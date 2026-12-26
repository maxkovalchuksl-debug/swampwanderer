package com.swampwanderer.reforge;

import com.swampwanderer.SwampWandererMod;
import com.swampwanderer.item.ForgottenCrownMaskItem;
import com.swampwanderer.item.HiveCrookItem;
import com.swampwanderer.item.TwinBogIronFangsItem;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterials;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MaceItem;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.TieredItem;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.TridentItem;

/**
 * Central helper for gear eligibility, default rarity assignment, component resolution,
 * and aggregate player bonuses with armor hard-caps.
 */
public final class ReforgeHelper {
    private ReforgeHelper() {}

    public static boolean isReforgeable(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        Item item = stack.getItem();
        if (item instanceof BowItem || item instanceof CrossbowItem) {
            return false;
        }
        return getCategory(stack) != null;
    }

    public static ReforgeModifier.TargetCategory getCategory(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return null;
        }
        Item item = stack.getItem();
        if (item instanceof BowItem || item instanceof CrossbowItem) {
            return null;
        }
        if (item instanceof ArmorItem || item instanceof ShieldItem || item instanceof ForgottenCrownMaskItem) {
            return ReforgeModifier.TargetCategory.ARMOR;
        }
        if (item instanceof SwordItem || item instanceof AxeItem || item instanceof TridentItem
            || item instanceof MaceItem || item instanceof TwinBogIronFangsItem
            || item instanceof HiveCrookItem) {
            return ReforgeModifier.TargetCategory.WEAPON_OR_TOMB;
        }
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(item);
        String ns = id.getNamespace();
        String path = id.getPath();
        if ("irons_spellbooks".equals(ns)) {
            if (path.contains("spell_book") || path.contains("staff") || path.contains("wand") || path.contains("rod")) {
                return ReforgeModifier.TargetCategory.WEAPON_OR_TOMB;
            }
            if (path.contains("helmet") || path.contains("chestplate") || path.contains("leggings") || path.contains("boots")) {
                return ReforgeModifier.TargetCategory.ARMOR;
            }
        }
        if (("epicfight".equals(ns) || "wom".equals(ns)) && !path.contains("bow") && !path.contains("crossbow")) {
            if (path.contains("helmet") || path.contains("chestplate") || path.contains("leggings") || path.contains("boots")) {
                return ReforgeModifier.TargetCategory.ARMOR;
            }
            if (stack.has(DataComponents.ATTRIBUTE_MODIFIERS) || item instanceof TieredItem) {
                return ReforgeModifier.TargetCategory.WEAPON_OR_TOMB;
            }
        }
        return null;
    }

    public static ItemRarity getDefaultBaseRarity(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return ItemRarity.COMMON;
        }
        Item item = stack.getItem();
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(item);
        if (item instanceof com.swampwanderer.item.ShadowAssassinArmorItem sa) {
            return sa.getTier() == 1 ? ItemRarity.RARE : ItemRarity.EPIC;
        }
        if (item instanceof com.swampwanderer.item.ClassGeoArmorItem ca) {
            return ca.getTier() == 1 ? ItemRarity.RARE : ItemRarity.EPIC;
        }
        if (item instanceof com.swampwanderer.item.ElementalMageArmorItem ea) {
            return ea.getTier() == 1 ? ItemRarity.RARE : ItemRarity.EPIC;
        }
        if (item instanceof com.swampwanderer.item.WayfarerWarriorArmorItem
            || item instanceof com.swampwanderer.item.ApprenticeMageArmorItem) {
            return ItemRarity.UNCOMMON;
        }
        if (item instanceof com.swampwanderer.item.BlightShroudArmorItem bs) {
            return bs.getTier() == 1 ? ItemRarity.EPIC : ItemRarity.LEGENDARY;
        }
        if (item instanceof com.swampwanderer.item.ElementalEndgameArmorItem ee) {
            return ee.getTier().isTier2() ? ItemRarity.LEGENDARY : ItemRarity.EPIC;
        }
        if (item instanceof com.swampwanderer.item.WarriorSubclassArmorItem ws) {
            return switch (ws.getWarriorSet().reforgeTier()) {
                case 1 -> ItemRarity.RARE;
                case 3 -> ItemRarity.LEGENDARY;
                default -> ItemRarity.EPIC;
            };
        }
        if (item instanceof com.swampwanderer.item.ShadowTantoItem) {
            return ItemRarity.EPIC;
        }
        if (item instanceof com.swampwanderer.item.GladiatorHatchetsItem) {
            return ItemRarity.EPIC;
        }
        if (item instanceof com.swampwanderer.item.GoblinSlayerPartisanItem) {
            return ItemRarity.EPIC;
        }
        if ("swampwanderer".equals(id.getNamespace())) {
            return ItemRarity.LEGENDARY;
        }
        ItemRarity modOverride = getModdedArmorRarityOverride(id, item);
        if (modOverride != null) {
            return modOverride;
        }
        if (item instanceof ArmorItem armor) {
            var mat = armor.getMaterial();
            if (mat.is(ArmorMaterials.NETHERITE)) return ItemRarity.EPIC;
            if (mat.is(ArmorMaterials.DIAMOND) || mat.is(ArmorMaterials.TURTLE)) return ItemRarity.RARE;
            if (mat.is(ArmorMaterials.IRON) || mat.is(ArmorMaterials.CHAIN)) return ItemRarity.UNCOMMON;
            return ItemRarity.COMMON;
        }
        if (item instanceof TieredItem tiered) {
            var tier = tiered.getTier();
            if (tier == Tiers.NETHERITE) return ItemRarity.EPIC;
            if (tier == Tiers.DIAMOND) return ItemRarity.RARE;
            if (tier == Tiers.IRON) return ItemRarity.UNCOMMON;
            return ItemRarity.COMMON;
        }
        if (item instanceof TridentItem || item instanceof MaceItem) {
            return ItemRarity.RARE;
        }
        if (item instanceof ShieldItem) {
            return ItemRarity.UNCOMMON;
        }
        String path = id.getPath();
        if (path.contains("netherite") || path.contains("netherite_")) return ItemRarity.EPIC;
        if (path.contains("diamond") || path.contains("dragonskin") || path.contains("eldritch")) return ItemRarity.RARE;
        if (path.contains("iron") || path.contains("gold") && "irons_spellbooks".equals(id.getNamespace())) return ItemRarity.UNCOMMON;
        return ItemRarity.COMMON;
    }

    public static net.minecraft.world.item.Rarity getVanillaRarityOverride(ResourceLocation id, Item item) {
        ItemRarity mapped = getModdedArmorRarityOverride(id, item);
        if (mapped == null) {
            return null;
        }
        return switch (mapped) {
            case COMMON -> net.minecraft.world.item.Rarity.COMMON;
            case UNCOMMON -> net.minecraft.world.item.Rarity.UNCOMMON;
            case RARE -> net.minecraft.world.item.Rarity.RARE;
            default -> net.minecraft.world.item.Rarity.EPIC;
        };
    }

    private static ItemRarity getModdedArmorRarityOverride(ResourceLocation id, Item item) {
        String ns = id.getNamespace();
        String path = id.getPath();
        if ("irons_spellbooks".equals(ns)) {
            if (path.startsWith("wandering_magician_")) {
                return ItemRarity.COMMON;
            }
            if (path.startsWith("wizard_") || path.startsWith("pumpkin_") || path.startsWith("scarecrow_")) {
                return ItemRarity.UNCOMMON;
            }
            if (path.startsWith("pyromancer_")
                || path.startsWith("cryomancer_")
                || path.startsWith("electromancer_")
                || path.startsWith("archevoker_")
                || path.startsWith("priest_")
                || path.startsWith("plagued_")
                || path.startsWith("cultist_")
                || path.startsWith("shadowwalker_")
                || "infernal_sorcerer_chestplate".equals(path)
                || "tarnished_helmet".equals(path)
                || "gold_crown".equals(path)) {
                return ItemRarity.RARE;
            }
            if (path.startsWith("netherite_mage_")
                || "paladin_chestplate".equals(path)
                || "speed_boots".equals(path)) {
                return ItemRarity.EPIC;
            }
        } else if ("epicfight".equals(ns) && item instanceof ArmorItem) {
            if (path.startsWith("stray_")) {
                return ItemRarity.UNCOMMON;
            }
            if (path.contains("netherite")) {
                return ItemRarity.EPIC;
            }
            return ItemRarity.RARE;
        } else if ("wom".equals(ns) && item instanceof ArmorItem) {
            if (path.contains("netherite") || path.contains("unholy")) {
                return ItemRarity.EPIC;
            }
            if (path.contains("diamond") || path.contains("cursed")) {
                return ItemRarity.RARE;
            }
            return ItemRarity.UNCOMMON;
        }
        return null;
    }

    public static ReforgeComponent getOrDefaultComponent(ItemStack stack) {
        if (!isReforgeable(stack)) {
            return null;
        }
        ItemRarity naturalBase = getDefaultBaseRarity(stack);
        ReforgeComponent comp = stack.get(SwampWandererMod.REFORGE_COMPONENT.get());
        if (comp == null) {
            return ReforgeComponent.ofRarity(naturalBase);
        }
        if (comp.baseRarity().index() < naturalBase.index()) {
            return comp.withBaseRarity(naturalBase);
        }
        return comp;
    }

    public static void ensureAndUpdateComponent(ItemStack stack, ReforgeComponent comp) {
        if (comp != null) {
            stack.set(SwampWandererMod.REFORGE_COMPONENT.get(), comp);
        }
    }

    public static boolean matchesBaseMaterialForReforge(ItemStack mat, ItemRarity rarity) {
        if (mat == null || mat.isEmpty()) {
            return false;
        }
        return switch (rarity) {
            case COMMON, UNCOMMON -> mat.is(Items.IRON_INGOT) || mat.is(Items.GOLD_INGOT) || mat.is(Items.COPPER_INGOT);
            case RARE -> mat.is(Items.DIAMOND);
            case EPIC -> mat.is(Items.NETHERITE_INGOT) || mat.is(Items.DIAMOND);
            case LEGENDARY, MYTHIC -> mat.is(SwampWandererMod.SOUL_XP_SHARD.get()) || mat.is(Items.NETHERITE_INGOT);
        };
    }

    public static String requiredMaterialLabel(ItemRarity rarity) {
        return switch (rarity) {
            case COMMON, UNCOMMON -> "Злитки (залізо/золото/мідь)";
            case RARE -> "Діамант";
            case EPIC -> "Незерит / Діамант";
            case LEGENDARY, MYTHIC -> "Осколок душі / Незерит";
        };
    }

    public static boolean matchesRepairMaterial(ItemStack gear, ItemStack mat, ItemRarity rarity) {
        if (mat == null || mat.isEmpty()) {
            return false;
        }
        return switch (rarity) {
            case COMMON -> gear.getItem().isValidRepairItem(gear, mat) || mat.is(Items.IRON_INGOT) || mat.is(Items.LEATHER) || mat.is(Items.GOLD_INGOT);
            case UNCOMMON -> gear.getItem().isValidRepairItem(gear, mat) || mat.is(Items.IRON_INGOT);
            case RARE -> gear.getItem().isValidRepairItem(gear, mat) || mat.is(Items.DIAMOND);
            case EPIC -> gear.getItem().isValidRepairItem(gear, mat) || mat.is(Items.NETHERITE_INGOT) || mat.is(Items.DIAMOND);
            case LEGENDARY, MYTHIC -> mat.is(SwampWandererMod.SOUL_XP_SHARD.get()) || mat.is(Items.NETHERITE_INGOT);
        };
    }

    public record EquippedReforgeBonuses(
        double critChancePct,
        double debuffDamagePct,
        double lifestealRatio,
        double healPowerPct,
        double cappedMaxHpPct,
        double cappedArmorPct,
        boolean hasDeepWounds,
        boolean hasBloodthirsty,
        boolean hasCataclysmic,
        boolean hasVenomous,
        int bastionPieces,
        boolean hasBlessedSet,
        double dodgeStaminaDiscount,
        double backstabDamageBonus,
        double manaCostPenalty
    ) {}

    private static final EquipmentSlot[] ARMOR_SLOTS = {
        EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
    };
    private record CachedReforge(
        long gameTime,
        ItemStack main,
        ItemStack head,
        ItemStack chest,
        ItemStack legs,
        ItemStack feet,
        EquippedReforgeBonuses bonuses
    ) {}
    private static final java.util.Map<java.util.UUID, CachedReforge> REFORGE_CACHE = new java.util.concurrent.ConcurrentHashMap<>();

    public static void clearReforgeCache(java.util.UUID entityId) {
        if (entityId != null) {
            REFORGE_CACHE.remove(entityId);
        }
    }

    public static EquippedReforgeBonuses collectEquippedBonuses(LivingEntity entity) {
        long now = entity.level().getGameTime();
        ItemStack main = entity.getMainHandItem();
        ItemStack head = entity.getItemBySlot(EquipmentSlot.HEAD);
        ItemStack chest = entity.getItemBySlot(EquipmentSlot.CHEST);
        ItemStack legs = entity.getItemBySlot(EquipmentSlot.LEGS);
        ItemStack feet = entity.getItemBySlot(EquipmentSlot.FEET);
        CachedReforge cached = REFORGE_CACHE.get(entity.getUUID());
        if (cached != null
                && cached.gameTime == now
                && cached.main == main
                && cached.head == head
                && cached.chest == chest
                && cached.legs == legs
                && cached.feet == feet) {
            return cached.bonuses;
        }

        double crit = 0.0;
        double debuffDmg = 0.0;
        double lifesteal = 0.0;
        double healPow = 0.0;
        double armorHp = 0.0;
        double armorDef = 0.0;
        boolean deepWounds = false;
        boolean bloodthirsty = false;
        boolean cataclysmic = false;
        boolean venomous = false;
        int shadowedCount = 0;
        int shadowedAdvCount = 0;
        int bastionPieces = 0;
        int blessedPieces = 0;

        ReforgeComponent mainComp = getOrDefaultComponent(main);
        if (mainComp != null && mainComp.hasReforge()) {
            float mult = mainComp.effectiveRarity().multiplier();
            for (String id : mainComp.reforgeIds()) {
                ReforgeModifier mod = ReforgeModifier.byId(id);
                if (mod != null) {
                    crit += mod.critChancePct * mult;
                    debuffDmg += mod.debuffDamagePct * mult;
                    lifesteal += mod.lifestealRatio * mult;
                    if (mod.deepWounds) deepWounds = true;
                    if ("bloodthirsty".equals(mod.id)) bloodthirsty = true;
                    if ("cataclysmic".equals(mod.id)) cataclysmic = true;
                    if ("venomous".equals(mod.id)) venomous = true;
                }
            }
        }

        for (EquipmentSlot slot : ARMOR_SLOTS) {
            ItemStack armor = entity.getItemBySlot(slot);
            ReforgeComponent comp = getOrDefaultComponent(armor);
            if (comp != null && comp.hasReforge()) {
                ItemRarity eff = comp.effectiveRarity();
                float mult = eff.multiplier();
                boolean hasShadowed = false;
                boolean hasShadowedAdv = false;
                boolean hasBastion = false;
                boolean hasBlessed = false;
                for (String id : comp.reforgeIds()) {
                    ReforgeModifier mod = ReforgeModifier.byId(id);
                    if (mod != null) {
                        crit += mod.critChancePct * mult;
                        healPow += mod.healPowerPct * mult;
                        armorHp += mod.scaledMaxHpPct(eff);
                        armorDef += mod.scaledArmorPct(eff);
                        if ("shadowed".equals(mod.id)) hasShadowed = true;
                        else if ("shadowed_advanced".equals(mod.id)) hasShadowedAdv = true;
                        else if ("bastion".equals(mod.id)) hasBastion = true;
                        else if ("blessed".equals(mod.id)) hasBlessed = true;
                    }
                }
                if (hasShadowedAdv) shadowedAdvCount++;
                else if (hasShadowed) shadowedCount++;
                if (hasBastion) bastionPieces++;
                if (hasBlessed) blessedPieces++;
            }
        }

        double dodgeDiscount = 0.0;
        double backstabBonus = 0.0;
        double manaPenalty = 0.0;
        if (shadowedAdvCount >= 4) {
            dodgeDiscount = 0.225;
            backstabBonus = 0.18;
            manaPenalty += 0.15;
        } else if (shadowedCount + shadowedAdvCount >= 4) {
            dodgeDiscount = 0.15;
            backstabBonus = 0.12;
            manaPenalty += 0.15;
        }
        if (cataclysmic) {
            manaPenalty += 0.10;
        }

        EquippedReforgeBonuses result = new EquippedReforgeBonuses(
            crit,
            debuffDmg,
            lifesteal,
            healPow,
            Math.min(ReforgeModifier.ARMOR_HP_CAP_TOTAL, armorHp),
            Math.min(ReforgeModifier.ARMOR_ARMOR_CAP_TOTAL, armorDef),
            deepWounds,
            bloodthirsty,
            cataclysmic,
            venomous,
            bastionPieces,
            blessedPieces >= 4,
            dodgeDiscount,
            backstabBonus,
            manaPenalty
        );
        if (REFORGE_CACHE.size() > 512) {
            REFORGE_CACHE.clear();
        }
        REFORGE_CACHE.put(entity.getUUID(), new CachedReforge(now, main, head, chest, legs, feet, result));
        return result;
    }
}
