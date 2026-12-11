package com.swampwanderer.compat;

import com.swampwanderer.progression.PlayerProgressionData;
import com.swampwanderer.progression.ProgressionAttachments;
import com.swampwanderer.progression.ProgressionConfig;
import com.swampwanderer.progression.ProgressionConfig.ActiveRule;
import com.swampwanderer.progression.ProgressionConfig.SkillAvailability;
import com.swampwanderer.progression.ProgressionConfigManager;
import com.swampwanderer.progression.ProgressionNetwork;
import io.redspace.ironsspellbooks.api.events.SpellCooldownAddedEvent;
import io.redspace.ironsspellbooks.api.events.SpellDamageEvent;
import io.redspace.ironsspellbooks.api.events.SpellOnCastEvent;
import io.redspace.ironsspellbooks.api.events.SpellPreCastEvent;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.CastSource;
import io.redspace.ironsspellbooks.api.spells.ISpellContainer;
import io.redspace.ironsspellbooks.api.spells.SchoolType;
import io.redspace.ironsspellbooks.api.spells.SpellData;
import io.redspace.ironsspellbooks.capabilities.magic.SyncedSpellData;
import io.redspace.ironsspellbooks.item.Scroll;
import io.redspace.ironsspellbooks.item.SpellBook;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.SlotResult;

/**
 * Optional Iron's Spellbooks integration:
 * 1) Removes Eldritch manuscript learning lock.
 * 2) Exposes enabled spells categorized by combat role (attack, defense, summon, control, utility).
 * 3) Enforces learned/disabled rules, mana cost reduction, and built-in spell slot casting.
 * 4) Grants role + element buffs from equipped/held SpellBook grimoires.
 */
public final class IronsSpellbooksCompat {
    public static final byte ACTION_UPGRADE = 0;

    public record MagicSpellView(
        ResourceLocation id,
        String roleKey,
        String schoolKey,
        Component roleName,
        Component schoolName,
        Component displayName,
        Component description,
        int accentColor,
        ResourceLocation texture
    ) {}

    public record GrimoireBuff(
        String roleKey,
        String schoolKey,
        int damagePct,
        int bonusLevel,
        int cooldownPct,
        int manaPct
    ) {}

    private IronsSpellbooksCompat() {}

    public static boolean isLoaded() {
        return ModList.get().isLoaded("irons_spellbooks");
    }

    public static void registerCombatHooks() {
        if (!isLoaded()) {
            return;
        }
        Internal.registerHooks();
    }

    public static void unlockEldritchSpells(ServerPlayer player) {
        if (player == null || !isLoaded()) {
            return;
        }
        Internal.unlockEldritchSpells(player);
    }

    public static List<MagicSpellView> listMagicSpells() {
        if (!isLoaded()) {
            return List.of();
        }
        return Internal.listMagicSpells();
    }

    public static void applyConfigToPlayer(ServerPlayer player, ProgressionConfig config) {
        if (player == null || config == null || !isLoaded()) {
            return;
        }
        Internal.applyConfigToPlayer(player, config);
    }

    public static boolean handleAction(
        ServerPlayer player,
        PlayerProgressionData data,
        ProgressionConfig config,
        ResourceLocation spellId,
        byte action
    ) {
        if (player == null || data == null || config == null || spellId == null || !isLoaded()) {
            return false;
        }
        return Internal.handleAction(player, data, config, spellId, action);
    }

    public static boolean isSpellLearnedForPlayer(
        PlayerProgressionData data,
        ProgressionConfig config,
        ResourceLocation spellId
    ) {
        if (data == null || config == null || spellId == null || !isLoaded()) {
            return false;
        }
        return Internal.isSpellLearnedForPlayer(data, config, spellId);
    }

    public static void castBuiltInSlot(ServerPlayer player, int slot) {
        if (player == null || !isLoaded()) {
            return;
        }
        Internal.castBuiltInSlot(player, slot);
    }

    public static int getDefaultMaxLevel(ResourceLocation spellId) {
        if (spellId == null || !isLoaded()) {
            return 5;
        }
        return Internal.getDefaultMaxLevel(spellId);
    }

