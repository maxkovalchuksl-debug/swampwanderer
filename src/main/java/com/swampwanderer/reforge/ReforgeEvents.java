package com.swampwanderer.reforge;

import com.swampwanderer.SwampWandererMod;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Container;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AnvilUpdateEvent;
import net.neoforged.neoforge.event.ItemAttributeModifierEvent;
import net.neoforged.neoforge.event.ModifyDefaultComponentsEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.player.AnvilRepairEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

public final class ReforgeEvents {
    private ReforgeEvents() {}

    @EventBusSubscriber(modid = SwampWandererMod.MODID, bus = EventBusSubscriber.Bus.MOD)
    public static final class ModBus {
        @SubscribeEvent
        public static void onModifyDefaultComponents(ModifyDefaultComponentsEvent event) {
            for (Item item : BuiltInRegistries.ITEM) {
                ItemStack probe = new ItemStack(item);
                ResourceLocation id = BuiltInRegistries.ITEM.getKey(item);
                net.minecraft.world.item.Rarity rarityOverride = ReforgeHelper.getVanillaRarityOverride(id, item);
                boolean reforgeable = ReforgeHelper.isReforgeable(probe);
                if (rarityOverride != null || reforgeable) {
                    event.modify(item, builder -> {
                        if (rarityOverride != null) {
                            builder.set(DataComponents.RARITY, rarityOverride);
                        }
                        if (reforgeable) {
                            ItemRarity base = ReforgeHelper.getDefaultBaseRarity(probe);
                            builder.set(
                                SwampWandererMod.REFORGE_COMPONENT.get(),
                                ReforgeComponent.ofRarity(base)
                            );
                        }
                    });
                }
            }
        }
    }

