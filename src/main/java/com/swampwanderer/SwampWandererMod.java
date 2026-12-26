/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer
 *  net.minecraft.core.Registry
 *  net.minecraft.core.registries.BuiltInRegistries
 *  net.minecraft.core.registries.Registries
 *  net.minecraft.network.chat.Component
 *  net.minecraft.resources.ResourceKey
 *  net.minecraft.world.effect.MobEffect
 *  net.minecraft.world.entity.EntityType
 *  net.minecraft.world.entity.EntityType$Builder
 *  net.minecraft.world.entity.MobCategory
 *  net.minecraft.world.item.CreativeModeTab
 *  net.minecraft.world.item.Item
 *  net.minecraft.world.item.Item$Properties
 *  net.minecraft.world.item.ItemStack
 *  net.minecraft.world.level.ItemLike
 *  net.neoforged.api.distmarker.Dist
 *  net.neoforged.bus.api.IEventBus
 *  net.neoforged.bus.api.SubscribeEvent
 *  net.neoforged.fml.common.EventBusSubscriber
 *  net.neoforged.fml.common.EventBusSubscriber$Bus
 *  net.neoforged.fml.common.Mod
 *  net.neoforged.neoforge.client.event.EntityRenderersEvent$RegisterRenderers
 *  net.neoforged.neoforge.client.extensions.common.IClientItemExtensions
 *  net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent
 *  net.neoforged.neoforge.common.DeferredSpawnEggItem
 *  net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent
 *  net.neoforged.neoforge.registries.DeferredHolder
 *  net.neoforged.neoforge.registries.DeferredItem
 *  net.neoforged.neoforge.registries.DeferredRegister
 *  net.neoforged.neoforge.registries.DeferredRegister$Items
 */
package com.swampwanderer;

import com.swampwanderer.block.LocationBarrierBlock;
import com.swampwanderer.block.LocationBarrierBlockEntity;
import com.swampwanderer.compat.EpicFightSkillBridge;
import com.swampwanderer.progression.ProgressionAttachments;
import com.swampwanderer.progression.ProgressionNetwork;
import com.swampwanderer.effect.BlightCorrosionEffect;
import com.swampwanderer.effect.QuenShieldEffect;
import com.swampwanderer.effect.RootStunEffect;
import com.swampwanderer.entity.ExplosiveBudEntity;
import com.swampwanderer.entity.ForgottenSwampWandererEntity;
import com.swampwanderer.entity.PetalProjectileEntity;
import com.swampwanderer.entity.RootLashProjectileEntity;
import com.swampwanderer.entity.SinkingMireZoneEntity;
import com.swampwanderer.entity.TestDummyEntity;
import com.swampwanderer.entity.ToxicGlobEntity;
import com.swampwanderer.entity.VineFangProjectileEntity;
import com.swampwanderer.item.ApprenticeMageArmorItem;
import com.swampwanderer.item.BlightShroudArmorItem;
import com.swampwanderer.item.BloodsandBastionItem;
import com.swampwanderer.item.ChimeraYamatoItem;
import com.swampwanderer.item.ClassGeoArmorItem;
import com.swampwanderer.item.ElementalEndgameArmorItem;
import com.swampwanderer.item.ElementalMageArmorItem;
import com.swampwanderer.item.ForgottenCrownMaskItem;
import com.swampwanderer.item.GrabGauntletItem;
import com.swampwanderer.item.HiveCrookItem;
import com.swampwanderer.item.LichBlackKatanaItem;
import com.swampwanderer.item.LichWalkerRevolverItem;
import com.swampwanderer.item.LocationBarrierWandItem;
import com.swampwanderer.item.LoreMaterialItem;
import com.swampwanderer.item.ShadowAssassinArmorItem;
import com.swampwanderer.item.WayfarerWarriorArmorItem;
import com.swampwanderer.item.SoulXpShardItem;
import com.swampwanderer.item.TwinBogIronFangsItem;
import com.swampwanderer.item.TwinBogIronFangsOffhandItem;
import com.swampwanderer.item.WarriorSubclassArmorItem;
import com.swampwanderer.reforge.RecombobulatorItem;
import com.swampwanderer.reforge.ReforgeComponent;
import com.swampwanderer.reforge.ReforgeSlotExpanderItem;
import com.swampwanderer.reforge.ReforgeSmithingRecipe;
import com.swampwanderer.reforge.ReforgeStoneItem;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLLoadCompleteEvent;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeModificationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod(value="swampwanderer")
public class SwampWandererMod {
    public static final String MODID = "swampwanderer";
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks((String)"swampwanderer");
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems((String)"swampwanderer");
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create((Registry)BuiltInRegistries.BLOCK_ENTITY_TYPE, (String)"swampwanderer");
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create((Registry)BuiltInRegistries.ENTITY_TYPE, (String)"swampwanderer");
    public static final DeferredRegister<MobEffect> MOB_EFFECTS = DeferredRegister.create((Registry)BuiltInRegistries.MOB_EFFECT, (String)"swampwanderer");
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create((ResourceKey)Registries.CREATIVE_MODE_TAB, (String)"swampwanderer");
    public static final DeferredRegister<DataComponentType<?>> DATA_COMPONENTS = DeferredRegister.create(Registries.DATA_COMPONENT_TYPE, MODID);
    public static final DeferredRegister<RecipeSerializer<?>> RECIPE_SERIALIZERS = DeferredRegister.create(BuiltInRegistries.RECIPE_SERIALIZER, MODID);
    public static final DeferredRegister<Attribute> ATTRIBUTES = DeferredRegister.create(BuiltInRegistries.ATTRIBUTE, MODID);
    public static final DeferredRegister<ArmorMaterial> ARMOR_MATERIALS = DeferredRegister.create(BuiltInRegistries.ARMOR_MATERIAL, MODID);
    public static final DeferredRegister<net.minecraft.core.particles.ParticleType<?>> PARTICLE_TYPES =
        DeferredRegister.create(BuiltInRegistries.PARTICLE_TYPE, MODID);
    public static final DeferredHolder<net.minecraft.core.particles.ParticleType<?>, net.minecraft.core.particles.SimpleParticleType> BLACK_SMOKE_WISP =
        PARTICLE_TYPES.register("black_smoke_wisp", () -> new net.minecraft.core.particles.SimpleParticleType(true) {});
    public static final DeferredHolder<net.minecraft.core.particles.ParticleType<?>, net.minecraft.core.particles.SimpleParticleType> SHADOW_AURA =
        PARTICLE_TYPES.register("shadow_aura", () -> new net.minecraft.core.particles.SimpleParticleType(true) {});
    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> SHADOW_ASSASSIN_MATERIAL = ARMOR_MATERIALS.register("shadow_assassin",
        () -> new ArmorMaterial(
            java.util.Map.of(
                ArmorItem.Type.HELMET, 2,
                ArmorItem.Type.CHESTPLATE, 4,
                ArmorItem.Type.LEGGINGS, 4,
                ArmorItem.Type.BOOTS, 2
            ),
            15,
            net.minecraft.sounds.SoundEvents.ARMOR_EQUIP_LEATHER,
            () -> net.minecraft.world.item.crafting.Ingredient.EMPTY,
            java.util.List.of(new ArmorMaterial.Layer(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("irons_spellbooks", "shadowwalker"))),
            0.0f,
            0.0f
        ));
    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> WAYFARER_WARRIOR_MATERIAL = ARMOR_MATERIALS.register("wayfarer_warrior",
        () -> new ArmorMaterial(
            java.util.Map.of(
                ArmorItem.Type.HELMET, 3,
                ArmorItem.Type.CHESTPLATE, 5,
                ArmorItem.Type.LEGGINGS, 4,
                ArmorItem.Type.BOOTS, 3
            ),
            12,
            net.minecraft.sounds.SoundEvents.ARMOR_EQUIP_IRON,
            () -> net.minecraft.world.item.crafting.Ingredient.of(net.minecraft.world.item.Items.IRON_INGOT),
            java.util.List.of(new ArmorMaterial.Layer(net.minecraft.resources.ResourceLocation.withDefaultNamespace("iron"))),
            0.0f,
            0.0f
        ));
    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> BLIGHT_SHROUD_MATERIAL = ARMOR_MATERIALS.register("blight_shroud",
        () -> new ArmorMaterial(
            java.util.Map.of(
                ArmorItem.Type.HELMET, 4,
                ArmorItem.Type.CHESTPLATE, 7,
                ArmorItem.Type.LEGGINGS, 6,
                ArmorItem.Type.BOOTS, 5
            ),
            18,
            net.minecraft.sounds.SoundEvents.ARMOR_EQUIP_LEATHER,
            () -> net.minecraft.world.item.crafting.Ingredient.EMPTY,
            java.util.List.of(new ArmorMaterial.Layer(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(MODID, "blight_shroud_t1"))),
            0.0f,
            0.0f
        ));
    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> BLIGHT_SHROUD_T2_MATERIAL = ARMOR_MATERIALS.register("blight_shroud_t2",
        () -> new ArmorMaterial(
            java.util.Map.of(
                ArmorItem.Type.HELMET, 4,
                ArmorItem.Type.CHESTPLATE, 8,
                ArmorItem.Type.LEGGINGS, 7,
                ArmorItem.Type.BOOTS, 6
            ),
            20,
            net.minecraft.sounds.SoundEvents.ARMOR_EQUIP_LEATHER,
            () -> net.minecraft.world.item.crafting.Ingredient.EMPTY,
            java.util.List.of(new ArmorMaterial.Layer(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(MODID, "blight_shroud_t2"))),
            0.0f,
            0.0f
        ));
    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> SANCTUARY_HEALER_MATERIAL = ARMOR_MATERIALS.register("sanctuary_healer",
        () -> new ArmorMaterial(
            java.util.Map.of(
                ArmorItem.Type.HELMET, 3,
                ArmorItem.Type.CHESTPLATE, 5,
                ArmorItem.Type.LEGGINGS, 4,
                ArmorItem.Type.BOOTS, 3
            ),
            18,
            net.minecraft.sounds.SoundEvents.ARMOR_EQUIP_LEATHER,
            () -> net.minecraft.world.item.crafting.Ingredient.EMPTY,
            java.util.List.of(new ArmorMaterial.Layer(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("irons_spellbooks", "priest"))),
            0.0f,
            0.0f
        ));
    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> PLAGUE_ALCHEMIST_MATERIAL = ARMOR_MATERIALS.register("plague_alchemist",
        () -> new ArmorMaterial(
            java.util.Map.of(
                ArmorItem.Type.HELMET, 3,
                ArmorItem.Type.CHESTPLATE, 5,
                ArmorItem.Type.LEGGINGS, 4,
                ArmorItem.Type.BOOTS, 3
            ),
            18,
            net.minecraft.sounds.SoundEvents.ARMOR_EQUIP_LEATHER,
            () -> net.minecraft.world.item.crafting.Ingredient.EMPTY,
            java.util.List.of(new ArmorMaterial.Layer(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("irons_spellbooks", "plagued"))),
            0.0f,
            0.0f
        ));
    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> APPRENTICE_MAGE_MATERIAL = ARMOR_MATERIALS.register("apprentice_mage",
        () -> new ArmorMaterial(
            java.util.Map.of(
                ArmorItem.Type.HELMET, 2,
                ArmorItem.Type.CHESTPLATE, 3,
                ArmorItem.Type.LEGGINGS, 2,
                ArmorItem.Type.BOOTS, 2
            ),
            15,
            net.minecraft.sounds.SoundEvents.ARMOR_EQUIP_LEATHER,
            () -> net.minecraft.world.item.crafting.Ingredient.EMPTY,
            java.util.List.of(new ArmorMaterial.Layer(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("irons_spellbooks", "wandering_magician"))),
            0.0f,
            0.0f
        ));
    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> PYROMANCER_MATERIAL = registerElementalArmorMaterial("pyromancer");
    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> ELECTROMANCER_MATERIAL = registerElementalArmorMaterial("electromancer");
    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> CRYOMANCER_MATERIAL = registerElementalArmorMaterial("cryomancer");

