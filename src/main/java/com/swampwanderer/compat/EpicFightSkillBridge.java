package com.swampwanderer.compat;

import com.swampwanderer.progression.PlayerProgressionData;
import com.swampwanderer.progression.ProgressionAttachments;
import com.swampwanderer.progression.ProgressionConfig;
import com.swampwanderer.progression.ProgressionConfig.ActiveRule;
import com.swampwanderer.progression.ProgressionConfig.SkillAvailability;
import com.swampwanderer.progression.ProgressionConfigManager;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.fml.ModList;
import yesman.epicfight.api.event.EpicFightEventHooks;
import yesman.epicfight.network.EpicFightNetworkManager;
import yesman.epicfight.registry.EpicFightRegistries;
import yesman.epicfight.skill.Skill;
import yesman.epicfight.skill.SkillCategories;
import yesman.epicfight.skill.SkillCategory;
import yesman.epicfight.skill.SkillContainer;
import yesman.epicfight.skill.SkillSlots;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch;
import yesman.epicfight.world.capabilities.entitypatch.player.ServerPlayerPatch;
import yesman.epicfight.world.capabilities.skill.PlayerSkills;

/**
 * Optional Epic Fight integration isolating skill discovery, always-active enforcement,
 * slot equipping, and configurable resource reduction scaling.
 */
public final class EpicFightSkillBridge {
    private static final Set<SkillCategory> ACTIVE_CATEGORIES = Set.of(
        SkillCategories.DODGE,
        SkillCategories.GUARD,
        SkillCategories.MOVER,
        SkillCategories.IDENTITY
    );

    public record ActiveSkillView(
        ResourceLocation id,
        String categoryKey,
        Component categoryName,
        Component displayName,
        Component description,
        int accentColor,
        ResourceLocation texture,
        ResourceLocation priorSkillId
    ) {}

    private EpicFightSkillBridge() {}

    public static boolean isLoaded() {
        return ModList.get().isLoaded("epicfight");
    }

    public static void registerCombatHooks() {
        if (!isLoaded()) {
            return;
        }
        Internal.registerHooks();
    }

    public static List<ActiveSkillView> listActiveSkills() {
        if (!isLoaded()) {
            return List.of();
        }
        return Internal.listActiveSkills();
    }

    public static void applyConfigToPlayer(ServerPlayer player, ProgressionConfig config) {
        if (!isLoaded()) {
            return;
        }
        Internal.applyConfigToPlayer(player, config);
    }

    public static Set<ResourceLocation> getServerLearnedActiveIds(ServerPlayer player) {
        if (!isLoaded()) {
            return Set.of();
        }
        return Internal.getLearnedActiveIds(player);
    }

    public static Set<ResourceLocation> getServerEquippedActiveIds(ServerPlayer player) {
        if (!isLoaded()) {
            return Set.of();
        }
        return Internal.getEquippedActiveIds(player);
    }

    public static boolean handleAction(
        ServerPlayer player,
        PlayerProgressionData data,
        ProgressionConfig config,
        ResourceLocation skillId,
        byte action
    ) {
        if (!isLoaded()) {
            return false;
        }
        return Internal.handleAction(player, data, config, skillId, action);
    }

    public static void tickCoexistingSkills(ServerPlayer player) {
        if (!isLoaded()) {
            return;
        }
        Internal.tickCoexistingSkills(player);
    }

    public static void clearPlayerAuxContainers(UUID playerId) {
        if (!isLoaded() || playerId == null) {
            return;
        }
        Internal.clearPlayerAux(playerId);
    }

    public static List<ResourceLocation> getDodgeSoundIds() {
        if (!isLoaded()) {
            return List.of();
        }
        return List.of(
            yesman.epicfight.registry.entries.EpicFightSounds.WHOOSH.get().getLocation(),
            yesman.epicfight.registry.entries.EpicFightSounds.WHOOSH_SMALL.get().getLocation(),
            yesman.epicfight.registry.entries.EpicFightSounds.WHOOSH_BIG.get().getLocation(),
            yesman.epicfight.registry.entries.EpicFightSounds.WHOOSH_SHARP.get().getLocation(),
            yesman.epicfight.registry.entries.EpicFightSounds.ROLL.get().getLocation()
        );
    }

    public static void executeGodOfWarDodge(ServerPlayer player, boolean isDoubleTap, CompoundTag args) {
        if (!isLoaded() || player == null) {
            return;
        }
        Internal.executeGodOfWarDodge(player, isDoubleTap, args);
    }

    public static void playGuardBreak(ServerPlayer player) {
        if (!isLoaded() || player == null) {
            return;
        }
        Internal.playGuardBreak(player);
    }

    public static boolean isHoldingGuard(ServerPlayer player) {
        return isLoaded() && player != null && Internal.isHoldingGuard(player);
    }

    public static void addStamina(ServerPlayer player, float amount) {
        if (isLoaded() && player != null && amount > 0.0f) {
            Internal.addStamina(player, amount);
        }
    }

    public static void restoreFullStamina(ServerPlayer player) {
        if (isLoaded() && player != null) {
            Internal.restoreFullStamina(player);
        }
    }

    public static boolean consumeStamina(ServerPlayer player, float amount) {
        if (!isLoaded() || player == null || amount <= 0.0f) {
            return true;
        }
        return Internal.consumeStamina(player, amount);
    }

    public static void applyNeutralizeStun(net.minecraft.world.entity.LivingEntity target, float seconds) {
        if (isLoaded() && target != null) {
            Internal.applyStun(target, yesman.epicfight.world.damagesource.StunType.NEUTRALIZE, seconds);
        }
    }

    public static void applyShortStun(net.minecraft.world.entity.LivingEntity target, float seconds) {
        if (isLoaded() && target != null) {
            Internal.applyStun(target, yesman.epicfight.world.damagesource.StunType.SHORT, seconds);
        }
    }

    public static void playHeavySwingAnimation(ServerPlayer player) {
        if (isLoaded() && player != null) {
            Internal.playHeavySwing(player);
        }
    }

    private static final class Internal {
        private static final Map<UUID, Map<ResourceLocation, SkillContainer>> AUX_CONTAINERS = new ConcurrentHashMap<>();
        private static final Map<UUID, Long> LAST_DOUBLE_TAP_MS = new ConcurrentHashMap<>();
        private static final Map<UUID, Integer> LAST_ENDERSTEP_MANA_TICK = new ConcurrentHashMap<>();
        private static final Map<UUID, Long> LAST_LICH_STEP_MS = new ConcurrentHashMap<>();
        private static final Map<UUID, Float> LAST_LICH_STEP_COST = new ConcurrentHashMap<>();
        private static void playGuardBreak(ServerPlayer player) {
            ServerPlayerPatch patch = EpicFightCapabilities.getEntityPatch(player, ServerPlayerPatch.class);
            if (patch != null && yesman.epicfight.gameasset.Animations.BIPED_COMMON_NEUTRALIZED != null) {
                patch.playAnimationSynchronized(yesman.epicfight.gameasset.Animations.BIPED_COMMON_NEUTRALIZED, 0.0f);
            }
        }

