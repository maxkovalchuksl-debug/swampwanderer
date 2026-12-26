/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  com.mojang.blaze3d.vertex.PoseStack
 *  com.mojang.blaze3d.vertex.VertexConsumer
 *  net.minecraft.client.renderer.MultiBufferSource
 *  net.minecraft.client.renderer.RenderType
 *  net.minecraft.client.renderer.entity.EntityRendererProvider$Context
 *  net.minecraft.resources.ResourceLocation
 *  net.minecraft.world.entity.Entity
 *  software.bernie.geckolib.cache.object.BakedGeoModel
 *  software.bernie.geckolib.model.GeoModel
 *  software.bernie.geckolib.renderer.GeoEntityRenderer
 */
package com.swampwanderer.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.swampwanderer.SwampWandererMod;
import com.swampwanderer.client.ForgottenSwampWandererModel;
import com.swampwanderer.entity.ForgottenSwampWandererEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;
import software.bernie.geckolib.renderer.layer.BlockAndItemGeoLayer;

public class ForgottenSwampWandererRenderer
extends GeoEntityRenderer<ForgottenSwampWandererEntity> {
    private static final String BONE_DAGGER_ROSE = "dagger_rose";
    private static final String BONE_DAGGER_AMBER = "dagger_amber";
    private final ItemStack impaledRoseDagger;
    private final ItemStack impaledAmberDagger;

    public ForgottenSwampWandererRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, (GeoModel)new ForgottenSwampWandererModel());
        this.shadowRadius = 1.15f;
        this.impaledRoseDagger = new ItemStack(SwampWandererMod.TWIN_BOG_IRON_FANGS.get());
        this.impaledAmberDagger = new ItemStack(SwampWandererMod.TWIN_BOG_IRON_FANGS_OFFHAND.get());
        this.addRenderLayer(new AutoGlowingGeoLayer<>(this));
        this.addRenderLayer(new BlockAndItemGeoLayer<ForgottenSwampWandererEntity>(this) {
            @Override
            protected ItemStack getStackForBone(GeoBone bone, ForgottenSwampWandererEntity animatable) {
                return switch (bone.getName()) {
                    case BONE_DAGGER_ROSE -> impaledRoseDagger;
                    case BONE_DAGGER_AMBER -> impaledAmberDagger;
                    default -> null;
                };
            }

            @Override
            protected ItemDisplayContext getTransformTypeForStack(GeoBone bone, ItemStack stack, ForgottenSwampWandererEntity animatable) {
                return ItemDisplayContext.NONE;
            }

            @Override
            protected void renderStackForBone(PoseStack poseStack, GeoBone bone, ItemStack stack, ForgottenSwampWandererEntity animatable, MultiBufferSource bufferSource, float partialTick, int packedLight, int packedOverlay) {
                poseStack.pushPose();
                // dagger_rose / dagger_amber bones stay at rot=(0,0,0); orient real item models here in right-handed entity space
                // In GeckoLib entity space, +X is viewer's LEFT, -X is viewer's RIGHT (entity's left), -Z is forward toward viewer.
                if (BONE_DAGGER_ROSE.equals(bone.getName())) {
                    poseStack.mulPose(Axis.ZP.rotationDegrees(34.0f));
                    poseStack.mulPose(Axis.XP.rotationDegrees(10.0f));
                    poseStack.mulPose(Axis.YP.rotationDegrees(-15.0f));
                    poseStack.translate(0.0f, 0.08f, 0.0f);
                    poseStack.scale(0.42f, 0.42f, 0.42f);
                    poseStack.mulPose(Axis.ZP.rotationDegrees(180.0f));
                } else {
                    poseStack.mulPose(Axis.ZP.rotationDegrees(40.0f));
                    poseStack.mulPose(Axis.XP.rotationDegrees(-36.0f));
                    poseStack.mulPose(Axis.YP.rotationDegrees(22.0f));
                    poseStack.translate(0.0f, 0.05f, 0.0f);
                    poseStack.scale(0.40f, 0.40f, 0.40f);
                    poseStack.mulPose(Axis.ZP.rotationDegrees(180.0f));
                }
                super.renderStackForBone(poseStack, bone, stack, animatable, bufferSource, partialTick, packedLight, packedOverlay);
                poseStack.popPose();
            }
        });
    }

    public RenderType getRenderType(ForgottenSwampWandererEntity animatable, ResourceLocation texture, MultiBufferSource bufferSource, float partialTick) {
        return RenderType.entityCutoutNoCull((ResourceLocation)texture);
    }

    @Override
    protected float getDeathMaxRotation(ForgottenSwampWandererEntity animatable) {
        return 0.0f;
    }

    protected void applyRotations(ForgottenSwampWandererEntity animatable, PoseStack poseStack, float ageInTicks, float rotationYaw, float partialTick, float nativeScale) {
        int savedHurtTime = animatable.hurtTime;
        animatable.hurtTime = 0;
        super.applyRotations(animatable, poseStack, ageInTicks, rotationYaw, partialTick, nativeScale);
        animatable.hurtTime = savedHurtTime;
    }

    public void preRender(PoseStack poseStack, ForgottenSwampWandererEntity animatable, BakedGeoModel model, MultiBufferSource bufferSource, VertexConsumer buffer, boolean isReRender, float partialTick, int packedLight, int packedOverlay, int colour) {
        // Twin daggers stay permanently impaled in torso/shoulder across all phases; hands remain bare claws
        model.getBone("dagger_rose").ifPresent(b -> b.setHidden(false));
        model.getBone("dagger_amber").ifPresent(b -> b.setHidden(false));
        super.preRender(poseStack, animatable, model, bufferSource, buffer, isReRender, partialTick, packedLight, packedOverlay, colour);
    }
}