    private static DeferredHolder<ArmorMaterial, ArmorMaterial> registerElementalArmorMaterial(String name) {
        return ARMOR_MATERIALS.register(name, () -> new ArmorMaterial(
            java.util.Map.of(
                ArmorItem.Type.HELMET, 2,
                ArmorItem.Type.CHESTPLATE, 4,
                ArmorItem.Type.LEGGINGS, 3,
                ArmorItem.Type.BOOTS, 2
            ),
            18,
            net.minecraft.sounds.SoundEvents.ARMOR_EQUIP_LEATHER,
            () -> net.minecraft.world.item.crafting.Ingredient.EMPTY,
            java.util.List.of(new ArmorMaterial.Layer(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("irons_spellbooks", name))),
            0.0f,
            0.0f
        ));
    }
    public static final DeferredHolder<Attribute, Attribute> MAGIC_RESIST = ATTRIBUTES.register("magic_resist",
        () -> new RangedAttribute("attribute.name.swampwanderer.magic_resist", 0.0, 0.0, 250.0).setSyncable(true));
    public static final DeferredHolder<Attribute, Attribute> PROJECTILE_ARMOR = ATTRIBUTES.register("projectile_armor",
        () -> new RangedAttribute("attribute.name.swampwanderer.projectile_armor", 0.0, 0.0, 250.0).setSyncable(true));
    public static final DeferredHolder<Attribute, Attribute> BLAST_ARMOR = ATTRIBUTES.register("blast_armor",
        () -> new RangedAttribute("attribute.name.swampwanderer.blast_armor", 0.0, 0.0, 250.0).setSyncable(true));
    public static final DeferredHolder<Attribute, Attribute> FIRE_RESIST = ATTRIBUTES.register("fire_resist",
        () -> new RangedAttribute("attribute.name.swampwanderer.fire_resist", 0.0, 0.0, 250.0).setSyncable(true));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<ReforgeComponent>> REFORGE_COMPONENT =
        DATA_COMPONENTS.register("reforge", () -> DataComponentType.<ReforgeComponent>builder()
            .persistent(ReforgeComponent.CODEC)
            .networkSynchronized(ReforgeComponent.STREAM_CODEC)
            .build());
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> UPGRADE_TIER =
        DATA_COMPONENTS.register("upgrade_tier", () -> DataComponentType.<Integer>builder()
            .persistent(com.mojang.serialization.Codec.INT)
            .networkSynchronized(net.minecraft.network.codec.ByteBufCodecs.VAR_INT)
            .build());
    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<ReforgeSmithingRecipe>> REFORGE_SMITHING_SERIALIZER =
        RECIPE_SERIALIZERS.register("reforge_smithing", ReforgeSmithingRecipe.Serializer::new);
    public static final DeferredHolder<MobEffect, RootStunEffect> ROOT_STUN = MOB_EFFECTS.register("root_stun", RootStunEffect::new);
    public static final DeferredHolder<MobEffect, QuenShieldEffect> QUEN_SHIELD = MOB_EFFECTS.register("quen_shield", QuenShieldEffect::new);
    public static final DeferredHolder<MobEffect, BlightCorrosionEffect> BLIGHT_CORROSION = MOB_EFFECTS.register("blight_corrosion", BlightCorrosionEffect::new);
    public static final DeferredHolder<MobEffect, com.swampwanderer.effect.ElectroshockEffect> ELECTROSHOCK = MOB_EFFECTS.register("electroshock", com.swampwanderer.effect.ElectroshockEffect::new);
    public static final DeferredHolder<MobEffect, com.swampwanderer.effect.ViscousArmorEffect> VISCOUS_ARMOR = MOB_EFFECTS.register("viscous_armor", com.swampwanderer.effect.ViscousArmorEffect::new);
    public static final DeferredHolder<EntityType<?>, EntityType<ForgottenSwampWandererEntity>> FORGOTTEN_SWAMP_WANDERER = ENTITIES.register("forgotten_swamp_wanderer", () -> EntityType.Builder.of(ForgottenSwampWandererEntity::new, (MobCategory)MobCategory.MONSTER).sized(1.5f, 3.8f).clientTrackingRange(10).build("forgotten_swamp_wanderer"));
    public static final DeferredHolder<EntityType<?>, EntityType<com.swampwanderer.entity.LichGunslingerEntity>> LICH_GUNSLINGER = ENTITIES.register("lich_gunslinger", () -> EntityType.Builder.of(com.swampwanderer.entity.LichGunslingerEntity::new, MobCategory.MONSTER).sized(1.15f, 3.5f).clientTrackingRange(10).build("lich_gunslinger"));
    public static final DeferredHolder<EntityType<?>, EntityType<com.swampwanderer.entity.ShadowAssassinEntity>> SHADOW_ASSASSIN = ENTITIES.register("shadow_assassin", () -> EntityType.Builder.of(com.swampwanderer.entity.ShadowAssassinEntity::new, MobCategory.MONSTER).sized(0.6f, 1.95f).clientTrackingRange(10).build("shadow_assassin"));
    public static final DeferredHolder<EntityType<?>, EntityType<com.swampwanderer.entity.GladiatorEntity>> GLADIATOR = ENTITIES.register("gladiator", () -> EntityType.Builder.of(com.swampwanderer.entity.GladiatorEntity::new, MobCategory.MONSTER).sized(0.6f, 1.95f).clientTrackingRange(10).build("gladiator"));
    public static final DeferredHolder<EntityType<?>, EntityType<com.swampwanderer.entity.GoblinSlayerEntity>> GOBLIN_SLAYER = ENTITIES.register("goblin_slayer", () -> EntityType.Builder.of(com.swampwanderer.entity.GoblinSlayerEntity::new, MobCategory.MONSTER).sized(0.6f, 1.95f).clientTrackingRange(10).build("goblin_slayer"));
    public static final DeferredHolder<EntityType<?>, EntityType<ToxicGlobEntity>> TOXIC_GLOB = ENTITIES.register("toxic_glob", () -> EntityType.Builder.<ToxicGlobEntity>of(ToxicGlobEntity::new, MobCategory.MISC).sized(0.55f, 0.55f).clientTrackingRange(8).updateInterval(2).build("toxic_glob"));
    public static final DeferredHolder<EntityType<?>, EntityType<PetalProjectileEntity>> PETAL_PROJECTILE = ENTITIES.register("petal_projectile", () -> EntityType.Builder.<PetalProjectileEntity>of(PetalProjectileEntity::new, MobCategory.MISC).sized(0.6f, 0.45f).clientTrackingRange(8).updateInterval(2).build("petal_projectile"));
    public static final DeferredHolder<EntityType<?>, EntityType<RootLashProjectileEntity>> ROOT_LASH = ENTITIES.register("root_lash", () -> EntityType.Builder.<RootLashProjectileEntity>of(RootLashProjectileEntity::new, MobCategory.MISC).sized(0.55f, 0.55f).clientTrackingRange(8).updateInterval(2).build("root_lash"));
    public static final DeferredHolder<EntityType<?>, EntityType<SinkingMireZoneEntity>> SINKING_MIRE_ZONE = ENTITIES.register("sinking_mire_zone", () -> EntityType.Builder.<SinkingMireZoneEntity>of(SinkingMireZoneEntity::new, MobCategory.MISC).sized(1.0f, 0.2f).clientTrackingRange(8).build("sinking_mire_zone"));
    public static final DeferredHolder<EntityType<?>, EntityType<ExplosiveBudEntity>> EXPLOSIVE_BUD = ENTITIES.register("explosive_bud", () -> EntityType.Builder.<ExplosiveBudEntity>of(ExplosiveBudEntity::new, MobCategory.MISC).sized(1.0f, 1.4f).clientTrackingRange(10).build("explosive_bud"));
    public static final DeferredHolder<EntityType<?>, EntityType<VineFangProjectileEntity>> VINE_FANG = ENTITIES.register("vine_fang", () -> EntityType.Builder.<VineFangProjectileEntity>of(VineFangProjectileEntity::new, MobCategory.MISC).sized(0.45f, 0.45f).clientTrackingRange(16).updateInterval(1).build("vine_fang"));
    public static final DeferredHolder<EntityType<?>, EntityType<TestDummyEntity>> TEST_DUMMY_1000 = ENTITIES.register("test_dummy_1000", () -> EntityType.Builder.<TestDummyEntity>of(TestDummyEntity::new, MobCategory.MISC).sized(0.6f, 1.8f).clientTrackingRange(10).build("test_dummy_1000"));
    public static final DeferredHolder<EntityType<?>, EntityType<TestDummyEntity>> TEST_DUMMY_2000 = ENTITIES.register("test_dummy_2000", () -> EntityType.Builder.<TestDummyEntity>of(TestDummyEntity::new, MobCategory.MISC).sized(0.6f, 1.8f).clientTrackingRange(10).build("test_dummy_2000"));
    public static final DeferredHolder<EntityType<?>, EntityType<TestDummyEntity>> TEST_DUMMY_3000 = ENTITIES.register("test_dummy_3000", () -> EntityType.Builder.<TestDummyEntity>of(TestDummyEntity::new, MobCategory.MISC).sized(0.6f, 1.8f).clientTrackingRange(10).build("test_dummy_3000"));
    public static final DeferredHolder<EntityType<?>, EntityType<com.swampwanderer.entity.LightningSlashProjectileEntity>> LIGHTNING_SLASH = ENTITIES.register("lightning_slash", () -> EntityType.Builder.<com.swampwanderer.entity.LightningSlashProjectileEntity>of(com.swampwanderer.entity.LightningSlashProjectileEntity::new, MobCategory.MISC).sized(0.8f, 0.5f).clientTrackingRange(16).updateInterval(1).build("lightning_slash"));
    public static final DeferredHolder<EntityType<?>, EntityType<com.swampwanderer.entity.JudgementCutEntity>> JUDGEMENT_CUT = ENTITIES.register("judgement_cut", () -> EntityType.Builder.<com.swampwanderer.entity.JudgementCutEntity>of(com.swampwanderer.entity.JudgementCutEntity::new, MobCategory.MISC).sized(2.2f, 2.2f).clientTrackingRange(24).updateInterval(1).build("judgement_cut"));
    public static final DeferredHolder<EntityType<?>, EntityType<com.swampwanderer.entity.SlimeTridentProjectileEntity>> SLIME_TRIDENT = ENTITIES.register("slime_trident", () -> EntityType.Builder.<com.swampwanderer.entity.SlimeTridentProjectileEntity>of(com.swampwanderer.entity.SlimeTridentProjectileEntity::new, MobCategory.MISC).sized(0.75f, 0.75f).clientTrackingRange(20).updateInterval(1).build("slime_trident"));
    public static final DeferredHolder<net.minecraft.world.level.block.Block, LocationBarrierBlock> LOCATION_BARRIER = BLOCKS.register("location_barrier", () -> new LocationBarrierBlock());
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<LocationBarrierBlockEntity>> LOCATION_BARRIER_BE = BLOCK_ENTITIES.register("location_barrier", () -> BlockEntityType.Builder.of(LocationBarrierBlockEntity::new, LOCATION_BARRIER.get()).build(null));
    public static final DeferredItem<BlockItem> LOCATION_BARRIER_ITEM = ITEMS.registerSimpleBlockItem("location_barrier", LOCATION_BARRIER);
    public static final DeferredItem<RecombobulatorItem> RECOMBOBULATOR = ITEMS.register("recombobulator", RecombobulatorItem::new);
    public static final DeferredItem<ReforgeSlotExpanderItem> REFORGE_SLOT_EXPANDER = ITEMS.register("reforge_slot_expander", ReforgeSlotExpanderItem::new);
    public static final DeferredItem<ReforgeStoneItem> REFORGE_STONE_TEMPERED = ITEMS.register("reforge_stone_tempered", () -> new ReforgeStoneItem("tempered"));
    public static final DeferredItem<ReforgeStoneItem> REFORGE_STONE_ARCANE = ITEMS.register("reforge_stone_arcane", () -> new ReforgeStoneItem("arcane"));
    public static final DeferredItem<ReforgeStoneItem> REFORGE_STONE_STURDY = ITEMS.register("reforge_stone_sturdy", () -> new ReforgeStoneItem("sturdy"));
    public static final DeferredItem<ReforgeStoneItem> REFORGE_STONE_BALANCED = ITEMS.register("reforge_stone_balanced", () -> new ReforgeStoneItem("balanced"));
    public static final DeferredItem<ReforgeStoneItem> REFORGE_STONE_SERRATED = ITEMS.register("reforge_stone_serrated", () -> new ReforgeStoneItem("serrated"));
    public static final DeferredItem<ReforgeStoneItem> REFORGE_STONE_SHADOWED = ITEMS.register("reforge_stone_shadowed", () -> new ReforgeStoneItem("shadowed"));
    public static final DeferredItem<ReforgeStoneItem> REFORGE_STONE_SHADOWED_ADVANCED = ITEMS.register("reforge_stone_shadowed_advanced", () -> new ReforgeStoneItem("shadowed_advanced"));
    public static final DeferredItem<ReforgeStoneItem> REFORGE_STONE_FIERCE = ITEMS.register("reforge_stone_fierce", () -> new ReforgeStoneItem("fierce"));
    public static final DeferredItem<ReforgeStoneItem> REFORGE_STONE_BLOODTHIRSTY = ITEMS.register("reforge_stone_bloodthirsty", () -> new ReforgeStoneItem("bloodthirsty"));
    public static final DeferredItem<ReforgeStoneItem> REFORGE_STONE_TITANIC = ITEMS.register("reforge_stone_titanic", () -> new ReforgeStoneItem("titanic"));
    public static final DeferredItem<ReforgeStoneItem> REFORGE_STONE_BASTION = ITEMS.register("reforge_stone_bastion", () -> new ReforgeStoneItem("bastion"));
    public static final DeferredItem<ReforgeStoneItem> REFORGE_STONE_WISE = ITEMS.register("reforge_stone_wise", () -> new ReforgeStoneItem("wise"));
    public static final DeferredItem<ReforgeStoneItem> REFORGE_STONE_CATACLYSMIC = ITEMS.register("reforge_stone_cataclysmic", () -> new ReforgeStoneItem("cataclysmic"));
    public static final DeferredItem<ReforgeStoneItem> REFORGE_STONE_QUICKENED = ITEMS.register("reforge_stone_quickened", () -> new ReforgeStoneItem("quickened"));
    public static final DeferredItem<ReforgeStoneItem> REFORGE_STONE_BLESSED = ITEMS.register("reforge_stone_blessed", () -> new ReforgeStoneItem("blessed"));
    public static final DeferredItem<ReforgeStoneItem> REFORGE_STONE_BLIGHTED = ITEMS.register("reforge_stone_blighted", () -> new ReforgeStoneItem("blighted"));
    public static final DeferredItem<ReforgeStoneItem> REFORGE_STONE_VENOMOUS = ITEMS.register("reforge_stone_venomous", () -> new ReforgeStoneItem("venomous"));
    public static final DeferredItem<LocationBarrierWandItem> LOCATION_BARRIER_WAND = ITEMS.register("location_barrier_wand", LocationBarrierWandItem::new);
    public static final DeferredItem<SoulXpShardItem> SOUL_XP_SHARD = ITEMS.register("soul_xp_shard", SoulXpShardItem::new);
    public static final DeferredItem<TwinBogIronFangsItem> TWIN_BOG_IRON_FANGS = ITEMS.register("twin_bog_iron_fangs", TwinBogIronFangsItem::new);
    public static final DeferredItem<TwinBogIronFangsOffhandItem> TWIN_BOG_IRON_FANGS_OFFHAND = ITEMS.register("twin_bog_iron_fangs_offhand", TwinBogIronFangsOffhandItem::new);
    public static final DeferredItem<com.swampwanderer.item.ShadowTantoItem> SHADOW_TANTO = ITEMS.register("shadow_tanto", com.swampwanderer.item.ShadowTantoItem::new);
    public static final DeferredItem<com.swampwanderer.item.GladiatorHatchetsItem> GLADIATOR_HATCHETS = ITEMS.register("gladiator_hatchets", com.swampwanderer.item.GladiatorHatchetsItem::new);
    public static final DeferredItem<com.swampwanderer.item.GoblinSlayerPartisanItem> GOBLIN_SLAYER_PARTISAN = ITEMS.register("goblin_slayer_partisan", com.swampwanderer.item.GoblinSlayerPartisanItem::new);
    public static final DeferredItem<Item> GOBLIN_SLAYER_SHIELD = ITEMS.register("goblin_slayer_shield", () -> new Item(new Item.Properties().stacksTo(1)));
    public static final DeferredItem<LichBlackKatanaItem> LICH_BLACK_KATANA = ITEMS.register("lich_black_katana", LichBlackKatanaItem::new);
    public static final DeferredItem<ChimeraYamatoItem> CHIMERA_YAMATO = ITEMS.register("chimera_yamato", ChimeraYamatoItem::new);
    public static final DeferredItem<Item> CHIMERA_YAMATO_SAYA = ITEMS.register("chimera_yamato_saya", () -> new Item(new Item.Properties().stacksTo(1)));
    public static final DeferredItem<BloodsandBastionItem> BLOODSAND_BASTION = ITEMS.register("bloodsand_bastion", BloodsandBastionItem::new);
    public static final DeferredItem<HiveCrookItem> HIVE_CROOK = ITEMS.register("hive_crook", HiveCrookItem::new);
    public static final DeferredItem<LichWalkerRevolverItem> LICH_WALKER_REVOLVER = ITEMS.register("lich_walker_revolver", LichWalkerRevolverItem::new);
    public static final DeferredItem<ForgottenCrownMaskItem> FORGOTTEN_CROWN_MASK = ITEMS.register("forgotten_crown_mask", ForgottenCrownMaskItem::new);
    public static final DeferredItem<GrabGauntletItem> GRAB_GAUNTLET = ITEMS.register("grab_gauntlet", () -> new GrabGauntletItem(false));
    public static final DeferredItem<GrabGauntletItem> GRAB_GAUNTLET_NO_DAMAGE = ITEMS.register("grab_gauntlet_no_damage", () -> new GrabGauntletItem(true));
    public static final DeferredItem<ShadowAssassinArmorItem> SHADOW_ASSASSIN_T1_HELMET = ITEMS.register("shadow_assassin_t1_helmet", () -> new ShadowAssassinArmorItem(SHADOW_ASSASSIN_MATERIAL, ArmorItem.Type.HELMET, 1));
    public static final DeferredItem<ShadowAssassinArmorItem> SHADOW_ASSASSIN_T1_CHESTPLATE = ITEMS.register("shadow_assassin_t1_chestplate", () -> new ShadowAssassinArmorItem(SHADOW_ASSASSIN_MATERIAL, ArmorItem.Type.CHESTPLATE, 1));
    public static final DeferredItem<ShadowAssassinArmorItem> SHADOW_ASSASSIN_T1_LEGGINGS = ITEMS.register("shadow_assassin_t1_leggings", () -> new ShadowAssassinArmorItem(SHADOW_ASSASSIN_MATERIAL, ArmorItem.Type.LEGGINGS, 1));
    public static final DeferredItem<ShadowAssassinArmorItem> SHADOW_ASSASSIN_T1_BOOTS = ITEMS.register("shadow_assassin_t1_boots", () -> new ShadowAssassinArmorItem(SHADOW_ASSASSIN_MATERIAL, ArmorItem.Type.BOOTS, 1));
    public static final DeferredItem<ShadowAssassinArmorItem> SHADOW_ASSASSIN_T2_HELMET = ITEMS.register("shadow_assassin_t2_helmet", () -> new ShadowAssassinArmorItem(SHADOW_ASSASSIN_MATERIAL, ArmorItem.Type.HELMET, 2));
    public static final DeferredItem<ShadowAssassinArmorItem> SHADOW_ASSASSIN_T2_CHESTPLATE = ITEMS.register("shadow_assassin_t2_chestplate", () -> new ShadowAssassinArmorItem(SHADOW_ASSASSIN_MATERIAL, ArmorItem.Type.CHESTPLATE, 2));
    public static final DeferredItem<ShadowAssassinArmorItem> SHADOW_ASSASSIN_T2_LEGGINGS = ITEMS.register("shadow_assassin_t2_leggings", () -> new ShadowAssassinArmorItem(SHADOW_ASSASSIN_MATERIAL, ArmorItem.Type.LEGGINGS, 2));
    public static final DeferredItem<ShadowAssassinArmorItem> SHADOW_ASSASSIN_T2_BOOTS = ITEMS.register("shadow_assassin_t2_boots", () -> new ShadowAssassinArmorItem(SHADOW_ASSASSIN_MATERIAL, ArmorItem.Type.BOOTS, 2));
    public static final DeferredItem<ShadowAssassinArmorItem> SHADOW_ASSASSIN_T3_HELMET = ITEMS.register("shadow_assassin_t3_helmet", () -> new ShadowAssassinArmorItem(SHADOW_ASSASSIN_MATERIAL, ArmorItem.Type.HELMET, 3));
    public static final DeferredItem<ShadowAssassinArmorItem> SHADOW_ASSASSIN_T3_CHESTPLATE = ITEMS.register("shadow_assassin_t3_chestplate", () -> new ShadowAssassinArmorItem(SHADOW_ASSASSIN_MATERIAL, ArmorItem.Type.CHESTPLATE, 3));
    public static final DeferredItem<ShadowAssassinArmorItem> SHADOW_ASSASSIN_T3_LEGGINGS = ITEMS.register("shadow_assassin_t3_leggings", () -> new ShadowAssassinArmorItem(SHADOW_ASSASSIN_MATERIAL, ArmorItem.Type.LEGGINGS, 3));
    public static final DeferredItem<ShadowAssassinArmorItem> SHADOW_ASSASSIN_T3_BOOTS = ITEMS.register("shadow_assassin_t3_boots", () -> new ShadowAssassinArmorItem(SHADOW_ASSASSIN_MATERIAL, ArmorItem.Type.BOOTS, 3));
    public static final DeferredItem<WayfarerWarriorArmorItem> WAYFARER_WARRIOR_HELMET = ITEMS.register("wayfarer_warrior_helmet", () -> new WayfarerWarriorArmorItem(WAYFARER_WARRIOR_MATERIAL, ArmorItem.Type.HELMET));
    public static final DeferredItem<WayfarerWarriorArmorItem> WAYFARER_WARRIOR_CHESTPLATE = ITEMS.register("wayfarer_warrior_chestplate", () -> new WayfarerWarriorArmorItem(WAYFARER_WARRIOR_MATERIAL, ArmorItem.Type.CHESTPLATE));
    public static final DeferredItem<WayfarerWarriorArmorItem> WAYFARER_WARRIOR_LEGGINGS = ITEMS.register("wayfarer_warrior_leggings", () -> new WayfarerWarriorArmorItem(WAYFARER_WARRIOR_MATERIAL, ArmorItem.Type.LEGGINGS));
    public static final DeferredItem<WayfarerWarriorArmorItem> WAYFARER_WARRIOR_BOOTS = ITEMS.register("wayfarer_warrior_boots", () -> new WayfarerWarriorArmorItem(WAYFARER_WARRIOR_MATERIAL, ArmorItem.Type.BOOTS));
    public static final DeferredItem<LoreMaterialItem> SWAMP_ALLOY_INGOT = ITEMS.register("swamp_alloy_ingot", () -> new LoreMaterialItem(net.minecraft.world.item.Rarity.EPIC, "tooltip.swampwanderer.swamp_alloy_ingot.lore"));
    public static final DeferredItem<LoreMaterialItem> CURSED_SWAMP_ROOTS = ITEMS.register("cursed_swamp_roots", () -> new LoreMaterialItem(net.minecraft.world.item.Rarity.EPIC, "tooltip.swampwanderer.cursed_swamp_roots.lore"));
    public static final DeferredItem<LoreMaterialItem> LICH_PHYLACTERY_SHARD = ITEMS.register("lich_phylactery_shard", () -> new LoreMaterialItem(net.minecraft.world.item.Rarity.EPIC, "tooltip.swampwanderer.lich_phylactery_shard.lore"));
    public static final DeferredItem<LoreMaterialItem> NECROPOLIS_ASH = ITEMS.register("necropolis_ash", () -> new LoreMaterialItem(net.minecraft.world.item.Rarity.EPIC, "tooltip.swampwanderer.necropolis_ash.lore"));
    public static final DeferredItem<BlightShroudArmorItem> BLIGHT_SHROUD_T1_HELMET = ITEMS.register("blight_shroud_t1_helmet", () -> new BlightShroudArmorItem(BLIGHT_SHROUD_MATERIAL, ArmorItem.Type.HELMET, 1));
    public static final DeferredItem<BlightShroudArmorItem> BLIGHT_SHROUD_T1_CHESTPLATE = ITEMS.register("blight_shroud_t1_chestplate", () -> new BlightShroudArmorItem(BLIGHT_SHROUD_MATERIAL, ArmorItem.Type.CHESTPLATE, 1));
    public static final DeferredItem<BlightShroudArmorItem> BLIGHT_SHROUD_T1_LEGGINGS = ITEMS.register("blight_shroud_t1_leggings", () -> new BlightShroudArmorItem(BLIGHT_SHROUD_MATERIAL, ArmorItem.Type.LEGGINGS, 1));
    public static final DeferredItem<BlightShroudArmorItem> BLIGHT_SHROUD_T1_BOOTS = ITEMS.register("blight_shroud_t1_boots", () -> new BlightShroudArmorItem(BLIGHT_SHROUD_MATERIAL, ArmorItem.Type.BOOTS, 1));
    public static final DeferredItem<BlightShroudArmorItem> BLIGHT_SHROUD_T2_HELMET = ITEMS.register("blight_shroud_t2_helmet", () -> new BlightShroudArmorItem(BLIGHT_SHROUD_T2_MATERIAL, ArmorItem.Type.HELMET, 2));
    public static final DeferredItem<BlightShroudArmorItem> BLIGHT_SHROUD_T2_CHESTPLATE = ITEMS.register("blight_shroud_t2_chestplate", () -> new BlightShroudArmorItem(BLIGHT_SHROUD_T2_MATERIAL, ArmorItem.Type.CHESTPLATE, 2));
    public static final DeferredItem<BlightShroudArmorItem> BLIGHT_SHROUD_T2_LEGGINGS = ITEMS.register("blight_shroud_t2_leggings", () -> new BlightShroudArmorItem(BLIGHT_SHROUD_T2_MATERIAL, ArmorItem.Type.LEGGINGS, 2));
    public static final DeferredItem<BlightShroudArmorItem> BLIGHT_SHROUD_T2_BOOTS = ITEMS.register("blight_shroud_t2_boots", () -> new BlightShroudArmorItem(BLIGHT_SHROUD_T2_MATERIAL, ArmorItem.Type.BOOTS, 2));
    public static final DeferredItem<ClassGeoArmorItem> PLAGUE_ALCHEMIST_T1_HELMET = ITEMS.register("plague_alchemist_t1_helmet", () -> new ClassGeoArmorItem(PLAGUE_ALCHEMIST_MATERIAL, ArmorItem.Type.HELMET, ClassGeoArmorItem.ArmorRole.ALCHEMIST, 1));
    public static final DeferredItem<ClassGeoArmorItem> PLAGUE_ALCHEMIST_T1_CHESTPLATE = ITEMS.register("plague_alchemist_t1_chestplate", () -> new ClassGeoArmorItem(PLAGUE_ALCHEMIST_MATERIAL, ArmorItem.Type.CHESTPLATE, ClassGeoArmorItem.ArmorRole.ALCHEMIST, 1));
    public static final DeferredItem<ClassGeoArmorItem> PLAGUE_ALCHEMIST_T1_LEGGINGS = ITEMS.register("plague_alchemist_t1_leggings", () -> new ClassGeoArmorItem(PLAGUE_ALCHEMIST_MATERIAL, ArmorItem.Type.LEGGINGS, ClassGeoArmorItem.ArmorRole.ALCHEMIST, 1));
    public static final DeferredItem<ClassGeoArmorItem> PLAGUE_ALCHEMIST_T1_BOOTS = ITEMS.register("plague_alchemist_t1_boots", () -> new ClassGeoArmorItem(PLAGUE_ALCHEMIST_MATERIAL, ArmorItem.Type.BOOTS, ClassGeoArmorItem.ArmorRole.ALCHEMIST, 1));
    public static final DeferredItem<ClassGeoArmorItem> PLAGUE_ALCHEMIST_T2_HELMET = ITEMS.register("plague_alchemist_t2_helmet", () -> new ClassGeoArmorItem(PLAGUE_ALCHEMIST_MATERIAL, ArmorItem.Type.HELMET, ClassGeoArmorItem.ArmorRole.ALCHEMIST, 2));
    public static final DeferredItem<ClassGeoArmorItem> PLAGUE_ALCHEMIST_T2_CHESTPLATE = ITEMS.register("plague_alchemist_t2_chestplate", () -> new ClassGeoArmorItem(PLAGUE_ALCHEMIST_MATERIAL, ArmorItem.Type.CHESTPLATE, ClassGeoArmorItem.ArmorRole.ALCHEMIST, 2));
    public static final DeferredItem<ClassGeoArmorItem> PLAGUE_ALCHEMIST_T2_LEGGINGS = ITEMS.register("plague_alchemist_t2_leggings", () -> new ClassGeoArmorItem(PLAGUE_ALCHEMIST_MATERIAL, ArmorItem.Type.LEGGINGS, ClassGeoArmorItem.ArmorRole.ALCHEMIST, 2));
    public static final DeferredItem<ClassGeoArmorItem> PLAGUE_ALCHEMIST_T2_BOOTS = ITEMS.register("plague_alchemist_t2_boots", () -> new ClassGeoArmorItem(PLAGUE_ALCHEMIST_MATERIAL, ArmorItem.Type.BOOTS, ClassGeoArmorItem.ArmorRole.ALCHEMIST, 2));
    public static final DeferredItem<ClassGeoArmorItem> PLAGUE_ALCHEMIST_T3_HELMET = ITEMS.register("plague_alchemist_t3_helmet", () -> new ClassGeoArmorItem(PLAGUE_ALCHEMIST_MATERIAL, ArmorItem.Type.HELMET, ClassGeoArmorItem.ArmorRole.ALCHEMIST, 3));
    public static final DeferredItem<ClassGeoArmorItem> PLAGUE_ALCHEMIST_T3_CHESTPLATE = ITEMS.register("plague_alchemist_t3_chestplate", () -> new ClassGeoArmorItem(PLAGUE_ALCHEMIST_MATERIAL, ArmorItem.Type.CHESTPLATE, ClassGeoArmorItem.ArmorRole.ALCHEMIST, 3));
    public static final DeferredItem<ClassGeoArmorItem> PLAGUE_ALCHEMIST_T3_LEGGINGS = ITEMS.register("plague_alchemist_t3_leggings", () -> new ClassGeoArmorItem(PLAGUE_ALCHEMIST_MATERIAL, ArmorItem.Type.LEGGINGS, ClassGeoArmorItem.ArmorRole.ALCHEMIST, 3));
    public static final DeferredItem<ClassGeoArmorItem> PLAGUE_ALCHEMIST_T3_BOOTS = ITEMS.register("plague_alchemist_t3_boots", () -> new ClassGeoArmorItem(PLAGUE_ALCHEMIST_MATERIAL, ArmorItem.Type.BOOTS, ClassGeoArmorItem.ArmorRole.ALCHEMIST, 3));
    public static final DeferredItem<ClassGeoArmorItem> SANCTUARY_HEALER_T1_HELMET = ITEMS.register("sanctuary_healer_t1_helmet", () -> new ClassGeoArmorItem(SANCTUARY_HEALER_MATERIAL, ArmorItem.Type.HELMET, ClassGeoArmorItem.ArmorRole.HEALER, 1));
    public static final DeferredItem<ClassGeoArmorItem> SANCTUARY_HEALER_T1_CHESTPLATE = ITEMS.register("sanctuary_healer_t1_chestplate", () -> new ClassGeoArmorItem(SANCTUARY_HEALER_MATERIAL, ArmorItem.Type.CHESTPLATE, ClassGeoArmorItem.ArmorRole.HEALER, 1));
    public static final DeferredItem<ClassGeoArmorItem> SANCTUARY_HEALER_T1_LEGGINGS = ITEMS.register("sanctuary_healer_t1_leggings", () -> new ClassGeoArmorItem(SANCTUARY_HEALER_MATERIAL, ArmorItem.Type.LEGGINGS, ClassGeoArmorItem.ArmorRole.HEALER, 1));
    public static final DeferredItem<ClassGeoArmorItem> SANCTUARY_HEALER_T1_BOOTS = ITEMS.register("sanctuary_healer_t1_boots", () -> new ClassGeoArmorItem(SANCTUARY_HEALER_MATERIAL, ArmorItem.Type.BOOTS, ClassGeoArmorItem.ArmorRole.HEALER, 1));
    public static final DeferredItem<ClassGeoArmorItem> SANCTUARY_HEALER_T2_HELMET = ITEMS.register("sanctuary_healer_t2_helmet", () -> new ClassGeoArmorItem(SANCTUARY_HEALER_MATERIAL, ArmorItem.Type.HELMET, ClassGeoArmorItem.ArmorRole.HEALER, 2));
    public static final DeferredItem<ClassGeoArmorItem> SANCTUARY_HEALER_T2_CHESTPLATE = ITEMS.register("sanctuary_healer_t2_chestplate", () -> new ClassGeoArmorItem(SANCTUARY_HEALER_MATERIAL, ArmorItem.Type.CHESTPLATE, ClassGeoArmorItem.ArmorRole.HEALER, 2));
    public static final DeferredItem<ClassGeoArmorItem> SANCTUARY_HEALER_T2_LEGGINGS = ITEMS.register("sanctuary_healer_t2_leggings", () -> new ClassGeoArmorItem(SANCTUARY_HEALER_MATERIAL, ArmorItem.Type.LEGGINGS, ClassGeoArmorItem.ArmorRole.HEALER, 2));
    public static final DeferredItem<ClassGeoArmorItem> SANCTUARY_HEALER_T2_BOOTS = ITEMS.register("sanctuary_healer_t2_boots", () -> new ClassGeoArmorItem(SANCTUARY_HEALER_MATERIAL, ArmorItem.Type.BOOTS, ClassGeoArmorItem.ArmorRole.HEALER, 2));
    public static final DeferredItem<ClassGeoArmorItem> SANCTUARY_HEALER_T3_HELMET = ITEMS.register("sanctuary_healer_t3_helmet", () -> new ClassGeoArmorItem(SANCTUARY_HEALER_MATERIAL, ArmorItem.Type.HELMET, ClassGeoArmorItem.ArmorRole.HEALER, 3));
    public static final DeferredItem<ClassGeoArmorItem> SANCTUARY_HEALER_T3_CHESTPLATE = ITEMS.register("sanctuary_healer_t3_chestplate", () -> new ClassGeoArmorItem(SANCTUARY_HEALER_MATERIAL, ArmorItem.Type.CHESTPLATE, ClassGeoArmorItem.ArmorRole.HEALER, 3));
    public static final DeferredItem<ClassGeoArmorItem> SANCTUARY_HEALER_T3_LEGGINGS = ITEMS.register("sanctuary_healer_t3_leggings", () -> new ClassGeoArmorItem(SANCTUARY_HEALER_MATERIAL, ArmorItem.Type.LEGGINGS, ClassGeoArmorItem.ArmorRole.HEALER, 3));
    public static final DeferredItem<ClassGeoArmorItem> SANCTUARY_HEALER_T3_BOOTS = ITEMS.register("sanctuary_healer_t3_boots", () -> new ClassGeoArmorItem(SANCTUARY_HEALER_MATERIAL, ArmorItem.Type.BOOTS, ClassGeoArmorItem.ArmorRole.HEALER, 3));
    public static final DeferredItem<ApprenticeMageArmorItem> APPRENTICE_MAGE_HELMET = ITEMS.register("apprentice_mage_helmet", () -> new ApprenticeMageArmorItem(APPRENTICE_MAGE_MATERIAL, ArmorItem.Type.HELMET));
    public static final DeferredItem<ApprenticeMageArmorItem> APPRENTICE_MAGE_CHESTPLATE = ITEMS.register("apprentice_mage_chestplate", () -> new ApprenticeMageArmorItem(APPRENTICE_MAGE_MATERIAL, ArmorItem.Type.CHESTPLATE));
    public static final DeferredItem<ApprenticeMageArmorItem> APPRENTICE_MAGE_LEGGINGS = ITEMS.register("apprentice_mage_leggings", () -> new ApprenticeMageArmorItem(APPRENTICE_MAGE_MATERIAL, ArmorItem.Type.LEGGINGS));
    public static final DeferredItem<ApprenticeMageArmorItem> APPRENTICE_MAGE_BOOTS = ITEMS.register("apprentice_mage_boots", () -> new ApprenticeMageArmorItem(APPRENTICE_MAGE_MATERIAL, ArmorItem.Type.BOOTS));
    public static final java.util.List<DeferredItem<ElementalMageArmorItem>> ELEMENTAL_ARMOR_ITEMS = registerElementalArmorSets();
    public static final DeferredItem<ElementalEndgameArmorItem> STORMWEAVER_HELMET = ITEMS.register("stormweaver_helmet", () -> new ElementalEndgameArmorItem(ELECTROMANCER_MATERIAL, ArmorItem.Type.HELMET, ElementalEndgameArmorItem.EndgameTier.STORMWEAVER));
    public static final DeferredItem<ElementalEndgameArmorItem> STORMWEAVER_CHESTPLATE = ITEMS.register("stormweaver_chestplate", () -> new ElementalEndgameArmorItem(ELECTROMANCER_MATERIAL, ArmorItem.Type.CHESTPLATE, ElementalEndgameArmorItem.EndgameTier.STORMWEAVER));
    public static final DeferredItem<ElementalEndgameArmorItem> STORMWEAVER_LEGGINGS = ITEMS.register("stormweaver_leggings", () -> new ElementalEndgameArmorItem(ELECTROMANCER_MATERIAL, ArmorItem.Type.LEGGINGS, ElementalEndgameArmorItem.EndgameTier.STORMWEAVER));
    public static final DeferredItem<ElementalEndgameArmorItem> STORMWEAVER_BOOTS = ITEMS.register("stormweaver_boots", () -> new ElementalEndgameArmorItem(ELECTROMANCER_MATERIAL, ArmorItem.Type.BOOTS, ElementalEndgameArmorItem.EndgameTier.STORMWEAVER));
    public static final DeferredItem<ElementalEndgameArmorItem> HIGH_VOLTAGE_PARAGON_HELMET = ITEMS.register("high_voltage_paragon_helmet", () -> new ElementalEndgameArmorItem(ELECTROMANCER_MATERIAL, ArmorItem.Type.HELMET, ElementalEndgameArmorItem.EndgameTier.HIGH_VOLTAGE_PARAGON));
    public static final DeferredItem<ElementalEndgameArmorItem> HIGH_VOLTAGE_PARAGON_CHESTPLATE = ITEMS.register("high_voltage_paragon_chestplate", () -> new ElementalEndgameArmorItem(ELECTROMANCER_MATERIAL, ArmorItem.Type.CHESTPLATE, ElementalEndgameArmorItem.EndgameTier.HIGH_VOLTAGE_PARAGON));
    public static final DeferredItem<ElementalEndgameArmorItem> HIGH_VOLTAGE_PARAGON_LEGGINGS = ITEMS.register("high_voltage_paragon_leggings", () -> new ElementalEndgameArmorItem(ELECTROMANCER_MATERIAL, ArmorItem.Type.LEGGINGS, ElementalEndgameArmorItem.EndgameTier.HIGH_VOLTAGE_PARAGON));
    public static final DeferredItem<ElementalEndgameArmorItem> HIGH_VOLTAGE_PARAGON_BOOTS = ITEMS.register("high_voltage_paragon_boots", () -> new ElementalEndgameArmorItem(ELECTROMANCER_MATERIAL, ArmorItem.Type.BOOTS, ElementalEndgameArmorItem.EndgameTier.HIGH_VOLTAGE_PARAGON));
    public static final DeferredItem<ElementalEndgameArmorItem> CINDERWEAVER_HELMET = ITEMS.register("cinderweaver_helmet", () -> new ElementalEndgameArmorItem(PYROMANCER_MATERIAL, ArmorItem.Type.HELMET, ElementalEndgameArmorItem.EndgameTier.CINDERWEAVER));
    public static final DeferredItem<ElementalEndgameArmorItem> CINDERWEAVER_CHESTPLATE = ITEMS.register("cinderweaver_chestplate", () -> new ElementalEndgameArmorItem(PYROMANCER_MATERIAL, ArmorItem.Type.CHESTPLATE, ElementalEndgameArmorItem.EndgameTier.CINDERWEAVER));
    public static final DeferredItem<ElementalEndgameArmorItem> CINDERWEAVER_LEGGINGS = ITEMS.register("cinderweaver_leggings", () -> new ElementalEndgameArmorItem(PYROMANCER_MATERIAL, ArmorItem.Type.LEGGINGS, ElementalEndgameArmorItem.EndgameTier.CINDERWEAVER));
    public static final DeferredItem<ElementalEndgameArmorItem> CINDERWEAVER_BOOTS = ITEMS.register("cinderweaver_boots", () -> new ElementalEndgameArmorItem(PYROMANCER_MATERIAL, ArmorItem.Type.BOOTS, ElementalEndgameArmorItem.EndgameTier.CINDERWEAVER));
    public static final DeferredItem<ElementalEndgameArmorItem> INFERNAL_PARAGON_HELMET = ITEMS.register("infernal_paragon_helmet", () -> new ElementalEndgameArmorItem(PYROMANCER_MATERIAL, ArmorItem.Type.HELMET, ElementalEndgameArmorItem.EndgameTier.INFERNAL_PARAGON));
    public static final DeferredItem<ElementalEndgameArmorItem> INFERNAL_PARAGON_CHESTPLATE = ITEMS.register("infernal_paragon_chestplate", () -> new ElementalEndgameArmorItem(PYROMANCER_MATERIAL, ArmorItem.Type.CHESTPLATE, ElementalEndgameArmorItem.EndgameTier.INFERNAL_PARAGON));
    public static final DeferredItem<ElementalEndgameArmorItem> INFERNAL_PARAGON_LEGGINGS = ITEMS.register("infernal_paragon_leggings", () -> new ElementalEndgameArmorItem(PYROMANCER_MATERIAL, ArmorItem.Type.LEGGINGS, ElementalEndgameArmorItem.EndgameTier.INFERNAL_PARAGON));
    public static final DeferredItem<ElementalEndgameArmorItem> INFERNAL_PARAGON_BOOTS = ITEMS.register("infernal_paragon_boots", () -> new ElementalEndgameArmorItem(PYROMANCER_MATERIAL, ArmorItem.Type.BOOTS, ElementalEndgameArmorItem.EndgameTier.INFERNAL_PARAGON));
    public static final DeferredItem<ElementalEndgameArmorItem> FROSTWEAVER_HELMET = ITEMS.register("frostweaver_helmet", () -> new ElementalEndgameArmorItem(CRYOMANCER_MATERIAL, ArmorItem.Type.HELMET, ElementalEndgameArmorItem.EndgameTier.FROSTWEAVER));
    public static final DeferredItem<ElementalEndgameArmorItem> FROSTWEAVER_CHESTPLATE = ITEMS.register("frostweaver_chestplate", () -> new ElementalEndgameArmorItem(CRYOMANCER_MATERIAL, ArmorItem.Type.CHESTPLATE, ElementalEndgameArmorItem.EndgameTier.FROSTWEAVER));
    public static final DeferredItem<ElementalEndgameArmorItem> FROSTWEAVER_LEGGINGS = ITEMS.register("frostweaver_leggings", () -> new ElementalEndgameArmorItem(CRYOMANCER_MATERIAL, ArmorItem.Type.LEGGINGS, ElementalEndgameArmorItem.EndgameTier.FROSTWEAVER));
    public static final DeferredItem<ElementalEndgameArmorItem> FROSTWEAVER_BOOTS = ITEMS.register("frostweaver_boots", () -> new ElementalEndgameArmorItem(CRYOMANCER_MATERIAL, ArmorItem.Type.BOOTS, ElementalEndgameArmorItem.EndgameTier.FROSTWEAVER));
    public static final DeferredItem<ElementalEndgameArmorItem> GLACIAL_PARAGON_HELMET = ITEMS.register("glacial_paragon_helmet", () -> new ElementalEndgameArmorItem(CRYOMANCER_MATERIAL, ArmorItem.Type.HELMET, ElementalEndgameArmorItem.EndgameTier.GLACIAL_PARAGON));
    public static final DeferredItem<ElementalEndgameArmorItem> GLACIAL_PARAGON_CHESTPLATE = ITEMS.register("glacial_paragon_chestplate", () -> new ElementalEndgameArmorItem(CRYOMANCER_MATERIAL, ArmorItem.Type.CHESTPLATE, ElementalEndgameArmorItem.EndgameTier.GLACIAL_PARAGON));
    public static final DeferredItem<ElementalEndgameArmorItem> GLACIAL_PARAGON_LEGGINGS = ITEMS.register("glacial_paragon_leggings", () -> new ElementalEndgameArmorItem(CRYOMANCER_MATERIAL, ArmorItem.Type.LEGGINGS, ElementalEndgameArmorItem.EndgameTier.GLACIAL_PARAGON));
    public static final DeferredItem<ElementalEndgameArmorItem> GLACIAL_PARAGON_BOOTS = ITEMS.register("glacial_paragon_boots", () -> new ElementalEndgameArmorItem(CRYOMANCER_MATERIAL, ArmorItem.Type.BOOTS, ElementalEndgameArmorItem.EndgameTier.GLACIAL_PARAGON));
    public static final DeferredItem<ElementalEndgameArmorItem> DAWNWEAVER_HELMET = ITEMS.register("dawnweaver_helmet", () -> new ElementalEndgameArmorItem(SANCTUARY_HEALER_MATERIAL, ArmorItem.Type.HELMET, ElementalEndgameArmorItem.EndgameTier.DAWNWEAVER));
    public static final DeferredItem<ElementalEndgameArmorItem> DAWNWEAVER_CHESTPLATE = ITEMS.register("dawnweaver_chestplate", () -> new ElementalEndgameArmorItem(SANCTUARY_HEALER_MATERIAL, ArmorItem.Type.CHESTPLATE, ElementalEndgameArmorItem.EndgameTier.DAWNWEAVER));
    public static final DeferredItem<ElementalEndgameArmorItem> DAWNWEAVER_LEGGINGS = ITEMS.register("dawnweaver_leggings", () -> new ElementalEndgameArmorItem(SANCTUARY_HEALER_MATERIAL, ArmorItem.Type.LEGGINGS, ElementalEndgameArmorItem.EndgameTier.DAWNWEAVER));
    public static final DeferredItem<ElementalEndgameArmorItem> DAWNWEAVER_BOOTS = ITEMS.register("dawnweaver_boots", () -> new ElementalEndgameArmorItem(SANCTUARY_HEALER_MATERIAL, ArmorItem.Type.BOOTS, ElementalEndgameArmorItem.EndgameTier.DAWNWEAVER));
    public static final DeferredItem<ElementalEndgameArmorItem> CELESTIAL_PARAGON_HELMET = ITEMS.register("celestial_paragon_helmet", () -> new ElementalEndgameArmorItem(SANCTUARY_HEALER_MATERIAL, ArmorItem.Type.HELMET, ElementalEndgameArmorItem.EndgameTier.CELESTIAL_PARAGON));
    public static final DeferredItem<ElementalEndgameArmorItem> CELESTIAL_PARAGON_CHESTPLATE = ITEMS.register("celestial_paragon_chestplate", () -> new ElementalEndgameArmorItem(SANCTUARY_HEALER_MATERIAL, ArmorItem.Type.CHESTPLATE, ElementalEndgameArmorItem.EndgameTier.CELESTIAL_PARAGON));
    public static final DeferredItem<ElementalEndgameArmorItem> CELESTIAL_PARAGON_LEGGINGS = ITEMS.register("celestial_paragon_leggings", () -> new ElementalEndgameArmorItem(SANCTUARY_HEALER_MATERIAL, ArmorItem.Type.LEGGINGS, ElementalEndgameArmorItem.EndgameTier.CELESTIAL_PARAGON));
    public static final DeferredItem<ElementalEndgameArmorItem> CELESTIAL_PARAGON_BOOTS = ITEMS.register("celestial_paragon_boots", () -> new ElementalEndgameArmorItem(SANCTUARY_HEALER_MATERIAL, ArmorItem.Type.BOOTS, ElementalEndgameArmorItem.EndgameTier.CELESTIAL_PARAGON));
    public static final DeferredItem<ElementalEndgameArmorItem> VENOMWEAVER_HELMET = ITEMS.register("venomweaver_helmet", () -> new ElementalEndgameArmorItem(PLAGUE_ALCHEMIST_MATERIAL, ArmorItem.Type.HELMET, ElementalEndgameArmorItem.EndgameTier.VENOMWEAVER));
    public static final DeferredItem<ElementalEndgameArmorItem> VENOMWEAVER_CHESTPLATE = ITEMS.register("venomweaver_chestplate", () -> new ElementalEndgameArmorItem(PLAGUE_ALCHEMIST_MATERIAL, ArmorItem.Type.CHESTPLATE, ElementalEndgameArmorItem.EndgameTier.VENOMWEAVER));
    public static final DeferredItem<ElementalEndgameArmorItem> VENOMWEAVER_LEGGINGS = ITEMS.register("venomweaver_leggings", () -> new ElementalEndgameArmorItem(PLAGUE_ALCHEMIST_MATERIAL, ArmorItem.Type.LEGGINGS, ElementalEndgameArmorItem.EndgameTier.VENOMWEAVER));
    public static final DeferredItem<ElementalEndgameArmorItem> VENOMWEAVER_BOOTS = ITEMS.register("venomweaver_boots", () -> new ElementalEndgameArmorItem(PLAGUE_ALCHEMIST_MATERIAL, ArmorItem.Type.BOOTS, ElementalEndgameArmorItem.EndgameTier.VENOMWEAVER));
    public static final DeferredItem<ElementalEndgameArmorItem> PLAGUE_PARAGON_HELMET = ITEMS.register("plague_paragon_helmet", () -> new ElementalEndgameArmorItem(PLAGUE_ALCHEMIST_MATERIAL, ArmorItem.Type.HELMET, ElementalEndgameArmorItem.EndgameTier.PLAGUE_PARAGON));
    public static final DeferredItem<ElementalEndgameArmorItem> PLAGUE_PARAGON_CHESTPLATE = ITEMS.register("plague_paragon_chestplate", () -> new ElementalEndgameArmorItem(PLAGUE_ALCHEMIST_MATERIAL, ArmorItem.Type.CHESTPLATE, ElementalEndgameArmorItem.EndgameTier.PLAGUE_PARAGON));
    public static final DeferredItem<ElementalEndgameArmorItem> PLAGUE_PARAGON_LEGGINGS = ITEMS.register("plague_paragon_leggings", () -> new ElementalEndgameArmorItem(PLAGUE_ALCHEMIST_MATERIAL, ArmorItem.Type.LEGGINGS, ElementalEndgameArmorItem.EndgameTier.PLAGUE_PARAGON));
    public static final DeferredItem<ElementalEndgameArmorItem> PLAGUE_PARAGON_BOOTS = ITEMS.register("plague_paragon_boots", () -> new ElementalEndgameArmorItem(PLAGUE_ALCHEMIST_MATERIAL, ArmorItem.Type.BOOTS, ElementalEndgameArmorItem.EndgameTier.PLAGUE_PARAGON));
    public static final java.util.List<DeferredItem<WarriorSubclassArmorItem>> WARRIOR_SUBCLASS_ARMOR_ITEMS = registerWarriorSubclassArmorSets();