        private static boolean isHoldingGuard(ServerPlayer player) {
            ServerPlayerPatch patch = EpicFightCapabilities.getEntityPatch(player, ServerPlayerPatch.class);
            return patch != null && patch.getHoldingSkill() instanceof yesman.epicfight.skill.guard.GuardSkill;
        }

        private static void addStamina(ServerPlayer player, float amount) {
            ServerPlayerPatch patch = EpicFightCapabilities.getEntityPatch(player, ServerPlayerPatch.class);
            if (patch != null) {
                patch.setStamina(Math.min(patch.getMaxStamina(), patch.getStamina() + amount));
            }
        }

        private static void restoreFullStamina(ServerPlayer player) {
            ServerPlayerPatch patch = EpicFightCapabilities.getEntityPatch(player, ServerPlayerPatch.class);
            if (patch != null) {
                patch.setStamina(patch.getMaxStamina());
            }
        }

        private static boolean consumeStamina(ServerPlayer player, float amount) {
            ServerPlayerPatch patch = EpicFightCapabilities.getEntityPatch(player, ServerPlayerPatch.class);
            if (patch == null) {
                return true;
            }
            if (!patch.hasStamina(amount)) {
                return false;
            }
            patch.setStamina(Math.max(0.0f, patch.getStamina() - amount));
            return true;
        }

        private static void applyStun(net.minecraft.world.entity.LivingEntity target, yesman.epicfight.world.damagesource.StunType type, float seconds) {
            var patch = EpicFightCapabilities.getEntityPatch(target, yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch.class);
            if (patch != null) {
                patch.applyStun(type, seconds);
            }
        }

        private static void playHeavySwing(ServerPlayer player) {
            ServerPlayerPatch patch = EpicFightCapabilities.getEntityPatch(player, ServerPlayerPatch.class);
            if (patch != null) {
                var anim = yesman.epicfight.gameasset.Animations.GREATSWORD_DASH;
                if (anim != null) {
                    patch.playAnimationSynchronized(anim, 0.05f);
                }
            }
        }

        private static boolean isBloodsandControlsLocked(Object entityObj) {
            if (entityObj instanceof ServerPlayer sp) {
                return com.swampwanderer.combat.BloodsandBastionCombat.isPlayerControlsLocked(sp);
            }
            if (entityObj instanceof net.minecraft.world.entity.player.Player p
                    && p.level().isClientSide
                    && net.neoforged.fml.loading.FMLEnvironment.dist.isClient()) {
                return com.swampwanderer.client.BloodsandBastionClientHandler.isLocalPlayerControlsLocked();
            }
            return false;
        }

