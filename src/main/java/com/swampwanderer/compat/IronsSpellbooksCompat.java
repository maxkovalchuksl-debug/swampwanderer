package com.swampwanderer.compat;

import com.swampwanderer.item.TwinBogIronFangsItem;
import com.swampwanderer.item.TwinBogIronFangsOffhandItem;
import com.swampwanderer.progression.PlayerProgressionData;
import com.swampwanderer.progression.ProgressionAttachments;
import com.swampwanderer.progression.ProgressionConfig;
import com.swampwanderer.progression.ProgressionConfig.ActiveRule;
import com.swampwanderer.progression.ProgressionConfig.SkillAvailability;
import com.swampwanderer.progression.ProgressionConfigManager;
import com.swampwanderer.progression.ProgressionNetwork;
import com.swampwanderer.classes.ClassCombatCoreHandler;
import com.swampwanderer.classes.ClassRules;
import io.redspace.ironsspellbooks.api.events.SpellCooldownAddedEvent;
import io.redspace.ironsspellbooks.api.events.SpellDamageEvent;
import io.redspace.ironsspellbooks.api.events.SpellHealEvent;
import io.redspace.ironsspellbooks.api.events.SpellOnCastEvent;
import io.redspace.ironsspellbooks.api.events.SpellPreCastEvent;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.SchoolRegistry;
import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.CastSource;
import io.redspace.ironsspellbooks.api.spells.ISpellContainer;
import io.redspace.ironsspellbooks.api.spells.SchoolType;
import io.redspace.ironsspellbooks.api.spells.SpellData;
import io.redspace.ironsspellbooks.capabilities.magic.SyncedSpellData;
import io.redspace.ironsspellbooks.item.Scroll;
import io.redspace.ironsspellbooks.item.SpellBook;
import io.redspace.ironsspellbooks.network.SyncManaPacket;
import io.redspace.ironsspellbooks.network.casting.UpdateCastingStatePacket;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.network.PacketDistributor;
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

    public static final List<ResourceLocation> HIVE_CROOK_SPELLS = List.of(
        ResourceLocation.fromNamespaceAndPath("irons_spellbooks", "blessing_of_life"),
        ResourceLocation.fromNamespaceAndPath("irons_spellbooks", "healing_circle"),
        ResourceLocation.fromNamespaceAndPath("irons_spellbooks", "fortify"),
        ResourceLocation.fromNamespaceAndPath("irons_spellbooks", "firefly_swarm")
    );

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

    public static void restoreFullMana(ServerPlayer player) {
        if (player == null || !isLoaded()) {
            return;
        }
        Internal.restoreFullMana(player);
    }

    public static void syncMana(ServerPlayer player) {
        if (player == null || !isLoaded()) {
            return;
        }
        Internal.syncMana(player);
    }

    public static float getMaxMana(ServerPlayer player) {
        if (player == null || !isLoaded()) {
            return 100.0f;
        }
        return Internal.getMaxMana(player);
    }

    public static float getMana(ServerPlayer player) {
        if (player == null || !isLoaded()) {
            return 0.0f;
        }
        return Internal.getMana(player);
    }

    public static void setMana(ServerPlayer player, float mana) {
        if (player != null && isLoaded()) {
            Internal.setMana(player, mana);
        }
    }

    public static boolean hasMana(ServerPlayer player, float amount) {
        if (player == null || !isLoaded()) {
            return false;
        }
        return Internal.hasMana(player, amount);
    }

    public static boolean consumeMana(ServerPlayer player, float amount) {
        if (player == null || !isLoaded()) {
            return false;
        }
        return Internal.consumeMana(player, amount);
    }

    public static void drainAllMana(ServerPlayer player) {
        if (player != null && isLoaded()) {
            Internal.drainAllMana(player);
        }
    }

    public static boolean reduceAllSpellCooldowns(ServerPlayer player, int ticks) {
        if (player == null || ticks <= 0 || !isLoaded()) {
            return false;
        }
        return Internal.reduceAllSpellCooldowns(player, ticks);
    }

    public static void dealSchoolDamage(ServerPlayer attacker, LivingEntity target, ResourceLocation schoolId, float amount) {
        if (attacker == null || target == null || amount <= 0.0f) {
            return;
        }
        if (isLoaded()) {
            Internal.dealSchoolDamage(attacker, target, schoolId, amount);
        } else {
            target.invulnerableTime = 0;
            target.hurt(attacker.damageSources().indirectMagic(attacker, attacker), amount);
        }
    }

    /**
     * Executes an Iron's Spellbooks spell cast with zero mana cost, zero cooldown,
     * and without firing SpellOnCastEvent (used by Battle Mage's Arcane Blade echo).
     */
    public static void castEchoSpellFree(ServerPlayer player, ResourceLocation spellId, int spellLevel) {
        if (player == null || spellId == null || !isLoaded()) {
            return;
        }
        Internal.castEchoSpellFree(player, spellId, spellLevel);
    }

    public static void spawnZapArc(net.minecraft.server.level.ServerLevel level, double sx, double sy, double sz, double ex, double ey, double ez) {
        if (level != null && isLoaded()) {
            Internal.spawnZapArc(level, sx, sy, sz, ex, ey, ez);
        }
    }

    public static void spawnSparkParticle(net.minecraft.server.level.ServerLevel level, double x, double y, double z, float r, float g, float b) {
        if (level != null && isLoaded()) {
            Internal.spawnSparkParticle(level, x, y, z, r, g, b);
        }
    }

    public static int getClientMana() {
        if (!isLoaded() || !FMLEnvironment.dist.isClient()) {
            return 0;
        }
        return ClientOnly.getClientMana();
    }

    public static ResourceLocation getSpellIcon(ResourceLocation spellId) {
        if (!isLoaded() || spellId == null) {
            return null;
        }
        AbstractSpell spell = SpellRegistry.getSpell(spellId);
        return spell != null ? spell.getSpellIconResource() : null;
    }

    public static int getSpellManaCost(ResourceLocation spellId, int rank, int reductionPercent) {
        if (!isLoaded() || spellId == null) {
            return 0;
        }
        AbstractSpell spell = SpellRegistry.getSpell(spellId);
        if (spell == null) {
            return 0;
        }
        int base = spell.getManaCost(Math.max(1, rank));
        float factor = Math.max(0.1f, 1.0f - (Math.max(0, rank) * Math.max(0, reductionPercent)) / 100.0f);
        return Math.max(0, Math.round(base * factor));
    }

    public static float getSpellCooldownSeconds(ResourceLocation spellId) {
        if (!isLoaded() || spellId == null) {
            return 0.0f;
        }
        AbstractSpell spell = SpellRegistry.getSpell(spellId);
        return spell != null ? spell.getSpellCooldown() / 20.0f : 0.0f;
    }

    public static String resolveRoleKey(ResourceLocation spellId) {
        if (spellId == null) {
            return "attack";
        }
        return Internal.resolveRoleKey(spellId.getPath());
    }

    public static boolean isAttackSpell(ResourceLocation spellId) {
        return "attack".equals(resolveRoleKey(spellId));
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

    public static void applySlotGroupSynergyBonuses(ServerPlayer player, ProgressionConfig config) {
        if (player == null || config == null || !isLoaded()) {
            return;
        }
        Internal.applySlotGroupSynergyBonuses(player, config);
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

    public static String getActiveWeaponCastAbilityId(Player player) {
        if (player == null || !isLoaded()) {
            return null;
        }
        return Internal.getActiveWeaponCastAbilityId(player);
    }

    public static void castBuiltInSlot(ServerPlayer player, int slot) {
        if (player == null || !isLoaded()) {
            return;
        }
        Internal.castBuiltInSlot(player, slot);
    }

    public static boolean isRooted(LivingEntity entity) {
        if (entity == null || !isLoaded()) {
            return false;
        }
        return Internal.isRooted(entity);
    }

    public static void breakRoots(LivingEntity entity) {
        if (entity == null || !isLoaded()) {
            return;
        }
        Internal.breakRoots(entity);
    }

    public static void castWeaponRootSpell(ServerPlayer player) {
        if (player == null || !isLoaded()) {
            return;
        }
        Internal.castWeaponRootSpell(player);
    }

    public static final int STAFF_WHEEL_SLOTS = 4;
    public static final byte STAFF_ACTION_SELECT = 0;
    public static final byte STAFF_ACTION_BIND = 1;
    public static final byte STAFF_ACTION_CLEAR = 2;
    public static final byte STAFF_ACTION_CAST = 3;
    private static final String TAG_STAFF_SPELLS = "swampwanderer_staff_spells";
    private static final String TAG_STAFF_SEL = "swampwanderer_staff_sel";

    public static boolean isGenericIronsStaff(ItemStack stack) {
        return isLoaded()
            && stack != null
            && !stack.isEmpty()
            && !(stack.getItem() instanceof com.swampwanderer.item.HiveCrookItem)
            && Internal.isStaffItem(stack);
    }

    public static List<ResourceLocation> getStaffBoundSpells(ItemStack stack) {
        List<ResourceLocation> out = new ArrayList<>(STAFF_WHEEL_SLOTS);
        for (int i = 0; i < STAFF_WHEEL_SLOTS; i++) {
            out.add(null);
        }
        if (stack == null || stack.isEmpty()) {
            return out;
        }
        var customData = stack.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
        if (customData == null) {
            return out;
        }
        CompoundTag tag = customData.copyTag();
        if (tag.contains(TAG_STAFF_SPELLS, net.minecraft.nbt.Tag.TAG_LIST)) {
            net.minecraft.nbt.ListTag list = tag.getList(TAG_STAFF_SPELLS, net.minecraft.nbt.Tag.TAG_STRING);
            for (int i = 0; i < Math.min(STAFF_WHEEL_SLOTS, list.size()); i++) {
                String s = list.getString(i);
                if (s != null && !s.isBlank()) {
                    out.set(i, ResourceLocation.tryParse(s));
                }
            }
        }
        return out;
    }

    public static int getStaffSelectedSlot(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return 0;
        }
        var customData = stack.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
        if (customData == null) {
            return 0;
        }
        return Math.max(0, Math.min(STAFF_WHEEL_SLOTS - 1, customData.copyTag().getInt(TAG_STAFF_SEL)));
    }

    private static void saveStaffData(ItemStack stack, List<ResourceLocation> spells, int selectedSlot) {
        net.minecraft.world.item.component.CustomData.update(
            net.minecraft.core.component.DataComponents.CUSTOM_DATA,
            stack,
            tag -> {
                net.minecraft.nbt.ListTag list = new net.minecraft.nbt.ListTag();
                for (int i = 0; i < STAFF_WHEEL_SLOTS; i++) {
                    ResourceLocation id = i < spells.size() ? spells.get(i) : null;
                    list.add(net.minecraft.nbt.StringTag.valueOf(id != null ? id.toString() : ""));
                }
                tag.put(TAG_STAFF_SPELLS, list);
                tag.putInt(TAG_STAFF_SEL, Math.max(0, Math.min(STAFF_WHEEL_SLOTS - 1, selectedSlot)));
            }
        );
    }

    public static void handleStaffWheelAction(ServerPlayer player, byte action, int slot, String spellIdStr) {
        if (player == null || !isLoaded()) {
            return;
        }
        Internal.handleStaffWheelAction(player, action, slot, spellIdStr);
    }

    public static void castHiveCrookSpell(ServerPlayer player, int spellIndex) {
        if (player == null || !isLoaded()) {
            return;
        }
        Internal.castHiveCrookSpell(player, spellIndex);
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

        private static int getClientMana() {
            return io.redspace.ironsspellbooks.player.ClientMagicData.getPlayerMana();
        }
    }

    private static final class Internal {
        private static final ResourceLocation ROOT_SPELL_ID = ResourceLocation.fromNamespaceAndPath("irons_spellbooks", "root");
        private static final Set<UUID> ACTIVE_WEAPON_ROOT_CASTERS = ConcurrentHashMap.newKeySet();
        private static final Set<UUID> ACTIVE_HIVE_CROOK_CASTERS = ConcurrentHashMap.newKeySet();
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

        private static boolean isStaffItem(ItemStack stack) {
            return stack.getItem() instanceof io.redspace.ironsspellbooks.item.weapons.StaffItem;
        }

        private static GrimoireBuff getBuffForStack(ItemStack stack) {
            if (stack.isEmpty() || !(stack.getItem() instanceof SpellBook)) {
                return null;
            }
            ResourceLocation itemId = BuiltInRegistries.ITEM.getKey(stack.getItem());
            GrimoireBuffConfig.GrimoireEntry e = GrimoireBuffConfig.get().getForBookPath(itemId.getPath());
            return new GrimoireBuff(
                e.roleKey != null ? e.roleKey : "",
                e.schoolKey != null ? e.schoolKey : "",
                e.damagePct,
                e.bonusLevel,
                e.cooldownPct,
                e.manaPct
            );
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
            NeoForge.EVENT_BUS.addListener((io.redspace.ironsspellbooks.api.events.ChangeManaEvent event) -> {
                if (event.getEntity() instanceof ServerPlayer sp
                        && (sp.hasEffect(com.swampwanderer.SwampWandererMod.QUEN_SHIELD)
                            || sp.getPersistentData().getBoolean("swampwanderer_shadow_step_hold"))
                        && event.getNewMana() > event.getOldMana()) {
                    event.setCanceled(true);
                }
            });
            NeoForge.EVENT_BUS.addListener((EntityJoinLevelEvent event) -> {
                if (event.getLevel().isClientSide()
                    || !(event.getEntity() instanceof io.redspace.ironsspellbooks.entity.spells.root.RootEntity root)) {
                    return;
                }
                if (!root.getPersistentData().getBoolean("swampwanderer_dur_scaled")) {
                    CompoundTag nbt = new CompoundTag();
                    root.addAdditionalSaveData(nbt);
                    int dur = nbt.getInt("Duration");
                    if (dur > 0) {
                        root.setDuration(Math.max(10, Math.round(dur / 3.0f)));
                    }
                    root.getPersistentData().putBoolean("swampwanderer_dur_scaled", true);
                }
            });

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
                if (ROOT_SPELL_ID.equals(spellId)) {
                    return;
                }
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
                if (ROOT_SPELL_ID.equals(spellId)) {
                    if (!ACTIVE_WEAPON_ROOT_CASTERS.contains(player.getUUID())) {
                        event.setCanceled(true);
                        player.displayClientMessage(
                            Component.literal("Заклинання коренів доступне лише через Парні Іржаві Болотні Ікла.").withStyle(ChatFormatting.DARK_GREEN),
                            true
                        );
                    }
                    return;
                }
                if (ACTIVE_HIVE_CROOK_CASTERS.contains(player.getUUID()) && HIVE_CROOK_SPELLS.contains(spellId)) {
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
                com.swampwanderer.item.ElementalEndgameArmorItem.triggerEquippedBonus(player);
                PlayerProgressionData data = player.getData(ProgressionAttachments.PLAYER_PROGRESSION);
                int rank = Math.min(data.getMagicRank(spellId), ClassRules.getEffectiveMagicMaxLevel(data, spellId, rule.maxLevel()));
                if (rank <= 0 && (rule.mode() == SkillAvailability.ALWAYS_ACTIVE || rule.mode() == SkillAvailability.STARTER_LEARNED)) {
                    rank = 1;
                }
                String waId = com.swampwanderer.combat.WeaponAbilitySystem.getActiveAbilityId(player);
                boolean allowClassRes = (waId == null) || com.swampwanderer.combat.WeaponAbilitySystem.allowsClassResource(waId);
                boolean allowClassTriggers = (waId == null) || com.swampwanderer.combat.WeaponAbilitySystem.allowsClassTriggers(waId);
                int reductionPct = rank > 0 ? rank * rule.reductionPerLevelPercent() : 0;
                if (allowClassRes
                    && ClassRules.INVISIBILITY_SPELL_ID.equals(spellId)
                    && ClassRules.hasFullInvisibilityUnlocked(data)) {
                    reductionPct += 50;
                }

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
                double reforgeManaPenalty = com.swampwanderer.reforge.ReforgeHelper.collectEquippedBonuses(player).manaCostPenalty();
                if (reforgeManaPenalty > 0.001) {
                    event.setManaCost(Math.max(0, Math.round(event.getManaCost() * (float) (1.0 + reforgeManaPenalty))));
                }
                event.setManaCost(ClassCombatCoreHandler.modifySpellManaCost(player, spellId, event.getManaCost()));
                if (allowClassRes) {
                    event.setManaCost(com.swampwanderer.classes.ClassDuelistHandler.applyFocusManaReduction(player, event.getManaCost()));
                }
                if (allowClassTriggers) {
                    com.swampwanderer.classes.ClassDuelistHandler.onSpellCast(
                        player,
                        spellId,
                        event.getSpellLevel(),
                        event.getSchoolType() != null ? event.getSchoolType().getId() : null
                    );
                }
                ClassCombatCoreHandler.recordSupportSpellCast(player, spellId);
            });

            NeoForge.EVENT_BUS.addListener((SpellCooldownAddedEvent.Pre event) -> {
                if (!(event.getEntity() instanceof ServerPlayer player)) {
                    return;
                }
                if (event.getSpell() != null && ROOT_SPELL_ID.equals(event.getSpell().getSpellResource())) {
                    event.setEffectiveCooldown(Math.max(1, Math.round(event.getEffectiveCooldown() / 3.0f)));
                    return;
                }
                String waId = com.swampwanderer.combat.WeaponAbilitySystem.getActiveAbilityId(player);
                boolean allowClassCd = (waId == null) || com.swampwanderer.combat.WeaponAbilitySystem.allowsClassCooldown(waId);
                if (allowClassCd && event.getSpell() != null && ClassRules.INVISIBILITY_SPELL_ID.equals(event.getSpell().getSpellResource())) {
                    PlayerProgressionData data = player.getData(ProgressionAttachments.PLAYER_PROGRESSION);
                    if (ClassRules.hasFullInvisibilityUnlocked(data)) {
                        event.setEffectiveCooldown(Math.max(1, Math.round(event.getEffectiveCooldown() * 0.65f)));
                        return;
                    }
                }
                GrimoireBuff buff = getActiveGrimoireBuff(player);
                int cd = event.getEffectiveCooldown();
                if (buff != null && buff.cooldownPct() > 0 && matchesBuff(buff, event.getSpell())) {
                    float factor = Math.max(0.25f, 1.0f - (buff.cooldownPct() / 100.0f));
                    cd = Math.max(1, Math.round(cd * factor));
                }
                if (event.getSpell() != null) {
                    String schoolPath = (event.getSpell().getSchoolType() != null && event.getSpell().getSchoolType().getId() != null)
                        ? event.getSpell().getSchoolType().getId().getPath()
                        : null;
                    cd = ClassCombatCoreHandler.modifySpellCooldown(player, event.getSpell().getSpellResource(), schoolPath, cd);
                }
                event.setEffectiveCooldown(cd);
            });

            NeoForge.EVENT_BUS.addListener((SpellHealEvent event) -> {
                ClassCombatCoreHandler.recordSpellHeal(event.getEntity(), event.getTargetEntity(), event.getHealAmount());
            });

            NeoForge.EVENT_BUS.addListener((SpellDamageEvent event) -> {
                if (event.getSpellDamageSource() == null) {
                    return;
                }
                if (!(event.getSpellDamageSource().getEntity() instanceof ServerPlayer attacker)) {
                    return;
                }
                if (com.swampwanderer.classes.ClassDuelistHandler.isArcaneEchoDamage(attacker, event.getSpellDamageSource())) {
                    return;
                }
                AbstractSpell spell = event.getSpellDamageSource().spell();
                GrimoireBuff buff = getActiveGrimoireBuff(attacker);
                float dmg = event.getAmount();
                if (buff != null && buff.damagePct() > 0 && matchesBuff(buff, spell)) {
                    dmg *= (1.0f + buff.damagePct() / 100.0f);
                }
                ResourceLocation spellId = spell != null ? spell.getSpellResource() : null;
                String schoolPath = (spell != null && spell.getSchoolType() != null && spell.getSchoolType().getId() != null)
                    ? spell.getSchoolType().getId().getPath()
                    : null;
                String waId = com.swampwanderer.combat.WeaponAbilitySystem.getAbilityId(event.getSpellDamageSource());
                if (waId == null) {
                    waId = com.swampwanderer.combat.WeaponAbilitySystem.getActiveAbilityId(attacker);
                }
                if (waId == null || com.swampwanderer.combat.WeaponAbilitySystem.allowsClassDamage(waId)) {
                    dmg = ClassCombatCoreHandler.modifySpellDamage(attacker, event.getEntity(), spellId, schoolPath, dmg);
                }
                event.setAmount(dmg);
                if (schoolPath != null && !schoolPath.isEmpty()) {
                    com.swampwanderer.combat.ElementalReactionSystem.applyElement(event.getEntity(), attacker, schoolPath, dmg);
                }
            });

            NeoForge.EVENT_BUS.addListener((ItemTooltipEvent event) -> {
                ItemStack stack = event.getItemStack();
                if (isGenericIronsStaff(stack)) {
                    event.getToolTip().add(Component.translatable("tooltip.swampwanderer.staff_wheel.controls").withStyle(ChatFormatting.AQUA));
                    List<ResourceLocation> bound = getStaffBoundSpells(stack);
                    boolean any = false;
                    for (int i = 0; i < bound.size(); i++) {
                        ResourceLocation bid = bound.get(i);
                        if (bid != null) {
                            any = true;
                            event.getToolTip().add(Component.translatable(
                                "tooltip.swampwanderer.staff_wheel.slot",
                                i + 1,
                                Component.translatable("spell." + bid.getNamespace() + "." + bid.getPath())
                            ).withStyle(ChatFormatting.GREEN));
                        }
                    }
                    if (!any) {
                        event.getToolTip().add(Component.translatable("tooltip.swampwanderer.staff_wheel.empty").withStyle(ChatFormatting.DARK_GRAY));
                    }
                    return;
                }
                GrimoireBuff buff = getBuffForStack(stack);
                if (buff == null) {
                    return;
                }
                event.getToolTip().add(Component.translatable("tooltip.swampwanderer.grimoire_header").withStyle(ChatFormatting.LIGHT_PURPLE));
                event.getToolTip().add(Component.translatable("tooltip.swampwanderer.grimoire_catalyst_hint").withStyle(ChatFormatting.DARK_GRAY));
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

        private static float getMaxMana(ServerPlayer player) {
            float maxMana = BuiltInRegistries.ATTRIBUTE
                .getHolder(ResourceLocation.fromNamespaceAndPath("irons_spellbooks", "max_mana"))
                .map(attr -> (float) player.getAttributeValue(attr))
                .orElse(100.0f);
            return Math.max(1.0f, maxMana);
        }

        private static float getMana(ServerPlayer player) {
            return Math.max(0.0f, MagicData.getPlayerMagicData(player).getMana());
        }

        private static void setMana(ServerPlayer player, float mana) {
            float maxMana = getMaxMana(player);
            MagicData magic = MagicData.getPlayerMagicData(player);
            magic.setMana(Math.max(0.0f, Math.min(maxMana, mana)));
            PacketDistributor.sendToPlayer(player, new SyncManaPacket(magic));
        }

        private static void restoreFullMana(ServerPlayer player) {
            float maxMana = BuiltInRegistries.ATTRIBUTE
                .getHolder(ResourceLocation.fromNamespaceAndPath("irons_spellbooks", "max_mana"))
                .map(attr -> (float) player.getAttributeValue(attr))
                .orElse(100.0f);
            MagicData magic = MagicData.getPlayerMagicData(player);
            magic.setMana(Math.max(0.0f, maxMana));
            magic.getSyncedData().doSync();
            PacketDistributor.sendToPlayer(player, new SyncManaPacket(magic));
        }

        private static void syncMana(ServerPlayer player) {
            float maxMana = BuiltInRegistries.ATTRIBUTE
                .getHolder(ResourceLocation.fromNamespaceAndPath("irons_spellbooks", "max_mana"))
                .map(attr -> (float) player.getAttributeValue(attr))
                .orElse(100.0f);
            MagicData magic = MagicData.getPlayerMagicData(player);
            if (magic.getMana() > maxMana) {
                magic.setMana(Math.max(0.0f, maxMana));
            }
            PacketDistributor.sendToPlayer(player, new SyncManaPacket(magic));
        }

        private static boolean hasMana(ServerPlayer player, float amount) {
            return MagicData.getPlayerMagicData(player).getMana() >= amount;
        }

        private static boolean consumeMana(ServerPlayer player, float amount) {
            MagicData magic = MagicData.getPlayerMagicData(player);
            if (magic.getMana() < amount) {
                return false;
            }
            magic.setMana(Math.max(0.0f, magic.getMana() - amount));
            PacketDistributor.sendToPlayer(player, new SyncManaPacket(magic));
            return true;
        }

        private static void drainAllMana(ServerPlayer player) {
            MagicData magic = MagicData.getPlayerMagicData(player);
            magic.setMana(0.0f);
            PacketDistributor.sendToPlayer(player, new SyncManaPacket(magic));
        }

        private static boolean reduceAllSpellCooldowns(ServerPlayer player, int ticks) {
            MagicData magic = MagicData.getPlayerMagicData(player);
            var cooldowns = magic.getPlayerCooldowns();
            if (!cooldowns.hasCooldownsActive()) {
                return false;
            }
            cooldowns.tick(ticks);
            cooldowns.syncToPlayer(player);
            return true;
        }

        private static void dealSchoolDamage(ServerPlayer attacker, LivingEntity target, ResourceLocation schoolId, float amount) {
            net.minecraft.world.damagesource.DamageSource src = null;
            if (schoolId != null) {
                SchoolType school = SchoolRegistry.getSchool(schoolId);
                if (school != null && school.getDamageType() != null) {
                    var holder = attacker.registryAccess()
                            .registryOrThrow(net.minecraft.core.registries.Registries.DAMAGE_TYPE)
                            .getHolder(school.getDamageType());
                    if (holder.isPresent()) {
                        src = new net.minecraft.world.damagesource.DamageSource(holder.get(), attacker);
                    }
                }
            }
            if (src == null) {
                src = attacker.damageSources().indirectMagic(attacker, attacker);
            }
            target.invulnerableTime = 0;
            target.hurt(src, amount);
        }

        private static void castEchoSpellFree(ServerPlayer player, ResourceLocation spellId, int spellLevel) {
            AbstractSpell spell = SpellRegistry.getSpell(spellId);
            if (spell == null || !spell.isEnabled()) {
                return;
            }
            int clampedLvl = Math.max(1, Math.min(spell.getMaxLevel(), spellLevel));
            MagicData tempMagic = new MagicData(player);
            if (spell.checkPreCastConditions(player.serverLevel(), clampedLvl, player, tempMagic)) {
                spell.onCast(player.serverLevel(), clampedLvl, player, CastSource.COMMAND, tempMagic);
            }
        }

        private static void spawnZapArc(net.minecraft.server.level.ServerLevel level, double sx, double sy, double sz, double ex, double ey, double ez) {
            try {
                var opt = new io.redspace.ironsspellbooks.particle.ZapParticleOption(new net.minecraft.world.phys.Vec3(ex, ey, ez));
                level.sendParticles(opt, sx, sy, sz, 1, 0.0, 0.0, 0.0, 0.0);
            } catch (Throwable ignored) {}
        }

        private static void spawnSparkParticle(net.minecraft.server.level.ServerLevel level, double x, double y, double z, float r, float g, float b) {
            try {
                var opt = new io.redspace.ironsspellbooks.particle.SparkParticleOptions(r, g, b);
                level.sendParticles(opt, x, y, z, 1, 0.12, 0.12, 0.12, 0.05);
            } catch (Throwable ignored) {}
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
                if (id == null || "none".equals(id.getPath()) || "creeper_revenge".equals(id.getPath()) || "root".equals(id.getPath())) {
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
            applySlotGroupSynergyBonuses(player, config);
        }

        private static ResourceLocation synergyModifierId(ResourceLocation schoolId) {
            return ResourceLocation.fromNamespaceAndPath(
                "swampwanderer",
                "magic_group_synergy_" + schoolId.getNamespace() + "_" + schoolId.getPath()
            );
        }

        private static void applySlotGroupSynergyBonuses(ServerPlayer player, ProgressionConfig config) {
            PlayerProgressionData data = player.getData(ProgressionAttachments.PLAYER_PROGRESSION);
            int unlockedSlots = data.getUnlockedSpellSlotCount(config);
            double bonusPerGroup = Math.max(0, config.getMagicGroupSynergyPercent()) / 100.0;

            Map<ResourceLocation, Integer> schoolGroupCounts = new HashMap<>();
            for (int g = 0; g < 4; g++) {
                int base = g * 3;
                if (base + 2 >= unlockedSlots) {
                    continue;
                }
                ResourceLocation groupSchoolId = null;
                boolean match = true;
                for (int k = 0; k < 3; k++) {
                    ResourceLocation spellId = data.getEquippedSpellInSlot(base + k);
                    if (spellId == null || !isSpellLearnedForPlayer(data, config, spellId)) {
                        match = false;
                        break;
                    }
                    AbstractSpell spell = SpellRegistry.getSpell(spellId);
                    SchoolType school = (spell != null && spell.isEnabled()) ? spell.getSchoolType() : null;
                    ResourceLocation sid = school != null ? school.getId() : null;
                    if (sid == null) {
                        match = false;
                        break;
                    }
                    if (groupSchoolId == null) {
                        groupSchoolId = sid;
                    } else if (!groupSchoolId.equals(sid)) {
                        match = false;
                        break;
                    }
                }
                if (match && groupSchoolId != null) {
                    schoolGroupCounts.merge(groupSchoolId, 1, Integer::sum);
                }
            }

            // Always remove previous synergy modifiers on every school first so bonuses never stack/leak
            for (SchoolType school : SchoolRegistry.REGISTRY) {
                if (school == null || school.getId() == null) {
                    continue;
                }
                ResourceLocation schoolId = school.getId();
                ResourceLocation attrId = ResourceLocation.fromNamespaceAndPath(
                    schoolId.getNamespace(), schoolId.getPath() + "_spell_power"
                );
                var attrHolder = BuiltInRegistries.ATTRIBUTE.getHolder(attrId);
                if (attrHolder.isEmpty()) {
                    continue;
                }
                AttributeInstance inst = player.getAttribute(attrHolder.get());
                if (inst == null) {
                    continue;
                }
                ResourceLocation modId = synergyModifierId(schoolId);
                inst.removeModifier(modId);
                int count = schoolGroupCounts.getOrDefault(schoolId, 0);
                if (count > 0 && bonusPerGroup > 0.0) {
                    inst.addTransientModifier(new AttributeModifier(
                        modId,
                        count * bonusPerGroup,
                        AttributeModifier.Operation.ADD_MULTIPLIED_BASE
                    ));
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

        private static String getActiveWeaponCastAbilityId(Player player) {
            if (!(player instanceof ServerPlayer sp)) {
                return null;
            }
            MagicData magic = MagicData.getPlayerMagicData(sp);
            if (magic == null || !magic.isCasting()) {
                return null;
            }
            String slot = magic.getCastingEquipmentSlot();
            if ("swampwanderer_weapon_root".equals(slot)) {
                return "twin_bog_iron_fangs:root";
            }
            if ("swampwanderer_hive_crook".equals(slot)) {
                String spellIdStr = magic.getCastingSpellId();
                ResourceLocation spellId = spellIdStr != null ? ResourceLocation.tryParse(spellIdStr) : null;
                return spellId != null ? "hive_crook:" + spellId.getPath() : "hive_crook:spell";
            }
            return null;
        }

        private static void castBuiltInSlot(ServerPlayer player, int slot) {
            if (!player.isAlive() || player.isSpectator()
                || com.swampwanderer.combat.BloodsandBastionCombat.isPlayerControlsLocked(player)) {
                return;
            }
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
            int allowedMax = ClassRules.getEffectiveMagicMaxLevel(data, spellId, spell.getMaxLevel());
            int rank = Math.max(1, Math.min(data.getMagicRank(spellId), allowedMax));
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

        private static boolean isRooted(LivingEntity entity) {
            Entity vehicle = entity.getVehicle();
            return vehicle instanceof io.redspace.ironsspellbooks.entity.spells.root.RootEntity;
        }

        private static void breakRoots(LivingEntity entity) {
            Entity vehicle = entity.getVehicle();
            if (vehicle instanceof io.redspace.ironsspellbooks.entity.spells.root.RootEntity root) {
                entity.stopRiding();
                root.discard();
            }
        }

        private static void castWeaponRootSpell(ServerPlayer player) {
            boolean holdingFangs = player.getMainHandItem().getItem() instanceof TwinBogIronFangsItem
                || player.getOffhandItem().getItem() instanceof TwinBogIronFangsOffhandItem;
            if (!holdingFangs) {
                return;
            }
            AbstractSpell rootSpell = SpellRegistry.getSpell(ROOT_SPELL_ID);
            if (rootSpell == null || !rootSpell.isEnabled()) {
                return;
            }
            int maxLvl = Math.max(1, rootSpell.getMaxLevel());
            ACTIVE_WEAPON_ROOT_CASTERS.add(player.getUUID());
            try {
                com.swampwanderer.combat.WeaponAbilitySystem.run(player, "twin_bog_iron_fangs:root", () -> {
                    boolean initiated = rootSpell.attemptInitiateCast(
                        player.getMainHandItem(),
                        maxLvl,
                        player.level(),
                        player,
                        CastSource.SPELLBOOK,
                        true,
                        "swampwanderer_weapon_root"
                    );
                    if (initiated) {
                        MagicData magic = MagicData.getPlayerMagicData(player);
                        if (magic.isCasting()) {
                            magic.initiateCast(rootSpell, maxLvl, 5, CastSource.SPELLBOOK, "swampwanderer_weapon_root");
                            PacketDistributor.sendToPlayer(
                                player,
                                new UpdateCastingStatePacket(rootSpell.getSpellId(), maxLvl, 5, CastSource.SPELLBOOK, "swampwanderer_weapon_root")
                            );
                        }
                    }
                });
            } finally {
                ACTIVE_WEAPON_ROOT_CASTERS.remove(player.getUUID());
            }
        }

        private static void handleStaffWheelAction(ServerPlayer player, byte action, int slot, String spellIdStr) {
            if (!player.isAlive() || player.isSpectator() || slot < 0 || slot >= STAFF_WHEEL_SLOTS) {
                return;
            }
            ItemStack staffStack = ItemStack.EMPTY;
            if (isGenericIronsStaff(player.getMainHandItem())) {
                staffStack = player.getMainHandItem();
            } else if (isGenericIronsStaff(player.getOffhandItem())) {
                staffStack = player.getOffhandItem();
            }
            if (staffStack.isEmpty()) {
                return;
            }
            List<ResourceLocation> bound = getStaffBoundSpells(staffStack);
            int sel = getStaffSelectedSlot(staffStack);
            PlayerProgressionData data = player.getData(ProgressionAttachments.PLAYER_PROGRESSION);
            ProgressionConfig config = ProgressionConfigManager.get();

            if (action == STAFF_ACTION_SELECT) {
                saveStaffData(staffStack, bound, slot);
                return;
            }
            if (action == STAFF_ACTION_CLEAR) {
                bound.set(slot, null);
                saveStaffData(staffStack, bound, sel);
                return;
            }
            if (action == STAFF_ACTION_BIND) {
                ResourceLocation spellId = ResourceLocation.tryParse(spellIdStr != null ? spellIdStr : "");
                if (spellId == null || !isSpellLearnedForPlayer(data, config, spellId)) {
                    return;
                }
                bound.set(slot, spellId);
                saveStaffData(staffStack, bound, slot);
                return;
            }
            if (action == STAFF_ACTION_CAST) {
                if (com.swampwanderer.combat.BloodsandBastionCombat.isPlayerControlsLocked(player)) {
                    return;
                }
                ResourceLocation spellId = bound.get(slot);
                if (spellId == null || !isSpellLearnedForPlayer(data, config, spellId)) {
                    return;
                }
                AbstractSpell spell = SpellRegistry.getSpell(spellId);
                if (spell == null || !spell.isEnabled()) {
                    return;
                }
                int maxLvl = Math.max(1, spell.getMaxLevel());
                int allowedMax = ClassRules.getEffectiveMagicMaxLevel(data, spellId, maxLvl);
                int spellLevel = Math.max(1, Math.min(Math.max(1, data.getMagicRank(spellId)), allowedMax));
                spell.attemptInitiateCast(
                    staffStack,
                    spellLevel,
                    player.level(),
                    player,
                    CastSource.SPELLBOOK,
                    true,
                    "swampwanderer_staff_wheel"
                );
            }
        }

        private static void castHiveCrookSpell(ServerPlayer player, int spellIndex) {
            if (!player.isAlive() || player.isSpectator()
                    || spellIndex < 0 || spellIndex >= HIVE_CROOK_SPELLS.size()) {
                return;
            }
            ItemStack staffStack = ItemStack.EMPTY;
            if (player.getMainHandItem().getItem() instanceof com.swampwanderer.item.HiveCrookItem) {
                staffStack = player.getMainHandItem();
            } else if (player.getOffhandItem().getItem() instanceof com.swampwanderer.item.HiveCrookItem) {
                staffStack = player.getOffhandItem();
            }
            if (staffStack.isEmpty()) {
                return;
            }
            ResourceLocation spellId = HIVE_CROOK_SPELLS.get(spellIndex);
            AbstractSpell spell = SpellRegistry.getSpell(spellId);
            if (spell == null || !spell.isEnabled()) {
                return;
            }
            int maxLvl = Math.max(1, spell.getMaxLevel());
            int spellLevel = Math.min(5, maxLvl);
            PlayerProgressionData data = player.getData(ProgressionAttachments.PLAYER_PROGRESSION);
            if (data != null) {
                int allowedMax = ClassRules.getEffectiveMagicMaxLevel(data, spellId, maxLvl);
                int playerRank = Math.min(data.getMagicRank(spellId), allowedMax);
                if (playerRank > spellLevel) {
                    spellLevel = playerRank;
                }
            }
            final ItemStack finalStaffStack = staffStack;
            final int finalSpellLevel = spellLevel;
            ACTIVE_HIVE_CROOK_CASTERS.add(player.getUUID());
            try {
                com.swampwanderer.combat.WeaponAbilitySystem.run(player, "hive_crook:" + spellId.getPath(), () ->
                    spell.attemptInitiateCast(
                        finalStaffStack,
                        finalSpellLevel,
                        player.level(),
                        player,
                        CastSource.SPELLBOOK,
                        true,
                        "swampwanderer_hive_crook"
                    )
                );
            } finally {
                ACTIVE_HIVE_CROOK_CASTERS.remove(player.getUUID());
            }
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
            int allowedMax = ClassRules.getEffectiveMagicMaxLevel(data, spellId, rule.maxLevel());
            int currentRank = Math.min(data.getMagicRank(spellId), allowedMax);
            if (currentRank <= 0 && (rule.mode() == SkillAvailability.ALWAYS_ACTIVE || rule.mode() == SkillAvailability.STARTER_LEARNED)) {
                currentRank = 1;
            }
            if (currentRank >= allowedMax) {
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
