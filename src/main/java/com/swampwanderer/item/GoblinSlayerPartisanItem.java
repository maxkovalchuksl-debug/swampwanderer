package com.swampwanderer.item;

import com.swampwanderer.SwampWandererMod;
import com.swampwanderer.classes.ClassAllyHelper;
import com.swampwanderer.combat.BloodsandBastionCombat;
import com.swampwanderer.combat.CoopDownedSystem;
import com.swampwanderer.combat.WeaponAbilitySystem;
import com.swampwanderer.compat.IronsSpellbooksCompat;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.Unbreakable;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Goblin Slayer Partisan & Shield — paired Tank weapon dropped by the Goblin Slayer miniboss.
 * Shift+RMB activates «Bastion Call»: AoE shaft slam (Slowness II + Weakness I + knockback)
 * and grants tracked Absorption scaling with enemies hit.
 * Zero client imports — safe on dedicated server.
 */
@EventBusSubscriber(modid = SwampWandererMod.MODID, bus = EventBusSubscriber.Bus.GAME)
public class GoblinSlayerPartisanItem extends SwordItem {
    public static final String ABILITY_BASTION_CALL = "goblin_slayer_partisan:bastion_call";
    public static final String TAG_CALL_SHIELD_UNTIL = "swampwanderer_bastion_call_shield_until";
    public static final String TAG_CALL_SHIELD_AMT = "swampwanderer_bastion_call_shield_amt";

    private static final ResourceLocation RANGE_MOD_ID =
        ResourceLocation.fromNamespaceAndPath(SwampWandererMod.MODID, "goblin_slayer_partisan_range");
    private static final ResourceLocation ARMOR_MOD_ID =
        ResourceLocation.fromNamespaceAndPath(SwampWandererMod.MODID, "goblin_slayer_partisan_armor");
    private static final ResourceLocation KB_RES_MOD_ID =
        ResourceLocation.fromNamespaceAndPath(SwampWandererMod.MODID, "goblin_slayer_partisan_kb_res");

    private static final Tier IRONCLAD_TIER = new Tier() {
        @Override
        public int getUses() {
            return 1561;
        }

        @Override
        public float getSpeed() {
            return 7.0f;
        }

        @Override
        public float getAttackDamageBonus() {
            return 0.0f;
        }

        @Override
        public TagKey<Block> getIncorrectBlocksForDrops() {
            return BlockTags.INCORRECT_FOR_NETHERITE_TOOL;
        }

        @Override
        public int getEnchantmentValue() {
            return 14;
        }

        @Override
        public Ingredient getRepairIngredient() {
            return Ingredient.of(Items.IRON_INGOT);
        }
    };

    private ItemAttributeModifiers cachedModifiers;
    private int cachedConfigVersion = -1;

    public GoblinSlayerPartisanItem() {
        super(
            IRONCLAD_TIER,
            new Item.Properties()
                .rarity(Rarity.EPIC)
                .stacksTo(1)
                .component(DataComponents.UNBREAKABLE, new Unbreakable(true))
                .attributes(SwordItem.createAttributes(IRONCLAD_TIER, 11, -2.75f))
        );
    }