        private static void registerHooks() {
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(
                (net.neoforged.neoforge.event.entity.living.LivingEquipmentChangeEvent event) -> {
                    if (event.getEntity() instanceof ServerPlayer sp
                            && event.getSlot() == net.minecraft.world.entity.EquipmentSlot.MAINHAND
                            && event.getFrom().getItem() instanceof com.swampwanderer.item.LichBlackKatanaItem
                            && !(event.getTo().getItem() instanceof com.swampwanderer.item.LichBlackKatanaItem)) {
                        LichKatanaCombat.cancelAllKatanaActions(sp, true);
                    }
                }
            );
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(
                net.neoforged.bus.api.EventPriority.HIGHEST,
                (net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent event) -> {
                    if (event.getEntity() instanceof ServerPlayer sp) {
                        ServerPlayerPatch patch = EpicFightCapabilities.getEntityPatch(sp, ServerPlayerPatch.class);
                        long invulnUntil = sp.getPersistentData().getLong("swampwanderer_dodge_invuln_until");
                        if (LichKatanaCombat.isTimeTravelActive(sp)
                                || sp.level().getGameTime() <= invulnUntil
                                || (patch != null && (isPlayingShadowStep(patch) || isPlayingDodgeStep(patch)))) {
                            event.setCanceled(true);
                        }
                    }
                }
            );
            EpicFightEventHooks.Player.CAST_SKILL.registerEvent(event -> {
                if (isBloodsandControlsLocked(event.getPlayerPatch().getOriginal())) {
                    var container = event.getSkillContainer();
                    var skill = container != null ? container.getSkill() : null;
                    var cat = skill != null ? skill.getCategory() : null;
                    if (cat != SkillCategories.PASSIVE && cat != SkillCategories.WEAPON_PASSIVE) {
                        event.setSkillExecutable(false);
                        event.setStateExecutable(false);
                        event.cancel();
                    }
                }
            });
            EpicFightEventHooks.Player.COMBO_ATTACK.registerEvent(event -> {
                if (isBloodsandControlsLocked(event.getPlayerPatch().getOriginal())) {
                    event.cancel();
                }
            });
            EpicFightEventHooks.Player.CONSUME_SKILL.registerEvent(event -> {
                Skill skill = event.getSkill();
                if (skill == null || skill.getRegistryName() == null) {
                    return;
                }
                if (isBloodsandControlsLocked(event.getEntityPatch().getOriginal())
                        && skill.getCategory() != SkillCategories.PASSIVE
                        && skill.getCategory() != SkillCategories.WEAPON_PASSIVE) {
                    event.cancel();
                    return;
                }
                if (skill.getRegistryName().equals(ENDERSTEP_ID)) {
                    boolean useEnderstep = false;
                    if (event.getEntityPatch().getOriginal() instanceof ServerPlayer sp) {
                        useEnderstep = sp.getData(ProgressionAttachments.PLAYER_PROGRESSION).shouldUseEnderstepDodge();
                        if (useEnderstep) {
                            Integer prevTick = LAST_ENDERSTEP_MANA_TICK.get(sp.getUUID());
                            if (prevTick == null || prevTick != sp.tickCount) {
                                if (!com.swampwanderer.compat.IronsSpellbooksCompat.consumeMana(sp, ENDERSTEP_MANA_COST)) {
                                    event.cancel();
                                    return;
                                }
                                LAST_ENDERSTEP_MANA_TICK.put(sp.getUUID(), sp.tickCount);
                            }
                        }
                    } else if (event.getEntityPatch().getOriginal().level().isClientSide
                            && net.neoforged.fml.loading.FMLEnvironment.dist.isClient()) {
                        useEnderstep = com.swampwanderer.client.ProgressionClientState.shouldUseEnderstepDodge();
                        if (useEnderstep && com.swampwanderer.compat.IronsSpellbooksCompat.getClientMana() < ENDERSTEP_MANA_COST) {
                            event.cancel();
                            return;
                        }
                    }
                    if (useEnderstep) {
                        event.setAmount(0.0f);
                        event.setResourceType(Skill.Resource.NONE);
                        return;
                    }
                }
                if (!(event.getEntityPatch().getOriginal() instanceof ServerPlayer player)) {
                    return;
                }
                if (player.hasEffect(com.swampwanderer.SwampWandererMod.QUEN_SHIELD)
                        && skill.getCategory() != SkillCategories.GUARD) {
                    event.cancel();
                    return;
                }
                if (player.getMainHandItem().getItem() instanceof com.swampwanderer.item.LichBlackKatanaItem
                        && skill.getCategory() == SkillCategories.WEAPON_INNATE) {
                    event.cancel();
                    return;
                }
                if (player.getPersistentData().getBoolean("swampwanderer_revolver_stance")
                        && skill.getCategory() != SkillCategories.DODGE) {
                    event.cancel();
                    return;
                }
                ProgressionConfig config = ProgressionConfigManager.get();
                ActiveRule rule = config.getActiveRule(skill.getRegistryName());
                if (rule.mode() == SkillAvailability.DISABLED) {
                    return;
                }
                PlayerProgressionData data = player.getData(ProgressionAttachments.PLAYER_PROGRESSION);
                int rank = Math.min(data.getActiveRank(skill.getRegistryName()), rule.maxLevel());
                float factor = 1.0f;
                if (rank > 0 && rule.reductionPerLevelPercent() > 0) {
                    factor *= Math.max(0.20f, 1.0f - (rank * rule.reductionPerLevelPercent() / 100.0f));
                }
                com.swampwanderer.classes.ClassStatCalculator.ComputedClassStats classStats =
                    com.swampwanderer.classes.ClassCombatCoreHandler.getStats(player);
                String waId = com.swampwanderer.combat.WeaponAbilitySystem.getActiveAbilityId(player);
                boolean applyClassStamina = (waId == null)
                    || com.swampwanderer.combat.WeaponAbilitySystem.allowsClassResource(waId);
                if (skill.getCategory() == SkillCategories.GUARD) {
                    if (applyClassStamina && classStats.blockStaminaReduction() > 0.001) {
                        factor *= (float) Math.max(0.20, 1.0 - classStats.blockStaminaReduction());
                    }
                    factor *= (float) com.swampwanderer.combat.ArmorWeightSystem.getBlockStaminaMult(player);
                } else if (skill.getCategory() == SkillCategories.DODGE) {
                    if (applyClassStamina && classStats.dodgeStaminaReduction() > 0.001) {
                        factor *= (float) Math.max(0.20, 1.0 - classStats.dodgeStaminaReduction());
                    }
                    factor *= (float) com.swampwanderer.combat.ArmorWeightSystem.getDodgeStaminaMult(player);
                    double reforgeDodgeDiscount = com.swampwanderer.reforge.ReforgeHelper.collectEquippedBonuses(player).dodgeStaminaDiscount();
                    if (reforgeDodgeDiscount > 0.001) {
                        factor *= (float) Math.max(0.20, 1.0 - reforgeDodgeDiscount);
                    }
                    float setDodgeDiscount = Math.max(
                        com.swampwanderer.item.ShadowAssassinArmorItem.getSetDodgeStaminaDiscount(
                            com.swampwanderer.item.ShadowAssassinArmorItem.getEquippedSetTier(player)),
                        com.swampwanderer.item.BlightShroudArmorItem.getSetDodgeStaminaDiscount(
                            com.swampwanderer.item.BlightShroudArmorItem.getEquippedSetTier(player))
                    );
                    if (setDodgeDiscount > 0.0f) {
                        factor *= (1.0f - setDodgeDiscount);
                    }
                } else if (skill.getCategory() == SkillCategories.BASIC_ATTACK
                    || skill.getCategory() == SkillCategories.WEAPON_INNATE) {
                    if (applyClassStamina && classStats.attackStaminaReduction() > 0.001) {
                        factor *= (float) Math.max(0.20, 1.0 - classStats.attackStaminaReduction());
                    }
                }
                if (factor != 1.0f) {
                    event.setAmount(event.getAmount() * factor);
                }
            });
            EpicFightEventHooks.Entity.APPLY_STUN.registerEvent(event -> {
                if (event.getEntityPatch().getOriginal() instanceof ServerPlayer player) {
                    var st = com.swampwanderer.classes.ClassCombatCoreHandler.getStats(player);
                    float factor = (float) (Math.max(0.20, 1.0 - st.ccResist()) * st.incomingStunTimeMult());
                    if (Math.abs(factor - 1.0f) > 0.001f) {
                        event.setStunTime(event.getStunTime() * factor);
                    }
                } else if (event.getEntityPatch().getOriginal() instanceof net.minecraft.world.entity.LivingEntity mob
                        && event.getStunType() == yesman.epicfight.world.damagesource.StunType.SHORT
                        && !com.swampwanderer.combat.PostureCombatSystem.isApplyingInternalStun()
                        && !com.swampwanderer.combat.PostureCombatSystem.isStaggered(mob)) {
                    // Dampen weak random Epic Fight micro-stuns so Sekiro Posture Breaks remain meaningful
                    event.setStunTime(event.getStunTime() * 0.25f);
                }
            });
            EpicFightEventHooks.Entity.TAKE_DAMAGE_INCOME.registerEvent(event -> {
                if (event.getEntityPatch().getOriginal() instanceof ServerPlayer defender && isHoldingGuard(defender)) {
                    if (com.swampwanderer.combat.PostureCombatSystem.tryHandlePerfectGuard(
                            defender, event.getDamageSource(), event.getDamage())) {
                        event.setResult(yesman.epicfight.api.utils.AttackResult.ResultType.BLOCKED);
                        event.setParried(true);
                        event.cancel();
                    }
                }
            });
            EpicFightEventHooks.Entity.TAKE_DAMAGE_POST.registerEvent(event -> {
                if (event.getEntityPatch() instanceof ServerPlayerPatch spp
                        && spp.getOriginal() instanceof ServerPlayer defender
                        && isHoldingGuard(defender)
                        && !com.swampwanderer.combat.PostureCombatSystem.justPerfectGuarded(defender)
                        && spp.getStamina() <= 0.5f) {
                    ServerPlayer atk = event.getDamageSource().getEntity() instanceof ServerPlayer sp ? sp : null;
                    com.swampwanderer.combat.PostureCombatSystem.triggerGuardBreak(defender, atk);
                }
            });
            EpicFightEventHooks.Entity.ON_DODGE.registerEvent(event -> {
                if (event.getEntityPatch().getOriginal() instanceof ServerPlayer sp) {
                    PlayerProgressionData pData = sp.getData(ProgressionAttachments.PLAYER_PROGRESSION);
                    boolean useMana = pData.isMulticlassEnderstep()
                        && pData.getClassData().getCenterClass() != null
                        && pData.getClassData().getCenterClass().isMulticlass();
                    com.swampwanderer.combat.PostureCombatSystem.onPerfectDodge(
                        sp,
                        (float) com.swampwanderer.combat.CombatCoreConfig.get().perfectDodgeStaminaRefund,
                        useMana
                    );
                }
            });
        }

