/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.minecraft.tags.BlockTags
 *  net.minecraft.tags.TagKey
 *  net.minecraft.world.effect.MobEffectInstance
 *  net.minecraft.world.effect.MobEffects
 *  net.minecraft.world.entity.LivingEntity
 *  net.minecraft.world.entity.ai.attributes.AttributeInstance
 *  net.minecraft.world.entity.ai.attributes.AttributeModifier
 *  net.minecraft.world.entity.ai.attributes.AttributeModifier$Operation
 *  net.minecraft.world.entity.ai.attributes.Attributes
 *  net.minecraft.world.item.Item$Properties
 *  net.minecraft.world.item.ItemStack
 *  net.minecraft.world.item.Items
 *  net.minecraft.world.item.Rarity
 *  net.minecraft.world.item.SwordItem
 *  net.minecraft.world.item.Tier
 *  net.minecraft.world.item.crafting.Ingredient
 *  net.minecraft.world.level.ItemLike
 *  net.minecraft.world.level.block.Block
 *  software.bernie.geckolib.animatable.GeoAnimatable
 *  software.bernie.geckolib.animatable.GeoItem
 *  software.bernie.geckolib.animatable.instance.AnimatableInstanceCache
 *  software.bernie.geckolib.animation.AnimatableManager$ControllerRegistrar
 *  software.bernie.geckolib.util.GeckoLibUtil
 */
package com.swampwanderer.item;

import com.swampwanderer.item.TwinBogIronFangsItem;
import net.minecraft.core.component.DataComponents;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.component.Unbreakable;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import software.bernie.geckolib.animatable.GeoAnimatable;
import software.bernie.geckolib.animatable.GeoItem;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.util.GeckoLibUtil;

public class TwinBogIronFangsOffhandItem
extends SwordItem
implements GeoItem {
    private static final Tier BOG_IRON_OFFHAND_TIER = new Tier(){

        public int getUses() {
            return 1561;
        }

        public float getSpeed() {
            return 8.0f;
        }

        public float getAttackDamageBonus() {
            return 0.0f;
        }

        public TagKey<Block> getIncorrectBlocksForDrops() {
            return BlockTags.INCORRECT_FOR_NETHERITE_TOOL;
        }

        public int getEnchantmentValue() {
            return 15;
        }

        public Ingredient getRepairIngredient() {
            return Ingredient.of((ItemLike[])new ItemLike[]{Items.IRON_INGOT, Items.NETHERITE_SCRAP});
        }
    };
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache((GeoAnimatable)this);

    public TwinBogIronFangsOffhandItem() {
        super(BOG_IRON_OFFHAND_TIER, new Item.Properties().rarity(Rarity.EPIC).stacksTo(1)
            .component(DataComponents.UNBREAKABLE, new Unbreakable(true))
            .attributes(SwordItem.createAttributes((Tier)BOG_IRON_OFFHAND_TIER, (int)4, (float)-2.0f)));
    }

    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        if (!target.level().isClientSide) {
            AttributeInstance armorAttr = target.getAttribute(Attributes.ARMOR);
            if (armorAttr != null) {
                armorAttr.removeModifier(TwinBogIronFangsItem.ARMOR_SHRED_ID);
                armorAttr.addTransientModifier(new AttributeModifier(TwinBogIronFangsItem.ARMOR_SHRED_ID, -0.1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
                target.getPersistentData().putLong("swampwanderer_armor_shred_expiry", target.level().getGameTime() + 60L);
            }
            float armorBypassBonus = Math.max(0.5f, (float)target.getArmorValue() * 0.1f);
            if (attacker instanceof net.minecraft.world.entity.player.Player p) {
                com.swampwanderer.combat.WeaponAbilitySystem.dealDamage(
                    p, target, "twin_bog_iron_fangs:armor_bypass",
                    target.damageSources().indirectMagic(p, p), armorBypassBonus
                );
            } else {
                target.hurt(target.damageSources().indirectMagic(attacker, attacker), armorBypassBonus);
            }
            target.addEffect(new MobEffectInstance(MobEffects.POISON, 80, 0));
        }
        return super.hurtEnemy(stack, target, attacker);
    }

    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
    }

    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.cache;
    }
}