    private static java.util.List<DeferredItem<WarriorSubclassArmorItem>> registerWarriorSubclassArmorSets() {
        java.util.List<DeferredItem<WarriorSubclassArmorItem>> list = new java.util.ArrayList<>();
        ArmorItem.Type[] types = {ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE, ArmorItem.Type.LEGGINGS, ArmorItem.Type.BOOTS};
        String[] suffixes = {"helmet", "chestplate", "leggings", "boots"};
        for (WarriorSubclassArmorItem.WarriorSet set : WarriorSubclassArmorItem.WarriorSet.values()) {
            for (int i = 0; i < types.length; i++) {
                final ArmorItem.Type type = types[i];
                list.add(ITEMS.register(set.itemPrefix + "_" + suffixes[i], () -> new WarriorSubclassArmorItem(WAYFARER_WARRIOR_MATERIAL, type, set)));
            }
        }
        return java.util.List.copyOf(list);
    }

    private static java.util.List<DeferredItem<ElementalMageArmorItem>> registerElementalArmorSets() {
        java.util.List<DeferredItem<ElementalMageArmorItem>> list = new java.util.ArrayList<>();
        registerElementalSet(list, "pyromancer", PYROMANCER_MATERIAL, ElementalMageArmorItem.Element.PYROMANCER);
        registerElementalSet(list, "electromancer", ELECTROMANCER_MATERIAL, ElementalMageArmorItem.Element.ELECTROMANCER);
        registerElementalSet(list, "cryomancer", CRYOMANCER_MATERIAL, ElementalMageArmorItem.Element.CRYOMANCER);
        return java.util.List.copyOf(list);
    }