        private static List<ActiveSkillView> listActiveSkills() {
            List<ActiveSkillView> list = new ArrayList<>();
            for (Map.Entry<ResourceKey<Skill>, Skill> entry : EpicFightRegistries.SKILL.entrySet()) {
                Skill skill = entry.getValue();
                if (skill == null || skill == Skill.EMPTY) {
                    continue;
                }
                SkillCategory category = skill.getCategory();
                if (!ACTIVE_CATEGORIES.contains(category)) {
                    continue;
                }
                ResourceLocation id = entry.getKey().location();
                ResourceLocation texture = skill.getSkillTexture();
                Skill prior = skill.getPriorSkill();
                ResourceLocation priorId = prior != null ? prior.getRegistryName() : null;
                Component desc;
                try {
                    Object[] args = skill.getTooltipArgsOfScreen(new ArrayList<>()).toArray();
                    desc = Component.translatable(skill.getTranslationKey() + ".tooltip", args);
                } catch (Exception ignored) {
                    desc = Component.empty();
                }
                list.add(new ActiveSkillView(
                    id,
                    categoryKey(category),
                    categoryLabel(category),
                    skill.getDisplayName(),
                    desc,
                    categoryColor(category),
                    texture,
                    priorId
                ));
            }
            list.sort(Comparator.comparingInt((ActiveSkillView v) -> categoryOrder(v.categoryKey()))
                .thenComparing(v -> v.displayName().getString()));
            return list;
        }

        private static void applyConfigToPlayer(ServerPlayer player, ProgressionConfig config) {
            ServerPlayerPatch patch = EpicFightCapabilities.getEntityPatch(player, ServerPlayerPatch.class);
            if (patch == null) {
                return;
            }
            PlayerSkills playerSkills = patch.getPlayerSkills();
            PlayerProgressionData data = player.getData(ProgressionAttachments.PLAYER_PROGRESSION);
            for (Map.Entry<ResourceKey<Skill>, Skill> entry : EpicFightRegistries.SKILL.entrySet()) {
                Skill skill = entry.getValue();
                if (skill == null || skill == Skill.EMPTY || !ACTIVE_CATEGORIES.contains(skill.getCategory())) {
                    continue;
                }
                ResourceLocation id = entry.getKey().location();
                ActiveRule rule = config.getActiveRule(id);
                if (rule.mode() == SkillAvailability.ALWAYS_ACTIVE || rule.mode() == SkillAvailability.STARTER_LEARNED) {
                    if (!playerSkills.hasLearned(skill)) {
                        playerSkills.addLearnedSkill(skill);
                    }
                    if (rule.mode() == SkillAvailability.ALWAYS_ACTIVE
                        && !playerSkills.isEquipping(skill)
                        && !data.isCoexistingEquipped(id)) {
                        if (playerSkills.hasEmptyContainer(skill.getCategory())) {
                            SkillContainer empty = playerSkills.getFirstEmptyContainer(skill.getCategory());
                            if (empty != null && empty.setSkill(skill)) {
                                syncSlot(player, empty);
                            }
                        } else if (rule.coexist()) {
                            data.setCoexistingEquipped(id, true);
                        }
                    }
                } else if (rule.mode() == SkillAvailability.DISABLED) {
                    if (playerSkills.isEquipping(skill)) {
                        SkillContainer container = playerSkills.getSkillContainer(skill);
                        if (container != null && container.setSkill(null)) {
                            syncSlot(player, container);
                        }
                    }
                    data.setCoexistingEquipped(id, false);
                }
            }
            syncAuxContainers(player, patch, data, config);
        }

        private static Set<ResourceLocation> getLearnedActiveIds(Player player) {
            PlayerPatch<?> patch = EpicFightCapabilities.getEntityPatch(player, PlayerPatch.class);
            if (patch == null) {
                return Set.of();
            }
            Set<ResourceLocation> out = new HashSet<>();
            PlayerSkills skills = patch.getPlayerSkills();
            for (SkillCategory category : ACTIVE_CATEGORIES) {
                for (Map.Entry<ResourceKey<Skill>, Skill> entry : EpicFightRegistries.SKILL.entrySet()) {
                    Skill skill = entry.getValue();
                    if (skill.getCategory() == category && skills.hasLearned(skill)) {
                        out.add(entry.getKey().location());
                    }
                }
            }
            return out;
        }

        private static Set<ResourceLocation> getEquippedActiveIds(Player player) {
            PlayerPatch<?> patch = EpicFightCapabilities.getEntityPatch(player, PlayerPatch.class);
            if (patch == null) {
                return Set.of();
            }
            Set<ResourceLocation> out = new HashSet<>();
            for (SkillContainer container : patch.getPlayerSkills().skillContainers) {
                if (container != null && container.hasSkill() && ACTIVE_CATEGORIES.contains(container.getSkill().getCategory())) {
                    ResourceLocation id = container.getSkill().getRegistryName();
                    if (id != null) {
                        out.add(id);
                    }
                }
            }
            return out;
        }

        private static boolean handleAction(
            ServerPlayer player,
            PlayerProgressionData data,
            ProgressionConfig config,
            ResourceLocation skillId,
            byte action
        ) {
            Skill skill = EpicFightRegistries.SKILL.get(skillId);
            if (skill == null || !ACTIVE_CATEGORIES.contains(skill.getCategory())) {
                return false;
            }
            ActiveRule rule = config.getActiveRule(skillId);
            if (rule.mode() == SkillAvailability.DISABLED) {
                return false;
            }
            ServerPlayerPatch patch = EpicFightCapabilities.getEntityPatch(player, ServerPlayerPatch.class);
            if (patch == null) {
                return false;
            }
            PlayerSkills playerSkills = patch.getPlayerSkills();
            if (action == 0) {
                return handleUpgrade(player, playerSkills, data, config, rule, skillId, skill);
            }
            if (action == 1) {
                return handleEquip(player, playerSkills, data, config, rule, skillId, skill);
            }
            if (action == 2) {
                return handleUnequip(player, playerSkills, data, skillId, skill);
            }
            return false;
        }

        private static boolean handleUpgrade(
            ServerPlayer player,
            PlayerSkills playerSkills,
            PlayerProgressionData data,
            ProgressionConfig config,
            ActiveRule rule,
            ResourceLocation skillId,
            Skill skill
        ) {
            boolean learned = rule.mode() == SkillAvailability.ALWAYS_ACTIVE
                || rule.mode() == SkillAvailability.STARTER_LEARNED
                || playerSkills.hasLearned(skill);
            if (!learned && config.isCustomActiveTreeEnabled()) {
                for (ResourceLocation depId : config.getPrerequisites(skillId)) {
                    ActiveRule depRule = config.getActiveRule(depId);
                    if (depRule.mode() == SkillAvailability.DISABLED
                        || depRule.mode() == SkillAvailability.ALWAYS_ACTIVE
                        || depRule.mode() == SkillAvailability.STARTER_LEARNED) {
                        continue;
                    }
                    Skill depSkill = EpicFightRegistries.SKILL.get(depId);
                    if (depSkill != null && !playerSkills.hasLearned(depSkill)) {
                        return false;
                    }
                }
            }
            int currentRank = Math.min(data.getActiveRank(skillId), rule.maxLevel());
            if (learned && currentRank >= rule.maxLevel()) {
                return false;
            }
            int cost = rule.pointCost();
            if (data.getActivePoints() < cost) {
                return false;
            }
            data.addActivePoints(-cost);
            if (!playerSkills.hasLearned(skill)) {
                playerSkills.addLearnedSkill(skill);
                if (playerSkills.hasEmptyContainer(skill.getCategory())) {
                    SkillContainer empty = playerSkills.getFirstEmptyContainer(skill.getCategory());
                    if (empty != null && empty.setSkill(skill)) {
                        syncSlot(player, empty);
                    }
                }
            }
            data.setActiveRank(skillId, currentRank + 1);
            return true;
        }

