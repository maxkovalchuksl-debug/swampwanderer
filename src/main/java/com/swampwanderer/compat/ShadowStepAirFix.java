package com.swampwanderer.compat;

import com.swampwanderer.SwampWandererMod;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * While the WOM "Shadow Step" dodge animation is playing:
 * 1) Vertical movement is frozen (no gravity, Y velocity = 0, fallDistance = 0) so mid-air activation never drops.
 * 2) If the player keeps holding Alt (dodge key), Shadow Step extends continuously while draining 5% max mana/sec
 *    until Alt is released or mana runs out.
 */
@EventBusSubscriber(modid = SwampWandererMod.MODID, bus = EventBusSubscriber.Bus.GAME)
public final class ShadowStepAirFix {
    private static final String TAG_FROZEN = "swampwanderer_shadow_step_nograv";
    private static final String TAG_HOLD = "swampwanderer_shadow_step_hold";
    private static final String TAG_YROT = "swampwanderer_shadow_step_yrot";
    private static final float MANA_PCT_PER_SEC = 0.05f; // 5% of max mana per second (20 ticks)

    private ShadowStepAirFix() {}

    @SubscribeEvent
    public static void onPlayerTickPre(PlayerTickEvent.Pre event) {
        Player player = event.getEntity();
        boolean inShadowStep = isInShadowStep(player);
        var tag = player.getPersistentData();
        boolean frozen = tag.getBoolean(TAG_FROZEN);

        // Continuous dense custom shadow smoke cloak following the player throughout the entire Lich step dash
        int stepSmoke = tag.getInt("swampwanderer_lich_step_smoke_ticks");
        if (stepSmoke > 0) {
            tag.putInt("swampwanderer_lich_step_smoke_ticks", stepSmoke - 1);
            if (player instanceof ServerPlayer sp && sp.level() instanceof ServerLevel sl) {
                spawnMovingCloak(sl, sp);
            }
        }

        if (inShadowStep) {
            if (!frozen) {
                tag.putBoolean(TAG_FROZEN, !player.isNoGravity());
                if (!player.isNoGravity()) {
                    player.setNoGravity(true);
                }
            }
            var v = player.getDeltaMovement();
            if (v.y != 0.0) {
                player.setDeltaMovement(v.x, 0.0, v.z);
            }
            player.fallDistance = 0.0f;

            // Dense custom shadow cloak moves WITH the player for the ENTIRE Shadow Step (not just when extending!)
            if (player instanceof ServerPlayer sp && sp.level() instanceof ServerLevel sl) {
                spawnMovingCloak(sl, sp);
            }

            // Client-side live steering, glide, braking & animation clamp
            if (player.level().isClientSide()) {
                ClientPart.tickControl(player);
            }
            // Server-side continuous Shadow Step extension while holding Alt (5% max mana/sec)
            if (player instanceof ServerPlayer sp && tag.getBoolean(TAG_HOLD)) {
                extendShadowStep(sp, tag);
            }
        } else {
            if (player.level().isClientSide()) {
                ClientPart.resetSteer();
            }
            if (frozen) {
                tag.putBoolean(TAG_FROZEN, false);
                tag.putBoolean(TAG_HOLD, false);
                player.setNoGravity(false);
            }
        }
    }

    private static void spawnMovingCloak(ServerLevel sl, ServerPlayer sp) {
        var wisp = SwampWandererMod.BLACK_SMOKE_WISP.get();
        var aura = SwampWandererMod.SHADOW_AURA.get();
        double cx = sp.getX();
        double cy = sp.getY() + 0.9;
        double cz = sp.getZ();
        // Zero-speed dense core right over the player's silhouette + surrounding shroud
        sl.sendParticles(wisp, cx, cy, cz, 14, 0.28, 0.56, 0.28, 0.008);
        sl.sendParticles(aura, cx, cy, cz, 14, 0.30, 0.58, 0.30, 0.006);
    }

    private static final double EXTEND_SPEED = 0.58;
    private static final double BASE_DASH_SPEED = 0.48;

