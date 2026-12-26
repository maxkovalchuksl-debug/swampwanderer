package com.swampwanderer.classes;

import com.swampwanderer.SwampWandererMod;
import com.swampwanderer.client.ProgressionClientState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;

/**
 * Client-side footstep suppression for Assassin's "Безшумний крок" perk,
 * handling both vanilla footsteps and Presence Footsteps sounds.
 */
@EventBusSubscriber(modid = SwampWandererMod.MODID, value = Dist.CLIENT)
public final class ClassClientSoundHandler {
    private static final ThreadLocal<Boolean> REENTERING = ThreadLocal.withInitial(() -> Boolean.FALSE);

    private ClassClientSoundHandler() {}

    @SubscribeEvent
    public static void onPlaySound(PlaySoundEvent event) {
        if (Boolean.TRUE.equals(REENTERING.get())) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || event.getSound() == null) {
            return;
        }
        SoundInstance sound = event.getSound();
        ResourceLocation loc = sound.getLocation();
        if (loc == null) {
            return;
        }
        String ns = loc.getNamespace();
        String path = loc.getPath();
        boolean isStep = path.contains(".step")
            || path.endsWith("_step")
            || ("presencefootsteps".equals(ns) && (path.contains("step") || path.contains("walk") || path.contains("run") || path.contains("land")));
        if (!isStep) {
            return;
        }
        double distSqr = mc.player.distanceToSqr(sound.getX(), sound.getY(), sound.getZ());
        if (distSqr > 4.0) {
            return;
        }
        double red = ClassStatCalculator.compute(
            ProgressionClientState.getClassData(), ClassConfigManager.get()
        ).quietStepsReduction();
        if (red <= 0.001) {
            return;
        }
        if (red >= 0.99) {
            event.setSound(null);
            return;
        }
        float volMult = (float) Math.max(0.0, 1.0 - red);
        float baseVol = 1.0f;
        float basePitch = 1.0f;
        try {
            baseVol = sound.getVolume();
            basePitch = sound.getPitch();
        } catch (Throwable ignored) {
        }
        if (!Float.isFinite(baseVol) || baseVol <= 0.01f) {
            baseVol = 1.0f;
        }
        if (!Float.isFinite(basePitch) || basePitch <= 0.01f) {
            basePitch = 1.0f;
        }
        if (baseVol * volMult <= 0.01f) {
            event.setSound(null);
            return;
        }
        REENTERING.set(Boolean.TRUE);
        try {
            event.setSound(new SimpleSoundInstance(
                loc,
                sound.getSource(),
                baseVol * volMult,
                basePitch,
                SoundInstance.createUnseededRandom(),
                sound.isLooping(),
                sound.getDelay(),
                sound.getAttenuation(),
                sound.getX(),
                sound.getY(),
                sound.getZ(),
                sound.isRelative()
            ));
        } finally {
            REENTERING.set(Boolean.FALSE);
        }
    }
}
