package com.swampwanderer.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.swampwanderer.SwampWandererMod;
import com.swampwanderer.block.LocationBarrierBlock;
import com.swampwanderer.block.LocationBarrierBlockEntity;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

/**
 * Queues visible Location Barrier blocks during BlockEntity pass and renders them in
 * AFTER_PARTICLES so translucent mobs (e.g. Slime outer gel) behind the barrier are properly tinted.
 */
@EventBusSubscriber(modid = SwampWandererMod.MODID, value = Dist.CLIENT)
public class LocationBarrierRenderer implements BlockEntityRenderer<LocationBarrierBlockEntity> {
    private static final ResourceLocation WHITE_TEX =
        ResourceLocation.fromNamespaceAndPath(SwampWandererMod.MODID, "textures/misc/white.png");
    private static final float CURTAIN_HEIGHT = 7.5f;
    private static final int SEGMENTS_PER_HALF = 4;
    private static final int V_SEGMENTS = 12;
    private static final float[] LAYER_OFFSETS = {-0.14f, 0.0f, 0.14f};

    private static final List<LocationBarrierBlockEntity> PENDING = new ArrayList<>();

    public LocationBarrierRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public AABB getRenderBoundingBox(LocationBarrierBlockEntity blockEntity) {
        return new AABB(blockEntity.getBlockPos())
            .expandTowards(0.0, CURTAIN_HEIGHT + 0.5, 0.0)
            .inflate(1.0, 0.0, 1.0);
    }