    public static float getClientCooldownPercent(ResourceLocation spellId) {
        if (spellId == null || !isLoaded() || !FMLEnvironment.dist.isClient()) {
            return 0.0f;
        }
        return ClientOnly.getClientCooldownPercent(spellId);
    }

    private static final class ClientOnly {
        private static float getClientCooldownPercent(ResourceLocation spellId) {
            AbstractSpell spell = SpellRegistry.getSpell(spellId);
            if (spell == null) {
                return 0.0f;
            }
            return io.redspace.ironsspellbooks.player.ClientMagicData.getCooldownPercent(spell);
        }
    }

    private static final class Internal {
        private static final Set<String> SUMMON_SPELLS = Set.of(
            "raise_dead", "summon_vex", "summon_horse", "summon_polar_bear",
            "summon_swords", "scapegoat", "sacrifice"
        );
        private static final Set<String> DEFENSE_SPELLS = Set.of(
            "heal", "greater_heal", "blessing_of_life", "cloud_of_regeneration",
            "healing_circle", "cleanse", "fortify", "oakskin", "ice_tomb",
            "shield", "heartstop", "abyssal_shroud", "counterspell"
        );
        private static final Set<String> CONTROL_SPELLS = Set.of(
            "root", "slow", "haste", "charge", "invisibility", "planar_sight",
            "spider_aspect", "echoing_strikes", "frostbite", "blight", "frostwave",
            "gravity_fissure", "arcane_shackle", "telekinesis", "guiding_bolt"
        );
        private static final Set<String> UTILITY_SPELLS = Set.of(
            "portal", "recall", "summon_ender_chest", "spectral_hammer", "touch_dig",
            "angel_wing", "ascension", "gluttony", "pocket_dimension", "throw", "wololo"
        );

        private static final Map<String, GrimoireBuff> GRIMOIRE_BUFFS = Map.ofEntries(
            Map.entry("blaze_spell_book", new GrimoireBuff("attack", "fire", 20, 1, 0, 15)),
            Map.entry("ice_spell_book", new GrimoireBuff("control", "ice", 15, 1, 20, 0)),
            Map.entry("cursed_doll_spell_book", new GrimoireBuff("attack", "blood", 18, 1, 0, 15)),
            Map.entry("druidic_spell_book", new GrimoireBuff("control", "nature", 0, 1, 20, 15)),
            Map.entry("evoker_spell_book", new GrimoireBuff("summon", "evocation", 15, 1, 0, 20)),
            Map.entry("illusioner_spell_book", new GrimoireBuff("control", "evocation", 0, 1, 20, 15)),
            Map.entry("necronomicon_spell_book", new GrimoireBuff("summon", "blood", 20, 1, 0, 20)),
            Map.entry("rotten_spell_book", new GrimoireBuff("summon", "nature", 15, 1, 0, 15)),
            Map.entry("villager_spell_book", new GrimoireBuff("defense", "holy", 20, 1, 20, 15)),
            Map.entry("unchained_book", new GrimoireBuff("utility", "eldritch", 15, 1, 25, 20)),
            Map.entry("dragonskin_spell_book", new GrimoireBuff("attack", "ender", 22, 1, 15, 15)),
            Map.entry("netherite_spell_book", new GrimoireBuff("attack", "", 15, 1, 0, 15)),
            Map.entry("diamond_spell_book", new GrimoireBuff("defense", "", 0, 1, 18, 15)),
            Map.entry("gold_spell_book", new GrimoireBuff("control", "", 0, 0, 15, 15)),
            Map.entry("iron_spell_book", new GrimoireBuff("defense", "", 0, 0, 15, 10)),
            Map.entry("copper_spell_book", new GrimoireBuff("utility", "", 0, 0, 10, 10)),
            Map.entry("wimpy_spell_book", new GrimoireBuff("utility", "", 0, 0, 10, 10))
        );
        private static final GrimoireBuff DEFAULT_GRIMOIRE_BUFF = new GrimoireBuff("attack", "", 10, 0, 0, 10);

        private static GrimoireBuff getBuffForStack(ItemStack stack) {
            if (stack.isEmpty() || !(stack.getItem() instanceof SpellBook)) {
                return null;
            }
            ResourceLocation itemId = BuiltInRegistries.ITEM.getKey(stack.getItem());
            return GRIMOIRE_BUFFS.getOrDefault(itemId.getPath(), DEFAULT_GRIMOIRE_BUFF);
        }