    private static void registerElementalSet(
        java.util.List<DeferredItem<ElementalMageArmorItem>> out,
        String prefix,
        DeferredHolder<ArmorMaterial, ArmorMaterial> mat,
        ElementalMageArmorItem.Element element
    ) {
        ArmorItem.Type[] types = {ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE, ArmorItem.Type.LEGGINGS, ArmorItem.Type.BOOTS};
        String[] suffixes = {"helmet", "chestplate", "leggings", "boots"};
        for (int tier = 1; tier <= 3; tier++) {
            final int t = tier;
            for (int i = 0; i < types.length; i++) {
                final ArmorItem.Type type = types[i];
                out.add(ITEMS.register(prefix + "_t" + t + "_" + suffixes[i], () -> new ElementalMageArmorItem(mat, type, element, t)));
            }
        }
    }
    public static final DeferredItem<DeferredSpawnEggItem> FORGOTTEN_SWAMP_WANDERER_SPAWN_EGG = ITEMS.register("forgotten_swamp_wanderer_spawn_egg", () -> new DeferredSpawnEggItem(FORGOTTEN_SWAMP_WANDERER, 1774608, 7220801, new Item.Properties()));
    public static final DeferredItem<DeferredSpawnEggItem> LICH_GUNSLINGER_SPAWN_EGG = ITEMS.register("lich_gunslinger_spawn_egg", () -> new DeferredSpawnEggItem(LICH_GUNSLINGER, 0x1A1516, 0xB81D24, new Item.Properties()));
    public static final DeferredItem<DeferredSpawnEggItem> SHADOW_ASSASSIN_SPAWN_EGG = ITEMS.register("shadow_assassin_spawn_egg", () -> new DeferredSpawnEggItem(SHADOW_ASSASSIN, 0x16131F, 0x7B3FE4, new Item.Properties()));
    public static final DeferredItem<DeferredSpawnEggItem> GLADIATOR_SPAWN_EGG = ITEMS.register("gladiator_spawn_egg", () -> new DeferredSpawnEggItem(GLADIATOR, 0x8A5A2B, 0xB82424, new Item.Properties()));
    public static final DeferredItem<DeferredSpawnEggItem> GOBLIN_SLAYER_SPAWN_EGG = ITEMS.register("goblin_slayer_spawn_egg", () -> new DeferredSpawnEggItem(GOBLIN_SLAYER, 0x3B4048, 0x8F1D24, new Item.Properties()));
    public static final DeferredItem<DeferredSpawnEggItem> TEST_DUMMY_1000_SPAWN_EGG = ITEMS.register("test_dummy_1000_spawn_egg", () -> new DeferredSpawnEggItem(TEST_DUMMY_1000, 0x4A7C59, 0xD4AF37, new Item.Properties()));
    public static final DeferredItem<DeferredSpawnEggItem> TEST_DUMMY_2000_SPAWN_EGG = ITEMS.register("test_dummy_2000_spawn_egg", () -> new DeferredSpawnEggItem(TEST_DUMMY_2000, 0x4A6B9E, 0xD4AF37, new Item.Properties()));
    public static final DeferredItem<DeferredSpawnEggItem> TEST_DUMMY_3000_SPAWN_EGG = ITEMS.register("test_dummy_3000_spawn_egg", () -> new DeferredSpawnEggItem(TEST_DUMMY_3000, 0x8E3B46, 0xD4AF37, new Item.Properties()));
    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> BOSSES_TAB = TABS.register("swampwanderer_bosses", () -> CreativeModeTab.builder()
        .title(Component.translatable("itemGroup.swampwanderer.bosses"))
        .icon(() -> new ItemStack(FORGOTTEN_SWAMP_WANDERER_SPAWN_EGG.get()))
        .displayItems((params, output) -> {
            output.accept(FORGOTTEN_SWAMP_WANDERER_SPAWN_EGG.get());
            output.accept(LICH_GUNSLINGER_SPAWN_EGG.get());
            output.accept(SHADOW_ASSASSIN_SPAWN_EGG.get());
            output.accept(GLADIATOR_SPAWN_EGG.get());
            output.accept(GOBLIN_SLAYER_SPAWN_EGG.get());
            output.accept(TWIN_BOG_IRON_FANGS.get());
            output.accept(SHADOW_TANTO.get());
            output.accept(GLADIATOR_HATCHETS.get());
            output.accept(GOBLIN_SLAYER_PARTISAN.get());
            output.accept(FORGOTTEN_CROWN_MASK.get());
            output.accept(LICH_BLACK_KATANA.get());
            output.accept(CHIMERA_YAMATO.get());
            output.accept(BLOODSAND_BASTION.get());
            output.accept(HIVE_CROOK.get());
            output.accept(GRAB_GAUNTLET.get());
            output.accept(GRAB_GAUNTLET_NO_DAMAGE.get());
        })
        .build());

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> WEAPONS_TAB = TABS.register("swampwanderer_weapons", () -> CreativeModeTab.builder()
        .title(Component.translatable("itemGroup.swampwanderer.weapons"))
        .icon(() -> new ItemStack(TWIN_BOG_IRON_FANGS.get()))
        .displayItems((params, output) -> {
            output.accept(TWIN_BOG_IRON_FANGS.get());
            output.accept(SHADOW_TANTO.get());
            output.accept(GLADIATOR_HATCHETS.get());
            output.accept(GOBLIN_SLAYER_PARTISAN.get());
            output.accept(LICH_BLACK_KATANA.get());
            output.accept(CHIMERA_YAMATO.get());
            output.accept(BLOODSAND_BASTION.get());
            output.accept(HIVE_CROOK.get());
        })
        .build());

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> ARMOR_TAB = TABS.register("swampwanderer_armor", () -> CreativeModeTab.builder()
        .title(Component.translatable("itemGroup.swampwanderer.armor"))
        .icon(() -> new ItemStack(SHADOW_ASSASSIN_T3_CHESTPLATE.get()))
        .displayItems((params, output) -> {
            output.accept(WAYFARER_WARRIOR_HELMET.get());
            output.accept(WAYFARER_WARRIOR_CHESTPLATE.get());
            output.accept(WAYFARER_WARRIOR_LEGGINGS.get());
            output.accept(WAYFARER_WARRIOR_BOOTS.get());
            output.accept(APPRENTICE_MAGE_HELMET.get());
            output.accept(APPRENTICE_MAGE_CHESTPLATE.get());
            output.accept(APPRENTICE_MAGE_LEGGINGS.get());
            output.accept(APPRENTICE_MAGE_BOOTS.get());
            output.accept(SHADOW_ASSASSIN_T1_HELMET.get());
            output.accept(SHADOW_ASSASSIN_T1_CHESTPLATE.get());
            output.accept(SHADOW_ASSASSIN_T1_LEGGINGS.get());
            output.accept(SHADOW_ASSASSIN_T1_BOOTS.get());
            output.accept(SHADOW_ASSASSIN_T2_HELMET.get());
            output.accept(SHADOW_ASSASSIN_T2_CHESTPLATE.get());
            output.accept(SHADOW_ASSASSIN_T2_LEGGINGS.get());
            output.accept(SHADOW_ASSASSIN_T2_BOOTS.get());
            output.accept(SHADOW_ASSASSIN_T3_HELMET.get());
            output.accept(SHADOW_ASSASSIN_T3_CHESTPLATE.get());
            output.accept(SHADOW_ASSASSIN_T3_LEGGINGS.get());
            output.accept(SHADOW_ASSASSIN_T3_BOOTS.get());
            output.accept(BLIGHT_SHROUD_T1_HELMET.get());
            output.accept(BLIGHT_SHROUD_T1_CHESTPLATE.get());
            output.accept(BLIGHT_SHROUD_T1_LEGGINGS.get());
            output.accept(BLIGHT_SHROUD_T1_BOOTS.get());
            output.accept(BLIGHT_SHROUD_T2_HELMET.get());
            output.accept(BLIGHT_SHROUD_T2_CHESTPLATE.get());
            output.accept(BLIGHT_SHROUD_T2_LEGGINGS.get());
            output.accept(BLIGHT_SHROUD_T2_BOOTS.get());
            output.accept(PLAGUE_ALCHEMIST_T1_HELMET.get());
            output.accept(PLAGUE_ALCHEMIST_T1_CHESTPLATE.get());
            output.accept(PLAGUE_ALCHEMIST_T1_LEGGINGS.get());
            output.accept(PLAGUE_ALCHEMIST_T1_BOOTS.get());
            output.accept(PLAGUE_ALCHEMIST_T2_HELMET.get());
            output.accept(PLAGUE_ALCHEMIST_T2_CHESTPLATE.get());
            output.accept(PLAGUE_ALCHEMIST_T2_LEGGINGS.get());
            output.accept(PLAGUE_ALCHEMIST_T2_BOOTS.get());
            output.accept(PLAGUE_ALCHEMIST_T3_HELMET.get());
            output.accept(PLAGUE_ALCHEMIST_T3_CHESTPLATE.get());
            output.accept(PLAGUE_ALCHEMIST_T3_LEGGINGS.get());
            output.accept(PLAGUE_ALCHEMIST_T3_BOOTS.get());
            output.accept(SANCTUARY_HEALER_T1_HELMET.get());
            output.accept(SANCTUARY_HEALER_T1_CHESTPLATE.get());
            output.accept(SANCTUARY_HEALER_T1_LEGGINGS.get());
            output.accept(SANCTUARY_HEALER_T1_BOOTS.get());
            output.accept(SANCTUARY_HEALER_T2_HELMET.get());
            output.accept(SANCTUARY_HEALER_T2_CHESTPLATE.get());
            output.accept(SANCTUARY_HEALER_T2_LEGGINGS.get());
            output.accept(SANCTUARY_HEALER_T2_BOOTS.get());
            output.accept(SANCTUARY_HEALER_T3_HELMET.get());
            output.accept(SANCTUARY_HEALER_T3_CHESTPLATE.get());
            output.accept(SANCTUARY_HEALER_T3_LEGGINGS.get());
            output.accept(SANCTUARY_HEALER_T3_BOOTS.get());
            ELEMENTAL_ARMOR_ITEMS.forEach(item -> output.accept(item.get()));
            output.accept(STORMWEAVER_HELMET.get());
            output.accept(STORMWEAVER_CHESTPLATE.get());
            output.accept(STORMWEAVER_LEGGINGS.get());
            output.accept(STORMWEAVER_BOOTS.get());
            output.accept(HIGH_VOLTAGE_PARAGON_HELMET.get());
            output.accept(HIGH_VOLTAGE_PARAGON_CHESTPLATE.get());
            output.accept(HIGH_VOLTAGE_PARAGON_LEGGINGS.get());
            output.accept(HIGH_VOLTAGE_PARAGON_BOOTS.get());
            output.accept(CINDERWEAVER_HELMET.get());
            output.accept(CINDERWEAVER_CHESTPLATE.get());
            output.accept(CINDERWEAVER_LEGGINGS.get());
            output.accept(CINDERWEAVER_BOOTS.get());
            output.accept(INFERNAL_PARAGON_HELMET.get());
            output.accept(INFERNAL_PARAGON_CHESTPLATE.get());
            output.accept(INFERNAL_PARAGON_LEGGINGS.get());
            output.accept(INFERNAL_PARAGON_BOOTS.get());
            output.accept(FROSTWEAVER_HELMET.get());
            output.accept(FROSTWEAVER_CHESTPLATE.get());
            output.accept(FROSTWEAVER_LEGGINGS.get());
            output.accept(FROSTWEAVER_BOOTS.get());
            output.accept(GLACIAL_PARAGON_HELMET.get());
            output.accept(GLACIAL_PARAGON_CHESTPLATE.get());
            output.accept(GLACIAL_PARAGON_LEGGINGS.get());
            output.accept(GLACIAL_PARAGON_BOOTS.get());
            output.accept(DAWNWEAVER_HELMET.get());
            output.accept(DAWNWEAVER_CHESTPLATE.get());
            output.accept(DAWNWEAVER_LEGGINGS.get());
            output.accept(DAWNWEAVER_BOOTS.get());
            output.accept(CELESTIAL_PARAGON_HELMET.get());
            output.accept(CELESTIAL_PARAGON_CHESTPLATE.get());
            output.accept(CELESTIAL_PARAGON_LEGGINGS.get());
            output.accept(CELESTIAL_PARAGON_BOOTS.get());
            output.accept(VENOMWEAVER_HELMET.get());
            output.accept(VENOMWEAVER_CHESTPLATE.get());
            output.accept(VENOMWEAVER_LEGGINGS.get());
            output.accept(VENOMWEAVER_BOOTS.get());
            output.accept(PLAGUE_PARAGON_HELMET.get());
            output.accept(PLAGUE_PARAGON_CHESTPLATE.get());
            output.accept(PLAGUE_PARAGON_LEGGINGS.get());
            output.accept(PLAGUE_PARAGON_BOOTS.get());
            WARRIOR_SUBCLASS_ARMOR_ITEMS.forEach(item -> output.accept(item.get()));
            output.accept(SWAMP_ALLOY_INGOT.get());
            output.accept(CURSED_SWAMP_ROOTS.get());
            output.accept(NECROPOLIS_ASH.get());
            output.accept(LICH_PHYLACTERY_SHARD.get());
        })
        .build());

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> REFORGES_TAB = TABS.register("swampwanderer_reforges", () -> CreativeModeTab.builder()
        .title(Component.translatable("itemGroup.swampwanderer.reforges"))
        .icon(() -> new ItemStack(REFORGE_STONE_SHADOWED_ADVANCED.get()))
        .displayItems((params, output) -> {
            output.accept(RECOMBOBULATOR.get());
            output.accept(REFORGE_SLOT_EXPANDER.get());
            output.accept(REFORGE_STONE_TEMPERED.get());
            output.accept(REFORGE_STONE_ARCANE.get());
            output.accept(REFORGE_STONE_STURDY.get());
            output.accept(REFORGE_STONE_BALANCED.get());
            output.accept(REFORGE_STONE_SERRATED.get());
            output.accept(REFORGE_STONE_SHADOWED.get());
            output.accept(REFORGE_STONE_SHADOWED_ADVANCED.get());
            output.accept(REFORGE_STONE_FIERCE.get());
            output.accept(REFORGE_STONE_BLOODTHIRSTY.get());
            output.accept(REFORGE_STONE_TITANIC.get());
            output.accept(REFORGE_STONE_BASTION.get());
            output.accept(REFORGE_STONE_WISE.get());
            output.accept(REFORGE_STONE_CATACLYSMIC.get());
            output.accept(REFORGE_STONE_QUICKENED.get());
            output.accept(REFORGE_STONE_BLESSED.get());
            output.accept(REFORGE_STONE_BLIGHTED.get());
            output.accept(REFORGE_STONE_VENOMOUS.get());
        })
        .build());

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> DEV_TAB = TABS.register("swampwanderer_dev", () -> CreativeModeTab.builder()
        .title(Component.translatable("itemGroup.swampwanderer.dev"))
        .icon(() -> new ItemStack(LOCATION_BARRIER_WAND.get()))
        .displayItems((params, output) -> {
            output.accept(LOCATION_BARRIER_ITEM.get());
            output.accept(LOCATION_BARRIER_WAND.get());
            output.accept(TEST_DUMMY_1000_SPAWN_EGG.get());
            output.accept(TEST_DUMMY_2000_SPAWN_EGG.get());
            output.accept(TEST_DUMMY_3000_SPAWN_EGG.get());
            output.accept(SOUL_XP_SHARD.get());
        })
        .build());