        private static boolean handleEquip(
            ServerPlayer player,
            PlayerSkills playerSkills,
            PlayerProgressionData data,
            ProgressionConfig config,
            ActiveRule rule,
            ResourceLocation skillId,
            Skill skill
        ) {
            if ((rule.mode() == SkillAvailability.ALWAYS_ACTIVE || rule.mode() == SkillAvailability.STARTER_LEARNED)
                && !playerSkills.hasLearned(skill)) {
                playerSkills.addLearnedSkill(skill);
            }
            if (!playerSkills.hasLearned(skill) || playerSkills.isEquipping(skill) || data.isCoexistingEquipped(skillId)) {
                return false;
            }

            // Unequip any conflicting primary or coexisting skills based on user coexistence/exclusion rules
            for (SkillContainer container : playerSkills.skillContainers) {
                if (container == null || !container.hasSkill() || !ACTIVE_CATEGORIES.contains(container.getSkill().getCategory())) {
                    continue;
                }
                Skill other = container.getSkill();
                ResourceLocation otherId = other.getRegistryName();
                boolean sameCategory = other.getCategory() == skill.getCategory();
                if (config.conflictsWith(skillId, otherId, sameCategory)) {
                    if (container.setSkill(null)) {
                        syncSlot(player, container);
                    }
                }
            }
            for (ResourceLocation otherId : new ArrayList<>(data.getCoexistingEquipped())) {
                Skill other = EpicFightRegistries.SKILL.get(otherId);
                boolean sameCategory = other != null && other.getCategory() == skill.getCategory();
                if (config.conflictsWith(skillId, otherId, sameCategory)) {
                    data.setCoexistingEquipped(otherId, false);
                }
            }

            SkillContainer target = playerSkills.getFirstEmptyContainer(skill.getCategory());
            if (target != null && target.setSkill(skill)) {
                syncSlot(player, target);
                syncAuxContainers(player, EpicFightCapabilities.getEntityPatch(player, ServerPlayerPatch.class), data, config);
                return true;
            }
            if (rule.coexist()) {
                data.setCoexistingEquipped(skillId, true);
                syncAuxContainers(player, EpicFightCapabilities.getEntityPatch(player, ServerPlayerPatch.class), data, config);
                return true;
            }
            Set<SkillContainer> containers = playerSkills.getSkillContainersFor(skill.getCategory());
            if (!containers.isEmpty()) {
                SkillContainer fallback = containers.iterator().next();
                if (fallback != null && fallback.setSkill(skill)) {
                    syncSlot(player, fallback);
                    syncAuxContainers(player, EpicFightCapabilities.getEntityPatch(player, ServerPlayerPatch.class), data, config);
                    return true;
                }
            }
            return false;
        }

        private static boolean handleUnequip(
            ServerPlayer player,
            PlayerSkills playerSkills,
            PlayerProgressionData data,
            ResourceLocation skillId,
            Skill skill
        ) {
            boolean changed = false;
            if (playerSkills.isEquipping(skill)) {
                SkillContainer container = playerSkills.getSkillContainer(skill);
                if (container != null && container.setSkill(null)) {
                    syncSlot(player, container);
                    changed = true;
                }
            }
            if (data.isCoexistingEquipped(skillId)) {
                data.setCoexistingEquipped(skillId, false);
                changed = true;
            }
            if (changed) {
                syncAuxContainers(player, EpicFightCapabilities.getEntityPatch(player, ServerPlayerPatch.class), data, ProgressionConfigManager.get());
            }
            return changed;
        }

        private static void syncAuxContainers(
            ServerPlayer player,
            ServerPlayerPatch patch,
            PlayerProgressionData data,
            ProgressionConfig config
        ) {
            if (patch == null) {
                return;
            }
            Map<ResourceLocation, SkillContainer> map = AUX_CONTAINERS.computeIfAbsent(player.getUUID(), k -> new HashMap<>());
            Iterator<Map.Entry<ResourceLocation, SkillContainer>> it = map.entrySet().iterator();
            while (it.hasNext()) {
                Map.Entry<ResourceLocation, SkillContainer> entry = it.next();
                ResourceLocation id = entry.getKey();
                ActiveRule r = config.getActiveRule(id);
                if (!data.isCoexistingEquipped(id) || r.mode() == SkillAvailability.DISABLED || !r.coexist()) {
                    entry.getValue().setSkill(null);
                    it.remove();
                }
            }
            for (ResourceLocation id : data.getCoexistingEquipped()) {
                Skill skill = EpicFightRegistries.SKILL.get(id);
                ActiveRule r = config.getActiveRule(id);
                if (skill == null || r.mode() == SkillAvailability.DISABLED || !r.coexist()) {
                    continue;
                }
                if (!map.containsKey(id)) {
                    Set<SkillContainer> slots = patch.getPlayerSkills().getSkillContainersFor(skill.getCategory());
                    if (!slots.isEmpty()) {
                        SkillContainer aux = new SkillContainer(patch, slots.iterator().next().getSlot());
                        aux.setSkill(skill, true);
                        map.put(id, aux);
                    }
                }
            }
        }

        private static void tickCoexistingSkills(ServerPlayer player) {
            LichKatanaCombat.tickPlayer(player);
            PlayerProgressionData data = player.getData(ProgressionAttachments.PLAYER_PROGRESSION);
            boolean holdingLichKatana = player.getMainHandItem().getItem() instanceof com.swampwanderer.item.LichBlackKatanaItem;
            if (!holdingLichKatana && data.shouldUseEnderstepDodge()) {
                ServerPlayerPatch patch = EpicFightCapabilities.getEntityPatch(player, ServerPlayerPatch.class);
                Skill enderSkill = EpicFightRegistries.SKILL.get(ENDERSTEP_ID);
                if (patch != null && enderSkill != null) {
                    SkillContainer dodgeSlot = patch.getSkill(SkillSlots.DODGE);
                    if (dodgeSlot != null && dodgeSlot.getSkill() != enderSkill) {
                        dodgeSlot.setSkill(enderSkill, true);
                        syncSlot(player, dodgeSlot);
                    }
                }
            }
            Map<ResourceLocation, SkillContainer> map = AUX_CONTAINERS.get(player.getUUID());
            if (map == null || map.isEmpty()) {
                return;
            }
            for (SkillContainer container : map.values()) {
                if (container.hasSkill()) {
                    container.update();
                }
            }
        }

