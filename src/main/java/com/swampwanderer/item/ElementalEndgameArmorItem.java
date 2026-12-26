package com.swampwanderer.item;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.swampwanderer.SwampWandererMod;
import io.redspace.ironsspellbooks.entity.armor.GenericCustomArmorRenderer;
import net.minecraft.ChatFormatting;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoItem;
import software.bernie.geckolib.animatable.client.GeoRenderProvider;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoRenderer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.Comparator;
import java.util.List;
import java.util.function.Consumer;

/**
 * Unified endgame Elemental Mage armor progression (Late Tier I & Tier II):
 * - Electromancer: Stormweaver (T1), High-Voltage Paragon (T2)
 * - Pyromancer:    Cinderweaver (T1), Infernal Paragon (T2)
 * - Cryomancer:    Frostweaver (T1), Glacial Paragon (T2)
 */
public class ElementalEndgameArmorItem extends ArmorItem implements GeoItem {
    private static final ResourceLocation ISS_FIRE_POWER =
        ResourceLocation.fromNamespaceAndPath("irons_spellbooks", "fire_spell_power");
    private static final ResourceLocation ISS_LIGHTNING_POWER =
        ResourceLocation.fromNamespaceAndPath("irons_spellbooks", "lightning_spell_power");
    private static final ResourceLocation ISS_ICE_POWER =
        ResourceLocation.fromNamespaceAndPath("irons_spellbooks", "ice_spell_power");
    private static final ResourceLocation ISS_HOLY_POWER =
        ResourceLocation.fromNamespaceAndPath("irons_spellbooks", "holy_spell_power");
    private static final ResourceLocation ISS_MAX_MANA =
        ResourceLocation.fromNamespaceAndPath("irons_spellbooks", "max_mana");
    private static final ResourceLocation ISS_MANA_REGEN =
        ResourceLocation.fromNamespaceAndPath("irons_spellbooks", "mana_regen");
    private static final ResourceLocation ISS_COOLDOWN_REDUCTION =
        ResourceLocation.fromNamespaceAndPath("irons_spellbooks", "cooldown_reduction");
    private static final ResourceLocation WIZARD_ARMOR_ANIM =
        ResourceLocation.fromNamespaceAndPath("irons_spellbooks", "animations/wizard_armor_animation.json");

    public enum EndgameTier {
        STORMWEAVER(
            "stormweaver", false, ISS_LIGHTNING_POWER,
            "Ендгейм Електромант — Tier I (Вісник Бурі)", null, ChatFormatting.AQUA
        ),
        HIGH_VOLTAGE_PARAGON(
            "high_voltage_paragon", true, ISS_LIGHTNING_POWER,
            "Ендгейм Електромант — Tier II (Високовольтний Парагон)",
            "4/4 Сет-бонус: Іскровий розряд при касті закляття", ChatFormatting.GOLD
        ),
        CINDERWEAVER(
            "cinderweaver", false, ISS_FIRE_POWER,
            "Ендгейм Піромант — Tier I (Вісник Попелу)", null, ChatFormatting.RED
        ),
        INFERNAL_PARAGON(
            "infernal_paragon", true, ISS_FIRE_POWER,
            "Ендгейм Піромант — Tier II (Інфернальний Парагон)",
            "4/4 Сет-бонус: Спалах жару при касті закляття (підпал)", ChatFormatting.GOLD
        ),
        FROSTWEAVER(
            "frostweaver", false, ISS_ICE_POWER,
            "Ендгейм Кріомант — Tier I (Вісник Морозу)", null, ChatFormatting.BLUE
        ),
        GLACIAL_PARAGON(
            "glacial_paragon", true, ISS_ICE_POWER,
            "Ендгейм Кріомант — Tier II (Льодовиковий Парагон)",
            "4/4 Сет-бонус: Крижаний імпульс при касті закляття (сповільнення)", ChatFormatting.AQUA
        ),
        DAWNWEAVER(
            "dawnweaver", false, ISS_HOLY_POWER, 1500,
            new int[] {4, 7, 6, 4}, 6.0, 18.0, 14.0, 0.15, 260.0, 0.25, 0.16, 0.0, 0.0,
            "Ендгейм Хілер — Tier I (Вісник Світанку)", null, ChatFormatting.GOLD
        ),
        CELESTIAL_PARAGON(
            "celestial_paragon", true, ISS_HOLY_POWER, 1750,
            new int[] {5, 8, 6, 5}, 8.0, 22.0, 16.0, 0.25, 320.0, 0.30, 0.22, 0.08, 0.0,
            "Ендгейм Хілер — Tier II (Небесний Парагон)",
            "4/4 Сет-бонус: Хвиля зцілення союзників при касті (+3 HP)", ChatFormatting.YELLOW
        ),
        VENOMWEAVER(
            "venomweaver", false, null, 1500,
            new int[] {4, 6, 6, 4}, 6.0, 16.0, 11.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.65,
            "Ендгейм Алхімік — Tier I (Вісник Отрути)",
            "4/4 Сет-бонус: Імунітет до своїх хмар, -65% тривалості отрут", ChatFormatting.DARK_GREEN
        ),
        PLAGUE_PARAGON(
            "plague_paragon", true, null, 1750,
            new int[] {5, 7, 6, 5}, 8.0, 20.0, 13.0, 0.0, 0.0, 0.0, 0.0, 0.08, 0.80,
            "Ендгейм Алхімік — Tier II (Парагон Чуми)",
            "4/4 Сет-бонус: -80% отрут + Отруйна хвиля при ударі чи касті", ChatFormatting.GREEN
        );