    @EventBusSubscriber(modid = SwampWandererMod.MODID, bus = EventBusSubscriber.Bus.GAME)
    public static final class GameBus {
        @SubscribeEvent
        public static void onItemAttributeModifiers(ItemAttributeModifierEvent event) {
            ItemStack stack = event.getItemStack();
            ReforgeComponent comp = ReforgeHelper.getOrDefaultComponent(stack);
            if (comp == null || !comp.hasReforge()) {
                return;
            }
            ReforgeModifier.TargetCategory cat = ReforgeHelper.getCategory(stack);
            if (cat == null) {
                return;
            }

            EquipmentSlotGroup group = resolveSlotGroup(stack, cat);
            String slotTag = group.getSerializedName();
            ItemRarity eff = comp.effectiveRarity();
            float mult = eff.multiplier();

            // Variant B: ReforgeHP% and ReforgeArmor% multiply ONLY this armor piece's own HP_armor and Armor_base.
            double baseArmorOnItem = cat == ReforgeModifier.TargetCategory.ARMOR ? sumAddValue(event, Attributes.ARMOR) : 0.0;
            double baseHpOnItem = cat == ReforgeModifier.TargetCategory.ARMOR ? sumAddValue(event, Attributes.MAX_HEALTH) : 0.0;

            for (String id : comp.reforgeIds()) {
                ReforgeModifier mod = ReforgeModifier.byId(id);
                if (mod == null) continue;
                String prefix = id + "_" + slotTag;
                addAttr(event, Attributes.ATTACK_DAMAGE, "atk_pct_" + prefix, mod.attackDamagePct * mult, AttributeModifier.Operation.ADD_MULTIPLIED_BASE, group);
                addAttr(event, Attributes.ATTACK_DAMAGE, "atk_flat_" + prefix, mod.attackDamageFlat * mult, AttributeModifier.Operation.ADD_VALUE, group);
                addAttr(event, Attributes.ATTACK_SPEED, "atk_spd_" + prefix, mod.attackSpeedPct * mult, AttributeModifier.Operation.ADD_MULTIPLIED_BASE, group);
                addAttr(event, Attributes.MOVEMENT_SPEED, "spd_" + prefix, mod.moveSpeedPct * mult, AttributeModifier.Operation.ADD_MULTIPLIED_BASE, group);
                addAttr(event, Attributes.KNOCKBACK_RESISTANCE, "kb_" + prefix, mod.knockbackResist * mult, AttributeModifier.Operation.ADD_VALUE, group);
                if (cat == ReforgeModifier.TargetCategory.ARMOR) {
                    addAttr(event, Attributes.MAX_HEALTH, "hp_" + prefix, baseHpOnItem * mod.scaledMaxHpPct(eff), AttributeModifier.Operation.ADD_VALUE, group);
                    addAttr(event, Attributes.ARMOR, "armor_" + prefix, baseArmorOnItem * mod.scaledArmorPct(eff), AttributeModifier.Operation.ADD_VALUE, group);
                } else {
                    addAttr(event, Attributes.MAX_HEALTH, "hp_" + prefix, mod.scaledMaxHpPct(eff), AttributeModifier.Operation.ADD_MULTIPLIED_BASE, group);
                    addAttr(event, Attributes.ARMOR, "armor_" + prefix, mod.scaledArmorPct(eff), AttributeModifier.Operation.ADD_MULTIPLIED_BASE, group);
                }

                addOptionalAttr(event, ResourceLocation.fromNamespaceAndPath("irons_spellbooks", "spell_power"), "sp_" + prefix, mod.spellPowerPct * mult, AttributeModifier.Operation.ADD_MULTIPLIED_BASE, group);
                addOptionalAttr(event, ResourceLocation.fromNamespaceAndPath("irons_spellbooks", "max_mana"), "mana_" + prefix, mod.maxManaPct * mult, AttributeModifier.Operation.ADD_MULTIPLIED_BASE, group);
                addOptionalAttr(event, ResourceLocation.fromNamespaceAndPath("irons_spellbooks", "spell_resist"), "sres_" + prefix, mod.spellResistPct * mult, AttributeModifier.Operation.ADD_MULTIPLIED_BASE, group);
                addOptionalAttr(event, ResourceLocation.fromNamespaceAndPath("irons_spellbooks", "cast_time_reduction"), "cast_" + prefix, mod.castTimeReductionPct * mult, AttributeModifier.Operation.ADD_MULTIPLIED_BASE, group);
                addOptionalAttr(event, ResourceLocation.fromNamespaceAndPath("irons_spellbooks", "cooldown_reduction"), "cdr_" + prefix, mod.cooldownReductionPct * mult, AttributeModifier.Operation.ADD_MULTIPLIED_BASE, group);
            }
        }

        private static double sumAddValue(ItemAttributeModifierEvent event, Holder<Attribute> attr) {
            double total = 0.0;
            for (var entry : event.getModifiers()) {
                if (entry.attribute().equals(attr) && entry.modifier().operation() == AttributeModifier.Operation.ADD_VALUE) {
                    total += entry.modifier().amount();
                }
            }
            return total;
        }

        private static EquipmentSlotGroup resolveSlotGroup(ItemStack stack, ReforgeModifier.TargetCategory cat) {
            if (cat == ReforgeModifier.TargetCategory.ARMOR) {
                if (stack.getItem() instanceof ArmorItem armor) {
                    return EquipmentSlotGroup.bySlot(armor.getEquipmentSlot());
                }
                if (stack.getItem() instanceof ShieldItem) {
                    return EquipmentSlotGroup.HAND;
                }
                return EquipmentSlotGroup.HEAD;
            }
            return EquipmentSlotGroup.MAINHAND;
        }

        private static void addAttr(
            ItemAttributeModifierEvent event,
            Holder<Attribute> attr,
            String key,
            double amount,
            AttributeModifier.Operation op,
            EquipmentSlotGroup group
        ) {
            if (Math.abs(amount) < 1.0E-5) {
                return;
            }
            event.addModifier(
                attr,
                new AttributeModifier(ResourceLocation.fromNamespaceAndPath(SwampWandererMod.MODID, "reforge_" + key), amount, op),
                group
            );
        }