        private static void clearPlayerAux(UUID playerId) {
            LAST_DOUBLE_TAP_MS.remove(playerId);
            LAST_LICH_STEP_MS.remove(playerId);
            LAST_LICH_STEP_COST.remove(playerId);
            Map<ResourceLocation, SkillContainer> removed = AUX_CONTAINERS.remove(playerId);
            if (removed != null) {
                for (SkillContainer container : removed.values()) {
                    container.setSkill(null);
                }
            }
        }

        private static void syncSlot(ServerPlayer player, SkillContainer container) {
            EpicFightNetworkManager.sendToPlayer(container.createSyncPacketToLocalPlayer(), player);
            EpicFightNetworkManager.sendToAllPlayerTrackingThisEntity(container.createSyncPacketToRemotePlayer(), player);
        }

        private static final ResourceLocation STEP_ID = ResourceLocation.fromNamespaceAndPath("epicfight", "step");
        private static final ResourceLocation ROLL_ID = ResourceLocation.fromNamespaceAndPath("epicfight", "roll");
        private static final ResourceLocation PRECISE_ROLL_ID = ResourceLocation.fromNamespaceAndPath("wom", "precise_roll");
        private static final ResourceLocation ENDERSTEP_ID = ResourceLocation.fromNamespaceAndPath("wom", "ender_step");
        private static final ResourceLocation SHADOW_STEP_ID = ResourceLocation.fromNamespaceAndPath("wom", "shadow_step");
        private static final float ENDERSTEP_MANA_COST = 20.0f;

        private static void executeGodOfWarDodge(ServerPlayer player, boolean isDoubleTap, CompoundTag clientArgs) {
            ServerPlayerPatch patch = EpicFightCapabilities.getEntityPatch(player, ServerPlayerPatch.class);
            if (patch == null || !patch.isEpicFightMode()) {
                return;
            }
            if (player.getMainHandItem().getItem() instanceof com.swampwanderer.item.LichBlackKatanaItem) {
                executeLichKatanaDodge(player, patch, isDoubleTap, clientArgs);
                return;
            }
            ProgressionConfig config = ProgressionConfigManager.get();
            PlayerProgressionData data = player.getData(ProgressionAttachments.PLAYER_PROGRESSION);

            if (data.shouldUseEnderstepDodge()) {
                Skill enderSkill = EpicFightRegistries.SKILL.get(ENDERSTEP_ID);
                if (enderSkill != null) {
                    if (!com.swampwanderer.compat.IronsSpellbooksCompat.hasMana(player, ENDERSTEP_MANA_COST)) {
                        player.displayClientMessage(
                            net.minecraft.network.chat.Component.literal("Недостатньо мани для Ендерстепу!")
                                .withStyle(net.minecraft.ChatFormatting.AQUA),
                            true
                        );
                        return;
                    }
                    SkillContainer dodgeSlot = patch.getSkill(SkillSlots.DODGE);
                    if (dodgeSlot == null) {
                        return;
                    }
                    if (dodgeSlot.getSkill() != enderSkill) {
                        dodgeSlot.setSkill(enderSkill, true);
                        syncSlot(player, dodgeSlot);
                    }
                    CompoundTag args = new CompoundTag();
                    int dir = clientArgs != null ? Math.max(0, Math.min(3, clientArgs.getInt("direction"))) : 0;
                    float yRot = (clientArgs != null && clientArgs.contains("yRot", net.minecraft.nbt.Tag.TAG_ANY_NUMERIC))
                        ? clientArgs.getFloat("yRot")
                        : player.getYRot();
                    if (!Float.isFinite(yRot)) {
                        yRot = player.getYRot();
                    }
                    args.putInt("direction", dir);
                    args.putFloat("yRot", yRot);
                    // Sync model facing before animation packet is dispatched so client/server root motion stay aligned.
                    patch.setModelYRot(yRot, true);

                    boolean casted = dodgeSlot.requestCasting(patch, args);
                    if (!casted && !patch.getEntityState().inaction()) {
                        enderSkill.executeOnServer(dodgeSlot, args);
                        casted = true;
                    }
                    if (casted) {
                        player.getPersistentData().putLong("swampwanderer_last_dodge_tick", player.level().getGameTime());
                        com.swampwanderer.compat.IronsSpellbooksCompat.consumeMana(player, ENDERSTEP_MANA_COST);
                        com.swampwanderer.classes.ClassDuelistHandler.onPlayerDodge(player);
                    }
                    return;
                }
            }

            ResourceLocation targetId = STEP_ID;
            if (isDoubleTap) {
                targetId = ROLL_ID;
                Skill preciseSkill = EpicFightRegistries.SKILL.get(PRECISE_ROLL_ID);
                ActiveRule preciseRule = config.getActiveRule(PRECISE_ROLL_ID);
                if (preciseSkill != null && preciseRule.mode() != SkillAvailability.DISABLED) {
                    boolean hasPrecise = preciseRule.mode() == SkillAvailability.ALWAYS_ACTIVE
                        || preciseRule.mode() == SkillAvailability.STARTER_LEARNED
                        || data.getActiveRank(PRECISE_ROLL_ID) > 0
                        || data.getLearnedMirror().contains(PRECISE_ROLL_ID)
                        || patch.getPlayerSkills().hasLearned(preciseSkill);
                    if (hasPrecise) {
                        targetId = PRECISE_ROLL_ID;
                    }
                }
            }

            if (config.getActiveRule(targetId).mode() == SkillAvailability.DISABLED) {
                return;
            }
            Skill skill = EpicFightRegistries.SKILL.get(targetId);
            if (skill == null) {
                return;
            }
            SkillContainer dodgeSlot = patch.getSkill(SkillSlots.DODGE);
            if (dodgeSlot == null) {
                return;
            }
            if (dodgeSlot.getSkill() != skill) {
                dodgeSlot.setSkill(skill, true);
                syncSlot(player, dodgeSlot);
            }
            if (isDoubleTap) {
                for (ResourceLocation soundId : getDodgeSoundIds()) {
                    player.connection.send(new net.minecraft.network.protocol.game.ClientboundStopSoundPacket(
                        soundId,
                        net.minecraft.sounds.SoundSource.PLAYERS
                    ));
                }
            }
            CompoundTag args = new CompoundTag();
            int maxDir = (isDoubleTap && ROLL_ID.equals(targetId)) ? 1 : 3;
            int dir = clientArgs != null ? Math.max(0, Math.min(maxDir, clientArgs.getInt("direction"))) : 0;
            float yRot = (clientArgs != null && clientArgs.contains("yRot", net.minecraft.nbt.Tag.TAG_ANY_NUMERIC))
                ? clientArgs.getFloat("yRot")
                : player.getYRot();
            if (!Float.isFinite(yRot)) {
                yRot = player.getYRot();
            }
            args.putInt("direction", dir);
            args.putFloat("yRot", yRot);

            boolean casted = dodgeSlot.requestCasting(patch, args);
            if (!casted && isDoubleTap) {
                long now = System.currentTimeMillis();
                long prev = LAST_DOUBLE_TAP_MS.getOrDefault(player.getUUID(), 0L);
                if (now - prev >= 350L && patch.hasStamina(skill.getConsumption())) {
                    LAST_DOUBLE_TAP_MS.put(player.getUUID(), now);
                    skill.executeOnServer(dodgeSlot, args);
                    casted = true;
                }
            }
            if (casted) {
                player.getPersistentData().putLong("swampwanderer_last_dodge_tick", player.level().getGameTime());
                com.swampwanderer.classes.ClassDuelistHandler.onPlayerDodge(player);
            }
        }

