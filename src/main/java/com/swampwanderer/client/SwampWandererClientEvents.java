package com.swampwanderer.client;

import com.swampwanderer.SwampWandererMod;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import top.theillusivec4.curios.api.client.CuriosRendererRegistry;

/**
 * Client-only entity/item/curio renderer registrations isolated from SwampWandererMod.
 */
@EventBusSubscriber(modid = SwampWandererMod.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class SwampWandererClientEvents {
    private SwampWandererClientEvents() {}

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer((EntityType) SwampWandererMod.FORGOTTEN_SWAMP_WANDERER.get(), ForgottenSwampWandererRenderer::new);
        event.registerEntityRenderer((EntityType) SwampWandererMod.LICH_GUNSLINGER.get(), LichGunslingerRenderer::new);
        event.registerEntityRenderer((EntityType) SwampWandererMod.SHADOW_ASSASSIN.get(), ShadowAssassinRenderer::new);
        event.registerEntityRenderer((EntityType) SwampWandererMod.GLADIATOR.get(), GladiatorRenderer::new);
        event.registerEntityRenderer((EntityType) SwampWandererMod.GOBLIN_SLAYER.get(), GoblinSlayerRenderer::new);
        event.registerEntityRenderer((EntityType) SwampWandererMod.TOXIC_GLOB.get(), ctx -> new SimpleProjectileRenderer(ctx, 4880940, 0.45f));
        event.registerEntityRenderer((EntityType) SwampWandererMod.PETAL_PROJECTILE.get(), ctx -> new SimpleProjectileRenderer(ctx, 9388633, 0.3f));
        event.registerEntityRenderer((EntityType) SwampWandererMod.ROOT_LASH.get(), ctx -> new SimpleProjectileRenderer(ctx, 2373148, 0.4f));
        event.registerEntityRenderer((EntityType) SwampWandererMod.SINKING_MIRE_ZONE.get(), ctx -> new SimpleProjectileRenderer(ctx, 2366226, 0.1f));
        event.registerEntityRenderer((EntityType) SwampWandererMod.EXPLOSIVE_BUD.get(), ExplosiveBudRenderer::new);
        event.registerEntityRenderer((EntityType) SwampWandererMod.VINE_FANG.get(), VineFangProjectileRenderer::new);
        event.registerEntityRenderer((EntityType) SwampWandererMod.TEST_DUMMY_1000.get(), TestDummyRenderer::new);
        event.registerEntityRenderer((EntityType) SwampWandererMod.TEST_DUMMY_2000.get(), TestDummyRenderer::new);
        event.registerEntityRenderer((EntityType) SwampWandererMod.TEST_DUMMY_3000.get(), TestDummyRenderer::new);
        event.registerEntityRenderer((EntityType) SwampWandererMod.LIGHTNING_SLASH.get(), LightningSlashRenderer::new);
        event.registerEntityRenderer((EntityType) SwampWandererMod.JUDGEMENT_CUT.get(), JudgementCutRenderer::new);
        event.registerEntityRenderer((EntityType) SwampWandererMod.SLIME_TRIDENT.get(), SlimeTridentProjectileRenderer::new);
        event.registerBlockEntityRenderer(SwampWandererMod.LOCATION_BARRIER_BE.get(), LocationBarrierRenderer::new);
    }

    @SubscribeEvent
    public static void registerClientExtensions(RegisterClientExtensionsEvent event) {
        event.registerItem(new IClientItemExtensions() {
            private ForgottenCrownMaskRenderer renderer;

            @Override
            public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                if (this.renderer == null) {
                    this.renderer = new ForgottenCrownMaskRenderer();
                }
                return this.renderer;
            }
        }, new Item[]{(Item) SwampWandererMod.FORGOTTEN_CROWN_MASK.get()});
        event.registerItem(new IClientItemExtensions() {
            private LichBlackKatanaRenderer renderer;

            @Override
            public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                if (this.renderer == null) {
                    this.renderer = new LichBlackKatanaRenderer();
                }
                return this.renderer;
            }
        }, new Item[]{(Item) SwampWandererMod.LICH_BLACK_KATANA.get()});
        event.registerItem(new IClientItemExtensions() {
            private LichWalkerRevolverRenderer renderer;

            @Override
            public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                if (this.renderer == null) {
                    this.renderer = new LichWalkerRevolverRenderer();
                }
                return this.renderer;
            }
        }, new Item[]{(Item) SwampWandererMod.LICH_WALKER_REVOLVER.get()});
    }

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            CuriosRendererRegistry.register((Item) SwampWandererMod.FORGOTTEN_CROWN_MASK.get(), ForgottenCrownMaskCurioRenderer::new);
            net.minecraft.client.renderer.item.ItemProperties.register(
                SwampWandererMod.CHIMERA_YAMATO.get(),
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(SwampWandererMod.MODID, "sheathed"),
                (stack, level, entity, seed) ->
                    net.neoforged.fml.ModList.get().isLoaded("epicfight") && RenderChimeraYamato.RENDERING_SHEATHED
                        ? 1.0f : 0.0f
            );
            net.minecraft.client.renderer.item.ItemProperties.register(
                SwampWandererMod.CHIMERA_YAMATO.get(),
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(SwampWandererMod.MODID, "charged"),
                (stack, level, entity, seed) ->
                    ChimeraYamatoClientHandler.getClientCharges() > 0 ? 1.0f : 0.0f
            );
        });
    }
}