        private static GrimoireBuff getActiveGrimoireBuff(Player player) {
            if (player == null) {
                return null;
            }
            GrimoireBuff main = getBuffForStack(player.getMainHandItem());
            if (main != null) {
                return main;
            }
            GrimoireBuff off = getBuffForStack(player.getOffhandItem());
            if (off != null) {
                return off;
            }
            if (ModList.get().isLoaded("curios")) {
                Optional<SlotResult> curio = CuriosApi.getCuriosInventory(player)
                    .flatMap(inv -> inv.findFirstCurio(st -> st.getItem() instanceof SpellBook));
                if (curio.isPresent()) {
                    return getBuffForStack(curio.get().stack());
                }
            }
            return null;
        }

        private static boolean matchesBuff(GrimoireBuff buff, AbstractSpell spell) {
            if (buff == null || spell == null || spell.getSpellResource() == null) {
                return false;
            }
            String role = resolveRoleKey(spell.getSpellResource().getPath());
            String school = spell.getSchoolType() != null && spell.getSchoolType().getId() != null
                ? spell.getSchoolType().getId().getPath()
                : "";
            return (!buff.roleKey().isEmpty() && buff.roleKey().equals(role))
                || (!buff.schoolKey().isEmpty() && buff.schoolKey().equals(school));
        }

