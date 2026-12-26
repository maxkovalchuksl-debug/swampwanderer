package com.swampwanderer.mixin;

import com.swampwanderer.client.ArmorClothPhysics;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import software.bernie.geckolib.cache.object.GeoCube;
import software.bernie.geckolib.cache.object.GeoQuad;
import yesman.epicfight.api.client.model.SkinnedMesh;
import yesman.epicfight.compat.geckolib.client.GeoModelTransformer;

import java.util.List;

/**
 * Pure mixin delegation shell — all helpers and state live in ArmorClothPhysics
 * outside com.swampwanderer.mixin.* to satisfy SpongeMixin classloading rules.
 */
public final class ArmorRenderFixMixin {

    @Mixin(targets = "yesman.epicfight.compat.geckolib.client.GeoModelTransformer$ChestPartTransformer", remap = false)
    public static abstract class ChestTransformerWeightMixin {
        @Inject(method = "<clinit>", at = @At("TAIL"))
        private static void sw$fixWeightTableUnits(CallbackInfo ci) {
            ArmorClothPhysics.fixChestWeightTableUnits();
        }

        @Inject(method = "getYClipWeight(F)Lyesman/epicfight/compat/geckolib/client/GeoModelTransformer$ChestPartTransformer$VertexWeight;", at = @At("HEAD"), cancellable = true)
        @SuppressWarnings({"unchecked", "rawtypes"})
        private static void sw$fixedGetYClipWeight(float y, CallbackInfoReturnable cir) {
            Object vw = ArmorClothPhysics.createInterpolatedVertexWeight(y);
            if (vw != null) {
                cir.setReturnValue(vw);
            }
        }

        // require = 0: irons-spells-epicfight-armor-compat already redirects GeoCube.quads() when installed
        @Redirect(
            method = "bakeCube(Lcom/mojang/blaze3d/vertex/PoseStack;Lyesman/epicfight/api/client/model/MeshPartDefinition;Lsoftware/bernie/geckolib/cache/object/GeoCube;Ljava/util/List;Ljava/util/Map;Lyesman/epicfight/api/client/model/transformer/HumanoidModelTransformer$PartTransformer$IndexCounter;)V",
            at = @At(value = "INVOKE", target = "Lsoftware/bernie/geckolib/cache/object/GeoCube;quads()[Lsoftware/bernie/geckolib/cache/object/GeoQuad;"),
            require = 0
        )
        private GeoQuad[] sw$filterNullChestQuads(GeoCube cube) {
            return ArmorClothPhysics.nonNullQuads(cube);
        }
    }

    @Mixin(value = GeoModelTransformer.class, remap = false)
    public static abstract class GeoLeggingTorsoMixin {
        @Inject(
            method = "transformArmorModel(Lnet/minecraft/client/model/HumanoidModel;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/EquipmentSlot;)Lyesman/epicfight/api/client/model/SkinnedMesh;",
            at = @At("HEAD")
        )
        private void sw$captureCtx(HumanoidModel<?> original, LivingEntity entity, ItemStack stack, EquipmentSlot slot, CallbackInfoReturnable<SkinnedMesh> cir) {
            ArmorClothPhysics.pushTransformCtx(original, entity, stack, slot);
        }

        @Inject(
            method = "transformArmorModel(Lnet/minecraft/client/model/HumanoidModel;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/EquipmentSlot;)Lyesman/epicfight/api/client/model/SkinnedMesh;",
            at = @At("RETURN")
        )
        private void sw$clearCtx(HumanoidModel<?> original, LivingEntity entity, ItemStack stack, EquipmentSlot slot, CallbackInfoReturnable<SkinnedMesh> cir) {
            ArmorClothPhysics.clearTransformCtx();
        }

        @ModifyArg(
            method = "transformArmorModel(Lnet/minecraft/client/model/HumanoidModel;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/EquipmentSlot;)Lyesman/epicfight/api/client/model/SkinnedMesh;",
            at = @At(
                value = "INVOKE",
                target = "Lyesman/epicfight/compat/geckolib/client/GeoModelTransformer;bakeMeshFromCubes(Ljava/util/List;)Lyesman/epicfight/api/client/model/SkinnedMesh;"
            ),
            index = 0
        )
        @SuppressWarnings("rawtypes")
        private List sw$addLeggingTorsoPartition(List partitions) {
            return ArmorClothPhysics.addLeggingTorsoPartition(partitions);
        }

        // require = 0: irons-spells-epicfight-armor-compat already redirects GeoCube.quads() when installed
        @Redirect(
            method = "getCenterOfCube(Lcom/mojang/blaze3d/vertex/PoseStack;Lsoftware/bernie/geckolib/cache/object/GeoCube;)Lnet/minecraft/world/phys/Vec3;",
            at = @At(value = "INVOKE", target = "Lsoftware/bernie/geckolib/cache/object/GeoCube;quads()[Lsoftware/bernie/geckolib/cache/object/GeoQuad;"),
            require = 0
        )
        private static GeoQuad[] sw$filterNullCenterQuads(GeoCube cube) {
            return ArmorClothPhysics.nonNullQuads(cube);
        }
    }

    @Mixin(targets = "yesman.epicfight.compat.geckolib.client.GeoModelTransformer$LimbPartTransformer", remap = false)
    public static abstract class LimbTransformerNullQuadMixin {
        // require = 0: irons-spells-epicfight-armor-compat already redirects GeoCube.quads() when installed
        @Redirect(
            method = "bakeCube(Lcom/mojang/blaze3d/vertex/PoseStack;Lyesman/epicfight/api/client/model/MeshPartDefinition;Lsoftware/bernie/geckolib/cache/object/GeoCube;Ljava/util/List;Ljava/util/Map;Lyesman/epicfight/api/client/model/transformer/HumanoidModelTransformer$PartTransformer$IndexCounter;)V",
            at = @At(value = "INVOKE", target = "Lsoftware/bernie/geckolib/cache/object/GeoCube;quads()[Lsoftware/bernie/geckolib/cache/object/GeoQuad;"),
            require = 0
        )
        private GeoQuad[] sw$filterNullLimbQuads(GeoCube cube) {
            return ArmorClothPhysics.nonNullQuads(cube);
        }
    }

    @Mixin(PlayerRenderer.class)
    public static abstract class PlayerSkinLayerHideMixin {
        @Inject(method = "setModelProperties", at = @At("TAIL"))
        private void sw$hideCoveredOuterSkinLayers(AbstractClientPlayer player, CallbackInfo ci) {
            ArmorClothPhysics.hideCoveredOuterSkinLayers(player, ((PlayerRenderer) (Object) this).getModel());
        }
    }
}