    private ItemAttributeModifiers getLiveModifiers() {
        int v = WeaponBalanceConfig.getVersion();
        if (this.cachedModifiers == null || this.cachedConfigVersion != v) {
            WeaponBalanceConfig wc = WeaponBalanceConfig.get();
            this.cachedModifiers = ItemAttributeModifiers.builder()
                .add(
                    Attributes.ATTACK_DAMAGE,
                    new AttributeModifier(Item.BASE_ATTACK_DAMAGE_ID, Math.max(0.0, wc.goblinSlayerPartisanDamage - 1.0), AttributeModifier.Operation.ADD_VALUE),
                    EquipmentSlotGroup.MAINHAND
                )
                .add(
                    Attributes.ATTACK_SPEED,
                    new AttributeModifier(Item.BASE_ATTACK_SPEED_ID, wc.goblinSlayerPartisanAttackSpeed - 4.0, AttributeModifier.Operation.ADD_VALUE),
                    EquipmentSlotGroup.MAINHAND
                )
                .add(
                    Attributes.ENTITY_INTERACTION_RANGE,
                    new AttributeModifier(RANGE_MOD_ID, wc.goblinSlayerPartisanRange, AttributeModifier.Operation.ADD_VALUE),
                    EquipmentSlotGroup.MAINHAND
                )
                .add(
                    Attributes.ARMOR,
                    new AttributeModifier(ARMOR_MOD_ID, wc.goblinSlayerPartisanArmor, AttributeModifier.Operation.ADD_VALUE),
                    EquipmentSlotGroup.MAINHAND
                )
                .add(
                    Attributes.KNOCKBACK_RESISTANCE,
                    new AttributeModifier(KB_RES_MOD_ID, wc.goblinSlayerPartisanKnockbackRes, AttributeModifier.Operation.ADD_VALUE),
                    EquipmentSlotGroup.MAINHAND
                )
                .build();
            this.cachedConfigVersion = v;
        }
        return this.cachedModifiers;
    }

    @Override
    public ItemAttributeModifiers getDefaultAttributeModifiers() {
        return getLiveModifiers();
    }

    @Override
    public ItemAttributeModifiers getDefaultAttributeModifiers(ItemStack stack) {
        return getLiveModifiers();
    }

    @Override
    public boolean supportsEnchantment(ItemStack stack, Holder<Enchantment> enchantment) {
        return super.supportsEnchantment(stack, enchantment)
            || enchantment.is(EnchantmentTags.IN_ENCHANTING_TABLE)
            || enchantment.is(Enchantments.SHARPNESS)
            || enchantment.is(Enchantments.SMITE)
            || enchantment.is(Enchantments.BANE_OF_ARTHROPODS)
            || enchantment.is(Enchantments.FIRE_ASPECT)
            || enchantment.is(Enchantments.LOOTING)
            || enchantment.is(Enchantments.SWEEPING_EDGE)
            || enchantment.is(Enchantments.KNOCKBACK)
            || enchantment.is(Enchantments.UNBREAKING)
            || enchantment.is(Enchantments.MENDING)
            || enchantment.is(Enchantments.VANISHING_CURSE);
    }