        private static void registerHooks() {
            NeoForge.EVENT_BUS.addListener((PlayerInteractEvent.RightClickItem event) -> {
                if (event.getLevel().isClientSide() || !(event.getEntity() instanceof ServerPlayer player)) {
                    return;
                }
                ItemStack stack = event.getItemStack();
                if (!(stack.getItem() instanceof Scroll)) {
                    return;
                }
                ISpellContainer container = ISpellContainer.get(stack);
                if (container == null || container.isEmpty()) {
                    return;
                }
                SpellData spellData = container.getSpellAtIndex(0);
                if (spellData == null || spellData.getSpell() == null || !spellData.getSpell().isEnabled()) {
                    return;
                }
                ResourceLocation spellId = spellData.getSpell().getSpellResource();
                ProgressionConfig config = ProgressionConfigManager.get();
                if (config.getMagicRule(spellId).mode() != SkillAvailability.LEARNABLE) {
                    return;
                }
                PlayerProgressionData data = player.getData(ProgressionAttachments.PLAYER_PROGRESSION);
                if (!data.isMagicScrollUnlocked(spellId)) {
                    data.unlockMagicScroll(spellId);
                    if (data.getMagicRank(spellId) <= 0) {
                        data.setMagicRank(spellId, 1);
                    }
                    if (!player.getAbilities().instabuild) {
                        stack.shrink(1);
                    }
                    player.level().playSound(
                        null, player.blockPosition(), SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, 0.9f, 1.15f
                    );
                    player.displayClientMessage(
                        Component.literal("Вивчено заклинання: ")
                            .append(spellData.getSpell().getDisplayName(player))
                            .append("! Тепер його можна прокачувати.")
                            .withStyle(ChatFormatting.GOLD),
                        true
                    );
                    ProgressionNetwork.syncTo(player);
                    event.setCancellationResult(InteractionResult.SUCCESS);
                    event.setCanceled(true);
                }
            });

            NeoForge.EVENT_BUS.addListener((SpellPreCastEvent event) -> {
                if (!(event.getEntity() instanceof ServerPlayer player)) {
                    return;
                }
                ResourceLocation spellId = ResourceLocation.tryParse(event.getSpellId());
                if (spellId == null) {
                    return;
                }
                ProgressionConfig config = ProgressionConfigManager.get();
                ActiveRule rule = config.getMagicRule(spellId);
                if (rule.mode() == SkillAvailability.DISABLED) {
                    event.setCanceled(true);
                    player.displayClientMessage(
                        Component.translatable("message.swampwanderer.magic_disabled").withStyle(ChatFormatting.RED),
                        true
                    );
                    return;
                }
                if (rule.mode() == SkillAvailability.LEARNABLE && event.getCastSource() != CastSource.SCROLL) {
                    PlayerProgressionData data = player.getData(ProgressionAttachments.PLAYER_PROGRESSION);
                    if (data.getMagicRank(spellId) <= 0) {
                        event.setCanceled(true);
                        player.displayClientMessage(
                            Component.translatable("message.swampwanderer.magic_locked").withStyle(ChatFormatting.GOLD),
                            true
                        );
                    }
                }
            });

            NeoForge.EVENT_BUS.addListener((SpellOnCastEvent event) -> {
                if (!(event.getEntity() instanceof ServerPlayer player)) {
                    return;
                }
                ResourceLocation spellId = ResourceLocation.tryParse(event.getSpellId());
                if (spellId == null) {
                    return;
                }
                ProgressionConfig config = ProgressionConfigManager.get();
                ActiveRule rule = config.getMagicRule(spellId);
                if (rule.mode() == SkillAvailability.DISABLED) {
                    return;
                }
                PlayerProgressionData data = player.getData(ProgressionAttachments.PLAYER_PROGRESSION);
                int rank = Math.min(data.getMagicRank(spellId), rule.maxLevel());
                if (rank <= 0 && (rule.mode() == SkillAvailability.ALWAYS_ACTIVE || rule.mode() == SkillAvailability.STARTER_LEARNED)) {
                    rank = 1;
                }
                int reductionPct = rank > 0 ? rank * rule.reductionPerLevelPercent() : 0;

                AbstractSpell spell = SpellRegistry.getSpell(spellId);
                GrimoireBuff buff = getActiveGrimoireBuff(player);
                if (matchesBuff(buff, spell)) {
                    reductionPct += buff.manaPct();
                    if (buff.bonusLevel() > 0) {
                        event.setSpellLevel(event.getSpellLevel() + buff.bonusLevel());
                    }
                }
                if (reductionPct > 0) {
                    float factor = Math.max(0.20f, 1.0f - (reductionPct / 100.0f));
                    event.setManaCost(Math.max(0, Math.round(event.getManaCost() * factor)));
                }
            });

            NeoForge.EVENT_BUS.addListener((SpellCooldownAddedEvent.Pre event) -> {
                if (!(event.getEntity() instanceof ServerPlayer player)) {
                    return;
                }
                GrimoireBuff buff = getActiveGrimoireBuff(player);
                if (buff != null && buff.cooldownPct() > 0 && matchesBuff(buff, event.getSpell())) {
                    float factor = Math.max(0.25f, 1.0f - (buff.cooldownPct() / 100.0f));
                    event.setEffectiveCooldown(Math.max(1, Math.round(event.getEffectiveCooldown() * factor)));
                }
            });

            NeoForge.EVENT_BUS.addListener((SpellDamageEvent event) -> {
                if (event.getSpellDamageSource() == null) {
                    return;
                }
                if (!(event.getSpellDamageSource().getEntity() instanceof ServerPlayer attacker)) {
                    return;
                }
                GrimoireBuff buff = getActiveGrimoireBuff(attacker);
                if (buff != null && buff.damagePct() > 0 && matchesBuff(buff, event.getSpellDamageSource().spell())) {
                    event.setAmount(event.getAmount() * (1.0f + buff.damagePct() / 100.0f));
                }
            });

            NeoForge.EVENT_BUS.addListener((ItemTooltipEvent event) -> {
                GrimoireBuff buff = getBuffForStack(event.getItemStack());
                if (buff == null) {
                    return;
                }
                event.getToolTip().add(Component.translatable("tooltip.swampwanderer.grimoire_header").withStyle(ChatFormatting.LIGHT_PURPLE));
                if (!buff.roleKey().isEmpty()) {
                    event.getToolTip().add(Component.translatable(
                        "tooltip.swampwanderer.grimoire_role",
                        Component.translatable("magic_role.swampwanderer." + buff.roleKey())
                    ).withStyle(ChatFormatting.AQUA));
                }
                if (!buff.schoolKey().isEmpty()) {
                    event.getToolTip().add(Component.translatable(
                        "tooltip.swampwanderer.grimoire_school",
                        Component.translatable("school.irons_spellbooks." + buff.schoolKey())
                    ).withStyle(ChatFormatting.GOLD));
                }
                if (buff.damagePct() > 0) {
                    event.getToolTip().add(Component.translatable("tooltip.swampwanderer.grimoire_dmg", buff.damagePct()).withStyle(ChatFormatting.GREEN));
                }
                if (buff.bonusLevel() > 0) {
                    event.getToolTip().add(Component.translatable("tooltip.swampwanderer.grimoire_lvl", buff.bonusLevel()).withStyle(ChatFormatting.GREEN));
                }
                if (buff.cooldownPct() > 0) {
                    event.getToolTip().add(Component.translatable("tooltip.swampwanderer.grimoire_cd", buff.cooldownPct()).withStyle(ChatFormatting.GREEN));
                }
                if (buff.manaPct() > 0) {
                    event.getToolTip().add(Component.translatable("tooltip.swampwanderer.grimoire_mana", buff.manaPct()).withStyle(ChatFormatting.GREEN));
                }
            });
        }

