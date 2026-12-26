package com.swampwanderer.combat;

import com.swampwanderer.SwampWandererMod;
import com.swampwanderer.compat.IronsSpellbooksCompat;
import com.swampwanderer.entity.JudgementCutEntity;
import com.swampwanderer.entity.LightningSlashProjectileEntity;
import com.swampwanderer.item.ChimeraYamatoItem;
import com.swampwanderer.progression.ProgressionNetwork;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Server-side combat & charge manager for Chimera Rider's Yamato (Катана Дімки):
 * - 3 electric charges, 450 mana total (150 mana per charge), channeled while holding side mouse button.
 * - While charges >= 1, every swing launches a Lightning Slash projectile (3.0 dmg, does not consume charge).
 * - Hitting 3 Lightning Slash blades applies Electroshock (1.5s = 30 ticks).
 * - Judgement Cut consumes 1 charge and targets crosshair/nearest living entity within 20 blocks (35.0 dmg).
 */
@EventBusSubscriber(modid = SwampWandererMod.MODID, bus = EventBusSubscriber.Bus.GAME)
public final class ChimeraYamatoCombat {
    public static final String ABILITY_CHARGE = "chimera_yamato:charge";
    public static final String ABILITY_LIGHTNING_SLASH = "chimera_yamato:lightning_slash";
    public static final String ABILITY_JUDGEMENT_CUT = "chimera_yamato:judgement_cut";

    public static final int MAX_CHARGES = 3;
    public static final float MANA_PER_CHARGE = 150.0f;         // 450 mana for 3 charges
    public static final float MANA_DRAIN_PER_TICK = 4.5f;       // ~1.67s per charge, 5.0s (100 ticks) total
    public static final double JUDGEMENT_CUT_RANGE = 20.0;
    public static final int ELECTROSHOCK_DURATION_TICKS = 30;   // 1.5s

    public static final byte ACTION_CHARGE_START = 0;
    public static final byte ACTION_CHARGE_STOP = 1;
    public static final byte ACTION_SWING_SLASH = 2;
    public static final byte ACTION_JUDGEMENT_CUT = 3;

    public static final String TAG_SHOCK_STACKS = "swampwanderer_yamato_shock_stacks";
    public static final String TAG_SHOCK_EXPIRE = "swampwanderer_yamato_shock_expire";

    private static final class ChargeState {
        int charges = 0;
        float progress = 0.0f;   // 0..MANA_PER_CHARGE
        boolean charging = false;
        long lastSlashTick = -100L;
        long lastJudgementTick = -100L;
    }

    private static final Map<UUID, ChargeState> STATES = new ConcurrentHashMap<>();

    private ChimeraYamatoCombat() {}

    private static ChargeState state(ServerPlayer player) {
        return STATES.computeIfAbsent(player.getUUID(), k -> new ChargeState());
    }

    public static void handleAction(ServerPlayer player, byte action) {
        if (player == null || !player.isAlive() || player.isSpectator()) {
            return;
        }
        ChargeState st = state(player);
        switch (action) {
            case ACTION_CHARGE_START -> {
                if (isHoldingYamato(player) && st.charges < MAX_CHARGES) {
                    st.charging = true;
                    sync(player, st);
                }
            }
            case ACTION_CHARGE_STOP -> {
                if (st.charging) {
                    st.charging = false;
                    sync(player, st);
                }
            }
            case ACTION_SWING_SLASH -> tryLaunchLightningSlash(player, st);
            case ACTION_JUDGEMENT_CUT -> tryJudgementCut(player, st);
            default -> {}
        }
    }

    private static boolean isHoldingYamato(ServerPlayer player) {
        return player.getMainHandItem().getItem() instanceof ChimeraYamatoItem;
    }

    private static void tryLaunchLightningSlash(ServerPlayer player, ChargeState st) {
        if (!isHoldingYamato(player) || st.charges <= 0) {
            return;
        }
        ServerLevel sl = player.serverLevel();
        long now = sl.getGameTime();
        if (now - st.lastSlashTick < 6L || WeaponAbilitySystem.isOnCooldown(player, ABILITY_LIGHTNING_SLASH)) {
            return;
        }
        st.lastSlashTick = now;
        WeaponAbilitySystem.startCooldown(player, ABILITY_LIGHTNING_SLASH, 6);

        float roll = (player.getRandom().nextFloat() - 0.5f) * 34.0f;
        LightningSlashProjectileEntity slash = new LightningSlashProjectileEntity(sl, player, player.getLookAngle(), roll);
        WeaponAbilitySystem.run(player, ABILITY_LIGHTNING_SLASH, () -> {
            WeaponAbilitySystem.tagEntity(slash, ABILITY_LIGHTNING_SLASH);
            sl.addFreshEntity(slash);
        });
        sl.playSound(
            null,
            player.getX(), player.getY() + 1.2, player.getZ(),
            SoundEvents.PLAYER_ATTACK_SWEEP,
            SoundSource.PLAYERS,
            0.75f,
            1.65f + (player.getRandom().nextFloat() * 0.25f)
        );
    }