    @Override
    public boolean isBookEnchantable(ItemStack stack, ItemStack book) {
        return true;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        // Plain RMB passes so Epic Fight SPEAR_GUARD stays uninterrupted
        if (!player.isShiftKeyDown()) {
            return InteractionResultHolder.pass(stack);
        }
        if (level.isClientSide) {
            return InteractionResultHolder.sidedSuccess(stack, true);
        }
        if (!(player instanceof ServerPlayer sp)
            || !sp.isAlive()
            || sp.isSpectator()
            || CoopDownedSystem.isDowned(sp.getUUID())
            || BloodsandBastionCombat.isPlayerControlsLocked(sp)) {
            return InteractionResultHolder.pass(stack);
        }
        if (WeaponAbilitySystem.isOnCooldown(sp, ABILITY_BASTION_CALL)) {
            return InteractionResultHolder.pass(stack);
        }
        WeaponBalanceConfig wc = WeaponBalanceConfig.get();
        Boolean activated = WeaponAbilitySystem.call(sp, ABILITY_BASTION_CALL, () -> {
            if (!sp.getAbilities().instabuild && IronsSpellbooksCompat.isLoaded()) {
                if (!WeaponAbilitySystem.tryConsumeMana(sp, ABILITY_BASTION_CALL, (float) wc.goblinSlayerPartisanCallManaCost)) {
                    sp.displayClientMessage(
                        Component.translatable("message.swampwanderer.goblin_slayer_partisan.no_mana").withStyle(ChatFormatting.RED),
                        true
                    );
                    return false;
                }
            }
            WeaponAbilitySystem.startCooldown(sp, ABILITY_BASTION_CALL, wc.goblinSlayerPartisanCallCooldownTicks);
            sp.getCooldowns().addCooldown(this, wc.goblinSlayerPartisanCallCooldownTicks);

            double radius = wc.goblinSlayerPartisanCallRadius;
            AABB box = sp.getBoundingBox().inflate(radius, 2.0, radius);
            int debuffTicks = Math.max(20, wc.goblinSlayerPartisanCallDebuffTicks);
            int hits = 0;
            for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, box,
                    e -> e != sp && e.isAlive() && !ClassAllyHelper.isAlly(sp, e))) {
                if (target.distanceToSqr(sp) > radius * radius) {
                    continue;
                }
                target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, debuffTicks, 1, false, true, true));
                target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, debuffTicks, 0, false, true, true));
                Vec3 push = target.position().subtract(sp.position());
                Vec3 flat = new Vec3(push.x, 0.0, push.z);
                if (flat.lengthSqr() > 1.0e-4) {
                    flat = flat.normalize();
                    target.push(flat.x * 0.45, 0.18, flat.z * 0.45);
                    target.hurtMarked = true;
                }
                hits++;
            }

            // Track only the absorption granted by this ability so expiry never strips unrelated shields
            float prevTracked = sp.getPersistentData().getFloat(TAG_CALL_SHIELD_AMT);
            float baseAbs = Math.max(0.0f, sp.getAbsorptionAmount() - prevTracked);
            float shield = (float) Math.min(
                wc.goblinSlayerPartisanCallShieldMax,
                Math.max(wc.goblinSlayerPartisanCallShieldPerEnemy, hits * wc.goblinSlayerPartisanCallShieldPerEnemy)
            );
            sp.setAbsorptionAmount(baseAbs + shield);
            sp.getPersistentData().putFloat(TAG_CALL_SHIELD_AMT, shield);
            sp.getPersistentData().putLong(TAG_CALL_SHIELD_UNTIL, level.getGameTime() + wc.goblinSlayerPartisanCallShieldDurationTicks);

            if (level instanceof ServerLevel sl) {
                for (int i = 0; i < 20; i++) {
                    double ang = (Math.PI * 2.0 * i) / 20.0;
                    double px = sp.getX() + Math.cos(ang) * (radius * 0.72);
                    double pz = sp.getZ() + Math.sin(ang) * (radius * 0.72);
                    sl.sendParticles(ParticleTypes.CLOUD, px, sp.getY() + 0.15, pz, 1, 0.15, 0.05, 0.15, 0.02);
                    sl.sendParticles(ParticleTypes.CRIT, px, sp.getY() + 0.5, pz, 1, 0.1, 0.15, 0.1, 0.08);
                }
            }
            level.playSound(null, sp.getX(), sp.getY(), sp.getZ(),
                SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.55f, 0.9f);
            level.playSound(null, sp.getX(), sp.getY(), sp.getZ(),
                SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 0.9f, 0.75f);
            return true;
        });
        return Boolean.TRUE.equals(activated) ? InteractionResultHolder.success(stack) : InteractionResultHolder.fail(stack);
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer sp) || sp.level().isClientSide()) {
            return;
        }
        long until = sp.getPersistentData().getLong(TAG_CALL_SHIELD_UNTIL);
        if (until <= 0L) {
            return;
        }
        if (sp.level().getGameTime() > until) {
            float amt = sp.getPersistentData().getFloat(TAG_CALL_SHIELD_AMT);
            sp.getPersistentData().remove(TAG_CALL_SHIELD_UNTIL);
            sp.getPersistentData().remove(TAG_CALL_SHIELD_AMT);
            if (amt > 0.0f) {
                sp.setAbsorptionAmount(Math.max(0.0f, sp.getAbsorptionAmount() - amt));
            }
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.swampwanderer.goblin_slayer_partisan.paired").withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.translatable("tooltip.swampwanderer.goblin_slayer_partisan.bastion_call").withStyle(ChatFormatting.GOLD));
        tooltip.add(Component.translatable("tooltip.swampwanderer.goblin_slayer_partisan.bastion_shield").withStyle(ChatFormatting.GRAY));
    }
}