        private static boolean isPlayingShadowStep(ServerPlayerPatch patch) {
            var animAccessor = patch.getServerAnimator().animationPlayer.getAnimation();
            if (animAccessor == null || animAccessor.registryName() == null) {
                return false;
            }
            return animAccessor.registryName().getPath().contains("shadow_step");
        }

        private static boolean isPlayingDodgeStep(ServerPlayerPatch patch) {
            var animAccessor = patch.getServerAnimator().animationPlayer.getAnimation();
            if (animAccessor == null || animAccessor.registryName() == null) {
                return false;
            }
            String path = animAccessor.registryName().getPath();
            return path.contains("step") || path.contains("roll");
        }

        private static void executeLichKatanaDodge(ServerPlayer player, ServerPlayerPatch patch, boolean isDoubleTap, CompoundTag clientArgs) {
            SkillContainer dodgeSlot = patch.getSkill(SkillSlots.DODGE);
            if (dodgeSlot == null) {
                return;
            }
            if (clientArgs != null && clientArgs.getBoolean("hasShadowStepHold")) {
                boolean wantHold = clientArgs.getBoolean("shadowStepHold");
                if (!wantHold || isPlayingShadowStep(patch)) {
                    player.getPersistentData().putBoolean("swampwanderer_shadow_step_hold", wantHold);
                }
                return;
            }
            boolean cancelRequested = clientArgs != null && clientArgs.getBoolean("cancelShadowStep");
            if (cancelRequested || isPlayingShadowStep(patch)) {
                player.getPersistentData().putBoolean("swampwanderer_shadow_step_hold", false);
                player.getPersistentData().putBoolean("swampwanderer_shadow_step_nograv", false);
                player.setNoGravity(false);
                var vel = player.getDeltaMovement();
                player.setDeltaMovement(vel.x * 0.2, 0.0, vel.z * 0.2);
                player.hurtMarked = true;
                var idleAnim = EpicFightCompat.LICH_KATANA_IDLE != null
                    ? EpicFightCompat.LICH_KATANA_IDLE
                    : yesman.epicfight.gameasset.Animations.BIPED_IDLE;
                if (idleAnim != null) {
                    patch.playAnimationSynchronized(idleAnim, 0.05f);
                }
                if (player.level() instanceof net.minecraft.server.level.ServerLevel sl) {
                    spawnDenseShadowCloak(sl, player.getX(), player.getY() + 0.9, player.getZ(), 22, 0.55);
                }
                return;
            }

            float yRot = (clientArgs != null && clientArgs.contains("yRot", net.minecraft.nbt.Tag.TAG_ANY_NUMERIC))
                ? clientArgs.getFloat("yRot")
                : player.getYRot();
            if (!Float.isFinite(yRot)) {
                yRot = player.getYRot();
            }
            int dir = clientArgs != null ? Math.max(0, Math.min(3, clientArgs.getInt("direction"))) : 0;
            CompoundTag args = new CompoundTag();
            args.putInt("direction", dir);
            args.putFloat("yRot", yRot);

            if (isDoubleTap) {
                Skill shadowStep = EpicFightRegistries.SKILL.get(SHADOW_STEP_ID);
                if (shadowStep == null) {
                    return;
                }
                if (dodgeSlot.getSkill() != shadowStep) {
                    dodgeSlot.setSkill(shadowStep, true);
                    syncSlot(player, dodgeSlot);
                }
                for (ResourceLocation soundId : getDodgeSoundIds()) {
                    player.connection.send(new net.minecraft.network.protocol.game.ClientboundStopSoundPacket(
                        soundId,
                        net.minecraft.sounds.SoundSource.PLAYERS
                    ));
                }
                float faceYaw = (clientArgs != null && clientArgs.contains("faceYaw", net.minecraft.nbt.Tag.TAG_ANY_NUMERIC))
                    ? clientArgs.getFloat("faceYaw")
                    : player.getYRot();
                if (!Float.isFinite(faceYaw)) {
                    faceYaw = player.getYRot();
                }
                float moveYaw = (clientArgs != null && clientArgs.contains("moveYaw", net.minecraft.nbt.Tag.TAG_ANY_NUMERIC))
                    ? clientArgs.getFloat("moveYaw")
                    : yRot;
                if (!Float.isFinite(moveYaw)) {
                    moveYaw = yRot;
                }
                patch.setModelYRot(faceYaw, true);
                player.getPersistentData().putFloat("swampwanderer_shadow_step_yrot", moveYaw);
                long stepNow = System.currentTimeMillis();
                Long lastStepMs = LAST_LICH_STEP_MS.remove(player.getUUID());
                Float lastStepCost = LAST_LICH_STEP_COST.remove(player.getUUID());
                if (lastStepMs != null && lastStepCost != null && stepNow - lastStepMs <= 400L && lastStepCost > 0.0f) {
                    patch.setStamina(Math.min(patch.getMaxStamina(), patch.getStamina() + lastStepCost));
                }
                com.swampwanderer.combat.WeaponAbilitySystem.run(player, LichKatanaCombat.ABILITY_SHADOW_STEP, () -> {
                    boolean executed = dodgeSlot.requestCasting(patch, args);
                    if (!executed) {
                        long now = System.currentTimeMillis();
                        long prev = LAST_DOUBLE_TAP_MS.getOrDefault(player.getUUID(), 0L);
                        if (now - prev >= 350L && patch.hasStamina(shadowStep.getConsumption())) {
                            LAST_DOUBLE_TAP_MS.put(player.getUUID(), now);
                            shadowStep.executeOnServer(dodgeSlot, args);
                            executed = true;
                        }
                    }
                    if (executed) {
                        long gameTime = player.level().getGameTime();
                        int extraI = com.swampwanderer.combat.ArmorWeightSystem.getExtraDodgeIFrames(player);
                        player.getPersistentData().putLong("swampwanderer_last_dodge_tick", gameTime);
                        player.getPersistentData().putLong("swampwanderer_dodge_invuln_until", gameTime + 18L + extraI);
                    }
                });
                return;
            }

            Skill stepSkill = EpicFightRegistries.SKILL.get(STEP_ID);
            if (stepSkill == null) {
                return;
            }
            if (dodgeSlot.getSkill() != stepSkill) {
                dodgeSlot.setSkill(stepSkill, true);
                syncSlot(player, dodgeSlot);
            }
            float stepFaceYaw = (clientArgs != null && clientArgs.contains("faceYaw", net.minecraft.nbt.Tag.TAG_ANY_NUMERIC))
                ? clientArgs.getFloat("faceYaw")
                : player.getYRot();
            if (!Float.isFinite(stepFaceYaw)) {
                stepFaceYaw = player.getYRot();
            }
            patch.setModelYRot(stepFaceYaw, true);
            final float finalYRot = yRot;
            com.swampwanderer.combat.WeaponAbilitySystem.run(player, LichKatanaCombat.ABILITY_STEP, () -> {
                boolean casted = dodgeSlot.requestCasting(patch, args);
                if (!casted && !patch.getEntityState().inaction() && patch.hasStamina(stepSkill.getConsumption())) {
                    stepSkill.executeOnServer(dodgeSlot, args);
                    casted = true;
                }
                if (casted) {
                    LAST_LICH_STEP_MS.put(player.getUUID(), System.currentTimeMillis());
                    LAST_LICH_STEP_COST.put(player.getUUID(), stepSkill.getConsumption());
                    int stepDist = (clientArgs != null && clientArgs.contains("stepDist", net.minecraft.nbt.Tag.TAG_ANY_NUMERIC))
                        ? net.minecraft.util.Mth.clamp(clientArgs.getInt("stepDist"), 1, 4)
                        : 3;
                    long gameTime = player.level().getGameTime();
                    int extraI = com.swampwanderer.combat.ArmorWeightSystem.getExtraDodgeIFrames(player);
                    player.getPersistentData().putLong("swampwanderer_last_dodge_tick", gameTime);
                    player.getPersistentData().putLong("swampwanderer_dodge_invuln_until", gameTime + 10L + extraI);
                    performBlackSmokeStepTeleport(player, dir, finalYRot, stepDist);
                }
            });
        }