    public SwampWandererMod(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        ENTITIES.register(modBus);
        MOB_EFFECTS.register(modBus);
        TABS.register(modBus);
        DATA_COMPONENTS.register(modBus);
        RECIPE_SERIALIZERS.register(modBus);
        ATTRIBUTES.register(modBus);
        ARMOR_MATERIALS.register(modBus);
        PARTICLE_TYPES.register(modBus);
        ProgressionAttachments.register(modBus);
        modBus.addListener(this::registerAttributes);
        modBus.addListener(this::modifyEntityAttributes);
        modBus.addListener(this::onLoadComplete);
        modBus.addListener(ProgressionNetwork::registerPayloads);
        if (net.neoforged.fml.ModList.get().isLoaded("epicfight")) {
            com.swampwanderer.compat.EpicFightCompat.register(modBus);
            EpicFightSkillBridge.registerCombatHooks();
        }
        if (com.swampwanderer.compat.IronsSpellbooksCompat.isLoaded()) {
            com.swampwanderer.compat.IronsSpellbooksCompat.registerCombatHooks();
        }
    }

    private void registerAttributes(EntityAttributeCreationEvent event) {
        event.put((EntityType)FORGOTTEN_SWAMP_WANDERER.get(), ForgottenSwampWandererEntity.createAttributes().build());
        event.put((EntityType)LICH_GUNSLINGER.get(), com.swampwanderer.entity.LichGunslingerEntity.createAttributes().build());
        event.put((EntityType)SHADOW_ASSASSIN.get(), com.swampwanderer.entity.ShadowAssassinEntity.createAttributes().build());
        event.put((EntityType)GLADIATOR.get(), com.swampwanderer.entity.GladiatorEntity.createAttributes().build());
        event.put((EntityType)GOBLIN_SLAYER.get(), com.swampwanderer.entity.GoblinSlayerEntity.createAttributes().build());
        event.put((EntityType)EXPLOSIVE_BUD.get(), ExplosiveBudEntity.createAttributes().build());
        event.put((EntityType)TEST_DUMMY_1000.get(), TestDummyEntity.createAttributes(1000.0).build());
        event.put((EntityType)TEST_DUMMY_2000.get(), TestDummyEntity.createAttributes(1000.0).build());
        event.put((EntityType)TEST_DUMMY_3000.get(), TestDummyEntity.createAttributes(1000.0).build());
    }

    private void modifyEntityAttributes(EntityAttributeModificationEvent event) {
        for (EntityType<? extends LivingEntity> type : event.getTypes()) {
            if (!event.has(type, MAGIC_RESIST)) event.add(type, MAGIC_RESIST);
            if (!event.has(type, PROJECTILE_ARMOR)) event.add(type, PROJECTILE_ARMOR);
            if (!event.has(type, BLAST_ARMOR)) event.add(type, BLAST_ARMOR);
            if (!event.has(type, FIRE_RESIST)) event.add(type, FIRE_RESIST);
        }
    }

    private void onLoadComplete(FMLLoadCompleteEvent event) {
        event.enqueueWork(() -> {
            if (Attributes.ARMOR.value() instanceof com.swampwanderer.mixin.RangedAttributeAccessor acc) {
                acc.swampwanderer$setMaxValue(250.0);
            }
            if (Attributes.ARMOR_TOUGHNESS.value() instanceof com.swampwanderer.mixin.RangedAttributeAccessor acc) {
                acc.swampwanderer$setMaxValue(100.0);
            }
        });
    }
}