    private static void extendShadowStep(ServerPlayer sp, net.minecraft.nbt.CompoundTag tag) {
        if (!(sp.getMainHandItem().getItem() instanceof com.swampwanderer.item.LichBlackKatanaItem)) {
            tag.putBoolean(TAG_HOLD, false);
            return;
        }
        float manaPerTick = (IronsSpellbooksCompat.getMaxMana(sp) * MANA_PCT_PER_SEC) / 20.0f;
        if (!com.swampwanderer.combat.WeaponAbilitySystem.tryConsumeMana(sp, LichKatanaCombat.ABILITY_SHADOW_STEP, manaPerTick)) {
            tag.putBoolean(TAG_HOLD, false);
            return;
        }
        try {
            var patch = yesman.epicfight.world.capabilities.EpicFightCapabilities.getEntityPatch(
                sp, yesman.epicfight.world.capabilities.entitypatch.player.ServerPlayerPatch.class);
            if (patch == null) {
                return;
            }
            // Refresh invulnerability while actively extending Shadow Step
            tag.putLong("swampwanderer_dodge_invuln_until", sp.level().getGameTime() + 6L);

            // Smoothly hold inside the gliding portion of the clip WITHOUT re-triggering begin()/sound or root-motion reset
            var ap = patch.getServerAnimator().animationPlayer;
            var animAcc = ap.getRealAnimation();
            if (animAcc != null && animAcc.get() != null) {
                float total = animAcc.get().getTotalTime();
                float holdAt = total * 0.40f;
                if (ap.getElapsedTime() >= total * 0.46f || ap.isEnd()) {
                    ap.setElapsedTime(holdAt, holdAt);
                }
            }

            if (sp.level() instanceof ServerLevel sl) {
                var wisp = SwampWandererMod.BLACK_SMOKE_WISP.get();
                var aura = SwampWandererMod.SHADOW_AURA.get();
                double cx = sp.getX();
                double cy = sp.getY() + 0.9;
                double cz = sp.getZ();
                // Dense custom shadow cloak shrouding the player every tick during Shadow Step (zero vanilla smoke)
                sl.sendParticles(wisp, cx, cy, cz, 8, 0.32, 0.58, 0.32, 0.015);
                sl.sendParticles(aura, cx, cy, cz, 8, 0.34, 0.60, 0.34, 0.01);
            }
        } catch (Throwable ignored) {}
    }

