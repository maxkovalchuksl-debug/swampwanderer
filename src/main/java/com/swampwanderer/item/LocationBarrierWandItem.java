package com.swampwanderer.item;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;

/**
 * Creative configuration wand required to open the Location Barrier color customization menu.
 */
public class LocationBarrierWandItem extends Item {
    public LocationBarrierWandItem() {
        super(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC));
    }

    @Override
    public void appendHoverText(
        ItemStack stack,
        TooltipContext context,
        List<Component> tooltipComponents,
        TooltipFlag tooltipFlag
    ) {
        tooltipComponents.add(
            Component.translatable("tooltip.swampwanderer.location_barrier_wand")
                .withStyle(ChatFormatting.GRAY)
        );
    }
}
