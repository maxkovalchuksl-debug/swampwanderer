package com.swampwanderer.mixin;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import yesman.epicfight.skill.SkillContainer;
import yesman.epicfight.world.capabilities.entitypatch.player.ServerPlayerPatch;

/**
 * Common/server-safe half of EnderStepFixMixin: syncs validated modelYRot before
 * EnderStepSkill executes on the server. Client input logic lives in EnderStepClientFixMixin.
 */
@Mixin(targets = "reascer.wom.skill.dodges.EnderStepSkill", remap = false)
public abstract class EnderStepFixMixin {

    @Inject(method = "executeOnServer", at = @At("HEAD"))
    private void swampwanderer$syncModelYRotBeforeAnim(SkillContainer container, CompoundTag args, CallbackInfo ci) {
        if (args == null || !args.contains("yRot", Tag.TAG_ANY_NUMERIC)) {
            return;
        }
        float yRot = args.getFloat("yRot");
        if (!Float.isFinite(yRot)) {
            return;
        }
        ServerPlayerPatch serverPatch = container.getServerExecutor();
        if (serverPatch != null) {
            serverPatch.setModelYRot(yRot, true);
        }
    }
}
