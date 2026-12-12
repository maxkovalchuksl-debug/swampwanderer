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
import com.swampwanderer.effect.QuenShieldEffect;
import com.swampwanderer.effect.RootStunEffect;
import com.swampwanderer.entity.ExplosiveBudEntity;
import com.swampwanderer.entity.ForgottenSwampWandererEntity;
import com.swampwanderer.entity.PetalProjectileEntity;
import com.swampwanderer.entity.RootLashProjectileEntity;
import com.swampwanderer.entity.SinkingMireZoneEntity;
import com.swampwanderer.entity.ToxicGlobEntity;
import com.swampwanderer.item.ForgottenCrownMaskItem;
import com.swampwanderer.item.LocationBarrierWandItem;
import com.swampwanderer.item.TwinBogIronFangsItem;
import com.swampwanderer.item.TwinBogIronFangsOffhandItem;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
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
    public static final DeferredHolder<MobEffect, RootStunEffect> ROOT_STUN = MOB_EFFECTS.register("root_stun", RootStunEffect::new);
    public static final DeferredHolder<MobEffect, QuenShieldEffect> QUEN_SHIELD = MOB_EFFECTS.register("quen_shield", QuenShieldEffect::new);
    public static final DeferredHolder<EntityType<?>, EntityType<ForgottenSwampWandererEntity>> FORGOTTEN_SWAMP_WANDERER = ENTITIES.register("forgotten_swamp_wanderer", () -> EntityType.Builder.of(ForgottenSwampWandererEntity::new, (MobCategory)MobCategory.MONSTER).sized(1.35f, 3.0f).clientTrackingRange(10).build("forgotten_swamp_wanderer"));
    public static final DeferredHolder<EntityType<?>, EntityType<ToxicGlobEntity>> TOXIC_GLOB = ENTITIES.register("toxic_glob", () -> EntityType.Builder.<ToxicGlobEntity>of(ToxicGlobEntity::new, MobCategory.MISC).sized(0.55f, 0.55f).clientTrackingRange(8).updateInterval(2).build("toxic_glob"));
    public static final DeferredHolder<EntityType<?>, EntityType<PetalProjectileEntity>> PETAL_PROJECTILE = ENTITIES.register("petal_projectile", () -> EntityType.Builder.<PetalProjectileEntity>of(PetalProjectileEntity::new, MobCategory.MISC).sized(0.6f, 0.45f).clientTrackingRange(8).updateInterval(2).build("petal_projectile"));
    public static final DeferredHolder<EntityType<?>, EntityType<RootLashProjectileEntity>> ROOT_LASH = ENTITIES.register("root_lash", () -> EntityType.Builder.<RootLashProjectileEntity>of(RootLashProjectileEntity::new, MobCategory.MISC).sized(0.55f, 0.55f).clientTrackingRange(8).updateInterval(2).build("root_lash"));
    public static final DeferredHolder<EntityType<?>, EntityType<SinkingMireZoneEntity>> SINKING_MIRE_ZONE = ENTITIES.register("sinking_mire_zone", () -> EntityType.Builder.<SinkingMireZoneEntity>of(SinkingMireZoneEntity::new, MobCategory.MISC).sized(1.0f, 0.2f).clientTrackingRange(8).build("sinking_mire_zone"));
    public static final DeferredHolder<EntityType<?>, EntityType<ExplosiveBudEntity>> EXPLOSIVE_BUD = ENTITIES.register("explosive_bud", () -> EntityType.Builder.<ExplosiveBudEntity>of(ExplosiveBudEntity::new, MobCategory.MISC).sized(1.0f, 1.4f).clientTrackingRange(10).build("explosive_bud"));
    public static final DeferredHolder<net.minecraft.world.level.block.Block, LocationBarrierBlock> LOCATION_BARRIER = BLOCKS.register("location_barrier", () -> new LocationBarrierBlock());
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<LocationBarrierBlockEntity>> LOCATION_BARRIER_BE = BLOCK_ENTITIES.register("location_barrier", () -> BlockEntityType.Builder.of(LocationBarrierBlockEntity::new, LOCATION_BARRIER.get()).build(null));
    public static final DeferredItem<BlockItem> LOCATION_BARRIER_ITEM = ITEMS.registerSimpleBlockItem("location_barrier", LOCATION_BARRIER);
    public static final DeferredItem<LocationBarrierWandItem> LOCATION_BARRIER_WAND = ITEMS.register("location_barrier_wand", LocationBarrierWandItem::new);
    public static final DeferredItem<TwinBogIronFangsItem> TWIN_BOG_IRON_FANGS = ITEMS.register("twin_bog_iron_fangs", TwinBogIronFangsItem::new);
    public static final DeferredItem<TwinBogIronFangsOffhandItem> TWIN_BOG_IRON_FANGS_OFFHAND = ITEMS.register("twin_bog_iron_fangs_offhand", TwinBogIronFangsOffhandItem::new);
    public static final DeferredItem<ForgottenCrownMaskItem> FORGOTTEN_CROWN_MASK = ITEMS.register("forgotten_crown_mask", ForgottenCrownMaskItem::new);
    public static final DeferredItem<DeferredSpawnEggItem> FORGOTTEN_SWAMP_WANDERER_SPAWN_EGG = ITEMS.register("forgotten_swamp_wanderer_spawn_egg", () -> new DeferredSpawnEggItem(FORGOTTEN_SWAMP_WANDERER, 1774608, 7220801, new Item.Properties()));
    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> SWAMP_TAB = TABS.register("swampwanderer_tab", () -> CreativeModeTab.builder(CreativeModeTab.Row.TOP, 0).title((Component)Component.translatable((String)"itemGroup.swampwanderer")).icon(() -> new ItemStack((ItemLike)TWIN_BOG_IRON_FANGS.get())).displayItems((params, output) -> {
        output.accept((ItemLike)TWIN_BOG_IRON_FANGS.get());
        output.accept((ItemLike)FORGOTTEN_CROWN_MASK.get());
        output.accept((ItemLike)FORGOTTEN_SWAMP_WANDERER_SPAWN_EGG.get());
        output.accept((ItemLike)LOCATION_BARRIER_ITEM.get());
        output.accept((ItemLike)LOCATION_BARRIER_WAND.get());
    }).build());

    public SwampWandererMod(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        ENTITIES.register(modBus);
        MOB_EFFECTS.register(modBus);
        TABS.register(modBus);
        ProgressionAttachments.register(modBus);
        modBus.addListener(this::registerAttributes);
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
        event.put((EntityType)EXPLOSIVE_BUD.get(), ExplosiveBudEntity.createAttributes().build());
    }
}

