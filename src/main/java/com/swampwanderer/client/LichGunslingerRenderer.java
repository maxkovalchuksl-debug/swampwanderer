package com.swampwanderer.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.swampwanderer.entity.LichGunslingerEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.BlockAndItemGeoLayer;

public class LichGunslingerRenderer extends GeoEntityRenderer<LichGunslingerEntity> {
    private static final String BONE_RIGHT_ITEM = "item_right";
    private static final String BONE_LEFT_ITEM = "item_left";

    public LichGunslingerRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new LichGunslingerModel());
        this.withScale(0.89f);
        this.shadowRadius = 0.85f;
        addRenderLayer(new BlockAndItemGeoLayer<>(this) {
            @Override
            protected ItemStack getStackForBone(GeoBone bone, LichGunslingerEntity animatable) {
                return switch (bone.getName()) {
                    case BONE_RIGHT_ITEM -> animatable.getMainHandItem();
                    case BONE_LEFT_ITEM -> animatable.getOffhandItem();
                    default -> null;
                };
            }

            @Override
            protected ItemDisplayContext getTransformTypeForStack(GeoBone bone, ItemStack stack, LichGunslingerEntity animatable) {
                return BONE_LEFT_ITEM.equals(bone.getName())
                    ? ItemDisplayContext.THIRD_PERSON_LEFT_HAND
                    : ItemDisplayContext.THIRD_PERSON_RIGHT_HAND;
            }

            @Override
            protected void renderStackForBone(
                PoseStack poseStack,
                GeoBone bone,
                ItemStack stack,
                LichGunslingerEntity animatable,
                MultiBufferSource bufferSource,
                float partialTick,
                int packedLight,
                int packedOverlay
            ) {
                poseStack.pushPose();
                String name = bone.getName();
                if (BONE_RIGHT_ITEM.equals(name)) {
                    poseStack.translate(-1.2f / 16.0f, -1.6f / 16.0f, -1.6f / 16.0f);
                    poseStack.mulPose(Axis.XP.rotationDegrees(-95.3f));
                    poseStack.scale(1.25f, 1.25f, 1.25f);
                } else if (BONE_LEFT_ITEM.equals(name)) {
                    poseStack.translate(1.2f / 16.0f, 0.9f / 16.0f, -3.9f / 16.0f);
                    poseStack.mulPose(Axis.XP.rotationDegrees(-82.0f));
                    poseStack.scale(1.25f, 1.25f, 1.25f);
                }
                super.renderStackForBone(poseStack, bone, stack, animatable, bufferSource, partialTick, packedLight, packedOverlay);
                poseStack.popPose();
            }
        });
    }

    @Override
    public RenderType getRenderType(
        LichGunslingerEntity animatable,
        ResourceLocation texture,
        MultiBufferSource bufferSource,
        float partialTick
    ) {
        return RenderType.entityCutoutNoCull(texture);
    }
}
