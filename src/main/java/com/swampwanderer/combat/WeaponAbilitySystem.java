package com.swampwanderer.combat;

import com.swampwanderer.SwampWandererMod;
import com.swampwanderer.classes.ClassConfig;
import com.swampwanderer.classes.ClassConfigManager;
import com.swampwanderer.compat.IronsSpellbooksCompat;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TraceableEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * Universal entry point for weapon abilities (damage, effects, mana/stamina context,
 * cooldowns, entity tagging, reload filtering, and config-driven class exceptions).
 * By default, ALL class bonuses, debuffs, and perk triggers ignore weapon abilities
 * unless explicitly opted in under ClassConfig.weaponAbilityExceptions.
 * Zero client imports — safe on dedicated server.
 */
@EventBusSubscriber(modid = SwampWandererMod.MODID, bus = EventBusSubscriber.Bus.GAME)
public final class WeaponAbilitySystem {
    public static final String TAG_ABILITY_ID = "swampwanderer_weapon_ability_id";
    private static final String TAG_CLASS_PROC = "swampwanderer_class_proc";
    private static final String TAG_CD_PREFIX = "swampwanderer_wa_cd_";

    private static final ThreadLocal<Deque<String>> THREAD_ABILITY_STACK = ThreadLocal.withInitial(ArrayDeque::new);
    private static final Map<UUID, Deque<String>> PLAYER_ABILITY_STACK = new ConcurrentHashMap<>();
    private static final Map<UUID, Integer> CLASS_PROC_DEPTH = new ConcurrentHashMap<>();
    private static final Map<UUID, Float> LAST_CLASS_DMG_MULT = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> LAST_CLASS_DMG_TICK = new ConcurrentHashMap<>();

    private WeaponAbilitySystem() {}

    // ── Execution context ──

    public static void run(Player player, String abilityId, Runnable action) {
        if (action == null) {
            return;
        }
        call(player, abilityId, () -> {
            action.run();
            return null;
        });
    }

    public static <T> T call(Player player, String abilityId, Supplier<T> action) {
        if (action == null) {
            return null;
        }
        if (abilityId == null || abilityId.isBlank()) {
            return action.get();
        }
        Deque<String> threadStack = THREAD_ABILITY_STACK.get();
        threadStack.push(abilityId);
        Deque<String> playerStack = null;
        UUID playerId = player != null ? player.getUUID() : null;
        if (playerId != null) {
            playerStack = PLAYER_ABILITY_STACK.computeIfAbsent(playerId, k -> new ArrayDeque<>());
            playerStack.push(abilityId);
        }
        try {
            return action.get();
        } finally {
            if (!threadStack.isEmpty()) {
                threadStack.pop();
            }
            if (playerStack != null) {
                if (!playerStack.isEmpty()) {
                    playerStack.pop();
                }
                if (playerStack.isEmpty()) {
                    PLAYER_ABILITY_STACK.remove(playerId, playerStack);
                }
            }
        }
    }

    public static String getActiveAbilityId(Player player) {
        if (player != null) {
            Deque<String> stack = PLAYER_ABILITY_STACK.get(player.getUUID());
            if (stack != null && !stack.isEmpty()) {
                return stack.peek();
            }
            String castAbility = IronsSpellbooksCompat.getActiveWeaponCastAbilityId(player);
            if (castAbility != null) {
                return castAbility;
            }
        }
        Deque<String> threadStack = THREAD_ABILITY_STACK.get();
        return threadStack.isEmpty() ? null : threadStack.peek();
    }

    public static boolean isInWeaponAbility(Player player) {
        return getActiveAbilityId(player) != null;
    }

    // ── Unmistakable damage & entity tagging ──

    public static DamageSource tagDamageSource(DamageSource base, String abilityId) {
        if (base == null || abilityId == null || abilityId.isBlank()) {
            return base;
        }
        if (base instanceof WeaponAbilityDamageSource) {
            return base;
        }
        return new WeaponAbilityDamageSource(base, abilityId);
    }

