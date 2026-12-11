package com.swampwanderer.client;

import com.swampwanderer.SwampWandererMod;
import com.swampwanderer.event.BossEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;

/**
 * Client-side input lockdown when player is afflicted with Root Stun.
 */
@EventBusSubscriber(modid = SwampWandererMod.MODID, value = Dist.CLIENT)
public final class ClientBossEvents {
    private static int lockedHotbarSlot = -1;

    private ClientBossEvents() {}

    @SubscribeEvent
    public static void onMovementInputUpdate(MovementInputUpdateEvent event) {
        Player player = event.getEntity();
        if (BossEvents.isRootStunned((LivingEntity) player)) {
            event.getInput().forwardImpulse = 0.0f;
            event.getInput().leftImpulse = 0.0f;
            event.getInput().up = false;
            event.getInput().down = false;
            event.getInput().left = false;
            event.getInput().right = false;
            event.getInput().jumping = false;
            event.getInput().shiftKeyDown = false;
        }
    }

    @SubscribeEvent
    public static void onInteractionKey(InputEvent.InteractionKeyMappingTriggered event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (BossEvents.isRootStunned((LivingEntity) player)) {
            event.setCanceled(true);
            event.setSwingHand(false);
        }
    }

    @SubscribeEvent
    public static void onMouseScroll(InputEvent.MouseScrollingEvent event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (BossEvents.isRootStunned((LivingEntity) player)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onClientTickPre(ClientTickEvent.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (BossEvents.isRootStunned((LivingEntity) player)) {
            if (lockedHotbarSlot < 0) {
                lockedHotbarSlot = player.getInventory().selected;
            } else {
                player.getInventory().selected = lockedHotbarSlot;
            }
            for (KeyMapping hotbarKey : mc.options.keyHotbarSlots) {
                while (hotbarKey.consumeClick()) {
                }
                hotbarKey.setDown(false);
            }
            mc.options.keyAttack.setDown(false);
            mc.options.keyUse.setDown(false);
            mc.options.keyJump.setDown(false);
            mc.options.keyShift.setDown(false);
            for (KeyMapping km : mc.options.keyMappings) {
                if (!km.getCategory().toLowerCase().contains("epicfight") && !km.getName().toLowerCase().contains("epicfight")) continue;
                while (km.consumeClick()) {
                }
                km.setDown(false);
            }
        } else {
            lockedHotbarSlot = -1;
        }
    }
}