        private static void addOptionalAttr(
            ItemAttributeModifierEvent event,
            ResourceLocation attrId,
            String key,
            double amount,
            AttributeModifier.Operation op,
            EquipmentSlotGroup group
        ) {
            if (Math.abs(amount) < 1.0E-5) {
                return;
            }
            BuiltInRegistries.ATTRIBUTE.getHolder(attrId).ifPresent(holder ->
                event.addModifier(
                    holder,
                    new AttributeModifier(ResourceLocation.fromNamespaceAndPath(SwampWandererMod.MODID, "reforge_" + key), amount, op),
                    group
                )
            );
        }

        @SubscribeEvent
        public static void onAnvilUpdate(AnvilUpdateEvent event) {
            ItemStack left = event.getLeft();
            ItemStack right = event.getRight();

            // Completely remove Mending from Anvil
            if (hasMending(right)) {
                event.setCanceled(true);
                return;
            }

            ReforgeComponent leftComp = ReforgeHelper.getOrDefaultComponent(left);

            // Recombobulator in Vanilla Anvil
            if (leftComp != null && right.getItem() instanceof RecombobulatorItem) {
                if (leftComp.recombobulated() || leftComp.effectiveRarity() == ItemRarity.MYTHIC) {
                    event.setCanceled(true);
                    return;
                }
                ItemStack out = left.copy();
                ReforgeHelper.ensureAndUpdateComponent(out, leftComp.withRecombobulated());
                out.set(DataComponents.REPAIR_COST, 0);
                stripMending(out);
                event.setOutput(out);
                event.setCost(1);
                event.setMaterialCost(1);
                return;
            }

            // Rarity-based repair without cumulative anvil penalty
            if (leftComp != null && left.isDamaged() && !right.isEmpty()) {
                ItemRarity effRarity = leftComp.effectiveRarity();
                if (ReforgeHelper.matchesRepairMaterial(left, right, effRarity)) {
                    int maxDmg = left.getMaxDamage();
                    int step = Math.max(1, maxDmg / 4);
                    int dmg = left.getDamageValue();
                    int used = 0;
                    while (dmg > 0 && used < right.getCount()) {
                        dmg = Math.max(0, dmg - step);
                        used++;
                    }
                    if (used > 0) {
                        ItemStack out = left.copy();
                        out.setDamageValue(dmg);
                        out.set(DataComponents.REPAIR_COST, 0);
                        stripMending(out);
                        event.setOutput(out);
                        event.setCost(effRarity.repairXpLevels());
                        event.setMaterialCost(used);
                        return;
                    }
                }
            }
        }

        @SubscribeEvent
        public static void onAnvilRepair(AnvilRepairEvent event) {
            ItemStack out = event.getOutput();
            if (!out.isEmpty()) {
                out.set(DataComponents.REPAIR_COST, 0);
                stripMending(out);
            }
        }

        @SubscribeEvent
        public static void onEntityJoinLevel(EntityJoinLevelEvent event) {
            if (!event.getLevel().isClientSide() && event.getEntity() instanceof ItemEntity ie) {
                stripMending(ie.getItem());
            }
        }

        @SubscribeEvent
        public static void onItemCrafted(PlayerEvent.ItemCraftedEvent event) {
            ItemStack result = event.getCrafting();
            stripMending(result);
            if (!ReforgeHelper.isReforgeable(result)) {
                return;
            }
            Container inv = event.getInventory();
            for (int i = 0; i < inv.getContainerSize(); i++) {
                ItemStack ing = inv.getItem(i);
                if (ing.isEmpty()) continue;
                ReforgeComponent old = ing.get(SwampWandererMod.REFORGE_COMPONENT.get());
                if (old != null && (old.hasReforge() || old.recombobulated() || old.extraSlots() > 0)) {
                    ItemRarity natural = ReforgeHelper.getDefaultBaseRarity(result);
                    ItemRarity newBase = ItemRarity.max(old.baseRarity(), natural);
                    ReforgeHelper.ensureAndUpdateComponent(
                        result,
                        new ReforgeComponent(old.reforgeIds(), newBase, old.recombobulated(), old.extraSlots())
                    );
                    break;
                }
            }
        }