    private static boolean isInShadowStep(Player player) {
        try {
            if (player.level().isClientSide()) {
                return ClientPart.isInShadowStep(player);
            }
            var patch = yesman.epicfight.world.capabilities.EpicFightCapabilities.getEntityPatch(
                player, yesman.epicfight.world.capabilities.entitypatch.player.ServerPlayerPatch.class);
            if (patch == null) {
                return false;
            }
            var player0 = patch.getServerAnimator().animationPlayer;
            return !player0.isEnd() && isShadowStepAnimation(player0.getRealAnimation());
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static boolean isShadowStepAnimation(yesman.epicfight.api.asset.AssetAccessor<?> anim) {
        if (anim == null || anim.registryName() == null) {
            return false;
        }
        return anim.registryName().getPath().contains("shadow_step");
    }

    /** Isolated so server-side class loading never touches client-only Epic Fight classes. */
    private static final class ClientPart {
        private static float activeSteerYaw = Float.NaN;
        private static boolean wasInShadowStep = false;

        static void resetSteer() {
            activeSteerYaw = Float.NaN;
            wasInShadowStep = false;
        }

        static boolean isInShadowStep(Player player) {
            if (player != net.minecraft.client.Minecraft.getInstance().player) {
                return false;
            }
            var patch = yesman.epicfight.world.capabilities.EpicFightCapabilities.getEntityPatch(
                player, yesman.epicfight.client.world.capabilites.entitypatch.player.LocalPlayerPatch.class);
            if (patch == null) {
                return false;
            }
            var ap = patch.getClientAnimator().baseLayer.animationPlayer;
            return !ap.isEnd() && isShadowStepAnimation(ap.getRealAnimation());
        }

        static void tickControl(Player player) {
            var mc = net.minecraft.client.Minecraft.getInstance();
            if (player != mc.player || mc.screen != null) {
                return;
            }
            float camYaw = com.swampwanderer.client.InventoryTabsHandler.getAimYaw(mc);
            if (!wasInShadowStep || Float.isNaN(activeSteerYaw)) {
                activeSteerYaw = com.swampwanderer.client.InventoryTabsHandler.getShadowStepMoveYaw(camYaw);
                wasInShadowStep = true;
            }

            boolean holdingKatana = player.getMainHandItem().getItem() instanceof com.swampwanderer.item.LichBlackKatanaItem;
            boolean extending = holdingKatana
                && yesman.epicfight.client.input.EpicFightKeyMappings.DODGE.isDown()
                && !mc.options.keyShift.isDown()
                && IronsSpellbooksCompat.getClientMana() >= 1;

            int fwdKey = (mc.options.keyUp.isDown() ? 1 : 0) - (mc.options.keyDown.isDown() ? 1 : 0);
            int leftKey = (mc.options.keyLeft.isDown() ? 1 : 0) - (mc.options.keyRight.isDown() ? 1 : 0);
            float targetYaw;
            if (fwdKey != 0 || leftKey != 0) {
                targetYaw = com.swampwanderer.client.InventoryTabsHandler.computeRawCameraMoveYaw(mc, activeSteerYaw);
            } else if (extending) {
                targetYaw = camYaw;
            } else {
                targetYaw = activeSteerYaw;
            }
            float maxStep = extending ? 28.0f : 20.0f;
            float delta = net.minecraft.util.Mth.wrapDegrees(targetYaw - activeSteerYaw);
            activeSteerYaw = net.minecraft.util.Mth.wrapDegrees(
                activeSteerYaw + net.minecraft.util.Mth.clamp(delta, -maxStep, maxStep)
            );
            com.swampwanderer.client.InventoryTabsHandler.setShadowStepMoveYaw(activeSteerYaw);

            var patch = yesman.epicfight.world.capabilities.EpicFightCapabilities.getEntityPatch(
                player, yesman.epicfight.client.world.capabilites.entitypatch.player.LocalPlayerPatch.class);
            if (patch == null) {
                return;
            }
            var ap = patch.getClientAnimator().baseLayer.animationPlayer;
            var animAcc = ap.getRealAnimation();
            boolean isBackAnim = animAcc != null
                && animAcc.registryName() != null
                && animAcc.registryName().getPath().contains("backward");

            float visualYaw = isBackAnim
                ? net.minecraft.util.Mth.wrapDegrees(activeSteerYaw + 180.0f)
                : activeSteerYaw;
            patch.setModelYRot(visualYaw, false);
            player.yBodyRot = visualYaw;

            double rad = Math.toRadians(activeSteerYaw);
            double dx = -Math.sin(rad);
            double dz = Math.cos(rad);
            var v = player.getDeltaMovement();
            double curSpd = Math.hypot(v.x, v.z);

            if (extending) {
                if (animAcc != null && animAcc.get() != null) {
                    float total = animAcc.get().getTotalTime();
                    float holdAt = total * 0.40f;
                    if (ap.getElapsedTime() >= total * 0.46f) {
                        ap.setElapsedTime(holdAt, holdAt);
                    }
                }
                player.setDeltaMovement(dx * EXTEND_SPEED, 0.0, dz * EXTEND_SPEED);
            } else if (animAcc != null && animAcc.get() != null) {
                float total = animAcc.get().getTotalTime();
                if (ap.getElapsedTime() < total * 0.70f) {
                    double spd = Math.max(curSpd, BASE_DASH_SPEED);
                    player.setDeltaMovement(dx * spd, 0.0, dz * spd);
                } else {
                    double spd = curSpd * 0.65;
                    player.setDeltaMovement(dx * spd, 0.0, dz * spd);
                }
            }
        }
    }
}