        final String idPrefix;
        final boolean tier2;
        final ResourceLocation geoModel;
        final ResourceLocation texture;
        final ResourceLocation emissiveTexture;
        final ResourceLocation spellPowerAttr;
        final int durability;
        final int[] armorPerSlot;
        final double totalToughness;
        final double totalMaxHealth;
        final double totalMagicResist;
        final double spellPowerPct;
        final double totalMaxMana;
        final double manaRegenPct;
        final double spellHastePct;
        final double moveSpeedPct;
        final double poisonReductionPct;
        final String label;
        final String setBonusTooltip;
        final ChatFormatting accent;

        EndgameTier(
            String idPrefix,
            boolean tier2,
            ResourceLocation spellPowerAttr,
            String label,
            String setBonusTooltip,
            ChatFormatting accent
        ) {
            this(
                idPrefix, tier2, spellPowerAttr,
                tier2 ? 900 : 650,
                tier2 ? new int[] {4, 6, 5, 3} : new int[] {3, 4, 3, 2},
                tier2 ? 6.0 : 3.0,
                0.0, 0.0,
                tier2 ? 0.25 : 0.15,
                tier2 ? 80.0 : 40.0,
                tier2 ? 0.15 : 0.0,
                tier2 ? 0.20 : 0.10,
                tier2 ? 0.10 : 0.0,
                0.0,
                label, setBonusTooltip, accent
            );
        }

        EndgameTier(
            String idPrefix,
            boolean tier2,
            ResourceLocation spellPowerAttr,
            int durability,
            int[] armorPerSlot,
            double totalToughness,
            double totalMaxHealth,
            double totalMagicResist,
            double spellPowerPct,
            double totalMaxMana,
            double manaRegenPct,
            double spellHastePct,
            double moveSpeedPct,
            double poisonReductionPct,
            String label,
            String setBonusTooltip,
            ChatFormatting accent
        ) {
            this.idPrefix = idPrefix;
            this.tier2 = tier2;
            this.geoModel = ResourceLocation.fromNamespaceAndPath(SwampWandererMod.MODID, "geo/armor/" + idPrefix + ".geo.json");
            this.texture = ResourceLocation.fromNamespaceAndPath(SwampWandererMod.MODID, "textures/models/armor/" + idPrefix + ".png");
            this.emissiveTexture = ResourceLocation.fromNamespaceAndPath(SwampWandererMod.MODID, "textures/models/armor/" + idPrefix + "_e.png");
            this.spellPowerAttr = spellPowerAttr;
            this.durability = durability;
            this.armorPerSlot = armorPerSlot;
            this.totalToughness = totalToughness;
            this.totalMaxHealth = totalMaxHealth;
            this.totalMagicResist = totalMagicResist;
            this.spellPowerPct = spellPowerPct;
            this.totalMaxMana = totalMaxMana;
            this.manaRegenPct = manaRegenPct;
            this.spellHastePct = spellHastePct;
            this.moveSpeedPct = moveSpeedPct;
            this.poisonReductionPct = poisonReductionPct;
            this.label = label;
            this.setBonusTooltip = setBonusTooltip;
            this.accent = accent;
        }

