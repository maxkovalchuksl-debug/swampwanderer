package com.swampwanderer.event;

import com.swampwanderer.SwampWandererMod;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.ItemAttributeModifierEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

import java.util.HashMap;
import java.util.Map;

/**
 * SwampWanderer RPG Hyperbolic Armor & EHP system (K = 20, hard cap 90% DR):
 *  - Rebalances all vanilla armor sets and all Iron's Spellbooks armor sets/items.
 *  - Uses targeted removeAllModifiersFor(ARMOR / ARMOR_TOUGHNESS) so native ISS stats stay intact.
 *  - Supports upgrade_tier (1..3) scaling on tiered sets.
 *  - Disables vanilla armor & EPF reductions; applies hyperbolic DR separately for Physical & Magic/Fire/Poison.
 */
@EventBusSubscriber(modid = SwampWandererMod.MODID, bus = EventBusSubscriber.Bus.GAME)
public final class ArmorDefenseHandler {
    private static final double K_PLAYER = 20.0;
    private static final double K_MOB = 50.0;
    private static final double MAX_DR = 0.90;

    private record ArmorPieceStats(double armor, double toughness, double magicResist, double hpArmor, boolean tiered, EquipmentSlotGroup slot) {}

    private static final Map<ResourceLocation, ArmorPieceStats> ITEM_REBALANCE = buildRebalanceMap();

    private static Map<ResourceLocation, ArmorPieceStats> buildRebalanceMap() {
        Map<ResourceLocation, ArmorPieceStats> map = new HashMap<>();

        // --- Vanilla sets (0 tiers) ---
        addSet(map, "minecraft", "leather", new double[]{1, 1, 1, 0}, 0.0, 0.5, 0.5, false);
        addSet(map, "minecraft", "golden", new double[]{1, 2, 1, 1}, 0.0, 2.0, 1.0, false);
        addSet(map, "minecraft", "chainmail", new double[]{1, 3, 2, 1}, 0.0, 0.75, 1.0, false);
        addSet(map, "minecraft", "iron", new double[]{2, 4, 3, 1}, 0.0, 0.5, 1.5, false);
        addSet(map, "minecraft", "diamond", new double[]{2, 5, 4, 3}, 1.0, 1.0, 2.5, false);
        addSet(map, "minecraft", "netherite", new double[]{3, 6, 5, 4}, 2.0, 1.5, 3.5, false);

        // --- Iron's Spellbooks sets ---
        addSet(map, "irons_spellbooks", "wandering_magician", new double[]{1, 1, 1, 0}, 0.0, 1.0, 0.0, false);
        addSet(map, "irons_spellbooks", "wizard", new double[]{1, 2, 1, 1}, 0.0, 1.5, 0.0, false);
        putPiece(map, "irons_spellbooks:wizard_hat", 1.0, 0.0, 1.5, 0.0, false, EquipmentSlotGroup.HEAD);
        putPiece(map, "irons_spellbooks:wizard_helmet_hat", 1.0, 0.0, 1.5, 0.0, false, EquipmentSlotGroup.HEAD);

        // Scarecrow (pumpkin_*)
        addSet(map, "irons_spellbooks", "pumpkin", new double[]{2, 3, 2, 1}, 0.0, 2.0, 1.5, true);

        // Elemental Mage robes (Pyro / Cryo / Electro / Archevoker)
        addSet(map, "irons_spellbooks", "pyromancer", new double[]{2, 4, 4, 2}, 0.0, 3.5, 4.0, true);
        addSet(map, "irons_spellbooks", "cryomancer", new double[]{2, 4, 4, 2}, 0.0, 3.5, 4.0, true);
        addSet(map, "irons_spellbooks", "electromancer", new double[]{2, 4, 4, 2}, 0.0, 3.5, 4.0, true);
        addSet(map, "irons_spellbooks", "archevoker", new double[]{2, 4, 4, 2}, 0.0, 3.5, 4.0, true);

        // Priest (Healer)
        addSet(map, "irons_spellbooks", "priest", new double[]{2, 4, 4, 2}, 0.0, 4.0, 4.0, true);

        // Plagued (Alchemist)
        addSet(map, "irons_spellbooks", "plagued", new double[]{3, 6, 5, 4}, 1.0, 3.0, 3.5, true);

        // Cultist (Berserk / Battle Mage)
        addSet(map, "irons_spellbooks", "cultist", new double[]{3, 7, 6, 4}, 1.0, 2.5, 4.0, true);

        // Shadow-Walker (Assassin)
        addSet(map, "irons_spellbooks", "shadowwalker", new double[]{3, 7, 6, 4}, 1.0, 2.5, 3.5, true);

        // Netherite Battlemage
        addSet(map, "irons_spellbooks", "netherite_mage", new double[]{4, 7, 6, 5}, 1.5, 3.5, 5.0, true);

        // Individual slot items
        putPiece(map, "irons_spellbooks:infernal_sorcerer_chestplate", 4.5, 2.0, 4.0, 4.0, false, EquipmentSlotGroup.CHEST);
        putPiece(map, "irons_spellbooks:paladin_chestplate", 14.0, 4.0, 4.0, 6.0, false, EquipmentSlotGroup.CHEST);
        putPiece(map, "irons_spellbooks:speed_boots", 4.0, 0.0, 2.0, 2.0, false, EquipmentSlotGroup.FEET);
        putPiece(map, "irons_spellbooks:gold_crown", 0.0, 0.0, 6.0, 4.0, false, EquipmentSlotGroup.HEAD);
        putPiece(map, "irons_spellbooks:tarnished_helmet", 0.0, 0.0, 6.0, 4.0, false, EquipmentSlotGroup.HEAD);

        return Map.copyOf(map);
    }

