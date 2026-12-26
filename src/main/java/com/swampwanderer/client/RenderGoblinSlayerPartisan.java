package com.swampwanderer.client;

import com.google.gson.JsonElement;
import com.mojang.blaze3d.vertex.PoseStack;
import com.swampwanderer.SwampWandererMod;
import com.swampwanderer.item.WeaponTransformConfig;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import yesman.epicfight.api.utils.math.MathUtils;
import yesman.epicfight.api.utils.math.OpenMatrix4f;
import yesman.epicfight.client.renderer.patched.item.RenderItemBase;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;

/**
 * Renders the Goblin Slayer Steel Partisan in MAIN_HAND and the paired custom
 * Heater Shield in OFF_HAND from a single inventory item in Epic Fight.
 */
public class RenderGoblinSlayerPartisan extends RenderItemBase {
    private final ItemStack offhandShield = new ItemStack(SwampWandererMod.GOBLIN_SLAYER_SHIELD.get());

    public RenderGoblinSlayerPartisan(JsonElement jsonElement) {
        super(jsonElement);
    }

    @Override
    public void renderItemInHand(
        ItemStack stack,
        LivingEntityPatch<?> entitypatch,
        InteractionHand hand,
        OpenMatrix4f[] poses,
        MultiBufferSource buffer,
        PoseStack poseStack,
        int packedLight,
        float partialTicks
    ) {
        if (hand != InteractionHand.MAIN_HAND) {
            return;
        }
        WeaponTransformConfig.WeaponPairTransform pair = WeaponTransformConfig.get().getWeapon("goblin_slayer_partisan");

        OpenMatrix4f mainMat = getCorrectionMatrix(entitypatch, InteractionHand.MAIN_HAND, poses);
        poseStack.pushPose();
        MathUtils.mulStack(poseStack, mainMat);
        pair.rightHand.apply(poseStack);
        itemRenderer.renderStatic(
            stack,
            ItemDisplayContext.THIRD_PERSON_RIGHT_HAND,
            packedLight,
            OverlayTexture.NO_OVERLAY,
            poseStack,
            buffer,
            null,
            0
        );
        poseStack.popPose();

        LivingEntity holder = entitypatch.getOriginal();
        if (holder == null || holder.getOffhandItem().isEmpty() || holder.getOffhandItem().getItem() == stack.getItem()) {
            OpenMatrix4f offMat = getCorrectionMatrix(entitypatch, InteractionHand.OFF_HAND, poses);
            poseStack.pushPose();
            MathUtils.mulStack(poseStack, offMat);
            pair.leftHand.apply(poseStack);
            itemRenderer.renderStatic(
                this.offhandShield,
                ItemDisplayContext.THIRD_PERSON_LEFT_HAND,
                packedLight,
                OverlayTexture.NO_OVERLAY,
                poseStack,
                buffer,
                null,
                0
            );
            poseStack.popPose();
        }
    }
}
