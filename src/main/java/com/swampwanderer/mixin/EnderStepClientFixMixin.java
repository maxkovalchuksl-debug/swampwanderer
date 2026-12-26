package com.swampwanderer.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.attributes.Attributes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import yesman.epicfight.api.client.camera.EpicFightCameraAPI;
import yesman.epicfight.client.events.engine.ControlEngine;
import yesman.epicfight.client.input.InputUtils;
import yesman.epicfight.client.world.capabilites.entitypatch.player.LocalPlayerPatch;
import yesman.epicfight.skill.SkillContainer;

/**
 * Client-only half of EnderStepFixMixin: aligns EnderStepSkill strictly with the player's
 * body axis and flips 180 deg when facing the camera so S+Dodge dashes toward the camera.
 */
@Mixin(targets = "reascer.wom.skill.dodges.EnderStepSkill", remap = false)
public abstract class EnderStepClientFixMixin {

    @Inject(method = "gatherArguments", at = @At("HEAD"), cancellable = true)
    private void swampwanderer$cameraRelativeEnderStep(
        SkillContainer container,
        ControlEngine controlEngine,
        CompoundTag args,
        CallbackInfo ci
    ) {
        LocalPlayerPatch clientPatch = container.getClientExecutor();
        if (clientPatch == null || !(clientPatch.getOriginal() instanceof LocalPlayer player)) {
            return;
        }
        float sneakSpeed = (float) player.getAttributeValue(Attributes.SNEAKING_SPEED);
        InputUtils.sneakingTick(player, false, sneakSpeed);

        Minecraft mc = Minecraft.getInstance();
        int vert = (mc.options.keyUp.isDown() ? 1 : 0) - (mc.options.keyDown.isDown() ? 1 : 0);
        int horiz = (mc.options.keyLeft.isDown() ? 1 : 0) - (mc.options.keyRight.isDown() ? 1 : 0);

        float bodyYRot = Mth.wrapDegrees(player.getYRot());
        float camYRot = Mth.wrapDegrees(EpicFightCameraAPI.getInstance().getForwardYRot());
        boolean facingCamera = Math.abs(Mth.wrapDegrees(bodyYRot - camYRot)) >= 90.0f;
        float baseAxis = facingCamera ? Mth.wrapDegrees(bodyYRot + 180.0f) : bodyYRot;

        float yRot = (vert == 0 && horiz == 0)
            ? baseAxis
            : Mth.wrapDegrees(baseAxis - (float) Math.toDegrees(Math.atan2(horiz, vert)));

        args.putInt("direction", 0);
        args.putFloat("yRot", yRot);
        clientPatch.setModelYRot(yRot, false);
        player.yBodyRot = yRot;
        ci.cancel();
    }
}