    @Override
    public boolean shouldRenderOffScreen(LocationBarrierBlockEntity blockEntity) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return 128;
    }

    @Override
    public void render(
        LocationBarrierBlockEntity be,
        float partialTick,
        PoseStack poseStack,
        MultiBufferSource buffer,
        int packedLight,
        int packedOverlay
    ) {
        if (be.getLevel() != null) {
            PENDING.add(be);
        }
    }

    @SubscribeEvent
    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL || PENDING.isEmpty()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        Level level = mc.level;
        if (level == null) {
            PENDING.clear();
            return;
        }

        Vec3 camPos = event.getCamera().getPosition();
        float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        float time = (level.getGameTime() + partialTick) * 0.045f;

        // Sort back-to-front for clean translucent layering
        PENDING.sort(Comparator.comparingDouble((LocationBarrierBlockEntity be) -> {
            BlockPos p = be.getBlockPos();
            double dx = (p.getX() + 0.5) - camPos.x;
            double dy = (p.getY() + 0.5) - camPos.y;
            double dz = (p.getZ() + 0.5) - camPos.z;
            return dx * dx + dy * dy + dz * dz;
        }).reversed());

        PoseStack poseStack = event.getPoseStack();
        MultiBufferSource.BufferSource bufferSource = mc.renderBuffers().bufferSource();
        RenderType renderType = RenderType.entityTranslucentEmissive(WHITE_TEX);
        VertexConsumer vc = bufferSource.getBuffer(renderType);

        for (LocationBarrierBlockEntity be : PENDING) {
            if (be.isRemoved() || be.getLevel() != level) {
                continue;
            }
            BlockPos pos = be.getBlockPos();
            poseStack.pushPose();
            poseStack.translate(pos.getX() - camPos.x, pos.getY() - camPos.y, pos.getZ() - camPos.z);
            renderBarrier(be, level, pos, time, vc, poseStack.last().pose());
            poseStack.popPose();
        }
        PENDING.clear();
        bufferSource.endBatch(renderType);
    }

    private static void renderBarrier(
        LocationBarrierBlockEntity be,
        Level level,
        BlockPos pos,
        float time,
        VertexConsumer vc,
        Matrix4f mat
    ) {
        int rgb = be.getColor();
        int rHi = (rgb >> 16) & 0xFF;
        int gHi = (rgb >> 8) & 0xFF;
        int bHi = rgb & 0xFF;
        int rLo = Math.round(rHi * 0.42f);
        int gLo = Math.round(gHi * 0.34f);
        int bLo = Math.round(bHi * 0.52f);

        boolean n = isBarrier(level, pos.north());
        boolean s = isBarrier(level, pos.south());
        boolean e = isBarrier(level, pos.east());
        boolean w = isBarrier(level, pos.west());

        boolean ne = !n && !e && isBarrier(level, pos.north().east());
        boolean nw = !n && !w && isBarrier(level, pos.north().west());
        boolean se = !s && !e && isBarrier(level, pos.south().east());
        boolean sw = !s && !w && isBarrier(level, pos.south().west());

        boolean anyConnection = n || s || e || w || ne || nw || se || sw;

        if (!anyConnection) {
            for (int layer = 0; layer < LAYER_OFFSETS.length; layer++) {
                float off = LAYER_OFFSETS[layer];
                renderCurtainSegment(vc, mat, pos, time, layer, off, 0.0f, 0.5f, 1.0f, 0.5f, rLo, gLo, bLo, rHi, gHi, bHi);
                renderCurtainSegment(vc, mat, pos, time, layer, off, 0.5f, 0.0f, 0.5f, 1.0f, rLo, gLo, bLo, rHi, gHi, bHi);
            }
            return;
        }

        for (int layer = 0; layer < LAYER_OFFSETS.length; layer++) {
            float off = LAYER_OFFSETS[layer];
            if (w) {
                renderCurtainSegment(vc, mat, pos, time, layer, off, 0.0f, 0.5f, 0.5f, 0.5f, rLo, gLo, bLo, rHi, gHi, bHi);
            }
            if (e) {
                renderCurtainSegment(vc, mat, pos, time, layer, off, 0.5f, 0.5f, 1.0f, 0.5f, rLo, gLo, bLo, rHi, gHi, bHi);
            }
            if (n) {
                renderCurtainSegment(vc, mat, pos, time, layer, off, 0.5f, 0.0f, 0.5f, 0.5f, rLo, gLo, bLo, rHi, gHi, bHi);
            }
            if (s) {
                renderCurtainSegment(vc, mat, pos, time, layer, off, 0.5f, 0.5f, 0.5f, 1.0f, rLo, gLo, bLo, rHi, gHi, bHi);
            }
            if (ne) {
                renderCurtainSegment(vc, mat, pos, time, layer, off, 0.5f, 0.5f, 1.0f, 0.0f, rLo, gLo, bLo, rHi, gHi, bHi);
            }
            if (nw) {
                renderCurtainSegment(vc, mat, pos, time, layer, off, 0.5f, 0.5f, 0.0f, 0.0f, rLo, gLo, bLo, rHi, gHi, bHi);
            }
            if (se) {
                renderCurtainSegment(vc, mat, pos, time, layer, off, 0.5f, 0.5f, 1.0f, 1.0f, rLo, gLo, bLo, rHi, gHi, bHi);
            }
            if (sw) {
                renderCurtainSegment(vc, mat, pos, time, layer, off, 0.5f, 0.5f, 0.0f, 1.0f, rLo, gLo, bLo, rHi, gHi, bHi);
            }
        }
    }

    private static boolean isBarrier(Level level, BlockPos pos) {
        return level.getBlockState(pos).getBlock() instanceof LocationBarrierBlock;
    }

    private static void renderCurtainSegment(
        VertexConsumer vc,
        Matrix4f mat,
        BlockPos pos,
        float time,
        int layer,
        float baseOffset,
        float xStart,
        float zStart,
        float xEnd,
        float zEnd,
        int rLo,
        int gLo,
        int bLo,
        int rHi,
        int gHi,
        int bHi
    ) {
        float dx = xEnd - xStart;
        float dz = zEnd - zStart;
        float len = Mth.sqrt(dx * dx + dz * dz);
        if (len < 1.0E-4f) {
            return;
        }
        float nx = -dz / len;
        float nz = dx / len;

        for (int i = 0; i < SEGMENTS_PER_HALF; i++) {
            float t0 = (float) i / SEGMENTS_PER_HALF;
            float t1 = (float) (i + 1) / SEGMENTS_PER_HALF;

            float bx0 = xStart + dx * t0;
            float bz0 = zStart + dz * t0;
            float bx1 = xStart + dx * t1;
            float bz1 = zStart + dz * t1;

            float w0 = pos.getX() + bx0 + pos.getZ() + bz0;
            float w1 = pos.getX() + bx1 + pos.getZ() + bz1;

            float wave0 = baseOffset + 0.045f * Mth.sin(w0 * 1.8f + time * 0.9f + layer * 1.9f);
            float wave1 = baseOffset + 0.045f * Mth.sin(w1 * 1.8f + time * 0.9f + layer * 1.9f);

            float x0 = bx0 + nx * wave0;
            float z0 = bz0 + nz * wave0;
            float x1 = bx1 + nx * wave1;
            float z1 = bz1 + nz * wave1;

            float ray0 = computeColumnIntensity(w0, time, layer);
            float ray1 = computeColumnIntensity(w1, time, layer);

            for (int vy = 0; vy < V_SEGMENTS; vy++) {
                float v0 = (float) vy / V_SEGMENTS;
                float v1 = (float) (vy + 1) / V_SEGMENTS;
                float y0 = v0 * CURTAIN_HEIGHT;
                float y1 = v1 * CURTAIN_HEIGHT;

                float fade0 = computeVerticalFade(v0);
                float fade1 = computeVerticalFade(v1);

                float i00 = ray0 * fade0;
                float i10 = ray1 * fade0;
                float i01 = ray0 * fade1;
                float i11 = ray1 * fade1;

                if (i00 < 0.01f && i10 < 0.01f && i01 < 0.01f && i11 < 0.01f) {
                    continue;
                }

                emitCurtainVertex(vc, mat, x0, y0, z0, i00, rLo, gLo, bLo, rHi, gHi, bHi);
                emitCurtainVertex(vc, mat, x0, y1, z0, i01, rLo, gLo, bLo, rHi, gHi, bHi);
                emitCurtainVertex(vc, mat, x1, y1, z1, i11, rLo, gLo, bLo, rHi, gHi, bHi);
                emitCurtainVertex(vc, mat, x1, y0, z1, i10, rLo, gLo, bLo, rHi, gHi, bHi);

                emitCurtainVertex(vc, mat, x1, y0, z1, i10, rLo, gLo, bLo, rHi, gHi, bHi);
                emitCurtainVertex(vc, mat, x1, y1, z1, i11, rLo, gLo, bLo, rHi, gHi, bHi);
                emitCurtainVertex(vc, mat, x0, y1, z0, i01, rLo, gLo, bLo, rHi, gHi, bHi);
                emitCurtainVertex(vc, mat, x0, y0, z0, i00, rLo, gLo, bLo, rHi, gHi, bHi);
            }
        }
    }

    private static float computeColumnIntensity(float worldCoord, float time, int layer) {
        float w1 = 0.5f + 0.5f * Mth.sin(worldCoord * 1.95f + time * 0.65f + layer * 1.7f);
        float w2 = 0.5f + 0.5f * Mth.sin(worldCoord * 4.35f - time * 1.05f + layer * 2.4f);
        float w3 = 0.5f + 0.5f * Mth.sin(worldCoord * 0.85f + time * 0.35f - layer * 1.1f);
        return 0.28f + 0.72f * (0.50f * w1 + 0.30f * w2 + 0.20f * w3);
    }

    private static float computeVerticalFade(float vFrac) {
        float topFade = (float) Math.pow(Math.max(0.0f, 1.0f - vFrac), 2.1);
        float bottomBoost = Mth.clamp(vFrac * 16.0f + 0.55f, 0.55f, 1.0f);
        return topFade * bottomBoost;
    }

    private static void emitCurtainVertex(
        VertexConsumer vc,
        Matrix4f mat,
        float x,
        float y,
        float z,
        float intensity,
        int rLo,
        int gLo,
        int bLo,
        int rHi,
        int gHi,
        int bHi
    ) {
        float clamped = Mth.clamp(intensity, 0.0f, 1.0f);
        int r = Math.round(Mth.lerp(clamped, rLo, rHi));
        int g = Math.round(Mth.lerp(clamped, gLo, gHi));
        int b = Math.round(Mth.lerp(clamped, bLo, bHi));
        int a = Math.round(clamped * 102f);
        vc.addVertex(mat, x, y, z)
            .setColor(r, g, b, a)
            .setUv(0.5f, 0.5f)
            .setOverlay(OverlayTexture.NO_OVERLAY)
            .setLight(0xF000F0)
            .setNormal(0.0f, 1.0f, 0.0f);
    }
}