        private static void unlockEldritchSpells(ServerPlayer player) {
            SyncedSpellData synced = MagicData.getPlayerMagicData(player).getSyncedData();
            boolean changed = false;
            for (AbstractSpell spell : SpellRegistry.REGISTRY) {
                if (spell != null && spell.requiresLearning() && !synced.isSpellLearned(spell)) {
                    synced.learnSpell(spell, false);
                    changed = true;
                }
            }
            if (changed) {
                synced.doSync();
            }
        }

        private static int getDefaultMaxLevel(ResourceLocation spellId) {
            AbstractSpell spell = SpellRegistry.getSpell(spellId);
            return spell != null ? Math.max(1, spell.getMaxLevel()) : 5;
        }

        private static List<MagicSpellView> listMagicSpells() {
            List<MagicSpellView> out = new ArrayList<>();
            for (AbstractSpell spell : SpellRegistry.REGISTRY) {
                if (spell == null || !spell.isEnabled()) {
                    continue;
                }
                ResourceLocation id = spell.getSpellResource();
                if (id == null || "none".equals(id.getPath()) || "creeper_revenge".equals(id.getPath())) {
                    continue;
                }
                String path = id.getPath();
                String roleKey = resolveRoleKey(path);
                SchoolType school = spell.getSchoolType();
                String schoolKey = school != null && school.getId() != null ? school.getId().getPath() : "other";
                Component roleName = Component.translatable("magic_role.swampwanderer." + roleKey);
                Component schoolName = school != null ? school.getDisplayName() : Component.literal(schoolKey);
                Component displayName = spell.getDisplayName(null);
                Component description = Component.translatable("spell." + id.getNamespace() + "." + path + ".guide");
                out.add(new MagicSpellView(
                    id,
                    roleKey,
                    schoolKey,
                    roleName,
                    schoolName,
                    displayName,
                    description,
                    roleColor(roleKey),
                    spell.getSpellIconResource()
                ));
            }
            out.sort(Comparator.comparingInt((MagicSpellView v) -> roleOrder(v.roleKey()))
                .thenComparing(v -> v.displayName().getString(), String.CASE_INSENSITIVE_ORDER));
            return out;
        }

        private static void applyConfigToPlayer(ServerPlayer player, ProgressionConfig config) {
            PlayerProgressionData data = player.getData(ProgressionAttachments.PLAYER_PROGRESSION);
            for (AbstractSpell spell : SpellRegistry.REGISTRY) {
                if (spell == null || !spell.isEnabled()) {
                    continue;
                }
                ResourceLocation id = spell.getSpellResource();
                if (id == null || "none".equals(id.getPath())) {
                    continue;
                }
                ActiveRule rule = config.getMagicRule(id);
                if (rule.mode() == SkillAvailability.ALWAYS_ACTIVE || rule.mode() == SkillAvailability.STARTER_LEARNED) {
                    if (data.getMagicRank(id) < 1) {
                        data.setMagicRank(id, 1);
                    }
                }
            }
        }

        private static boolean isSpellLearnedForPlayer(
            PlayerProgressionData data,
            ProgressionConfig config,
            ResourceLocation spellId
        ) {
            AbstractSpell spell = SpellRegistry.getSpell(spellId);
            if (spell == null || !spell.isEnabled()) {
                return false;
            }
            ActiveRule rule = config.getMagicRule(spellId);
            if (rule.mode() == SkillAvailability.DISABLED) {
                return false;
            }
            return rule.mode() == SkillAvailability.ALWAYS_ACTIVE
                || rule.mode() == SkillAvailability.STARTER_LEARNED
                || data.getMagicRank(spellId) > 0;
        }