        public boolean isTier2() {
            return tier2;
        }
    }

    private static final String NBT_PULSE_CD = "swampwanderer_endgame_pulse_cd";
    private static final String NBT_HEAL_CD = "swampwanderer_sanctuary_pulse_cd";
    private static final String NBT_NOVA_CD = "swampwanderer_plague_nova_cd";
    private static final long PULSE_COOLDOWN_TICKS = 50L;
    private static final long HEAL_COOLDOWN_TICKS = 60L;
    private static final long NOVA_COOLDOWN_TICKS = 80L;
    private static final double PULSE_RADIUS = 6.0;
    private static final double NOVA_RADIUS = 5.0;
    private static final int PULSE_MAX_TARGETS = 3;

    private final EndgameTier tier;
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private volatile ItemAttributeModifiers defaultModifiers;

    public ElementalEndgameArmorItem(Holder<ArmorMaterial> material, Type type, EndgameTier tier) {
        super(material, type, new Properties().stacksTo(1).durability(tier.durability).rarity(Rarity.EPIC));
        this.tier = tier;
    }

    public EndgameTier getTier() {
        return tier;
    }

    private ItemAttributeModifiers getOrBuildModifiers() {
        ItemAttributeModifiers mods = this.defaultModifiers;
        if (mods == null) {
            mods = buildModifiers(this.type, this.tier);
            this.defaultModifiers = mods;
        }
        return mods;
    }

    @Override
    public ItemAttributeModifiers getDefaultAttributeModifiers() {
        return getOrBuildModifiers();
    }

    @Override
    public ItemAttributeModifiers getDefaultAttributeModifiers(ItemStack stack) {
        return getOrBuildModifiers();
    }

    private static ItemAttributeModifiers buildModifiers(Type type, EndgameTier tier) {
        EquipmentSlotGroup group = EquipmentSlotGroup.bySlot(type.getSlot());
        String key = tier.idPrefix + "_" + type.getSlot().getName();
        int idx = switch (type) {
            case HELMET -> 0;
            case CHESTPLATE -> 1;
            case LEGGINGS -> 2;
            default -> 3;
        };

        ItemAttributeModifiers.Builder builder = ItemAttributeModifiers.builder();
        builder.add(
            Attributes.ARMOR,
            new AttributeModifier(
                ResourceLocation.fromNamespaceAndPath(SwampWandererMod.MODID, key + "_armor"),
                tier.armorPerSlot[idx],
                AttributeModifier.Operation.ADD_VALUE
            ),
            group
        );
        builder.add(
            Attributes.ARMOR_TOUGHNESS,
            new AttributeModifier(
                ResourceLocation.fromNamespaceAndPath(SwampWandererMod.MODID, key + "_toughness"),
                tier.totalToughness / 4.0,
                AttributeModifier.Operation.ADD_VALUE
            ),
            group
        );
        if (tier.totalMaxHealth > 0.0) {
            builder.add(
                Attributes.MAX_HEALTH,
                new AttributeModifier(
                    ResourceLocation.fromNamespaceAndPath(SwampWandererMod.MODID, key + "_max_health"),
                    tier.totalMaxHealth / 4.0,
                    AttributeModifier.Operation.ADD_VALUE
                ),
                group
            );
        }
        if (tier.totalMagicResist > 0.0) {
            builder.add(
                SwampWandererMod.MAGIC_RESIST,
                new AttributeModifier(
                    ResourceLocation.fromNamespaceAndPath(SwampWandererMod.MODID, key + "_magic_resist"),
                    tier.totalMagicResist / 4.0,
                    AttributeModifier.Operation.ADD_VALUE
                ),
                group
            );
        }
        if (tier.moveSpeedPct > 0.0) {
            builder.add(
                Attributes.MOVEMENT_SPEED,
                new AttributeModifier(
                    ResourceLocation.fromNamespaceAndPath(SwampWandererMod.MODID, key + "_move_speed"),
                    tier.moveSpeedPct / 4.0,
                    AttributeModifier.Operation.ADD_MULTIPLIED_BASE
                ),
                group
            );
        }
        if (tier.spellPowerAttr != null && tier.spellPowerPct > 0.0) {
            addModAttr(builder, tier.spellPowerAttr, key + "_spell_power", tier.spellPowerPct / 4.0, AttributeModifier.Operation.ADD_MULTIPLIED_BASE, group);
        }
        if (tier.totalMaxMana > 0.0) {
            addModAttr(builder, ISS_MAX_MANA, key + "_max_mana", tier.totalMaxMana / 4.0, AttributeModifier.Operation.ADD_VALUE, group);
        }
        if (tier.manaRegenPct > 0.0) {
            addModAttr(builder, ISS_MANA_REGEN, key + "_mana_regen", tier.manaRegenPct / 4.0, AttributeModifier.Operation.ADD_MULTIPLIED_BASE, group);
        }
        if (tier.spellHastePct > 0.0) {
            addModAttr(builder, ISS_COOLDOWN_REDUCTION, key + "_spell_haste", tier.spellHastePct / 4.0, AttributeModifier.Operation.ADD_MULTIPLIED_BASE, group);
        }
        return builder.build();
    }