    private static void tryJudgementCut(ServerPlayer player, ChargeState st) {
        if (!isHoldingYamato(player) || st.charges <= 0) {
            return;
        }
        ServerLevel sl = player.serverLevel();
        long now = sl.getGameTime();
        if (now - st.lastJudgementTick < 14L || WeaponAbilitySystem.isOnCooldown(player, ABILITY_JUDGEMENT_CUT)) {
            return;
        }
        LivingEntity target = findJudgementTarget(player);
        if (target == null) {
            return;
        }

        st.charges--;
        st.lastJudgementTick = now;
        st.charging = false;
        WeaponAbilitySystem.startCooldown(player, ABILITY_JUDGEMENT_CUT, 14);

        JudgementCutEntity cut = new JudgementCutEntity(sl, player, target);
        WeaponAbilitySystem.run(player, ABILITY_JUDGEMENT_CUT, () -> {
            WeaponAbilitySystem.tagEntity(cut, ABILITY_JUDGEMENT_CUT);
            sl.addFreshEntity(cut);
        });
        sl.playSound(
            null,
            player.getX(), player.getY() + 1.2, player.getZ(),
            SoundEvents.TRIDENT_THUNDER.value(),
            SoundSource.PLAYERS,
            0.55f,
            1.85f
        );
        sync(player, st);
    }

    private static LivingEntity findJudgementTarget(ServerPlayer player) {
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle().normalize();
        AABB box = player.getBoundingBox().inflate(JUDGEMENT_CUT_RANGE);

        List<LivingEntity> candidates = player.level().getEntitiesOfClass(
            LivingEntity.class,
            box,
            e -> e != player && e.isAlive() && !e.isSpectator()
                && !com.swampwanderer.classes.ClassAllyHelper.isAlly(player, e)
        );

        LivingEntity aimed = null;
        double aimedBest = Double.MAX_VALUE;
        LivingEntity nearest = null;
        double nearestDist = Double.MAX_VALUE;

        for (LivingEntity e : candidates) {
            Vec3 center = e.position().add(0.0, e.getBbHeight() * 0.55, 0.0);
            Vec3 to = center.subtract(eye);
            double dist = to.length();
            if (dist > JUDGEMENT_CUT_RANGE || dist < 0.05) {
                continue;
            }
            if (dist < nearestDist) {
                nearestDist = dist;
                nearest = e;
            }
            double dot = to.normalize().dot(look);
            if (dot > 0.86 && dist < aimedBest) {
                aimedBest = dist;
                aimed = e;
            }
        }
        return aimed != null ? aimed : nearest;
    }

    private static void sync(ServerPlayer player, ChargeState st) {
        float frac = st.charges >= MAX_CHARGES ? 0.0f : Math.max(0.0f, Math.min(1.0f, st.progress / MANA_PER_CHARGE));
        PacketDistributor.sendToPlayer(player, new ProgressionNetwork.YamatoStatePayload(st.charges, frac, st.charging));
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (STATES.isEmpty()) {
            return;
        }
        var server = event.getServer();
        for (Map.Entry<UUID, ChargeState> entry : STATES.entrySet()) {
            ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
            ChargeState st = entry.getValue();
            if (player == null || !player.isAlive()) {
                st.charging = false;
                continue;
            }
            if (!st.charging) {
                continue;
            }
            if (!isHoldingYamato(player) || st.charges >= MAX_CHARGES) {
                st.charging = false;
                sync(player, st);
                continue;
            }
            if (!WeaponAbilitySystem.tryConsumeMana(player, ABILITY_CHARGE, MANA_DRAIN_PER_TICK)) {
                st.charging = false;
                sync(player, st);
                continue;
            }
            st.progress += MANA_DRAIN_PER_TICK;
            ServerLevel sl = player.serverLevel();
            if (player.tickCount % 4 == 0) {
                IronsSpellbooksCompat.spawnSparkParticle(
                    sl, player.getX(), player.getY() + 1.0, player.getZ(), 0.18f, 0.65f, 1.0f
                );
            }
            if (st.progress >= MANA_PER_CHARGE) {
                st.progress -= MANA_PER_CHARGE;
                st.charges++;
                if (st.charges >= MAX_CHARGES) {
                    st.progress = 0.0f;
                    st.charging = false;
                }
                for (int i = 0; i < 4; i++) {
                    IronsSpellbooksCompat.spawnSparkParticle(
                        sl, player.getX(), player.getY() + 1.05, player.getZ(), 0.25f, 0.78f, 1.0f
                    );
                }
                sl.playSound(
                    null,
                    player.getX(), player.getY() + 1.0, player.getZ(),
                    SoundEvents.EXPERIENCE_ORB_PICKUP,
                    SoundSource.PLAYERS,
                    0.75f,
                    1.25f + st.charges * 0.2f
                );
            }
            sync(player, st);
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            STATES.remove(sp.getUUID());
        }
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            sync(sp, state(sp));
        }
    }
}