    public static String getAbilityId(DamageSource source) {
        if (source == null) {
            return null;
        }
        if (source instanceof WeaponAbilityDamageSource wads) {
            return wads.getAbilityId();
        }
        Entity direct = source.getDirectEntity();
        if (direct != null && direct.getPersistentData().contains(TAG_ABILITY_ID)) {
            String tagged = direct.getPersistentData().getString(TAG_ABILITY_ID);
            if (!tagged.isBlank()) {
                return tagged;
            }
        }
        if (source.getEntity() instanceof Player player) {
            return getActiveAbilityId(player);
        }
        Deque<String> threadStack = THREAD_ABILITY_STACK.get();
        return threadStack.isEmpty() ? null : threadStack.peek();
    }

    public static boolean isWeaponAbility(DamageSource source) {
        return getAbilityId(source) != null;
    }

    public static boolean dealDamage(Player attacker, LivingEntity target, String abilityId, DamageSource baseSource, float amount) {
        if (target == null || baseSource == null) {
            return false;
        }
        DamageSource tagged = tagDamageSource(baseSource, abilityId);
        return Boolean.TRUE.equals(call(attacker, abilityId, () -> target.hurt(tagged, amount)));
    }

    public static boolean applyEffect(Player attacker, LivingEntity target, String abilityId, MobEffectInstance effect) {
        if (target == null || effect == null) {
            return false;
        }
        return Boolean.TRUE.equals(call(attacker, abilityId, () -> target.addEffect(effect, attacker)));
    }

    public static void tagEntity(Entity entity, String abilityId) {
        if (entity != null && abilityId != null && !abilityId.isBlank()) {
            entity.getPersistentData().putString(TAG_ABILITY_ID, abilityId);
        }
    }

    // ── Resource costs ──

    public static boolean tryConsumeMana(ServerPlayer player, String abilityId, float amount) {
        if (player == null) {
            return false;
        }
        return Boolean.TRUE.equals(call(player, abilityId, () -> IronsSpellbooksCompat.consumeMana(player, amount)));
    }

    public static void tryDrainAllMana(ServerPlayer player, String abilityId) {
        if (player == null) {
            return;
        }
        run(player, abilityId, () -> IronsSpellbooksCompat.drainAllMana(player));
    }

    // ── Cooldowns ──

    public static boolean isOnCooldown(ServerPlayer player, String abilityId) {
        return getRemainingCooldownTicks(player, abilityId) > 0;
    }

    public static int getRemainingCooldownTicks(ServerPlayer player, String abilityId) {
        if (player == null || abilityId == null || abilityId.isBlank()) {
            return 0;
        }
        long cdUntil = player.getPersistentData().getLong(TAG_CD_PREFIX + abilityId);
        long now = player.level().getGameTime();
        return (int) Math.max(0L, cdUntil - now);
    }

    public static void startCooldown(ServerPlayer player, String abilityId, int ticks) {
        if (player == null || abilityId == null || abilityId.isBlank()) {
            return;
        }
        long now = player.level().getGameTime();
        player.getPersistentData().putLong(TAG_CD_PREFIX + abilityId, now + Math.max(0, ticks));
    }

    // ── Universal class-proc & multiplier tracking (decouples weapons from class handlers) ──

    public static void runAsClassProc(ServerPlayer player, Runnable action) {
        if (action == null) {
            return;
        }
        if (player == null) {
            action.run();
            return;
        }
        UUID id = player.getUUID();
        CLASS_PROC_DEPTH.merge(id, 1, Integer::sum);
        try {
            action.run();
        } finally {
            CLASS_PROC_DEPTH.computeIfPresent(id, (k, v) -> v <= 1 ? null : v - 1);
        }
    }

    public static boolean isInClassProc(ServerPlayer player) {
        return player != null && CLASS_PROC_DEPTH.getOrDefault(player.getUUID(), 0) > 0;
    }

    public static boolean isClassProcDamage(ServerPlayer player, DamageSource source) {
        if (isInClassProc(player)) {
            return true;
        }
        return source != null
            && source.getDirectEntity() != null
            && source.getDirectEntity().getPersistentData().getBoolean(TAG_CLASS_PROC);
    }

    public static void recordClassDamageMultiplier(ServerPlayer player, float mult) {
        if (player == null || !Float.isFinite(mult) || mult <= 1.0001f) {
            return;
        }
        UUID id = player.getUUID();
        long now = player.level().getGameTime();
        Long prevTick = LAST_CLASS_DMG_TICK.get(id);
        float prevMult = (prevTick != null && prevTick == now) ? LAST_CLASS_DMG_MULT.getOrDefault(id, 1.0f) : 1.0f;
        LAST_CLASS_DMG_TICK.put(id, now);
        LAST_CLASS_DMG_MULT.put(id, prevMult * mult);
    }