    private static void addModAttr(
        ItemAttributeModifiers.Builder builder,
        ResourceLocation attrId,
        String modifierName,
        double amount,
        AttributeModifier.Operation op,
        EquipmentSlotGroup group
    ) {
        BuiltInRegistries.ATTRIBUTE.getHolder(attrId).ifPresent(attr ->
            builder.add(
                attr,
                new AttributeModifier(ResourceLocation.fromNamespaceAndPath(SwampWandererMod.MODID, modifierName), amount, op),
                group
            )
        );
    }

    public static EndgameTier getFullTier2Set(LivingEntity entity) {
        if (entity == null) {
            return null;
        }
        EndgameTier matched = null;
        for (EquipmentSlot slot : new EquipmentSlot[] {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            if (!(entity.getItemBySlot(slot).getItem() instanceof ElementalEndgameArmorItem item)
                || !item.getTier().isTier2()) {
                return null;
            }
            if (matched == null) {
                matched = item.getTier();
            } else if (matched != item.getTier()) {
                return null;
            }
        }
        return matched;
    }

    public static boolean hasAlchemistCloudImmunity(LivingEntity entity) {
        if (entity == null) {
            return false;
        }
        for (EquipmentSlot slot : new EquipmentSlot[] {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            if (!(entity.getItemBySlot(slot).getItem() instanceof ElementalEndgameArmorItem item)) {
                return false;
            }
            EndgameTier t = item.getTier();
            if (t != EndgameTier.VENOMWEAVER && t != EndgameTier.PLAGUE_PARAGON) {
                return false;
            }
        }
        return true;
    }

    public static double getAlchemistPoisonReduction(LivingEntity entity) {
        if (!hasAlchemistCloudImmunity(entity)) {
            return 0.0;
        }
        double minRed = 1.0;
        for (EquipmentSlot slot : new EquipmentSlot[] {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            EndgameTier t = ((ElementalEndgameArmorItem) entity.getItemBySlot(slot).getItem()).getTier();
            minRed = Math.min(minRed, t.poisonReductionPct);
        }
        return minRed;
    }

    public static void triggerVenomNova(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        long now = level.getGameTime();
        if (now < player.getPersistentData().getLong(NBT_NOVA_CD)) {
            return;
        }
        List<LivingEntity> targets = level.getEntitiesOfClass(
            LivingEntity.class,
            player.getBoundingBox().inflate(NOVA_RADIUS),
            e -> e.isAlive() && e != player && !com.swampwanderer.classes.ClassAllyHelper.isAlly(player, e)
                && !(e instanceof Player && !com.swampwanderer.combat.PvpDuelSystem.areInDuel(player.getUUID(), e.getUUID()))
        );
        if (targets.isEmpty()) {
            return;
        }
        for (LivingEntity target : targets) {
            com.swampwanderer.combat.WeaponAbilitySystem.dealDamage(
                player, target, "armor:venom_nova",
                level.damageSources().indirectMagic(player, player), 4.0F
            );
            target.addEffect(new MobEffectInstance(MobEffects.POISON, 80, 1));
        }
        level.sendParticles(ParticleTypes.ITEM_SLIME, player.getX(), player.getY() + 1.0, player.getZ(), 24, 1.8, 0.4, 1.8, 0.08);
        level.playSound(null, player.blockPosition(), SoundEvents.BREWING_STAND_BREW, SoundSource.PLAYERS, 0.45F, 1.25F);
        player.getPersistentData().putLong(NBT_NOVA_CD, now + NOVA_COOLDOWN_TICKS);
    }

    public static void triggerEquippedBonus(ServerPlayer player) {
        EndgameTier fullSet = getFullTier2Set(player);
        if (fullSet == null) {
            return;
        }
        if (fullSet == EndgameTier.PLAGUE_PARAGON) {
            triggerVenomNova(player);
            return;
        }
        if (fullSet == EndgameTier.CELESTIAL_PARAGON) {
            ServerLevel level = player.serverLevel();
            long now = level.getGameTime();
            if (now < player.getPersistentData().getLong(NBT_HEAL_CD)) {
                return;
            }
            List<LivingEntity> allies = level.getEntitiesOfClass(
                LivingEntity.class,
                player.getBoundingBox().inflate(PULSE_RADIUS),
                e -> e.isAlive() && (e == player || com.swampwanderer.classes.ClassAllyHelper.isAlly(player, e))
            );
            for (LivingEntity ally : allies) {
                ally.heal(3.0F);
                com.swampwanderer.combat.ThreatSystem.addHealThreat(player, ally, 3.0F);
                level.sendParticles(ParticleTypes.HEART, ally.getX(), ally.getY() + ally.getBbHeight() * 0.7, ally.getZ(), 2, 0.25, 0.2, 0.25, 0.02);
            }
            level.sendParticles(ParticleTypes.END_ROD, player.getX(), player.getY() + 1.0, player.getZ(), 18, 1.6, 0.5, 1.6, 0.04);
            level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.65F, 1.25F);
            player.getPersistentData().putLong(NBT_HEAL_CD, now + HEAL_COOLDOWN_TICKS);
            return;
        }
        ServerLevel level = player.serverLevel();
        long now = level.getGameTime();
        if (now < player.getPersistentData().getLong(NBT_PULSE_CD)) {
            return;
        }

        List<LivingEntity> targets = level.getEntitiesOfClass(
            LivingEntity.class,
            player.getBoundingBox().inflate(PULSE_RADIUS),
            e -> e.isAlive() && e != player && !com.swampwanderer.classes.ClassAllyHelper.isAlly(player, e)
                && !(e instanceof Player && !com.swampwanderer.combat.PvpDuelSystem.areInDuel(player.getUUID(), e.getUUID()))
        );
        if (targets.isEmpty()) {
            return;
        }

        targets.sort(Comparator.comparingDouble(e -> e.distanceToSqr(player)));
        Vec3 start = player.getEyePosition().subtract(0.0, 0.35, 0.0);
        ParticleOptions particle = switch (fullSet) {
            case INFERNAL_PARAGON -> ParticleTypes.FLAME;
            case GLACIAL_PARAGON -> ParticleTypes.SNOWFLAKE;
            default -> ParticleTypes.ELECTRIC_SPARK;
        };
        float damage = fullSet == EndgameTier.GLACIAL_PARAGON ? 5.0F : 6.0F;

        int struck = 0;
        for (LivingEntity target : targets) {
            if (struck >= PULSE_MAX_TARGETS) {
                break;
            }
            com.swampwanderer.combat.WeaponAbilitySystem.dealDamage(
                player, target, "armor:" + fullSet.name().toLowerCase(java.util.Locale.ROOT),
                level.damageSources().indirectMagic(player, player), damage
            );
            if (fullSet == EndgameTier.INFERNAL_PARAGON) {
                target.igniteForSeconds(4.0F);
            } else if (fullSet == EndgameTier.GLACIAL_PARAGON) {
                target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1));
                target.setTicksFrozen(Math.max(target.getTicksFrozen(), 140));
            }
            Vec3 end = target.getEyePosition().subtract(0.0, 0.25, 0.0);
            for (int step = 1; step <= 6; step++) {
                Vec3 p = start.lerp(end, step / 6.0);
                level.sendParticles(particle, p.x, p.y, p.z, 2, 0.06, 0.06, 0.06, 0.02);
            }
            struck++;
        }

        player.getPersistentData().putLong(NBT_PULSE_CD, now + PULSE_COOLDOWN_TICKS);
        switch (fullSet) {
            case INFERNAL_PARAGON ->
                level.playSound(null, player.blockPosition(), SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 0.30F, 1.25F);
            case GLACIAL_PARAGON ->
                level.playSound(null, player.blockPosition(), SoundEvents.PLAYER_HURT_FREEZE, SoundSource.PLAYERS, 0.45F, 1.15F);
            default ->
                level.playSound(null, player.blockPosition(), SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.PLAYERS, 0.22F, 1.85F);
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        tooltip.add(Component.literal(tier.label).withStyle(tier.accent));
        if (tier.setBonusTooltip != null) {
            tooltip.add(Component.literal(tier.setBonusTooltip).withStyle(ChatFormatting.AQUA));
        }
    }

    @Override
    public void createGeoRenderer(Consumer<GeoRenderProvider> consumer) {
        consumer.accept(new GeoRenderProvider() {
            private GenericCustomArmorRenderer<ElementalEndgameArmorItem> renderer;

            @Override
            public <T extends LivingEntity> HumanoidModel<?> getGeoArmorRenderer(
                T livingEntity,
                ItemStack itemStack,
                EquipmentSlot equipmentSlot,
                HumanoidModel<T> original
            ) {
                if (this.renderer == null) {
                    this.renderer = new GenericCustomArmorRenderer<>(new ElementalEndgameGeoModel(ElementalEndgameArmorItem.this.tier));
                    this.renderer.addRenderLayer(new EmissiveGlowLayer(this.renderer));
                }
                return this.renderer;
            }
        });
    }

    private static final class EmissiveGlowLayer extends GeoRenderLayer<ElementalEndgameArmorItem> {
        private EmissiveGlowLayer(GeoRenderer<ElementalEndgameArmorItem> renderer) {
            super(renderer);
        }

        @Override
        public void render(
            PoseStack poseStack,
            ElementalEndgameArmorItem animatable,
            BakedGeoModel bakedModel,
            RenderType renderType,
            MultiBufferSource bufferSource,
            VertexConsumer buffer,
            float partialTick,
            int packedLight,
            int packedOverlay
        ) {
            RenderType glowType = RenderType.eyes(animatable.getTier().emissiveTexture);
            getRenderer().reRender(
                bakedModel,
                poseStack,
                bufferSource,
                animatable,
                glowType,
                bufferSource.getBuffer(glowType),
                partialTick,
                LightTexture.FULL_BRIGHT,
                OverlayTexture.NO_OVERLAY,
                0xFFFFFFFF
            );
        }
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "idle", 0, this::predicate));
    }

    private PlayState predicate(AnimationState<ElementalEndgameArmorItem> state) {
        state.getController().setAnimation(RawAnimation.begin().thenLoop("idle"));
        return PlayState.CONTINUE;
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.cache;
    }

    private static final class ElementalEndgameGeoModel extends GeoModel<ElementalEndgameArmorItem> {
        private final EndgameTier tier;

        private ElementalEndgameGeoModel(EndgameTier tier) {
            this.tier = tier;
        }

        @Override
        public ResourceLocation getModelResource(ElementalEndgameArmorItem animatable) {
            return tier.geoModel;
        }

        @Override
        public ResourceLocation getTextureResource(ElementalEndgameArmorItem animatable) {
            return tier.texture;
        }

        @Override
        public ResourceLocation getAnimationResource(ElementalEndgameArmorItem animatable) {
            return WIZARD_ARMOR_ANIM;
        }
    }
}
