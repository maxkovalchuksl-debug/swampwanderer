package com.swampwanderer.combat;

import com.swampwanderer.SwampWandererMod;
import com.swampwanderer.classes.ClassAllyHelper;
import com.swampwanderer.classes.ClassWeaponTags;
import com.swampwanderer.classes.SubclassType;
import com.swampwanderer.compat.EpicFightSkillBridge;
import com.swampwanderer.progression.PlayerProgressionData;
import com.swampwanderer.progression.ProgressionAttachments;
import com.swampwanderer.progression.ProgressionNetwork;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TieredItem;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Berserk-exclusive Charged Heavy Attack (#33):
 * Long risky windup (+20% incoming damage while charging) that shatters enemy guard
 * or deals massive Sekiro posture damage.
 * Zero client imports — safe on dedicated server.
 */
@EventBusSubscriber(modid = SwampWandererMod.MODID, bus = EventBusSubscriber.Bus.GAME)
public final class BerserkHeavyAttackSystem {
    private static final class ChargeSession {
        final long startTick;
        boolean readySoundPlayed;

        ChargeSession(long startTick) {
            this.startTick = startTick;
        }
    }

    private static final Map<UUID, ChargeSession> CHARGING = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> LAST_USE_TICK = new ConcurrentHashMap<>();

    private BerserkHeavyAttackSystem() {}

    public static int getCooldownTicksLeft(ServerPlayer player) {
        if (player == null) {
            return 0;
        }
        long last = LAST_USE_TICK.getOrDefault(player.getUUID(), -1000L);
        return (int) Math.max(0L, (last + CombatCoreConfig.get().berserkHeavyCooldownTicks) - player.level().getGameTime());
    }

    public static boolean isBerserkEligible(ServerPlayer player) {
        if (player == null || !player.isAlive() || player.isSpectator()) {
            return false;
        }
        PlayerProgressionData data = player.getData(ProgressionAttachments.PLAYER_PROGRESSION);
        if (!data.getClassData().isSubclassActive(SubclassType.BERSERK)) {
            return false;
        }
        if (BloodsandBastionCombat.isPlayerControlsLocked(player)) {
            return false;
        }
        ItemStack main = player.getMainHandItem();
        if (main.isEmpty()) {
            return false;
        }
        return main.getItem() instanceof TieredItem
            || main.is(ClassWeaponTags.BERSERK)
            || main.is(ClassWeaponTags.COMBAT_WEAPONS);
    }

    private static void syncState(ServerPlayer player, boolean charging, float progress, int cdTicks) {
        PacketDistributor.sendToPlayer(player, new ProgressionNetwork.BerserkChargeStatePayload(charging, progress, cdTicks));
    }

    public static void handleChargeInput(ServerPlayer player, boolean start) {
        if (player == null) {
            return;
        }
        CombatCoreConfig cfg = CombatCoreConfig.get();
        long now = player.level().getGameTime();
        UUID id = player.getUUID();
        if (start) {
            if (!isBerserkEligible(player) || CHARGING.containsKey(id)) {
                return;
            }
            long last = LAST_USE_TICK.getOrDefault(id, -1000L);
            int remCd = (int) Math.max(0L, (last + cfg.berserkHeavyCooldownTicks) - now);
            if (remCd > 0) {
                syncState(player, false, 0.0f, remCd);
                return;
            }
            CHARGING.put(id, new ChargeSession(now));
            syncState(player, true, 0.0f, 0);
        } else {
            ChargeSession session = CHARGING.remove(id);
            if (session == null) {
                return;
            }
            long elapsed = now - session.startTick;
            if (elapsed >= cfg.berserkHeavyMinChargeTicks && isBerserkEligible(player)) {
                unleashHeavySmash(player);
            } else {
                long last = LAST_USE_TICK.getOrDefault(id, -1000L);
                int remCd = (int) Math.max(0L, (last + cfg.berserkHeavyCooldownTicks) - now);
                syncState(player, false, 0.0f, remCd);
            }
        }
    }

    private static void unleashHeavySmash(ServerPlayer player) {
        CombatCoreConfig cfg = CombatCoreConfig.get();
        if (EpicFightSkillBridge.isLoaded() && !EpicFightSkillBridge.consumeStamina(player, (float) cfg.berserkHeavyStaminaCost)) {
            player.displayClientMessage(
                Component.translatable("message.swampwanderer.berserk.no_stamina").withStyle(ChatFormatting.RED),
                true
            );
            syncState(player, false, 0.0f, 0);
            return;
        }
        ServerLevel sl = player.serverLevel();
        LAST_USE_TICK.put(player.getUUID(), sl.getGameTime());
        syncState(player, false, 0.0f, cfg.berserkHeavyCooldownTicks);
        EpicFightSkillBridge.playHeavySwingAnimation(player);

        double range = cfg.berserkHeavyRange;
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle().normalize();
        float dmg = (float) (player.getAttributeValue(Attributes.ATTACK_DAMAGE) * cfg.berserkHeavyDamageMultiplier);
        AABB box = player.getBoundingBox().inflate(range);

        List<LivingEntity> victims = sl.getEntitiesOfClass(
            LivingEntity.class,
            box,
            e -> e != player && e.isAlive() && !e.isSpectator()
        );
        for (LivingEntity target : victims) {
            if (ClassAllyHelper.isAlly(player, target)) {
                continue;
            }
            Vec3 to = target.position().add(0.0, target.getBbHeight() * 0.5, 0.0).subtract(eye);
            double dist = to.length();
            if (dist > range || dist < 0.05) {
                continue;
            }
            if (to.normalize().dot(look) < 0.57) {
                continue;
            }
            boolean targetGuarding = target.isBlocking()
                || (target instanceof ServerPlayer tp && EpicFightSkillBridge.isHoldingGuard(tp));
            if (targetGuarding) {
                PostureCombatSystem.triggerGuardBreak(target, player);
            }
            target.setLastHurtByPlayer(player);
            WeaponAbilitySystem.dealDamage(player, target, "berserk:charged_heavy", player.damageSources().playerAttack(player), dmg);
            float postureDmg = (float) Math.max(
                cfg.berserkHeavyMinPostureDamage,
                PostureCombatSystem.computeMaxPosture(target) * cfg.berserkHeavyPostureRatio
            );
            PostureCombatSystem.addPostureDamage(target, player, postureDmg);
        }

        Vec3 hitCenter = eye.add(look.scale(1.9)).add(0.0, -0.5, 0.0);
        sl.sendParticles(ParticleTypes.SWEEP_ATTACK, hitCenter.x, hitCenter.y, hitCenter.z, 2, 0.3, 0.15, 0.3, 0.0);
        sl.sendParticles(ParticleTypes.CRIT, hitCenter.x, hitCenter.y, hitCenter.z, 18, 0.65, 0.3, 0.65, 0.2);
        sl.sendParticles(ParticleTypes.FLAME, hitCenter.x, hitCenter.y, hitCenter.z, 14, 0.55, 0.25, 0.55, 0.08);
        sl.playSound(null, player.getX(), player.getY(), player.getZ(),
            SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1.0f, 0.65f);
        sl.playSound(null, player.getX(), player.getY(), player.getZ(),
            SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.65f, 0.7f);
        ProgressionNetwork.sendCombatFeel(player, PostureCombatSystem.KIND_BERSERK_HEAVY, 0.8f, 3);
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (CHARGING.isEmpty()) {
            return;
        }
        CombatCoreConfig cfg = CombatCoreConfig.get();
        var server = event.getServer();
        for (UUID id : new ArrayList<>(CHARGING.keySet())) {
            ServerPlayer player = server.getPlayerList().getPlayer(id);
            ChargeSession session = CHARGING.get(id);
            if (player == null || session == null || !isBerserkEligible(player)) {
                CHARGING.remove(id);
                if (player != null) {
                    syncState(player, false, 0.0f, 0);
                }
                continue;
            }
            long now = player.level().getGameTime();
            long elapsed = now - session.startTick;
            float progress = Math.min(1.0f, elapsed / (float) Math.max(1, cfg.berserkHeavyMinChargeTicks));
            player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 4, 2, false, false, false));

            ServerLevel sl = player.serverLevel();
            if (elapsed % 3L == 0L) {
                sl.sendParticles(
                    progress >= 1.0f ? ParticleTypes.CRIT : ParticleTypes.FLAME,
                    player.getX(), player.getY() + 1.0, player.getZ(),
                    progress >= 1.0f ? 6 : 3, 0.45, 0.45, 0.45, 0.05
                );
            }
            if (!session.readySoundPlayed && elapsed >= cfg.berserkHeavyMinChargeTicks) {
                session.readySoundPlayed = true;
                sl.playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.PLAYERS, 0.75f, 1.35f);
            }
            if (elapsed >= cfg.berserkHeavyMaxChargeTicks) {
                CHARGING.remove(id);
                unleashHeavySmash(player);
            } else if (elapsed % 2L == 0L) {
                syncState(player, true, progress, 0);
            }
        }
    }

    @SubscribeEvent
    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp && CHARGING.containsKey(sp.getUUID())) {
            event.setAmount(event.getAmount() * (float) (1.0 + CombatCoreConfig.get().berserkHeavyChargeVulnerability));
        }
    }

    @SubscribeEvent
    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        UUID id = event.getEntity().getUUID();
        CHARGING.remove(id);
        LAST_USE_TICK.remove(id);
    }

    @SubscribeEvent
    public static void onLivingDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            CHARGING.remove(sp.getUUID());
        }
    }
}