        private static void performBlackSmokeStepTeleport(ServerPlayer player, int dir, float yRot, int stepDist) {
            if (!(player.level() instanceof net.minecraft.server.level.ServerLevel sl)) {
                return;
            }
            double startX = player.getX();
            double startY = player.getY();
            double startZ = player.getZ();

            // When stepping backward (dir == 1), Epic Fight keeps yRot facing forward while root-motion moves backward.
            float moveYaw = (dir == 1) ? (yRot + 180.0f) : yRot;
            double rad = Math.toRadians(moveYaw);
            double dx = -Math.sin(rad);
            double dz = Math.cos(rad);
            double maxDist = (double) stepDist;
            int steps = Math.max(4, stepDist * 3);
            double stepLen = maxDist / steps;

            double targetX = startX;
            double targetY = startY;
            double targetZ = startZ;

            for (int i = 1; i <= steps; i++) {
                double nx = startX + dx * stepLen * i;
                double nz = startZ + dz * stepLen * i;
                net.minecraft.world.phys.AABB box = player.getBoundingBox().move(nx - startX, 0.05, nz - startZ);
                if (sl.noCollision(player, box)) {
                    targetX = nx;
                    targetZ = nz;
                } else {
                    break;
                }
            }

            // Custom black-smoke ribbon + wisp trail from exact origin to destination (no silhouette, no red effects)
            net.neoforged.neoforge.network.PacketDistributor.sendToPlayersTrackingEntityAndSelf(
                player,
                new com.swampwanderer.progression.ProgressionNetwork.LichStepVfxPayload(
                    player.getId(), startX, startY, startZ, targetX, targetY, targetZ
                )
            );

            // Mark active step duration so ShadowStepAirFix wraps the player in dense moving shadow smoke the whole dash
            player.getPersistentData().putInt("swampwanderer_lich_step_smoke_ticks", 14);
            // Dense custom black-smoke + shadow-aura cloak completely enveloping the player at origin and destination
            spawnDenseShadowCloak(sl, startX, startY + 0.9, startZ, 30, 0.55);
            if (targetX != startX || targetZ != startZ) {
                player.teleportTo(targetX, targetY, targetZ);
            }
            spawnDenseShadowCloak(sl, targetX, targetY + 0.9, targetZ, 36, 0.60);
            sl.playSound(
                null,
                targetX, targetY, targetZ,
                net.minecraft.sounds.SoundEvents.PHANTOM_FLAP,
                net.minecraft.sounds.SoundSource.PLAYERS,
                0.45f,
                1.55f
            );
        }

        private static void spawnDenseShadowCloak(net.minecraft.server.level.ServerLevel sl, double cx, double cy, double cz, int count, double radius) {
            var wisp = com.swampwanderer.SwampWandererMod.BLACK_SMOKE_WISP.get();
            var aura = com.swampwanderer.SwampWandererMod.SHADOW_AURA.get();
            // Thick outer shell ring wrapping the entire height of the player
            for (int i = 0; i < count; i++) {
                double ang = (Math.PI * 2.0 * i) / count;
                double px = cx + Math.cos(ang) * radius;
                double pz = cz + Math.sin(ang) * radius;
                sl.sendParticles(wisp, px, cy, pz, 2, 0.14, 0.55, 0.14, 0.015);
                sl.sendParticles(aura, px, cy, pz, 2, 0.16, 0.55, 0.16, 0.01);
            }
            // Dense inner core right over the character silhouette so they almost disappear
            sl.sendParticles(wisp, cx, cy, cz, 18, 0.28, 0.58, 0.28, 0.012);
            sl.sendParticles(aura, cx, cy, cz, 18, 0.30, 0.60, 0.30, 0.008);
        }

        private static String categoryKey(SkillCategory category) {
            if (category == SkillCategories.DODGE) return "dodge";
            if (category == SkillCategories.GUARD) return "guard";
            if (category == SkillCategories.MOVER) return "mover";
            if (category == SkillCategories.IDENTITY) return "identity";
            return "other";
        }

        private static int categoryOrder(String key) {
            return switch (key) {
                case "dodge" -> 0;
                case "guard" -> 1;
                case "mover" -> 2;
                case "identity" -> 3;
                default -> 9;
            };
        }

        private static Component categoryLabel(SkillCategory category) {
            return Component.translatable("category.swampwanderer." + categoryKey(category));
        }

        private static int categoryColor(SkillCategory category) {
            if (category == SkillCategories.DODGE) return 0xFF53C9A3;
            if (category == SkillCategories.GUARD) return 0xFF6B9EFF;
            if (category == SkillCategories.MOVER) return 0xFFF0B44E;
            if (category == SkillCategories.IDENTITY) return 0xFFC76BFF;
            return 0xFFAAAAAA;
        }
    }
}
