package com.swampwanderer.mixin;

import com.swampwanderer.block.LocationBarrierBlock;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Injects full-height (minBuildHeight..maxBuildHeight) Location Barrier column colliders
 * into Minecraft's native Entity physics collision solver, matching WorldBorder behavior.
 */
@Mixin(Entity.class)
public abstract class LocationBarrierCollisionMixin {
    @Inject(method = "collectColliders", at = @At("RETURN"), cancellable = true)
    private static void swampwanderer$addLocationBarrierColliders(
        @Nullable Entity entity,
        Level level,
        List<VoxelShape> collisions,
        AABB boundingBox,
        CallbackInfoReturnable<List<VoxelShape>> cir
    ) {
        if (level == null || (entity instanceof Player player && player.isSpectator())) {
            return;
        }
        List<VoxelShape> extra = LocationBarrierBlock.collectColumnBarriers(level, boundingBox);
        if (!extra.isEmpty()) {
            List<VoxelShape> combined = new ArrayList<>(cir.getReturnValue());
            combined.addAll(extra);
            cir.setReturnValue(combined);
        }
    }
}