    private static void addSet(
        Map<ResourceLocation, ArmorPieceStats> map,
        String ns, String prefix,
        double[] armor, double toughnessPerPiece, double mrPerPiece, double hpPerPiece, boolean tiered
    ) {
        String[] suffixes = {"helmet", "chestplate", "leggings", "boots"};
        EquipmentSlotGroup[] slots = {EquipmentSlotGroup.HEAD, EquipmentSlotGroup.CHEST, EquipmentSlotGroup.LEGS, EquipmentSlotGroup.FEET};
        for (int i = 0; i < 4; i++) {
            putPiece(map, ns + ":" + prefix + "_" + suffixes[i], armor[i], toughnessPerPiece, mrPerPiece, hpPerPiece, tiered, slots[i]);
        }
    }

    private static void putPiece(
        Map<ResourceLocation, ArmorPieceStats> map,
        String id, double armor, double toughness, double mr, double hp, boolean tiered, EquipmentSlotGroup slot
    ) {
        map.put(ResourceLocation.parse(id), new ArmorPieceStats(armor, toughness, mr, hp, tiered, slot));
    }

    private ArmorDefenseHandler() {}

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onItemAttributeModifiers(ItemAttributeModifierEvent event) {
        ItemStack stack = event.getItemStack();
        ResourceLocation itemId = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if ("minecraft".equals(itemId.getNamespace()) && "turtle_helmet".equals(itemId.getPath())) {
            event.addModifier(
                Attributes.MAX_HEALTH,
                new AttributeModifier(
                    ResourceLocation.fromNamespaceAndPath(SwampWandererMod.MODID, "rebalance_hp_turtle_helmet"),
                    2.0,
                    AttributeModifier.Operation.ADD_VALUE
                ),
                EquipmentSlotGroup.HEAD
            );
            return;
        }
        ArmorPieceStats stats = ITEM_REBALANCE.get(itemId);
        if (stats == null) {
            return;
        }

        // Targeted removal only: never wipe native mod bonuses (mana, spell power, speed, etc.)
        event.removeAllModifiersFor(Attributes.ARMOR);
        event.removeAllModifiersFor(Attributes.ARMOR_TOUGHNESS);

        double tierMult = 1.0;
        if (stats.tiered()) {
            int tier = Math.max(1, Math.min(3, stack.getOrDefault(SwampWandererMod.UPGRADE_TIER.get(), 3)));
            tierMult = tier == 1 ? 0.60 : (tier == 2 ? 0.80 : 1.0);
        }

        String slotName = stats.slot().getSerializedName();
        double armorVal = stats.armor() * tierMult;
        double hpVal = stats.hpArmor() * tierMult;

        if (armorVal > 0.0) {
            event.addModifier(
                Attributes.ARMOR,
                new AttributeModifier(
                    ResourceLocation.fromNamespaceAndPath(SwampWandererMod.MODID, "rebalance_armor_" + slotName),
                    armorVal,
                    AttributeModifier.Operation.ADD_VALUE
                ),
                stats.slot()
            );
        }
        if (stats.toughness() > 0.0) {
            event.addModifier(
                Attributes.ARMOR_TOUGHNESS,
                new AttributeModifier(
                    ResourceLocation.fromNamespaceAndPath(SwampWandererMod.MODID, "rebalance_toughness_" + slotName),
                    stats.toughness(),
                    AttributeModifier.Operation.ADD_VALUE
                ),
                stats.slot()
            );
        }
        if (stats.magicResist() > 0.0) {
            event.addModifier(
                SwampWandererMod.MAGIC_RESIST,
                new AttributeModifier(
                    ResourceLocation.fromNamespaceAndPath(SwampWandererMod.MODID, "rebalance_magic_resist_" + slotName),
                    stats.magicResist(),
                    AttributeModifier.Operation.ADD_VALUE
                ),
                stats.slot()
            );
        }
        if (hpVal > 0.0) {
            event.addModifier(
                Attributes.MAX_HEALTH,
                new AttributeModifier(
                    ResourceLocation.fromNamespaceAndPath(SwampWandererMod.MODID, "rebalance_hp_" + slotName),
                    hpVal,
                    AttributeModifier.Operation.ADD_VALUE
                ),
                stats.slot()
            );
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onLivingIncomingDamage(LivingIncomingDamageEvent event) {
        if (event.getSource().is(DamageTypeTags.BYPASSES_ARMOR)) {
            return;
        }
        event.addReductionModifier(DamageContainer.Reduction.ARMOR, (container, reduction) -> 0.0f);
        event.addReductionModifier(DamageContainer.Reduction.ENCHANTMENTS, (container, reduction) -> 0.0f);
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onLivingDamagePre(LivingDamageEvent.Pre event) {
        float damage = event.getNewDamage();
        if (damage <= 0.0f) {
            return;
        }
        DamageSource source = event.getSource();
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)
            || source.is(DamageTypeTags.IS_FALL)
            || source.is(DamageTypeTags.IS_DROWNING)
            || isNonCombatEnvironmental(source)) {
            return;
        }

        LivingEntity target = event.getEntity();
        double dr;
        if (isMagicSource(source)) {
            double mr = Math.max(0.0, getAttr(target, SwampWandererMod.MAGIC_RESIST));
            if (source.is(DamageTypeTags.IS_FIRE)) {
                mr += Math.max(0.0, getAttr(target, SwampWandererMod.FIRE_RESIST));
            }
            dr = hyperbolicDr(mr, target);
        } else if (!source.is(DamageTypeTags.BYPASSES_ARMOR)) {
            dr = hyperbolicDr(computePhysicalArmorEff(
                target,
                source.is(DamageTypeTags.IS_PROJECTILE),
                source.is(DamageTypeTags.IS_EXPLOSION)
            ), target);
        } else {
            return;
        }

        if (dr > 0.0) {
            event.setNewDamage((float) (damage * (1.0 - dr)));
        }
    }

    public static double getPhysicalDamageReduction(LivingEntity target) {
        if (target == null) {
            return 0.0;
        }
        return hyperbolicDr(computePhysicalArmorEff(target, false, false), target);
    }

    public static double getMagicDamageReduction(LivingEntity target) {
        if (target == null) {
            return 0.0;
        }
        return hyperbolicDr(Math.max(0.0, getAttr(target, SwampWandererMod.MAGIC_RESIST)), target);
    }

    private static double computePhysicalArmorEff(LivingEntity target, boolean isProjectile, boolean isExplosion) {
        AttributeInstance armorInst = target.getAttribute(Attributes.ARMOR);
        // ADD_VALUE already includes Armor_base * (1 + ReforgeArmor%) + 0.5 * Lvl_prot
        double armorBaseAndEnchant = getBasePlusAddValue(armorInst);
        // ADD_MULTIPLIED_BASE = BuffArmor%, ADD_MULTIPLIED_TOTAL = (1 - Shred%)
        double buffAndShredScale = getMultiplier(armorInst);
        double toughness = Math.max(0.0, target.getAttributeValue(Attributes.ARMOR_TOUGHNESS));

        double extraArmor = 0.0;
        if (isProjectile) {
            extraArmor += Math.max(0.0, getAttr(target, SwampWandererMod.PROJECTILE_ARMOR));
        }
        if (isExplosion) {
            extraArmor += Math.max(0.0, getAttr(target, SwampWandererMod.BLAST_ARMOR));
        }
        return Math.max(0.0, (armorBaseAndEnchant + 0.5 * toughness + extraArmor) * buffAndShredScale);
    }

    private static double hyperbolicDr(double effectiveStat, LivingEntity target) {
        if (effectiveStat <= 0.0) {
            return 0.0;
        }
        double k = (target instanceof Player) ? K_PLAYER : K_MOB;
        return Math.min(MAX_DR, effectiveStat / (effectiveStat + k));
    }

    private static boolean isMagicSource(DamageSource source) {
        if (source.is(DamageTypeTags.IS_FIRE) || source.is(DamageTypeTags.WITCH_RESISTANT_TO)) {
            return true;
        }
        String id = source.getMsgId().toLowerCase();
        return id.contains("magic")
            || id.contains("spell")
            || id.contains("poison")
            || id.contains("wither")
            || id.contains("irons_spellbooks");
    }

    private static boolean isNonCombatEnvironmental(DamageSource source) {
        String id = source.getMsgId();
        return "starve".equals(id)
            || "inWall".equals(id)
            || "cramming".equals(id)
            || "dryOut".equals(id)
            || "freeze".equals(id);
    }

    private static double getAttr(LivingEntity entity, Holder<Attribute> attr) {
        AttributeInstance inst = entity.getAttribute(attr);
        return inst != null ? inst.getValue() : 0.0;
    }

    private static double getBasePlusAddValue(AttributeInstance inst) {
        if (inst == null) {
            return 0.0;
        }
        double val = inst.getBaseValue();
        for (AttributeModifier mod : inst.getModifiers()) {
            if (mod.operation() == AttributeModifier.Operation.ADD_VALUE) {
                val += mod.amount();
            }
        }
        return val;
    }

    private static double getMultiplier(AttributeInstance inst) {
        if (inst == null) {
            return 1.0;
        }
        double addBase = 1.0;
        double multTotal = 1.0;
        for (AttributeModifier mod : inst.getModifiers()) {
            if (mod.operation() == AttributeModifier.Operation.ADD_MULTIPLIED_BASE) {
                addBase += mod.amount();
            } else if (mod.operation() == AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL) {
                multTotal *= (1.0 + mod.amount());
            }
        }
        return Math.max(0.0, addBase * multTotal);
    }
}
