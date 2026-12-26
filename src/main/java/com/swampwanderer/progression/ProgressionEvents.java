package com.swampwanderer.progression;

import com.swampwanderer.SwampWandererMod;
import com.swampwanderer.combat.WeaponAbilitySystem;
import com.swampwanderer.compat.EpicFightSkillBridge;
import com.swampwanderer.compat.IronsSpellbooksCompat;
import com.swampwanderer.compat.LichKatanaCombat;
import com.swampwanderer.entity.ForgottenSwampWandererEntity;
import com.swampwanderer.item.SoulXpShardItem;
import com.swampwanderer.item.TwinBogIronFangsItem;
import com.swampwanderer.item.TwinBogIronFangsOffhandItem;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.PlayLevelSoundEvent;
import net.neoforged.neoforge.event.VanillaGameEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import net.neoforged.neoforge.event.entity.living.LivingHealEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.entity.player.CriticalHitEvent;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Loads progression config on startup and reapplies stats/skills across player lifecycle events.
 */
@EventBusSubscriber(modid = SwampWandererMod.MODID)
public final class ProgressionEvents {
    private static final Map<UUID, Integer> CRIT_EVENT_TICK = new java.util.concurrent.ConcurrentHashMap<>();
    private static final Map<UUID, int[]> BLOODLUST_STATE = new java.util.concurrent.ConcurrentHashMap<>();
    private static final Map<UUID, Integer> DUELIST_HIT_COUNT = new java.util.concurrent.ConcurrentHashMap<>();
    private static final ResourceLocation BLOODLUST_DMG_ID = ResourceLocation.fromNamespaceAndPath("swampwanderer", "spec_bloodlust_dmg");
    private static final ResourceLocation BLOODLUST_SPD_ID = ResourceLocation.fromNamespaceAndPath("swampwanderer", "spec_bloodlust_spd");

    private ProgressionEvents() {}

    @SubscribeEvent
    public static void onServerStarting(ServerStartingEvent event) {
        ProgressionConfigManager.load();
        com.swampwanderer.classes.ClassConfigManager.load();
    }