        public static boolean hasMending(ItemStack stack) {
            if (stack == null || stack.isEmpty()) return false;
            return containsMending(stack.get(DataComponents.ENCHANTMENTS))
                || containsMending(stack.get(DataComponents.STORED_ENCHANTMENTS));
        }

        private static boolean containsMending(ItemEnchantments ench) {
            if (ench == null || ench.isEmpty()) return false;
            for (Holder<Enchantment> h : ench.keySet()) {
                if (h.is(Enchantments.MENDING)) return true;
            }
            return false;
        }

        public static void stripMending(ItemStack stack) {
            if (stack == null || stack.isEmpty()) return;
            ItemEnchantments enchs = stack.get(DataComponents.ENCHANTMENTS);
            if (containsMending(enchs)) {
                ItemEnchantments.Mutable mut = new ItemEnchantments.Mutable(enchs);
                mut.removeIf(h -> h.is(Enchantments.MENDING));
                stack.set(DataComponents.ENCHANTMENTS, mut.toImmutable());
            }
            ItemEnchantments stored = stack.get(DataComponents.STORED_ENCHANTMENTS);
            if (containsMending(stored)) {
                ItemEnchantments.Mutable mut = new ItemEnchantments.Mutable(stored);
                mut.removeIf(h -> h.is(Enchantments.MENDING));
                stack.set(DataComponents.STORED_ENCHANTMENTS, mut.toImmutable());
            }
        }
    }

    @EventBusSubscriber(modid = SwampWandererMod.MODID, bus = EventBusSubscriber.Bus.GAME, value = Dist.CLIENT)
    public static final class ClientBus {
        @SubscribeEvent
        public static void onItemTooltip(ItemTooltipEvent event) {
            ItemStack stack = event.getItemStack();
            ReforgeComponent comp = ReforgeHelper.getOrDefaultComponent(stack);
            if (comp == null) {
                return;
            }
            ItemRarity eff = comp.effectiveRarity();
            var tip = event.getToolTip();
            int insertIdx = Math.min(1, tip.size());
            Component rarityLine = Component.literal("Рідкість: ").withStyle(ChatFormatting.GRAY)
                .append(eff.badgeComponent());
            if (comp.recombobulated()) {
                rarityLine = rarityLine.copy().append(Component.literal(" ✦ Рекомбульовано").withStyle(ChatFormatting.LIGHT_PURPLE));
            }
            tip.add(insertIdx++, rarityLine);
            tip.add(insertIdx++, Component.literal("Слоти перековки: ").withStyle(ChatFormatting.GRAY)
                .append(Component.literal(comp.reforgeIds().size() + " / " + comp.totalSlots()).withStyle(ChatFormatting.AQUA)));
            if (comp.hasReforge()) {
                for (String id : comp.reforgeIds()) {
                    ReforgeModifier mod = ReforgeModifier.byId(id);
                    if (mod != null) {
                        tip.add(insertIdx++, Component.literal("Перековка: ").withStyle(ChatFormatting.GRAY)
                            .append(Component.literal(mod.displayName).withStyle(style -> style.withColor(eff.color()))));
                        for (String line : mod.describeBonuses(eff)) {
                            tip.add(insertIdx++, Component.literal("  • " + line).withStyle(ChatFormatting.GREEN));
                        }
                    }
                }
            }
            if (stack.getItem() instanceof ArmorItem) {
                var player = event.getEntity();
                if (player != null) {
                    double physDr = com.swampwanderer.event.ArmorDefenseHandler.getPhysicalDamageReduction(player) * 100.0;
                    double magDr = com.swampwanderer.event.ArmorDefenseHandler.getMagicDamageReduction(player) * 100.0;
                    tip.add(Component.literal(String.format(
                        java.util.Locale.ROOT,
                        "Захист персонажа: -%.1f%% фіз. | -%.1f%% маг. урону",
                        physDr, magDr
                    )).withStyle(ChatFormatting.AQUA));
                }
            }
        }
    }
}
