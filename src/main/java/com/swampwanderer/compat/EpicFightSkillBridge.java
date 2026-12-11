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

    private static final class Internal {
        private static final Map<UUID, Map<ResourceLocation, SkillContainer>> AUX_CONTAINERS = new ConcurrentHashMap<>();
        private static final Map<UUID, Long> LAST_DOUBLE_TAP_MS = new ConcurrentHashMap<>();
        private static void registerHooks() {
            EpicFightEventHooks.Player.CONSUME_SKILL.registerEvent(event -> {
                if (!(event.getEntityPatch().getOriginal() instanceof ServerPlayer player)) {
                    return;
                }
                Skill skill = event.getSkill();
                if (skill == null || skill.getRegistryName() == null) {
                    return;
                }
                ProgressionConfig config = ProgressionConfigManager.get();
                ActiveRule rule = config.getActiveRule(skill.getRegistryName());
                if (rule.mode() == SkillAvailability.DISABLED) {
                    return;
                }
                PlayerProgressionData data = player.getData(ProgressionAttachments.PLAYER_PROGRESSION);
                int rank = Math.min(data.getActiveRank(skill.getRegistryName()), rule.maxLevel());
                if (rank > 0 && rule.reductionPerLevelPercent() > 0) {
                    float factor = Math.max(0.20f, 1.0f - (rank * rule.reductionPerLevelPercent() / 100.0f));
                    event.setAmount(event.getAmount() * factor);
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

        private static void executeGodOfWarDodge(ServerPlayer player, boolean isDoubleTap, CompoundTag clientArgs) {
            ServerPlayerPatch patch = EpicFightCapabilities.getEntityPatch(player, ServerPlayerPatch.class);
            if (patch == null || !patch.isEpicFightMode()) {
                return;
            }
            ProgressionConfig config = ProgressionConfigManager.get();
            PlayerProgressionData data = player.getData(ProgressionAttachments.PLAYER_PROGRESSION);

            ResourceLocation targetId = STEP_ID;
            if (isDoubleTap) {
                targetId = ROLL_ID;
                Skill preciseSkill = EpicFightRegistries.SKILL.get(PRECISE_ROLL_ID);
                ActiveRule preciseRule = config.getActiveRule(PRECISE_ROLL_ID);
                if (preciseSkill != null && preciseRule.mode() != SkillAvailability.DISABLED) {
                    boolean hasPrecise = preciseRule.mode() == SkillAvailability.ALWAYS_ACTIVE
                        || preciseRule.mode() == SkillAvailability.STARTER_LEARNED
                        || data.getActiveRank(PRECISE_ROLL_ID) > 0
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
            int maxDir = isDoubleTap ? 1 : 3;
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
                }
            }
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