    @SubscribeEvent
    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            ProgressionConfigManager.applyToPlayer(player);
            IronsSpellbooksCompat.unlockEldritchSpells(player);
            ProgressionNetwork.syncTo(player);
        }
    }

    @SubscribeEvent
    public static void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            ProgressionConfigManager.applyToPlayer(player);
            player.setHealth(player.getMaxHealth());
            IronsSpellbooksCompat.restoreFullMana(player);
            EpicFightSkillBridge.restoreFullStamina(player);
            player.getPersistentData().putInt("swampwanderer_respawn_fill_ticks", 3);
            IronsSpellbooksCompat.unlockEldritchSpells(player);
            ProgressionNetwork.syncTo(player);
        }
    }

    @SubscribeEvent
    public static void onChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            ProgressionConfigManager.applyToPlayer(player);
            IronsSpellbooksCompat.unlockEldritchSpells(player);
            ProgressionNetwork.syncTo(player);
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            int respawnFill = player.getPersistentData().getInt("swampwanderer_respawn_fill_ticks");
            if (respawnFill > 0) {
                player.getPersistentData().putInt("swampwanderer_respawn_fill_ticks", respawnFill - 1);
                player.setHealth(player.getMaxHealth());
                IronsSpellbooksCompat.restoreFullMana(player);
                EpicFightSkillBridge.restoreFullStamina(player);
            }
            EpicFightSkillBridge.tickCoexistingSkills(player);
            com.swampwanderer.item.WayfarerWarriorArmorItem.updateSetBonus(player);
            com.swampwanderer.item.BlightShroudArmorItem.tickSwampResilience(player);
            PlayerProgressionData data = player.getData(ProgressionAttachments.PLAYER_PROGRESSION);
            if (data.getQuenCooldownTicks() > 0) {
                data.setQuenCooldownTicks(data.getQuenCooldownTicks() - 1);
            }
            if (data.getQuenShieldHp() > 0.0f && !player.hasEffect(SwampWandererMod.QUEN_SHIELD)) {
                data.setQuenShieldHp(0.0f);
            }
            int[] bl = BLOODLUST_STATE.get(player.getUUID());
            if (bl != null && bl[0] > 0 && player.tickCount > bl[1]) {
                BLOODLUST_STATE.remove(player.getUUID());
                clearBloodlustModifiers(player);
            }
            long btExpiry = player.getPersistentData().getLong("swampwanderer_bloodthirsty_expiry");
            if (btExpiry > 0L && player.level().getGameTime() >= btExpiry) {
                player.getPersistentData().remove("swampwanderer_bloodthirsty_expiry");
                player.getPersistentData().remove("swampwanderer_bloodthirsty_stacks");
                clearBloodthirstyModifiers(player);
            }
        }
    }

    @SubscribeEvent
    public static void onLivingHeal(LivingHealEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            double reforgeHeal = com.swampwanderer.reforge.ReforgeHelper.collectEquippedBonuses(player).healPowerPct();
            if (reforgeHeal > 0.001) {
                event.setAmount(Math.max(0.0f, event.getAmount() * (float) Math.max(0.1, 1.0 + reforgeHeal)));
            }
            if (com.swampwanderer.reforge.ReforgeHelper.collectEquippedBonuses(player).hasBlessedSet()
                && event.getAmount() > 0.0f
                && !player.getPersistentData().getBoolean("swampwanderer_blessed_tick")) {
                player.getPersistentData().putBoolean("swampwanderer_blessed_tick", true);
                try {
                    for (MobEffectInstance eff : new java.util.ArrayList<>(player.getActiveEffects())) {
                        if (eff.getEffect().value().getCategory() == MobEffectCategory.HARMFUL && eff.getDuration() > 10) {
                            int newDur = Math.max(1, Math.round(eff.getDuration() * 0.80f));
                            player.removeEffect(eff.getEffect());
                            player.addEffect(new MobEffectInstance(
                                eff.getEffect(), newDur, eff.getAmplifier(),
                                eff.isAmbient(), eff.isVisible(), eff.showIcon()
                            ));
                        }
                    }
                } finally {
                    player.getPersistentData().putBoolean("swampwanderer_blessed_tick", false);
                }
            }
        }
    }

    @SubscribeEvent
    public static void onMobEffectApplicable(net.neoforged.neoforge.event.entity.living.MobEffectEvent.Applicable event) {
        if (com.swampwanderer.item.BlightShroudArmorItem.getEquippedSetTier(event.getEntity()) >= 1
            && com.swampwanderer.item.BlightShroudArmorItem.isSwampResilienceBlockedEffect(event.getEffectInstance().getEffect())) {
            event.setResult(net.neoforged.neoforge.event.entity.living.MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
        }
    }

    public static double computeUncappedCritChance(
        net.minecraft.world.entity.player.Player player,
        PlayerProgressionData data,
        ProgressionConfig config
    ) {
        return computeUncappedCritChance(player, data, config, true);
    }

    public static double computeUncappedCritChance(
        net.minecraft.world.entity.player.Player player,
        PlayerProgressionData data,
        ProgressionConfig config,
        boolean includeClassBonus
    ) {
        if (player == null || data == null || config == null) {
            return 0.0;
        }
        ProgressionConfig.PassiveRule ccRule = config.getPassiveRule(PassiveStat.CRIT_CHANCE);
        WeaponMastery.MasteryResult mastery = WeaponMastery.evaluate(
            data, player.getMainHandItem(), player.getOffhandItem()
        );
        double classCrit = 0.0;
        if (includeClassBonus) {
            com.swampwanderer.classes.ClassStatCalculator.ComputedClassStats classStats =
                com.swampwanderer.classes.ClassStatCalculator.compute(
                    data.getClassData(), com.swampwanderer.classes.ClassConfigManager.get()
                );
            classCrit = classStats.critChanceBonus();
        }
        double weaponCrit = (player.getMainHandItem().getItem() instanceof TwinBogIronFangsItem
            || player.getOffhandItem().getItem() instanceof TwinBogIronFangsOffhandItem) ? 5.0 : 0.0;
        var reforgeBonuses = com.swampwanderer.reforge.ReforgeHelper.collectEquippedBonuses(player);
        double externalCritPct = net.minecraft.core.registries.BuiltInRegistries.ATTRIBUTE
            .getHolder(ResourceLocation.fromNamespaceAndPath("apothic_attributes", "crit_chance"))
            .map(player::getAttribute)
            .map(inst -> Math.max(0.0, inst.getValue() - inst.getBaseValue()) * 100.0)
            .orElse(0.0);
        return ccRule.cumulativeBonus(PassiveStat.CRIT_CHANCE, data.getPassiveRank(PassiveStat.CRIT_CHANCE))
            + classCrit
            + mastery.bonusCritChance()
            + weaponCrit
            + externalCritPct
            + reforgeBonuses.critChancePct()
            + com.swampwanderer.item.ShadowAssassinArmorItem.getSetCritChanceBonus(
                com.swampwanderer.item.ShadowAssassinArmorItem.getEquippedSetTier(player))
            + com.swampwanderer.item.BlightShroudArmorItem.getSetCritChanceBonus(
                com.swampwanderer.item.BlightShroudArmorItem.getEquippedSetTier(player));
    }

    public static double computeCritChance(
        net.minecraft.world.entity.player.Player player,
        PlayerProgressionData data,
        ProgressionConfig config,
        boolean includeBackstab
    ) {
        return computeCritChance(player, data, config, includeBackstab, true);
    }

    public static double computeCritChance(
        net.minecraft.world.entity.player.Player player,
        PlayerProgressionData data,
        ProgressionConfig config,
        boolean includeBackstab,
        boolean includeClassBonus
    ) {
        double raw = computeUncappedCritChance(player, data, config, includeClassBonus);
        double cap = com.swampwanderer.classes.ClassConfigManager.get().critChanceCapPercent;
        return Math.min(cap, Math.max(0.0, raw));
    }

    @SubscribeEvent
    public static void onCriticalHit(CriticalHitEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        CRIT_EVENT_TICK.put(player.getUUID(), player.tickCount);
        ProgressionConfig config = ProgressionConfigManager.get();
        PlayerProgressionData data = player.getData(ProgressionAttachments.PLAYER_PROGRESSION);
        com.swampwanderer.classes.ClassConfig classCfg = com.swampwanderer.classes.ClassConfigManager.get();
        com.swampwanderer.classes.ClassStatCalculator.ComputedClassStats classStats =
            com.swampwanderer.classes.ClassStatCalculator.compute(data.getClassData(), classCfg);
        double critChance = computeCritChance(player, data, config, false);
        if (!event.isCriticalHit() && critChance > 0.0 && player.getRandom().nextDouble() * 100.0 < critChance) {
            event.setCriticalHit(true);
        }
        if (event.isCriticalHit()) {
            float mult = (float) classCfg.baseCritMultiplier;
            event.setDamageMultiplier(mult);
            if (event.getTarget() instanceof LivingEntity target
                && com.swampwanderer.item.BlightShroudArmorItem.getEquippedSetTier(player) >= 2) {
                target.addEffect(new MobEffectInstance(SwampWandererMod.BLIGHT_CORROSION, 80, 0, false, true, true));
            }
            ProgressionNetwork.sendCritFeedback(player, false, mult);
            if (event.getTarget() instanceof net.minecraft.world.entity.Entity targetEntity
                && targetEntity.level() instanceof ServerLevel srv) {
                srv.sendParticles(
                    ParticleTypes.ENCHANTED_HIT,
                    targetEntity.getX(),
                    targetEntity.getY() + targetEntity.getBbHeight() * 0.55,
                    targetEntity.getZ(),
                    10, 0.25, 0.25, 0.25, 0.12
                );
            }
        }
    }

    @SubscribeEvent
    public static void onLivingIncomingDamage(LivingIncomingDamageEvent event) {
        if (event.getSource().getEntity() instanceof net.minecraft.world.entity.Mob mobAttacker
            && (IronsSpellbooksCompat.isRooted(mobAttacker) || mobAttacker.hasEffect(SwampWandererMod.ROOT_STUN))) {
            event.setCanceled(true);
            return;
        }
        if (event.getSource().is(DamageTypes.SONIC_BOOM) && event.getEntity() instanceof ServerPlayer targetPlayer) {
            long lastDodge = targetPlayer.getPersistentData().getLong("swampwanderer_last_dodge_tick");
            if (targetPlayer.level().getGameTime() - lastDodge <= 16L) {
                event.setCanceled(true);
                return;
            }
            if (event.getSource().getEntity() instanceof net.minecraft.world.entity.monster.warden.Warden w
                && w.getTarget() != targetPlayer) {
                event.setCanceled(true);
                return;
            }
        }
        if (event.getSource().getEntity() instanceof ServerPlayer attacker
            && attacker != event.getEntity()) {
            ProgressionConfig config = ProgressionConfigManager.get();
            PlayerProgressionData atkData = attacker.getData(ProgressionAttachments.PLAYER_PROGRESSION);
            com.swampwanderer.classes.ClassConfig classCfg = com.swampwanderer.classes.ClassConfigManager.get();
            com.swampwanderer.classes.ClassStatCalculator.ComputedClassStats classStats =
                com.swampwanderer.classes.ClassStatCalculator.compute(atkData.getClassData(), classCfg);
            WeaponMastery.MasteryResult mastery = WeaponMastery.evaluate(
                atkData, attacker.getMainHandItem(), attacker.getOffhandItem()
            );
            float dmgMult = mastery.damageMultiplier();

            String waId = WeaponAbilitySystem.getAbilityId(event.getSource());
            boolean allowClassDmg = (waId == null) || WeaponAbilitySystem.allowsClassDamage(waId);

            if (allowClassDmg
                && isInvisibleEffect(attacker)
                && com.swampwanderer.classes.ClassRules.hasFullInvisibilityUnlocked(atkData)) {
                dmgMult *= 1.25f;
            }
            if (dmgMult != 1.0f) {
                event.setAmount(event.getAmount() * dmgMult);
            }

            // Apply Crit for direct hits that bypassed Vanilla CriticalHitEvent (e.g. Epic Fight)
            if (event.getSource().getDirectEntity() == attacker) {
                Integer lastCritTick = CRIT_EVENT_TICK.get(attacker.getUUID());
                if (lastCritTick == null || lastCritTick != attacker.tickCount) {
                    double critChance = computeCritChance(attacker, atkData, config, false, allowClassDmg);
                    if (critChance > 0.0 && attacker.getRandom().nextDouble() * 100.0 < critChance) {
                        float mult = (float) classCfg.baseCritMultiplier;
                        event.setAmount(event.getAmount() * mult);
                        if (com.swampwanderer.item.BlightShroudArmorItem.getEquippedSetTier(attacker) >= 2) {
                            event.getEntity().addEffect(new MobEffectInstance(SwampWandererMod.BLIGHT_CORROSION, 80, 0, false, true, true));
                        }
                        ProgressionNetwork.sendCritFeedback(attacker, false, mult);
                        attacker.level().playSound(
                            null,
                            event.getEntity().getX(),
                            event.getEntity().getY(),
                            event.getEntity().getZ(),
                            net.minecraft.sounds.SoundEvents.PLAYER_ATTACK_CRIT,
                            net.minecraft.sounds.SoundSource.PLAYERS,
                            1.0f,
                            1.15f
                        );
                        if (event.getEntity().level() instanceof ServerLevel srv) {
                            srv.sendParticles(
                                ParticleTypes.CRIT,
                                event.getEntity().getX(),
                                event.getEntity().getY() + event.getEntity().getBbHeight() * 0.5,
                                event.getEntity().getZ(),
                                12, 0.25, 0.25, 0.25, 0.1
                            );
                            srv.sendParticles(
                                ParticleTypes.ENCHANTED_HIT,
                                event.getEntity().getX(),
                                event.getEntity().getY() + event.getEntity().getBbHeight() * 0.55,
                                event.getEntity().getZ(),
                                8, 0.25, 0.25, 0.25, 0.12
                            );
                        }
                    }
                }
                boolean hitFromBehind = isBehindTarget(attacker, event.getEntity());
                var atkReforge = com.swampwanderer.reforge.ReforgeHelper.collectEquippedBonuses(attacker);
                if (atkReforge.debuffDamagePct() > 0.001) {
                    boolean targetHasDebuff = false;
                    for (MobEffectInstance eff : event.getEntity().getActiveEffects()) {
                        if (eff.getEffect().value().getCategory() == MobEffectCategory.HARMFUL) {
                            targetHasDebuff = true;
                            break;
                        }
                    }
                    if (targetHasDebuff) {
                        event.setAmount(event.getAmount() * (float) (1.0 + atkReforge.debuffDamagePct()));
                    }
                }
                if (atkReforge.backstabDamageBonus() > 0.001 && hitFromBehind) {
                    event.setAmount(event.getAmount() * (float) (1.0 + atkReforge.backstabDamageBonus()));
                }
                if (atkReforge.hasDeepWounds() && event.getAmount() > 0.0f) {
                    applyDeepWounds(event.getEntity());
                }
                if (atkReforge.hasBloodthirsty() && event.getAmount() > 0.0f) {
                    applyBloodthirsty(attacker);
                }
                if (atkReforge.hasCataclysmic()
                    && event.getEntity().getHealth() / Math.max(1.0f, event.getEntity().getMaxHealth()) > 0.70f
                    && (event.getSource().is(net.minecraft.tags.DamageTypeTags.WITCH_RESISTANT_TO) || event.getSource().getDirectEntity() != attacker)) {
                    event.setAmount(event.getAmount() * 1.15f);
                }
                if (atkReforge.lifestealRatio() > 0.0001 && event.getAmount() > 0.0f) {
                    attacker.heal((float) (event.getAmount() * atkReforge.lifestealRatio()));
                }
            }
        }
        if (event.getEntity() instanceof ServerPlayer defender) {
            if (!defender.getPersistentData().getBoolean("swampwanderer_bastion_redirect") && event.getAmount() > 0.0f) {
                for (ServerPlayer ally : defender.serverLevel().getPlayers(p ->
                    p != defender && p.isAlive() && p.distanceToSqr(defender) <= 25.0
                    && com.swampwanderer.classes.ClassAllyHelper.isAlly(defender, p)
                    && p.getHealth() / Math.max(1.0f, p.getMaxHealth()) >= 0.25f)) {
                    int bastion = com.swampwanderer.reforge.ReforgeHelper.collectEquippedBonuses(ally).bastionPieces();
                    if (bastion > 0) {
                        double ratio = Math.min(0.25, 0.0625 * bastion);
                        float redirected = (float) (event.getAmount() * ratio);
                        event.setAmount(Math.max(0.0f, event.getAmount() - redirected));
                        ally.getPersistentData().putBoolean("swampwanderer_bastion_redirect", true);
                        try {
                            ally.hurt(ally.damageSources().magic(), redirected);
                        } finally {
                            ally.getPersistentData().putBoolean("swampwanderer_bastion_redirect", false);
                        }
                        break;
                    }
                }
            }
            // Stage 3/4 class incoming damage hooks attach here
        }
        if (!(event.getEntity() instanceof ServerPlayer player) || !player.hasEffect(SwampWandererMod.QUEN_SHIELD)) {
            return;
        }
        PlayerProgressionData data = player.getData(ProgressionAttachments.PLAYER_PROGRESSION);
        float shield = data.getQuenShieldHp();
        if (shield <= 0.0f) {
            player.removeEffect(SwampWandererMod.QUEN_SHIELD);
            return;
        }
        float dmg = event.getAmount();
        if (dmg <= 0.0f) {
            return;
        }
        event.setCanceled(true);
        ServerLevel level = player.serverLevel();
        float manaCost = dmg * 2.0f;
        if (WeaponAbilitySystem.tryConsumeMana(player, LichKatanaCombat.ABILITY_QUEN, manaCost)) {
            level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.9f, 1.3f);
            level.sendParticles(ParticleTypes.GLOW, player.getX(), player.getY() + 1.0, player.getZ(), 10, 0.4, 0.5, 0.4, 0.05);
        } else {
            WeaponAbilitySystem.tryDrainAllMana(player, LichKatanaCombat.ABILITY_QUEN);
            data.setQuenShieldHp(0.0f);
            player.removeEffect(SwampWandererMod.QUEN_SHIELD);
            com.swampwanderer.compat.EpicFightSkillBridge.playGuardBreak(player);
            level.playSound(null, player.blockPosition(), SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 1.0f, 1.4f);
            level.sendParticles(ParticleTypes.FLAME, player.getX(), player.getY() + 1.0, player.getZ(), 24, 0.6, 0.6, 0.6, 0.12);
            for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(3.5))) {
                if (target != player && target instanceof Enemy) {
                    Vec3 push = target.position().subtract(player.position()).normalize().scale(0.85);
                    target.push(push.x, 0.35, push.z);
                    WeaponAbilitySystem.dealDamage(player, target, LichKatanaCombat.ABILITY_QUEN, level.damageSources().magic(), 4.0f);
                }
            }
        }
    }

    @SubscribeEvent
    public static void onMobEffectAdded(MobEffectEvent.Added event) {
        if (!event.getEntity().level().isClientSide()
            && event.getEffectInstance().getEffect().value().getCategory() == MobEffectCategory.HARMFUL
            && !event.getEntity().getPersistentData().getBoolean("swampwanderer_venom_ext")
            && event.getEntity().getLastHurtByMob() instanceof ServerPlayer attacker
            && com.swampwanderer.reforge.ReforgeHelper.collectEquippedBonuses(attacker).hasVenomous()) {
            event.getEntity().getPersistentData().putBoolean("swampwanderer_venom_ext", true);
            MobEffectInstance cur = event.getEffectInstance();
            event.getEntity().addEffect(new MobEffectInstance(
                cur.getEffect(),
                Math.max(1, Math.round(cur.getDuration() * 1.25f)),
                cur.getAmplifier(),
                cur.isAmbient(),
                cur.isVisible(),
                cur.showIcon()
            ));
            event.getEntity().getPersistentData().putBoolean("swampwanderer_venom_ext", false);
        }
        if (event.getEntity() instanceof ServerPlayer player
            && (event.getEffectInstance().is(MobEffects.INVISIBILITY)
                || event.getEffectInstance().getEffect().is(ResourceLocation.fromNamespaceAndPath("irons_spellbooks", "true_invisibility")))) {
            if (!player.getPersistentData().getBoolean("swampwanderer_invis_doubled")
                && event.getEffectInstance().getDuration() > 600) {
                player.getPersistentData().putBoolean("swampwanderer_invis_doubled", true);
                MobEffectInstance cur = event.getEffectInstance();
                player.addEffect(new MobEffectInstance(
                    cur.getEffect(),
                    600,
                    cur.getAmplifier(),
                    cur.isAmbient(),
                    cur.isVisible(),
                    cur.showIcon()
                ));
                player.getPersistentData().putBoolean("swampwanderer_invis_doubled", false);
            }
        }
    }

    private static boolean isInvisibleEffect(LivingEntity entity) {
        if (entity.hasEffect(MobEffects.INVISIBILITY)) {
            return true;
        }
        return net.minecraft.core.registries.BuiltInRegistries.MOB_EFFECT
            .getHolder(ResourceLocation.fromNamespaceAndPath("irons_spellbooks", "true_invisibility"))
            .map(entity::hasEffect)
            .orElse(false);
    }

    @SubscribeEvent
    public static void onPlaySoundAtEntity(PlayLevelSoundEvent.AtEntity event) {
        if (event.getEntity() instanceof Player player && event.getSound() != null) {
            String path = event.getSound().value().getLocation().getPath();
            if (path.contains(".step") || path.endsWith("_step")) {
                PlayerProgressionData data = (player.level().isClientSide() && net.neoforged.fml.loading.FMLEnvironment.dist.isClient())
                    ? ClientDataBridge.getClientData(player)
                    : player.getData(ProgressionAttachments.PLAYER_PROGRESSION);
                double red = com.swampwanderer.classes.ClassStatCalculator.compute(
                    data.getClassData(), com.swampwanderer.classes.ClassConfigManager.get()
                ).quietStepsReduction();
                if (red >= 0.99) {
                    event.setCanceled(true);
                } else if (red > 0.001) {
                    event.setNewVolume(event.getNewVolume() * (float) Math.max(0.0, 1.0 - red));
                }
            }
        }
    }

    @SubscribeEvent
    public static void onVanillaGameEvent(VanillaGameEvent event) {
        if (event.getCause() instanceof Player player) {
            boolean isMovementVibration = event.getVanillaEvent().is(GameEvent.STEP)
                || event.getVanillaEvent().is(GameEvent.HIT_GROUND)
                || event.getVanillaEvent().is(GameEvent.SPLASH)
                || event.getVanillaEvent().is(GameEvent.SWIM);
            if (!isMovementVibration) {
                return;
            }
            PlayerProgressionData data = (player.level().isClientSide() && net.neoforged.fml.loading.FMLEnvironment.dist.isClient())
                ? ClientDataBridge.getClientData(player)
                : player.getData(ProgressionAttachments.PLAYER_PROGRESSION);
            double red = com.swampwanderer.classes.ClassStatCalculator.compute(
                data.getClassData(), com.swampwanderer.classes.ClassConfigManager.get()
            ).quietStepsReduction();
            if (red >= 0.99 || (red > 0.001 && player.getRandom().nextDouble() < red)) {
                event.setCanceled(true);
            }
        }
    }

    @SubscribeEvent
    public static void onLivingVisibility(LivingEvent.LivingVisibilityEvent event) {
        if (event.getEntity() instanceof Player player && !player.level().isClientSide()) {
            PlayerProgressionData data = player.getData(ProgressionAttachments.PLAYER_PROGRESSION);
            double red = com.swampwanderer.classes.ClassStatCalculator.compute(
                data.getClassData(), com.swampwanderer.classes.ClassConfigManager.get()
            ).quietStepsReduction();
            if (red > 0.001) {
                double visMult = Math.max(0.18, 1.0 - red * 0.82);
                event.modifyVisibility(visMult);
            }
        }
    }

    @SubscribeEvent
    public static void onLivingChangeTarget(LivingChangeTargetEvent event) {
        if (!(event.getNewAboutToBeSetTarget() instanceof Player player) || player.level().isClientSide()) {
            return;
        }
        LivingEntity mob = event.getEntity();
        if (mob.getPersistentData().getLong("swampwanderer_backstab_until") > mob.level().getGameTime()) {
            if (mob instanceof net.minecraft.world.entity.monster.warden.Warden warden) {
                warden.clearAnger(player);
            }
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onEntityTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof net.minecraft.world.entity.Mob mob) || mob.level().isClientSide()) {
            return;
        }
        long stunUntil = mob.getPersistentData().getLong("swampwanderer_stun_noai_until");
        if (stunUntil > 0L) {
            if (mob.level().getGameTime() < stunUntil) {
                if (!mob.isNoAi()) {
                    mob.setNoAi(true);
                }
                return;
            } else {
                mob.setNoAi(false);
                mob.getPersistentData().remove("swampwanderer_stun_noai_until");
            }
        }
        if (mob.hasEffect(SwampWandererMod.ROOT_STUN)) {
            mob.getNavigation().stop();
        }
        long dwExpiry = mob.getPersistentData().getLong("swampwanderer_deep_wounds_expiry");
        if (dwExpiry > 0L && mob.level().getGameTime() >= dwExpiry) {
            mob.getPersistentData().remove("swampwanderer_deep_wounds_expiry");
            mob.getPersistentData().remove("swampwanderer_deep_wounds_stacks");
            mob.getPersistentData().remove("swampwanderer_deep_wounds_last_tick");
            AttributeInstance armorAttr = mob.getAttribute(Attributes.ARMOR);
            if (armorAttr != null) {
                armorAttr.removeModifier(ResourceLocation.fromNamespaceAndPath(SwampWandererMod.MODID, "deep_wounds_shred"));
            }
        }
        if (mob.getPersistentData().getLong("swampwanderer_backstab_until") > mob.level().getGameTime()) {
            if (mob.getTarget() instanceof Player p && mob instanceof net.minecraft.world.entity.monster.warden.Warden warden) {
                warden.clearAnger(p);
            }
            mob.setTarget(null);
            mob.setLastHurtByMob(null);
            return;
        }
        if (mob.getPersistentData().contains("swampwanderer_unseen_ticks")) {
            mob.getPersistentData().remove("swampwanderer_unseen_ticks");
        }
    }

    private static void applyBackstabStun(LivingEntity target) {
        target.addEffect(new MobEffectInstance(SwampWandererMod.ROOT_STUN, 35, 0, false, true, true));
        target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 35, 4, false, false, false));
        if (target instanceof net.minecraft.world.entity.Mob mob) {
            mob.getPersistentData().putLong("swampwanderer_stun_noai_until", mob.level().getGameTime() + 35L);
            mob.setNoAi(true);
            mob.setTarget(null);
            mob.setLastHurtByMob(null);
            mob.getNavigation().stop();
            if (mob instanceof net.minecraft.world.entity.monster.warden.Warden warden) {
                clearWardenMemory(warden, null);
            }
        }
    }

    private static void clearWardenMemory(net.minecraft.world.entity.monster.warden.Warden warden, LivingEntity attacker) {
        if (attacker != null) {
            warden.clearAnger(attacker);
        }
        warden.setTarget(null);
        warden.setLastHurtByMob(null);
        var brain = warden.getBrain();
        brain.eraseMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.ATTACK_TARGET);
        brain.eraseMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.ROAR_TARGET);
        brain.eraseMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.LOOK_TARGET);
        brain.eraseMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.NEAREST_ATTACKABLE);
    }

    public static void activateQuen(ServerPlayer player) {
        if (player == null) {
            return;
        }
        if (!(player.getMainHandItem().getItem() instanceof com.swampwanderer.item.LichBlackKatanaItem)) {
            return;
        }
        if (!player.getPersistentData().getBoolean("swampwanderer_quen_guard_held")) {
            return;
        }
        if (player.hasEffect(SwampWandererMod.QUEN_SHIELD)) {
            return;
        }
        if (!WeaponAbilitySystem.tryConsumeMana(player, LichKatanaCombat.ABILITY_QUEN, 10.0f)) {
            player.displayClientMessage(
                Component.literal("Недостатньо мани для щита Квен (мін. 10)!").withStyle(ChatFormatting.RED),
                true
            );
            return;
        }
        PlayerProgressionData data = player.getData(ProgressionAttachments.PLAYER_PROGRESSION);
        data.setQuenShieldHp(9999.0f);
        data.setQuenCooldownTicks(0);
        player.addEffect(new MobEffectInstance(SwampWandererMod.QUEN_SHIELD, 20 * 600, 0, false, false, true));
        ServerLevel level = player.serverLevel();
        level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0f, 1.1f);
        level.sendParticles(ParticleTypes.GLOW, player.getX(), player.getY() + 1.0, player.getZ(), 18, 0.5, 0.6, 0.5, 0.08);
        player.displayClientMessage(
            Component.translatable("message.swampwanderer.quen_activated").withStyle(ChatFormatting.YELLOW),
            true
        );
    }

    @SubscribeEvent
    public static void onPlayerDrops(LivingDropsEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            if (player.level().getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY)) {
                return;
            }
            PlayerProgressionData data = player.getData(ProgressionAttachments.PLAYER_PROGRESSION);
            for (int i = 0; i < PlayerProgressionData.EXTRA_BAG_SIZE; i++) {
                ItemStack stack = data.getExtraBagStack(i);
                if (!stack.isEmpty()) {
                    ItemEntity drop = new ItemEntity(
                        player.level(),
                        player.getX(),
                        player.getY() + 0.5,
                        player.getZ(),
                        stack.copy()
                    );
                    drop.setPickUpDelay(40);
                    event.getDrops().add(drop);
                    data.setExtraBagStack(i, ItemStack.EMPTY);
                }
            }
            return;
        }

        if (event.getEntity() instanceof LivingEntity victim
            && event.getSource().getEntity() instanceof ServerPlayer) {
            if (isBossEntity(victim)) {
                if (victim instanceof ForgottenSwampWandererEntity || victim.getRandom().nextFloat() < 0.35f) {
                    event.getDrops().add(new ItemEntity(
                        victim.level(), victim.getX(), victim.getY() + 0.5, victim.getZ(),
                        new ItemStack(SwampWandererMod.RECOMBOBULATOR.get(), 1)
                    ));
                }
                if (victim instanceof ForgottenSwampWandererEntity || victim.getRandom().nextFloat() < 0.50f) {
                    event.getDrops().add(new ItemEntity(
                        victim.level(), victim.getX(), victim.getY() + 0.5, victim.getZ(),
                        new ItemStack(SwampWandererMod.REFORGE_STONE_SHADOWED.get(), 1)
                    ));
                }
                if (victim instanceof ForgottenSwampWandererEntity && victim.getRandom().nextFloat() < 0.25f) {
                    event.getDrops().add(new ItemEntity(
                        victim.level(), victim.getX(), victim.getY() + 0.5, victim.getZ(),
                        new ItemStack(SwampWandererMod.REFORGE_STONE_SHADOWED_ADVANCED.get(), 1)
                    ));
                }
            }
        }
    }

    @SubscribeEvent
    public static void onLivingDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof Player || event.getEntity().level().isClientSide()) {
            return;
        }
        LivingEntity victim = event.getEntity();
        ServerPlayer killer = null;
        if (event.getSource().getEntity() instanceof ServerPlayer sp) {
            killer = sp;
        } else if (victim.getKillCredit() instanceof ServerPlayer kp) {
            killer = kp;
        }
        if (killer == null) {
            return;
        }

        // Halved RPG XP from all mobs, credited instantly into the progression bar (no item drop)
        int xp = Math.max(2, (int) Math.round(victim.getMaxHealth() * (victim.getMaxHealth() >= 100.0f ? 0.75 : 0.40)));
        PlayerProgressionData data = killer.getData(ProgressionAttachments.PLAYER_PROGRESSION);
        int gained = data.addRpgXp(xp);

        ServerLevel level = killer.serverLevel();
        level.playSound(null, killer.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.45f, 1.35f);
        if (gained > 0) {
            level.playSound(null, killer.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.9f, 1.15f);
            killer.displayClientMessage(
                Component.translatable("message.swampwanderer.rpg_level_up", data.getRpgLevel(), gained)
                    .withStyle(ChatFormatting.GOLD),
                true
            );
        }
        ProgressionNetwork.syncTo(killer);
    }

    @SubscribeEvent
    public static void onItemPickupPre(ItemEntityPickupEvent.Pre event) {
        if (!(event.getPlayer() instanceof ServerPlayer player)) {
            return;
        }
        ItemEntity itemEntity = event.getItemEntity();
        ItemStack stack = itemEntity.getItem();
        if (stack.isEmpty() || itemEntity.hasPickUpDelay() || event.canPickup() == TriState.FALSE) {
            return;
        }
        if (stack.is(SwampWandererMod.SOUL_XP_SHARD.get())) {
            int totalXp = SoulXpShardItem.getXpAmount(stack) * Math.max(1, stack.getCount());
            PlayerProgressionData data = player.getData(ProgressionAttachments.PLAYER_PROGRESSION);
            int gained = data.addRpgXp(totalXp);
            itemEntity.discard();
            event.setCanPickup(TriState.FALSE);

            ServerLevel level = player.serverLevel();
            level.playSound(null, player.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.7f, 1.35f);
            if (gained > 0) {
                level.playSound(null, player.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.9f, 1.15f);
                player.displayClientMessage(
                    Component.translatable("message.swampwanderer.rpg_level_up", data.getRpgLevel(), gained)
                        .withStyle(ChatFormatting.GOLD),
                    true
                );
            }
            ProgressionNetwork.syncTo(player);
            return;
        }
        PlayerProgressionData data = player.getData(ProgressionAttachments.PLAYER_PROGRESSION);
        int unlocked = data.getUnlockedExtraBagSlots(ProgressionConfigManager.get());
        if (unlocked <= 0) {
            return;
        }
        if (player.getInventory().getFreeSlot() != -1 || player.getInventory().getSlotWithRemainingSpace(stack) != -1) {
            return;
        }
        int startCount = stack.getCount();
        for (int i = 0; i < unlocked && !stack.isEmpty(); i++) {
            ItemStack slot = data.getExtraBagStack(i);
            if (!slot.isEmpty() && ItemStack.isSameItemSameComponents(slot, stack) && slot.getCount() < slot.getMaxStackSize()) {
                int move = Math.min(stack.getCount(), slot.getMaxStackSize() - slot.getCount());
                slot.grow(move);
                stack.shrink(move);
                data.setExtraBagStack(i, slot);
            }
        }
        for (int i = 0; i < unlocked && !stack.isEmpty(); i++) {
            ItemStack slot = data.getExtraBagStack(i);
            if (slot.isEmpty()) {
                int move = Math.min(stack.getCount(), stack.getMaxStackSize());
                ItemStack placed = stack.copy();
                placed.setCount(move);
                stack.shrink(move);
                data.setExtraBagStack(i, placed);
            }
        }
        int moved = startCount - stack.getCount();
        if (moved > 0) {
            player.take(itemEntity, moved);
            player.serverLevel().playSound(
                null,
                player.getX(), player.getY(), player.getZ(),
                SoundEvents.ITEM_PICKUP,
                SoundSource.PLAYERS,
                0.2f,
                ((player.getRandom().nextFloat() - player.getRandom().nextFloat()) * 0.7f + 1.0f) * 2.0f
            );
            if (stack.isEmpty()) {
                itemEntity.discard();
                event.setCanPickup(TriState.FALSE);
            } else {
                itemEntity.setItem(stack);
            }
            ProgressionNetwork.syncTo(player);
        }
    }

    @SubscribeEvent
    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        UUID uid = event.getEntity().getUUID();
        CRIT_EVENT_TICK.remove(uid);
        BLOODLUST_STATE.remove(uid);
        DUELIST_HIT_COUNT.remove(uid);
        ProgressionNetwork.clearPlayerRateLimits(uid);
        com.swampwanderer.reforge.ReforgeHelper.clearReforgeCache(uid);
        EpicFightSkillBridge.clearPlayerAuxContainers(uid);
    }

    private static final class ClientDataBridge {
        private static PlayerProgressionData getClientData(Player player) {
            PlayerProgressionData d = com.swampwanderer.client.ProgressionClientState.getData();
            return d != null ? d : player.getData(ProgressionAttachments.PLAYER_PROGRESSION);
        }
    }

    private static final ResourceLocation BLOODTHIRSTY_DMG_ID =
        ResourceLocation.fromNamespaceAndPath(SwampWandererMod.MODID, "reforge_bloodthirsty_dmg");
    private static final ResourceLocation BLOODTHIRSTY_SPD_ID =
        ResourceLocation.fromNamespaceAndPath(SwampWandererMod.MODID, "reforge_bloodthirsty_spd");
    private static final ResourceLocation BLOODTHIRSTY_SRES_ID =
        ResourceLocation.fromNamespaceAndPath(SwampWandererMod.MODID, "reforge_bloodthirsty_sres");

    private static void applyBloodthirsty(ServerPlayer player) {
        long now = player.level().getGameTime();
        var pd = player.getPersistentData();
        int stacks = pd.getLong("swampwanderer_bloodthirsty_expiry") > now
            ? Math.min(5, pd.getInt("swampwanderer_bloodthirsty_stacks") + 1)
            : 1;
        pd.putInt("swampwanderer_bloodthirsty_stacks", stacks);
        pd.putLong("swampwanderer_bloodthirsty_expiry", now + 80L);
        clearBloodthirstyModifiers(player);
        AttributeInstance dmg = player.getAttribute(Attributes.ATTACK_DAMAGE);
        if (dmg != null) {
            dmg.addTransientModifier(new AttributeModifier(BLOODTHIRSTY_DMG_ID, 0.02 * stacks, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
        }
        AttributeInstance spd = player.getAttribute(Attributes.ATTACK_SPEED);
        if (spd != null) {
            spd.addTransientModifier(new AttributeModifier(BLOODTHIRSTY_SPD_ID, 0.02 * stacks, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
        }
        net.minecraft.core.registries.BuiltInRegistries.ATTRIBUTE
            .getHolder(ResourceLocation.fromNamespaceAndPath("irons_spellbooks", "spell_resist"))
            .ifPresent(holder -> {
                AttributeInstance sr = player.getAttribute(holder);
                if (sr != null) {
                    sr.addTransientModifier(new AttributeModifier(BLOODTHIRSTY_SRES_ID, -0.10, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
                }
            });
    }

    private static void clearBloodthirstyModifiers(ServerPlayer player) {
        AttributeInstance dmg = player.getAttribute(Attributes.ATTACK_DAMAGE);
        if (dmg != null) dmg.removeModifier(BLOODTHIRSTY_DMG_ID);
        AttributeInstance spd = player.getAttribute(Attributes.ATTACK_SPEED);
        if (spd != null) spd.removeModifier(BLOODTHIRSTY_SPD_ID);
        net.minecraft.core.registries.BuiltInRegistries.ATTRIBUTE
            .getHolder(ResourceLocation.fromNamespaceAndPath("irons_spellbooks", "spell_resist"))
            .ifPresent(holder -> {
                AttributeInstance sr = player.getAttribute(holder);
                if (sr != null) sr.removeModifier(BLOODTHIRSTY_SRES_ID);
            });
    }

    private static final ResourceLocation DEEP_WOUNDS_ID =
        ResourceLocation.fromNamespaceAndPath(SwampWandererMod.MODID, "deep_wounds_shred");

    private static void applyDeepWounds(LivingEntity target) {
        long now = target.level().getGameTime();
        var pd = target.getPersistentData();
        long lastTick = pd.getLong("swampwanderer_deep_wounds_last_tick");
        int stacks = (lastTick > 0L && (now - lastTick) <= 60L)
            ? pd.getInt("swampwanderer_deep_wounds_stacks")
            : 0;
        stacks = Math.min(5, stacks + 1);
        pd.putInt("swampwanderer_deep_wounds_stacks", stacks);
        pd.putLong("swampwanderer_deep_wounds_last_tick", now);
        pd.putLong("swampwanderer_deep_wounds_expiry", now + 80L);
        AttributeInstance armorAttr = target.getAttribute(Attributes.ARMOR);
        if (armorAttr != null) {
            armorAttr.removeModifier(DEEP_WOUNDS_ID);
            armorAttr.addTransientModifier(new AttributeModifier(
                DEEP_WOUNDS_ID, -0.03 * stacks, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL
            ));
        }
    }

    public static boolean isBossEntity(LivingEntity target) {
        return target instanceof ForgottenSwampWandererEntity
            || target instanceof net.minecraft.world.entity.boss.wither.WitherBoss
            || target instanceof net.minecraft.world.entity.boss.enderdragon.EnderDragon
            || target instanceof net.minecraft.world.entity.monster.ElderGuardian
            || target instanceof net.minecraft.world.entity.monster.warden.Warden
            || target.getType().is(net.neoforged.neoforge.common.Tags.EntityTypes.BOSSES);
    }

    public static boolean isBehindTarget(LivingEntity attacker, LivingEntity target) {
        Vec3 toTarget = new Vec3(target.getX() - attacker.getX(), 0.0, target.getZ() - attacker.getZ());
        Vec3 targetLook = Vec3.directionFromRotation(0.0f, target.getYRot());
        if (toTarget.lengthSqr() < 1.0E-5) return false;
        return toTarget.normalize().dot(targetLook.normalize()) > 0.5;
    }

    private static void applyBloodlustModifiers(ServerPlayer player, int stacks) {
        clearBloodlustModifiers(player);
        AttributeInstance dmg = player.getAttribute(Attributes.ATTACK_DAMAGE);
        if (dmg != null) {
            dmg.addTransientModifier(new AttributeModifier(BLOODLUST_DMG_ID, 0.015 * stacks, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
        }
        AttributeInstance spd = player.getAttribute(Attributes.ATTACK_SPEED);
        if (spd != null) {
            spd.addTransientModifier(new AttributeModifier(BLOODLUST_SPD_ID, 0.01 * stacks, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
        }
    }

    private static void clearBloodlustModifiers(ServerPlayer player) {
        AttributeInstance dmg = player.getAttribute(Attributes.ATTACK_DAMAGE);
        if (dmg != null) dmg.removeModifier(BLOODLUST_DMG_ID);
        AttributeInstance spd = player.getAttribute(Attributes.ATTACK_SPEED);
        if (spd != null) spd.removeModifier(BLOODLUST_SPD_ID);
    }
}