        private static void castBuiltInSlot(ServerPlayer player, int slot) {
            PlayerProgressionData data = player.getData(ProgressionAttachments.PLAYER_PROGRESSION);
            ProgressionConfig config = ProgressionConfigManager.get();
            int maxSlots = data.getUnlockedSpellSlotCount(config);
            if (slot < 0 || slot >= maxSlots) {
                return;
            }
            ResourceLocation spellId = data.getEquippedSpellInSlot(slot);
            if (spellId == null || !isSpellLearnedForPlayer(data, config, spellId)) {
                return;
            }
            AbstractSpell spell = SpellRegistry.getSpell(spellId);
            if (spell == null) {
                return;
            }
            int rank = Math.max(1, Math.min(data.getMagicRank(spellId), spell.getMaxLevel()));
            spell.attemptInitiateCast(
                ItemStack.EMPTY,
                rank,
                player.level(),
                player,
                CastSource.SPELLBOOK,
                true,
                "swampwanderer_slot_" + slot
            );
        }

        private static boolean handleAction(
            ServerPlayer player,
            PlayerProgressionData data,
            ProgressionConfig config,
            ResourceLocation spellId,
            byte action
        ) {
            if (action != ACTION_UPGRADE) {
                return false;
            }
            AbstractSpell spell = SpellRegistry.getSpell(spellId);
            if (spell == null || !spell.isEnabled()) {
                return false;
            }
            ActiveRule rule = config.getMagicRule(spellId);
            if (rule.mode() == SkillAvailability.DISABLED) {
                return false;
            }
            int currentRank = Math.min(data.getMagicRank(spellId), rule.maxLevel());
            if (currentRank <= 0 && (rule.mode() == SkillAvailability.ALWAYS_ACTIVE || rule.mode() == SkillAvailability.STARTER_LEARNED)) {
                currentRank = 1;
            }
            if (currentRank >= rule.maxLevel()) {
                return false;
            }
            if (currentRank == 0) {
                if (rule.mode() == SkillAvailability.LEARNABLE && !data.isMagicScrollUnlocked(spellId)) {
                    return false;
                }
                for (ResourceLocation depId : config.getMagicPrerequisites(spellId)) {
                    ActiveRule depRule = config.getMagicRule(depId);
                    if (depRule.mode() == SkillAvailability.DISABLED) {
                        continue;
                    }
                    int depRank = data.getMagicRank(depId);
                    boolean depUnlocked = depRank > 0
                        || depRule.mode() == SkillAvailability.ALWAYS_ACTIVE
                        || depRule.mode() == SkillAvailability.STARTER_LEARNED;
                    if (!depUnlocked) {
                        return false;
                    }
                }
            }
            int cost = rule.pointCost();
            if (data.getMagicPoints() < cost) {
                return false;
            }
            data.addMagicPoints(-cost);
            data.setMagicRank(spellId, currentRank + 1);
            return true;
        }

        private static String resolveRoleKey(String path) {
            if (SUMMON_SPELLS.contains(path)) {
                return "summon";
            }
            if (DEFENSE_SPELLS.contains(path)) {
                return "defense";
            }
            if (CONTROL_SPELLS.contains(path)) {
                return "control";
            }
            if (UTILITY_SPELLS.contains(path)) {
                return "utility";
            }
            return "attack";
        }

        private static int roleOrder(String roleKey) {
            return switch (roleKey) {
                case "attack" -> 0;
                case "defense" -> 1;
                case "summon" -> 2;
                case "control" -> 3;
                case "utility" -> 4;
                default -> 9;
            };
        }

        private static int roleColor(String roleKey) {
            return switch (roleKey) {
                case "attack" -> 0xFFE06D53;
                case "defense" -> 0xFF56C296;
                case "summon" -> 0xFFB07CE8;
                case "control" -> 0xFFE6BA5C;
                case "utility" -> 0xFF5AA9E6;
                default -> 0xFF9AA1B2;
            };
        }
    }
}