    public static float consumeClassDamageMultiplier(ServerPlayer player) {
        if (player == null) {
            return 1.0f;
        }
        UUID id = player.getUUID();
        Long tick = LAST_CLASS_DMG_TICK.remove(id);
        Float mult = LAST_CLASS_DMG_MULT.remove(id);
        if (tick != null && mult != null && mult > 1.0f && player.level().getGameTime() - tick <= 1L) {
            return mult;
        }
        return 1.0f;
    }

    public static float computeReloadDamage(ServerPlayer player, String reloadAbilityId, DamageSource source, float actualDamage) {
        if (player == null || actualDamage <= 0.0f) {
            return 0.0f;
        }
        if (isWeaponAbility(source)) {
            return 0.0f;
        }
        if (isClassProcDamage(player, source) && !allowsClassTriggers(reloadAbilityId)) {
            return 0.0f;
        }
        float classMult = allowsClassDamage(reloadAbilityId) ? 1.0f : consumeClassDamageMultiplier(player);
        return actualDamage / Math.max(1.0f, classMult);
    }

    public static boolean canTriggerReloadOnKill(ServerPlayer player, String reloadAbilityId, DamageSource source) {
        if (player == null) {
            return false;
        }
        if (isWeaponAbility(source)) {
            return false;
        }
        if (isClassProcDamage(player, source) && !allowsClassTriggers(reloadAbilityId)) {
            return false;
        }
        return true;
    }

    // ── Config-driven exception checks (ALL default false) ──

    private static ClassConfig.WeaponAbilityExceptionCfg getException(String abilityId) {
        if (abilityId == null || abilityId.isBlank()) {
            return null;
        }
        return ClassConfigManager.get().getWeaponAbilityException(abilityId);
    }

    public static boolean allowsClassDamage(String abilityId) {
        ClassConfig.WeaponAbilityExceptionCfg ex = getException(abilityId);
        return ex != null && ex.allowClassDamageModifiers;
    }

    public static boolean allowsClassResource(String abilityId) {
        ClassConfig.WeaponAbilityExceptionCfg ex = getException(abilityId);
        return ex != null && ex.allowClassResourceModifiers;
    }

    public static boolean allowsClassCooldown(String abilityId) {
        ClassConfig.WeaponAbilityExceptionCfg ex = getException(abilityId);
        return ex != null && ex.allowClassCooldownModifiers;
    }

    public static boolean allowsClassTriggers(String abilityId) {
        ClassConfig.WeaponAbilityExceptionCfg ex = getException(abilityId);
        return ex != null && ex.allowClassPerkTriggers;
    }

    public static boolean allowsClassEffects(String abilityId) {
        ClassConfig.WeaponAbilityExceptionCfg ex = getException(abilityId);
        return ex != null && ex.allowClassEffectModifiers;
    }

    // ── Lifecycle & spawned-entity propagation ──

    @SubscribeEvent
    public static void onEntityJoinLevel(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide()) {
            return;
        }
        Entity ent = event.getEntity();
        Entity owner = null;
        if (ent instanceof Projectile proj) {
            owner = proj.getOwner();
        } else if (ent instanceof AreaEffectCloud cloud) {
            owner = cloud.getOwner();
        } else if (ent instanceof TraceableEntity traceable) {
            owner = traceable.getOwner();
        }
        if (!(owner instanceof ServerPlayer sp)) {
            return;
        }
        String activeId = getActiveAbilityId(sp);
        if (activeId != null) {
            tagEntity(ent, activeId);
        }
        if (isInClassProc(sp)) {
            ent.getPersistentData().putBoolean(TAG_CLASS_PROC, true);
        }
    }

    @SubscribeEvent
    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            clearPlayerState(player.getUUID());
        }
    }

    @SubscribeEvent
    public static void onLivingDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            clearPlayerState(player.getUUID());
        }
    }

    private static void clearPlayerState(UUID id) {
        PLAYER_ABILITY_STACK.remove(id);
        CLASS_PROC_DEPTH.remove(id);
        LAST_CLASS_DMG_MULT.remove(id);
        LAST_CLASS_DMG_TICK.remove(id);
    }
}
