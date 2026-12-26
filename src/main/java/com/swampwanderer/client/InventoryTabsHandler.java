package com.swampwanderer.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.swampwanderer.SwampWandererMod;
import com.swampwanderer.client.ProgressionScreen.Tab;
import com.swampwanderer.compat.EpicFightSkillBridge;
import com.swampwanderer.compat.IronsSpellbooksCompat;
import com.swampwanderer.compat.IronsSpellbooksCompat.MagicSpellView;
import com.swampwanderer.progression.PlayerProgressionData;
import com.swampwanderer.progression.ProgressionNetwork.ActivateQuenPayload;
import com.swampwanderer.progression.ProgressionNetwork.CastBuiltInSpellPayload;
import com.swampwanderer.progression.ProgressionNetwork.CurioSwapPayload;
import com.swampwanderer.progression.ProgressionNetwork.EquipBuiltInSpellPayload;
import com.swampwanderer.progression.ProgressionNetwork.ExtraBagClickPayload;
import com.swampwanderer.progression.ProgressionNetwork.GodOfWarDodgePayload;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CraftingScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ContainerScreenEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.type.inventory.ICurioStacksHandler;
import top.theillusivec4.curios.api.type.inventory.IDynamicStackHandler;
import top.theillusivec4.curios.common.network.client.CPacketToggleRender;

/**
 * Compact 3-frame dark FTB Inventory (Armor/Curios | Bag+Hotbar | Stats+MagicSlots),
 * dedicated Crafting (+JEI & available craftables) tab, and Quen + spell slot hotkeys.
 */
@EventBusSubscriber(modid = SwampWandererMod.MODID, value = Dist.CLIENT)
public final class InventoryTabsHandler {
    private static final java.util.Map<Integer, Byte> CLIENT_VINE_FANG_HIDDEN_MASK = new java.util.HashMap<>();
    private static boolean cachedBackstabIndicator = false;

    public static byte getClientVineFangHiddenMask(int entityId) {
        return CLIENT_VINE_FANG_HIDDEN_MASK.getOrDefault(entityId, (byte) 0);
    }

    private static final String CURIOS_SCREEN_CLASS = "top.theillusivec4.curios.client.gui.CuriosScreen";
    private static final int TOP_BAR_H = 24;
    private static final int RAIL_W = 22;

    public static final KeyMapping OPEN_PROGRESSION_KEY = new KeyMapping(
        "key.swampwanderer.progression",
        KeyConflictContext.IN_GAME,
        InputConstants.Type.KEYSYM,
        GLFW.GLFW_KEY_J,
        "key.categories.swampwanderer"
    );

    public static final KeyMapping OPEN_WEAPON_POS_DEV_KEY = new KeyMapping(
        "key.swampwanderer.weapon_pos_dev",
        KeyConflictContext.IN_GAME,
        InputConstants.Type.KEYSYM,
        GLFW.GLFW_KEY_F7,
        "key.categories.swampwanderer"
    );

    public static final KeyMapping OPEN_DEV_CONFIG_KEY = new KeyMapping(
        "key.swampwanderer.dev_config",
        KeyConflictContext.IN_GAME,
        InputConstants.Type.KEYSYM,
        GLFW.GLFW_KEY_F8,
        "key.categories.swampwanderer"
    );

    public static final KeyMapping WEAPON_ABILITY_KEY = new KeyMapping(
        "key.swampwanderer.weapon_ability",
        KeyConflictContext.IN_GAME,
        InputConstants.Type.MOUSE,
        GLFW.GLFW_MOUSE_BUTTON_4,
        "key.categories.swampwanderer"
    );

    public static final KeyMapping BACKSTAB_STRIKE_KEY = new KeyMapping(
        "key.swampwanderer.katana_backstab",
        KeyConflictContext.IN_GAME,
        InputConstants.Type.MOUSE,
        GLFW.GLFW_MOUSE_BUTTON_5,
        "key.categories.swampwanderer"
    );

    public static final KeyMapping CAST_BUILTIN_SPELL_KEY = new KeyMapping(
        "key.swampwanderer.cast_slot",
        KeyConflictContext.IN_GAME,
        InputConstants.Type.KEYSYM,
        GLFW.GLFW_KEY_V,
        "key.categories.swampwanderer"
    );

    public static final KeyMapping CYCLE_BUILTIN_SPELL_KEY = new KeyMapping(
        "key.swampwanderer.cycle_slot",
        KeyConflictContext.IN_GAME,
        InputConstants.Type.KEYSYM,
        GLFW.GLFW_KEY_B,
        "key.categories.swampwanderer"
    );

    public static final KeyMapping[] SPELL_SLOT_KEYS = new KeyMapping[8];
    static {
        for (int i = 0; i < SPELL_SLOT_KEYS.length; i++) {
            SPELL_SLOT_KEYS[i] = new KeyMapping(
                "key.swampwanderer.spell_slot_" + (i + 1),
                KeyConflictContext.IN_GAME,
                InputConstants.Type.KEYSYM,
                InputConstants.UNKNOWN.getValue(),
                "key.categories.swampwanderer"
            );
        }
    }

    private static final int LEFT_FRAME_W = 148;
    private static final int LEFT_PROGRESS_H = 27;
    private static final int LEFT_BODY_OFFSET_Y = 35;
    private static final int LEFT_ENTITY_H = 98;
    private static final ResourceLocation ISS_MANA_OVERLAY_ID =
        ResourceLocation.fromNamespaceAndPath("irons_spellbooks", "mana_overlay");
    private static final ResourceLocation APPLESKIN_FOOD_OFFSET_ID =
        ResourceLocation.fromNamespaceAndPath("appleskin", "food_offset");
    private static boolean manaBarDrawnThisFrame = false;

    private static boolean craftingMode = false;
    private static final SharedBagGrid SHARED_BAG_GRID = new SharedBagGrid();
    private static SharedBagGrid.Layout lastBagLayout = null;
    private static MagicSlotsGrid.Layout lastMagicLayout = null;
    private static int lastHotbarSlotSize = 22;
    private static int lastCraftSlotSize = 22;
    private static int statsScroll = 0;
    private static int statsMaxScroll = 0;
    private static int curioScrollRow = 0;
    private static boolean chatPoseShifted = false;
    private static long lastDodgeTapMs = 0L;
    private static int lichStepDistance = 3;
    private static boolean wasDodgeDownLich = false;
    private static boolean lastSentShadowStepHold = false;
    private static float lastShadowStepMoveYaw = Float.NaN;

    public static float getShadowStepMoveYaw(float fallback) {
        return Float.isNaN(lastShadowStepMoveYaw) ? fallback : lastShadowStepMoveYaw;
    }

    public static void setShadowStepMoveYaw(float yaw) {
        lastShadowStepMoveYaw = yaw;
    }

    public static float computeRawCameraMoveYaw(Minecraft mc, float fallbackIfNoKeys) {
        int fwdKey = (mc.options.keyUp.isDown() ? 1 : 0) - (mc.options.keyDown.isDown() ? 1 : 0);
        int leftKey = (mc.options.keyLeft.isDown() ? 1 : 0) - (mc.options.keyRight.isDown() ? 1 : 0);
        if (fwdKey == 0 && leftKey == 0) {
            return fallbackIfNoKeys;
        }
        float offset = (float) Math.toDegrees(Math.atan2(-leftKey, fwdKey));
        return net.minecraft.util.Mth.wrapDegrees(getAimYaw(mc) + offset);
    }
    private static Map<ResourceLocation, MagicSpellView> cachedSpellsById = Map.of();

    private record CurioSlotEntry(String identifier, int index, ItemStack stack, Component slotName, boolean rendered) {}

    private InventoryTabsHandler() {}

    public static boolean isCraftingMode() {
        return craftingMode;
    }

    public static void setCraftingMode(boolean crafting) {
        craftingMode = crafting;
    }

    @SubscribeEvent
    public static void registerKeyMappings(RegisterKeyMappingsEvent event) {
        event.register(OPEN_PROGRESSION_KEY);
        event.register(OPEN_WEAPON_POS_DEV_KEY);
        event.register(OPEN_DEV_CONFIG_KEY);
        event.register(WEAPON_ABILITY_KEY);
        event.register(BACKSTAB_STRIKE_KEY);
        event.register(CAST_BUILTIN_SPELL_KEY);
        event.register(CYCLE_BUILTIN_SPELL_KEY);
        for (KeyMapping km : SPELL_SLOT_KEYS) {
            event.register(km);
        }
    }

    private static int selectedHiveCrookSpell = 0;

    public static int getSelectedHiveCrookSpell() {
        return selectedHiveCrookSpell;
    }

    public static void setSelectedHiveCrookSpell(int idx) {
        int n = IronsSpellbooksCompat.HIVE_CROOK_SPELLS.size();
        selectedHiveCrookSpell = (n > 0) ? Math.max(0, Math.min(n - 1, idx)) : 0;
    }

    private static boolean isHoldingHiveCrook(Minecraft mc) {
        return mc.player != null
            && (mc.player.getMainHandItem().getItem() instanceof com.swampwanderer.item.HiveCrookItem
                || mc.player.getOffhandItem().getItem() instanceof com.swampwanderer.item.HiveCrookItem);
    }

    private static ItemStack getHeldGenericIronsStaff(Minecraft mc) {
        if (mc.player == null) {
            return ItemStack.EMPTY;
        }
        if (IronsSpellbooksCompat.isGenericIronsStaff(mc.player.getMainHandItem())) {
            return mc.player.getMainHandItem();
        }
        if (IronsSpellbooksCompat.isGenericIronsStaff(mc.player.getOffhandItem())) {
            return mc.player.getOffhandItem();
        }
        return ItemStack.EMPTY;
    }

    private static String shortKeyLabel(KeyMapping km) {
        String keyLbl = km.getTranslatedKeyMessage().getString();
        if (keyLbl.length() > 4) {
            keyLbl = keyLbl.replace("Mouse Button ", "M").replace("Button ", "M");
        }
        if (keyLbl.length() > 5) {
            keyLbl = keyLbl.substring(0, 5);
        }
        return keyLbl;
    }

    private static boolean lichRevolverStanceHeld = false;
    private static boolean wasHoldingLichKatana = false;

    private static boolean interruptClientKatanaAttack(Minecraft mc, boolean includeGuardAndAim) {
        if (mc.player == null || !EpicFightSkillBridge.isLoaded()) {
            return false;
        }
        yesman.epicfight.client.world.capabilites.entitypatch.player.LocalPlayerPatch localPatch =
            yesman.epicfight.world.capabilities.EpicFightCapabilities.getEntityPatch(
                mc.player,
                yesman.epicfight.client.world.capabilites.entitypatch.player.LocalPlayerPatch.class
            );
        if (localPatch == null) {
            return false;
        }
        var animator = localPatch.getClientAnimator();
        java.util.List<yesman.epicfight.api.asset.AssetAccessor<? extends yesman.epicfight.api.animation.types.StaticAnimation>> toStop = new java.util.ArrayList<>();
        for (var layer : animator.getAllLayers()) {
            var ap = layer.animationPlayer;
            if (ap == null || ap.isEnd()) {
                continue;
            }
            var realAnim = ap.getRealAnimation();
            if (realAnim == null) {
                continue;
            }
            boolean isAttack = realAnim == com.swampwanderer.compat.EpicFightCompat.LICH_KATANA_AUTO1
                || realAnim == com.swampwanderer.compat.EpicFightCompat.LICH_KATANA_AUTO2
                || realAnim == com.swampwanderer.compat.EpicFightCompat.LICH_KATANA_AUTO3
                || realAnim == com.swampwanderer.compat.EpicFightCompat.LICH_KATANA_DASH
                || realAnim == com.swampwanderer.compat.EpicFightCompat.LICH_KATANA_AIRSLASH
                || realAnim.get() instanceof yesman.epicfight.api.animation.types.AttackAnimation;
            boolean isGuardOrAim = includeGuardAndAim && (
                realAnim == com.swampwanderer.compat.EpicFightCompat.LICH_KATANA_GUARD
                || realAnim == com.swampwanderer.compat.EpicFightCompat.LICH_REVOLVER_AIMING
            );
            if (isAttack || isGuardOrAim) {
                toStop.add(realAnim);
            }
        }
        if (toStop.isEmpty()) {
            return false;
        }
        for (var anim : toStop) {
            localPatch.stopPlaying(anim);
        }
        localPatch.updateEntityState();
        return true;
    }
    private static boolean clientQuenGuardHeld = false;
    private static int revolverChargeTicks = 0;

    public static boolean isLichRevolverStanceHeld() {
        return lichRevolverStanceHeld;
    }

    public static float getAimYaw(Minecraft mc) {
        if (ShoulderSurfingCompat.isShoulderSurfingActive()) {
            return ShoulderSurfingCompat.getCameraYaw(mc.player.getYRot());
        }
        var cam = yesman.epicfight.api.client.camera.EpicFightCameraAPI.getInstance();
        return cam.isTPSMode() ? cam.getCameraYRot() : mc.player.getYRot();
    }

    private static float getAimPitch(Minecraft mc) {
        if (ShoulderSurfingCompat.isShoulderSurfingActive()) {
            return ShoulderSurfingCompat.getCameraPitch(mc.player.getXRot());
        }
        var cam = yesman.epicfight.api.client.camera.EpicFightCameraAPI.getInstance();
        return cam.isTPSMode() ? cam.getCameraXRot() : mc.player.getXRot();
    }

    private static float[] getCrosshairShotAngles(Minecraft mc) {
        float fallbackYaw = getAimYaw(mc);
        float fallbackPitch = getAimPitch(mc);
        if (mc.level == null || mc.player == null) {
            return new float[]{fallbackYaw, fallbackPitch};
        }
        var mainCam = mc.gameRenderer.getMainCamera();
        net.minecraft.world.phys.Vec3 camPos = mainCam.getPosition();
        net.minecraft.world.phys.Vec3 camLook = net.minecraft.world.phys.Vec3.directionFromRotation(fallbackPitch, fallbackYaw).normalize();
        double range = 54.0;
        net.minecraft.world.phys.Vec3 camEnd = camPos.add(camLook.scale(range));

        var blockHit = mc.level.clip(new net.minecraft.world.level.ClipContext(
            camPos, camEnd,
            net.minecraft.world.level.ClipContext.Block.COLLIDER,
            net.minecraft.world.level.ClipContext.Fluid.NONE,
            mc.player
        ));
        net.minecraft.world.phys.Vec3 targetPoint = blockHit.getType() == net.minecraft.world.phys.HitResult.Type.MISS
            ? camEnd
            : blockHit.getLocation();
        double bestDistSq = camPos.distanceToSqr(targetPoint);

        var searchBox = new net.minecraft.world.phys.AABB(camPos, targetPoint).inflate(1.0);
        var entHit = net.minecraft.world.entity.projectile.ProjectileUtil.getEntityHitResult(
            mc.player, camPos, targetPoint, searchBox,
            e -> e instanceof net.minecraft.world.entity.LivingEntity && e.isAlive() && e.isPickable(),
            bestDistSq
        );
        if (entHit != null) {
            targetPoint = entHit.getLocation();
        }

        net.minecraft.world.phys.Vec3 eye = mc.player.getEyePosition();
        net.minecraft.world.phys.Vec3 toTarget = targetPoint.subtract(eye);
        double horiz = Math.sqrt(toTarget.x * toTarget.x + toTarget.z * toTarget.z);
        if (horiz < 1e-4 && Math.abs(toTarget.y) < 1e-4) {
            return new float[]{fallbackYaw, fallbackPitch};
        }
        float yaw = (float) (net.minecraft.util.Mth.atan2(toTarget.z, toTarget.x) * (180.0 / Math.PI)) - 90.0f;
        float pitch = (float) (-net.minecraft.util.Mth.atan2(toTarget.y, horiz) * (180.0 / Math.PI));
        return new float[]{yaw, pitch};
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onMovementInput(net.neoforged.neoforge.client.event.MovementInputUpdateEvent event) {
        if (LichShadowVfxRenderer.isBackstabLocked()) {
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

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onInteractionKey(net.neoforged.neoforge.client.event.InputEvent.InteractionKeyMappingTriggered event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && mc.player.hasEffect(com.swampwanderer.SwampWandererMod.QUEN_SHIELD) && event.isAttack()) {
            event.setCanceled(true);
            event.setSwingHand(false);
            return;
        }
        if (lichRevolverStanceHeld && (event.isAttack() || event.isUseItem())) {
            event.setCanceled(true);
            event.setSwingHand(false);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onClientTickPre(ClientTickEvent.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.screen != null || !EpicFightSkillBridge.isLoaded()) {
            return;
        }
        if (GrabClientHandler.isLocalPlayerHolding()) {
            // Block Alt dodge roll, katana backstab, weapon skills, and combos while holding a grabbed target
            while (yesman.epicfight.client.input.EpicFightKeyMappings.DODGE.consumeClick()) {}
            while (yesman.epicfight.client.input.EpicFightKeyMappings.ATTACK.consumeClick()) {}
            while (yesman.epicfight.client.input.EpicFightKeyMappings.GUARD.consumeClick()) {}
            while (yesman.epicfight.client.input.EpicFightKeyMappings.WEAPON_INNATE_SKILL.consumeClick()) {}
            while (BACKSTAB_STRIKE_KEY.consumeClick()) {}
            while (WEAPON_ABILITY_KEY.consumeClick()) {}
            return;
        }
        if (BloodsandBastionClientHandler.isLocalPlayerControlsLocked()) {
            while (yesman.epicfight.client.input.EpicFightKeyMappings.DODGE.consumeClick()) {}
            while (yesman.epicfight.client.input.EpicFightKeyMappings.ATTACK.consumeClick()) {}
            while (yesman.epicfight.client.input.EpicFightKeyMappings.GUARD.consumeClick()) {}
            while (yesman.epicfight.client.input.EpicFightKeyMappings.WEAPON_INNATE_SKILL.consumeClick()) {}
            while (BACKSTAB_STRIKE_KEY.consumeClick()) {}
            if (BloodsandBastionClientHandler.isLocalPlayerShielding()) {
                while (WEAPON_ABILITY_KEY.consumeClick()) {}
            }
            return;
        }
        if (lichRevolverStanceHeld) {
            boolean attackPressed = false;
            while (yesman.epicfight.client.input.EpicFightKeyMappings.ATTACK.consumeClick()) {
                attackPressed = true;
            }
            while (mc.options.keyAttack.consumeClick()) {
                attackPressed = true;
            }
            if (attackPressed) {
                float[] angles = getCrosshairShotAngles(mc);
                PacketDistributor.sendToServer(new com.swampwanderer.progression.ProgressionNetwork.RevolverShootPayload(
                    false, angles[0], angles[1]
                ));
            }
            boolean guardPressed = false;
            while (yesman.epicfight.client.input.EpicFightKeyMappings.GUARD.consumeClick()) {
                guardPressed = true;
            }
            while (mc.options.keyUse.consumeClick()) {
                guardPressed = true;
            }
            if (guardPressed) {
                float[] angles = getCrosshairShotAngles(mc);
                PacketDistributor.sendToServer(new com.swampwanderer.progression.ProgressionNetwork.RevolverShootPayload(
                    true, angles[0], angles[1]
                ));
            }
            while (yesman.epicfight.client.input.EpicFightKeyMappings.WEAPON_INNATE_SKILL.consumeClick()) {
                // Block katana innate skill while aiming revolver
            }
        }
        revolverChargeTicks = 0;
        LichShadowVfxRenderer.setClientChargeProgress(0.0f);
        boolean holdingLichKatana = mc.player.getMainHandItem().getItem() instanceof com.swampwanderer.item.LichBlackKatanaItem;
        boolean quenActive = mc.player.hasEffect(com.swampwanderer.SwampWandererMod.QUEN_SHIELD);
        if (holdingLichKatana && !lichRevolverStanceHeld && !quenActive
                && (mc.options.keyUse.isDown() || yesman.epicfight.client.input.EpicFightKeyMappings.GUARD.isDown())) {
            if (interruptClientKatanaAttack(mc, false)) {
                if (!clientQuenGuardHeld) {
                    clientQuenGuardHeld = true;
                    PacketDistributor.sendToServer(new com.swampwanderer.progression.ProgressionNetwork.QuenGuardStatePayload(true));
                }
                yesman.epicfight.client.world.capabilites.entitypatch.player.LocalPlayerPatch localPatch =
                    yesman.epicfight.world.capabilities.EpicFightCapabilities.getEntityPatch(
                        mc.player,
                        yesman.epicfight.client.world.capabilites.entitypatch.player.LocalPlayerPatch.class
                    );
                if (localPatch != null) {
                    var guardSlot = localPatch.getSkill(yesman.epicfight.skill.SkillSlots.GUARD);
                    if (guardSlot != null && guardSlot.hasSkill()) {
                        guardSlot.sendCastRequest(localPatch, yesman.epicfight.client.events.engine.ControlEngine.getInstance());
                    }
                }
            }
        }
        if (quenActive) {
            while (yesman.epicfight.client.input.EpicFightKeyMappings.ATTACK.consumeClick()
                    || mc.options.keyAttack.consumeClick()) {}
            while (yesman.epicfight.client.input.EpicFightKeyMappings.WEAPON_INNATE_SKILL.consumeClick()) {}
            while (yesman.epicfight.client.input.EpicFightKeyMappings.DODGE.consumeClick()) {}
            while (BACKSTAB_STRIKE_KEY.consumeClick()) {}
            while (WEAPON_ABILITY_KEY.consumeClick()) {}
            return;
        }
        if (holdingLichKatana) {
            boolean blocking = !lichRevolverStanceHeld
                && (mc.options.keyUse.isDown() || yesman.epicfight.client.input.EpicFightKeyMappings.GUARD.isDown());
            while (BACKSTAB_STRIKE_KEY.consumeClick()) {
                if (blocking) {
                    PacketDistributor.sendToServer(new ActivateQuenPayload());
                } else {
                    PacketDistributor.sendToServer(new com.swampwanderer.progression.ProgressionNetwork.KatanaBackstabPayload(
                        getAimYaw(mc), getAimPitch(mc)
                    ));
                }
            }
        }
        if (!holdingLichKatana && ProgressionClientState.shouldUseEnderstepDodge()) {
            if (IronsSpellbooksCompat.getClientMana() < 20) {
                while (yesman.epicfight.client.input.EpicFightKeyMappings.DODGE.consumeClick()) {
                    mc.player.displayClientMessage(
                        Component.literal("Недостатньо мани для Ендерстепу!").withStyle(ChatFormatting.AQUA),
                        true
                    );
                }
            }
            return;
        }
        boolean dodgeDownNow = yesman.epicfight.client.input.EpicFightKeyMappings.DODGE.isDown();
        if (holdingLichKatana) {
            var lp = yesman.epicfight.world.capabilities.EpicFightCapabilities.getEntityPatch(
                mc.player,
                yesman.epicfight.client.world.capabilites.entitypatch.player.LocalPlayerPatch.class
            );
            boolean inShadow = false;
            if (lp != null) {
                var act = lp.getClientAnimator().baseLayer.animationPlayer.getAnimation();
                inShadow = act != null && act.registryName() != null && act.registryName().getPath().contains("shadow_step");
            }
            if (inShadow && mc.options.keyShift.isDown()) {
                lastSentShadowStepHold = false;
                var v = mc.player.getDeltaMovement();
                mc.player.setDeltaMovement(v.x * 0.2, 0.0, v.z * 0.2);
                net.minecraft.nbt.CompoundTag cancelArgs = new net.minecraft.nbt.CompoundTag();
                cancelArgs.putBoolean("cancelShadowStep", true);
                PacketDistributor.sendToServer(new GodOfWarDodgePayload(false, cancelArgs));
            } else {
                boolean wantHold = inShadow && dodgeDownNow;
                if (wantHold != lastSentShadowStepHold) {
                    lastSentShadowStepHold = wantHold;
                    net.minecraft.nbt.CompoundTag holdArgs = new net.minecraft.nbt.CompoundTag();
                    holdArgs.putBoolean("hasShadowStepHold", true);
                    holdArgs.putBoolean("shadowStepHold", wantHold);
                    PacketDistributor.sendToServer(new GodOfWarDodgePayload(false, holdArgs));
                }
            }
        } else {
            if (lastSentShadowStepHold) {
                lastSentShadowStepHold = false;
                net.minecraft.nbt.CompoundTag holdArgs = new net.minecraft.nbt.CompoundTag();
                holdArgs.putBoolean("hasShadowStepHold", true);
                holdArgs.putBoolean("shadowStepHold", false);
                PacketDistributor.sendToServer(new GodOfWarDodgePayload(false, holdArgs));
            }
        }
        boolean justPressedDodge = dodgeDownNow && !wasDodgeDownLich;
        wasDodgeDownLich = dodgeDownNow;

        while (yesman.epicfight.client.input.EpicFightKeyMappings.DODGE.consumeClick()) {
            // On Lich Katana, ignore OS key-repeat events while Alt is already physically held down!
            if (holdingLichKatana && !justPressedDodge && dodgeDownNow) {
                continue;
            }
            justPressedDodge = false;
            yesman.epicfight.client.world.capabilites.entitypatch.player.LocalPlayerPatch localPatch =
                yesman.epicfight.world.capabilities.EpicFightCapabilities.getEntityPatch(
                    mc.player,
                    yesman.epicfight.client.world.capabilites.entitypatch.player.LocalPlayerPatch.class
                );
            long now = System.currentTimeMillis();
            if (holdingLichKatana && localPatch != null) {
                var activeAnim = localPatch.getClientAnimator().baseLayer.animationPlayer.getAnimation();
                if (activeAnim != null && activeAnim.registryName() != null
                    && activeAnim.registryName().getPath().contains("shadow_step")) {
                    // Never cancel Shadow Step with Alt taps — holding Alt extends it, releasing ends it cleanly
                    continue;
                }
            }
            boolean isDoubleTap = (now - lastDodgeTapMs) <= 380L;
            lastDodgeTapMs = isDoubleTap ? 0L : now;
            if (isDoubleTap) {
                net.minecraft.client.sounds.SoundManager sm = mc.getSoundManager();
                for (ResourceLocation soundId : EpicFightSkillBridge.getDodgeSoundIds()) {
                    sm.stop(soundId, net.minecraft.sounds.SoundSource.PLAYERS);
                }
            }
            net.minecraft.nbt.CompoundTag args = new net.minecraft.nbt.CompoundTag();
            if (localPatch != null) {
                yesman.epicfight.skill.SkillContainer dodgeSlot = localPatch.getSkill(yesman.epicfight.skill.SkillSlots.DODGE);
                ResourceLocation targetId;
                if (holdingLichKatana) {
                    targetId = isDoubleTap
                        ? ResourceLocation.fromNamespaceAndPath("wom", "shadow_step")
                        : ResourceLocation.fromNamespaceAndPath("epicfight", "step");
                } else if (isDoubleTap) {
                    ResourceLocation preciseRollId = ResourceLocation.fromNamespaceAndPath("wom", "precise_roll");
                    com.swampwanderer.progression.ProgressionConfig.ActiveRule preciseRule =
                        ProgressionClientState.getConfig().getActiveRule(preciseRollId);
                    yesman.epicfight.skill.Skill preciseSkill =
                        yesman.epicfight.registry.EpicFightRegistries.SKILL.get(preciseRollId);
                    boolean preciseEnabled = preciseSkill != null
                        && preciseRule.mode() != com.swampwanderer.progression.ProgressionConfig.SkillAvailability.DISABLED
                        && (preciseRule.mode() == com.swampwanderer.progression.ProgressionConfig.SkillAvailability.ALWAYS_ACTIVE
                            || preciseRule.mode() == com.swampwanderer.progression.ProgressionConfig.SkillAvailability.STARTER_LEARNED
                            || ProgressionClientState.getActiveRank(preciseRollId) > 0
                            || ProgressionClientState.getData().getLearnedMirror().contains(preciseRollId)
                            || localPatch.getPlayerSkills().hasLearned(preciseSkill));
                    targetId = preciseEnabled
                        ? preciseRollId
                        : ResourceLocation.fromNamespaceAndPath("epicfight", "roll");
                } else {
                    targetId = ResourceLocation.fromNamespaceAndPath("epicfight", "step");
                }
                yesman.epicfight.skill.Skill gatherSkill = yesman.epicfight.registry.EpicFightRegistries.SKILL.get(targetId);
                if (gatherSkill == null && dodgeSlot != null && dodgeSlot.hasSkill()) {
                    gatherSkill = dodgeSlot.getSkill();
                }
                if (holdingLichKatana && isDoubleTap) {
                    // Use raw physical WASD keys relative to live camera yaw so Epic Fight/ShoulderSurfing never double-rotate input
                    int fwdKey = (mc.options.keyUp.isDown() ? 1 : 0) - (mc.options.keyDown.isDown() ? 1 : 0);
                    int leftKey = (mc.options.keyLeft.isDown() ? 1 : 0) - (mc.options.keyRight.isDown() ? 1 : 0);
                    float camYaw = getAimYaw(mc);
                    float moveYaw = computeRawCameraMoveYaw(mc, camYaw);
                    lastShadowStepMoveYaw = moveYaw;
                    // Only pure S uses the back-first animation; diagonals and strafes dash cleanly face-first along moveYaw
                    boolean goBackwardAnim = (fwdKey < 0 && leftKey == 0);
                    float modelYaw = goBackwardAnim ? net.minecraft.util.Mth.wrapDegrees(moveYaw + 180.0f) : moveYaw;
                    args.putInt("direction", goBackwardAnim ? 1 : 0);
                    args.putFloat("yRot", modelYaw);
                    args.putFloat("faceYaw", modelYaw);
                    args.putFloat("moveYaw", moveYaw);
                } else if (dodgeSlot != null && gatherSkill != null) {
                    gatherSkill.gatherArguments(
                        dodgeSlot,
                        yesman.epicfight.client.events.engine.ControlEngine.getInstance(),
                        args
                    );
                    if (ShoulderSurfingCompat.isShoulderSurfingActive()
                            && args.contains("yRot", net.minecraft.nbt.Tag.TAG_ANY_NUMERIC)) {
                        float efForward = yesman.epicfight.api.client.camera.EpicFightCameraAPI.getInstance().getForwardYRot();
                        float ssForward = ShoulderSurfingCompat.getCameraYaw(efForward);
                        float adjusted = net.minecraft.util.Mth.wrapDegrees(
                            args.getFloat("yRot") + (ssForward - efForward)
                        );
                        args.putFloat("yRot", adjusted);
                    }
                    // WOM PreciseRollSkill bug: for pure left (2) / right (3), it adds +-90 deg to yRot
                    // even though roll_left/roll_right already move laterally, causing a 180 deg backward roll.
                    if (ResourceLocation.fromNamespaceAndPath("wom", "precise_roll").equals(targetId)
                            && (args.getInt("direction") == 2 || args.getInt("direction") == 3)) {
                        args.putFloat("yRot", getAimYaw(mc));
                    }
                }
            }
            if (holdingLichKatana && !isDoubleTap) {
                args.putInt("stepDist", lichStepDistance);
                args.putFloat("faceYaw", getAimYaw(mc));
            }
            PacketDistributor.sendToServer(new GodOfWarDodgePayload(isDoubleTap, args));
        }
    }

    @SubscribeEvent
    public static void onMouseScroll(net.neoforged.neoforge.client.event.InputEvent.MouseScrollingEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.screen != null) {
            return;
        }
        if (!(mc.player.getMainHandItem().getItem() instanceof com.swampwanderer.item.LichBlackKatanaItem)) {
            return;
        }
        if (!yesman.epicfight.client.input.EpicFightKeyMappings.DODGE.isDown()) {
            return;
        }
        double dy = event.getScrollDeltaY();
        if (dy == 0.0) {
            return;
        }
        int next = net.minecraft.util.Mth.clamp(lichStepDistance + (dy > 0 ? 1 : -1), 1, 4);
        if (next != lichStepDistance) {
            lichStepDistance = next;
        }
        mc.player.displayClientMessage(
            Component.literal("Ривок: " + lichStepDistance + " бл.").withStyle(ChatFormatting.DARK_PURPLE),
            true
        );
        event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }
        while (OPEN_PROGRESSION_KEY.consumeClick()) {
            if (mc.screen instanceof ProgressionScreen) {
                mc.setScreen(null);
            } else if (mc.screen == null) {
                mc.setScreen(new ProgressionScreen(Tab.PASSIVE));
            }
        }
        while (OPEN_WEAPON_POS_DEV_KEY.consumeClick()) {
            if (mc.screen instanceof WeaponPositionDevScreen) {
                mc.setScreen(null);
            } else if (mc.screen == null) {
                mc.setScreen(new WeaponPositionDevScreen());
            }
        }
        while (OPEN_DEV_CONFIG_KEY.consumeClick()) {
            if (mc.screen instanceof SwampDevConfigScreen) {
                mc.setScreen(null);
            } else if (mc.screen == null) {
                mc.setScreen(new SwampDevConfigScreen());
            }
        }
        if (mc.screen == null) {
            com.swampwanderer.entity.VineFangProjectileEntity.clientSteerZ =
                (mc.options.keyUp.isDown() ? 1.0f : 0.0f) - (mc.options.keyDown.isDown() ? 1.0f : 0.0f);
            com.swampwanderer.entity.VineFangProjectileEntity.clientSteerX =
                (mc.options.keyLeft.isDown() ? 1.0f : 0.0f) - (mc.options.keyRight.isDown() ? 1.0f : 0.0f);
        } else {
            com.swampwanderer.entity.VineFangProjectileEntity.clientSteerZ = 0.0f;
            com.swampwanderer.entity.VineFangProjectileEntity.clientSteerX = 0.0f;
        }
        CLIENT_VINE_FANG_HIDDEN_MASK.clear();
        for (com.swampwanderer.entity.VineFangProjectileEntity p : mc.level.getEntitiesOfClass(
                com.swampwanderer.entity.VineFangProjectileEntity.class, mc.player.getBoundingBox().inflate(56.0))) {
            int oid = p.getOwnerId();
            byte bit = (byte) (p.isLeftHand() ? 2 : 1);
            CLIENT_VINE_FANG_HIDDEN_MASK.put(oid, (byte) (CLIENT_VINE_FANG_HIDDEN_MASK.getOrDefault(oid, (byte) 0) | bit));
        }
        if (mc.screen == null && mc.options.keyAttack.isDown()
                && (getClientVineFangHiddenMask(mc.player.getId()) & 3) != 0) {
            mc.player.stopUsingItem();
            PacketDistributor.sendToServer(new com.swampwanderer.progression.ProgressionNetwork.DetachVineFangPayload());
        }
        if (mc.player.tickCount % 2 == 0) {
            boolean showBs = false;
            if (com.swampwanderer.classes.ClassStatCalculator.compute(
                    ProgressionClientState.getClassData(),
                    com.swampwanderer.classes.ClassConfigManager.get()
                ).backstabDamageBonus() > 0.001) {
                net.minecraft.world.entity.LivingEntity backstabTarget = null;
                if (mc.crosshairPickEntity instanceof net.minecraft.world.entity.LivingEntity le && le.isAlive()
                    && mc.player.distanceToSqr(le) <= 25.0) {
                    backstabTarget = le;
                } else {
                    net.minecraft.world.phys.Vec3 look = mc.player.getLookAngle();
                    double bestD2 = 25.0;
                    for (net.minecraft.world.entity.LivingEntity le : mc.level.getEntitiesOfClass(
                            net.minecraft.world.entity.LivingEntity.class, mc.player.getBoundingBox().inflate(5.0),
                            e -> e != mc.player && e.isAlive() && !e.isSpectator())) {
                        double d2 = mc.player.distanceToSqr(le);
                        if (d2 < bestD2) {
                            net.minecraft.world.phys.Vec3 dir = le.position().add(0.0, le.getBbHeight() * 0.5, 0.0)
                                .subtract(mc.player.getEyePosition()).normalize();
                            if (dir.dot(look) > 0.7) {
                                bestD2 = d2;
                                backstabTarget = le;
                            }
                        }
                    }
                }
                showBs = backstabTarget != null && com.swampwanderer.progression.ProgressionEvents.isBehindTarget(mc.player, backstabTarget);
            }
            cachedBackstabIndicator = showBs;
        }
        boolean holdingLich = mc.player.getMainHandItem().getItem() instanceof com.swampwanderer.item.LichBlackKatanaItem;
        if (!holdingLich && wasHoldingLichKatana) {
            if (LichShadowVfxRenderer.isBackstabLocked()) {
                LichShadowVfxRenderer.setBackstabState(0, 60, false);
            }
            interruptClientKatanaAttack(mc, true);
        }
        wasHoldingLichKatana = holdingLich;
        boolean holdingBlock = mc.screen == null
            && holdingLich
            && !lichRevolverStanceHeld
            && (mc.options.keyUse.isDown() || yesman.epicfight.client.input.EpicFightKeyMappings.GUARD.isDown());
        if (holdingBlock != clientQuenGuardHeld) {
            clientQuenGuardHeld = holdingBlock;
            PacketDistributor.sendToServer(new com.swampwanderer.progression.ProgressionNetwork.QuenGuardStatePayload(holdingBlock));
        }
        boolean shouldHoldRevolver = mc.screen == null
            && holdingLich
            && WEAPON_ABILITY_KEY.isDown()
            && !holdingBlock
            && !mc.player.hasEffect(com.swampwanderer.SwampWandererMod.QUEN_SHIELD);
        if (shouldHoldRevolver != lichRevolverStanceHeld) {
            lichRevolverStanceHeld = shouldHoldRevolver;
            if (shouldHoldRevolver) {
                interruptClientKatanaAttack(mc, false);
                while (yesman.epicfight.client.input.EpicFightKeyMappings.ATTACK.consumeClick()) {}
                while (mc.options.keyAttack.consumeClick()) {}
                while (yesman.epicfight.client.input.EpicFightKeyMappings.GUARD.consumeClick()) {}
                while (mc.options.keyUse.consumeClick()) {}
            }
            PacketDistributor.sendToServer(new com.swampwanderer.progression.ProgressionNetwork.RevolverStancePayload(shouldHoldRevolver));
        }
        if (lichRevolverStanceHeld && EpicFightSkillBridge.isLoaded()) {
            ShoulderSurfingCompat.lockToCrosshair();
            var cam = yesman.epicfight.api.client.camera.EpicFightCameraAPI.getInstance();
            if (!ShoulderSurfingCompat.isShoulderSurfingActive() && cam.isTPSMode()) {
                cam.setCouplingState(true);
                cam.alignPlayerLookToCameraRotation(true, false, false);
            }
            float aimYaw = getAimYaw(mc);
            float aimPitch = getAimPitch(mc);
            // Turn body 45 deg right while locking head & left arm directly to the crosshair
            float bodyYaw = aimYaw + 45.0f;
            mc.player.setXRot(aimPitch);
            mc.player.setYHeadRot(aimYaw);
            mc.player.setYBodyRot(bodyYaw);
            yesman.epicfight.client.world.capabilites.entitypatch.player.LocalPlayerPatch localPatch =
                yesman.epicfight.world.capabilities.EpicFightCapabilities.getEntityPatch(
                    mc.player,
                    yesman.epicfight.client.world.capabilites.entitypatch.player.LocalPlayerPatch.class
                );
            if (localPatch != null) {
                localPatch.setModelYRot(bodyYaw, true);
            }
        }
        while (WEAPON_ABILITY_KEY.consumeClick()) {
            if (mc.screen == null && IronsSpellbooksCompat.isLoaded()
                && !GrabClientHandler.isLocalPlayerHolding()
                && !BloodsandBastionClientHandler.isLocalPlayerControlsLocked()) {
                if (mc.player.getMainHandItem().getItem() instanceof com.swampwanderer.item.TwinBogIronFangsItem
                    || mc.player.getOffhandItem().getItem() instanceof com.swampwanderer.item.TwinBogIronFangsOffhandItem) {
                    PacketDistributor.sendToServer(new com.swampwanderer.progression.ProgressionNetwork.CastWeaponAbilityPayload());
                } else if (isHoldingHiveCrook(mc)) {
                    mc.setScreen(new HiveCrookRadialScreen(getSpellsById()));
                } else {
                    ItemStack genericStaff = getHeldGenericIronsStaff(mc);
                    if (!genericStaff.isEmpty()) {
                        mc.setScreen(new StaffRadialScreen(getSpellsById(), genericStaff));
                    }
                }
            }
        }
        boolean holdingKatanaOrYamato = mc.player.getMainHandItem().getItem() instanceof com.swampwanderer.item.LichBlackKatanaItem
            || mc.player.getMainHandItem().getItem() instanceof com.swampwanderer.item.ChimeraYamatoItem;
        if (isHoldingHiveCrook(mc) && !holdingKatanaOrYamato) {
            while (BACKSTAB_STRIKE_KEY.consumeClick()) {
                if (mc.screen == null && IronsSpellbooksCompat.isLoaded()
                    && !GrabClientHandler.isLocalPlayerHolding()
                    && !BloodsandBastionClientHandler.isLocalPlayerControlsLocked()) {
                    PacketDistributor.sendToServer(new com.swampwanderer.progression.ProgressionNetwork.CastHiveCrookSpellPayload(selectedHiveCrookSpell));
                }
            }
        } else if (!holdingKatanaOrYamato) {
            ItemStack genericStaff = getHeldGenericIronsStaff(mc);
            if (!genericStaff.isEmpty()) {
                while (BACKSTAB_STRIKE_KEY.consumeClick()) {
                    if (mc.screen == null && IronsSpellbooksCompat.isLoaded()
                        && !GrabClientHandler.isLocalPlayerHolding()
                        && !BloodsandBastionClientHandler.isLocalPlayerControlsLocked()) {
                        int sel = IronsSpellbooksCompat.getStaffSelectedSlot(genericStaff);
                        PacketDistributor.sendToServer(new com.swampwanderer.progression.ProgressionNetwork.StaffWheelActionPayload(
                            IronsSpellbooksCompat.STAFF_ACTION_CAST, sel, ""
                        ));
                    }
                }
            }
        }
        while (CYCLE_BUILTIN_SPELL_KEY.consumeClick()) {
            if (mc.screen == null && IronsSpellbooksCompat.isLoaded()
                && ProgressionClientState.getUnlockedSpellSlotCount() > 0) {
                mc.setScreen(new SpellRadialScreen(getSpellsById()));
            }
        }
        while (CAST_BUILTIN_SPELL_KEY.consumeClick()) {
            if (mc.screen == null && IronsSpellbooksCompat.isLoaded()) {
                int slot = ProgressionClientState.getSelectedSpellSlot();
                if (ProgressionClientState.getEquippedSpellInSlot(slot) != null) {
                    PacketDistributor.sendToServer(new CastBuiltInSpellPayload(slot));
                }
            }
        }
        for (int i = 0; i < SPELL_SLOT_KEYS.length; i++) {
            while (SPELL_SLOT_KEYS[i].consumeClick()) {
                if (mc.screen == null && IronsSpellbooksCompat.isLoaded()
                    && i < ProgressionClientState.getUnlockedSpellSlotCount()
                    && ProgressionClientState.getEquippedSpellInSlot(i) != null) {
                    ProgressionClientState.setSelectedSpellSlotLocal(i);
                    PacketDistributor.sendToServer(new CastBuiltInSpellPayload(i));
                }
            }
        }
    }

    private static boolean isInventoryOrCurios(Screen screen) {
        return screen instanceof InventoryScreen || CURIOS_SCREEN_CLASS.equals(screen.getClass().getName());
    }

    private static boolean isStyledContainer(Screen screen) {
        return isInventoryOrCurios(screen) || screen instanceof CraftingScreen;
    }

    private static Map<ResourceLocation, MagicSpellView> getSpellsById() {
        if (cachedSpellsById.isEmpty() && IronsSpellbooksCompat.isLoaded()) {
            Map<ResourceLocation, MagicSpellView> map = new HashMap<>();
            for (MagicSpellView view : IronsSpellbooksCompat.listMagicSpells()) {
                map.put(view.id(), view);
            }
            cachedSpellsById = Map.copyOf(map);
        }
        return cachedSpellsById;
    }

    private static List<CurioSlotEntry> collectCurioSlots(Player player) {
        List<CurioSlotEntry> list = new ArrayList<>();
        if (player == null) {
            return list;
        }
        CuriosApi.getCuriosInventory(player).ifPresent(handler -> {
            for (Map.Entry<String, ICurioStacksHandler> entry : handler.getCurios().entrySet()) {
                String id = entry.getKey();
                ICurioStacksHandler stacksHandler = entry.getValue();
                if (!stacksHandler.isVisible()) {
                    continue;
                }
                IDynamicStackHandler stacks = stacksHandler.getStacks();
                Component label = Component.translatable("curios.identifier." + id);
                for (int i = 0; i < stacks.getSlots(); i++) {
                    boolean rendered = i >= stacksHandler.getRenders().size() || stacksHandler.getRenders().get(i);
                    list.add(new CurioSlotEntry(id, i, stacks.getStackInSlot(i), label, rendered));
                }
            }
        });
        return list;
    }

    private static int rightFrameX() {
        return LEFT_FRAME_W + 6;
    }

    private static int unlockedBagSlots() {
        return SharedBagGrid.VANILLA_BAG_SLOTS + ProgressionClientState.getUnlockedExtraBagSlots();
    }

    private static int maxBagSlots() {
        var cfg = ProgressionClientState.getConfig();
        var rule = cfg.getPassiveRule(com.swampwanderer.progression.PassiveStat.CARRY_CAPACITY);
        int maxExtra = Math.max(0, Math.min(
            PlayerProgressionData.EXTRA_BAG_SIZE,
            (int) Math.round(rule.cumulativeBonus(com.swampwanderer.progression.PassiveStat.CARRY_CAPACITY, rule.maxLevel()))
        ));
        return Math.max(unlockedBagSlots(), SharedBagGrid.VANILLA_BAG_SLOTS + maxExtra);
    }

    private static int countUsedBagSlots(Player player) {
        if (player == null) {
            return 0;
        }
        int used = 0;
        for (int i = 9; i < 36; i++) {
            if (!player.getInventory().items.get(i).isEmpty()) {
                used++;
            }
        }
        int extra = ProgressionClientState.getUnlockedExtraBagSlots();
        for (int i = 0; i < extra; i++) {
            if (!ProgressionClientState.getExtraBagStack(i).isEmpty()) {
                used++;
            }
        }
        return used;
    }

    private static int computeBottomPanelHeight(int rw, int totalH) {
        int maxAllowed = Math.max(54, totalH - 96);
        int hotbarSize = Math.max(18, Math.min(26, (rw - 24 - 8 * 2) / 9));
        int magicMax = IronsSpellbooksCompat.isLoaded() ? Math.max(16, Math.min(24, (rw - 16 - 11 * 2) / 12)) : 0;
        int magicBlock = IronsSpellbooksCompat.isLoaded() ? (13 + magicMax + 6) : 0;
        int desired = magicBlock + 12 + hotbarSize + 6;
        return Math.max(54, Math.min(maxAllowed, desired));
    }

    private static int computeEntityPreviewHeight(int invH) {
        // Reserve room for grouped stats below, clamping gracefully on small GUI scales
        return Math.max(76, Math.min(104, invH - 134));
    }

    private static void hideForeignWidgets(InventoryScreen inv) {
        for (GuiEventListener child : inv.children()) {
            if (child instanceof AbstractWidget w && !(w instanceof InventoryTabWidget)) {
                w.visible = false;
                w.active = false;
            }
        }
    }

    private static void applyInventoryLayout(InventoryScreen inv) {
        if (!craftingMode) {
            inv.leftPos = 6;
            inv.topPos = 26;
            inv.imageWidth = Math.max(360, inv.width - 12);
            inv.imageHeight = Math.max(176, inv.height - 32);

            int rx = inv.leftPos + rightFrameX();
            int rw = inv.imageWidth - rightFrameX();
            int botH = computeBottomPanelHeight(rw, inv.imageHeight);
            int bagPanelH = Math.max(54, inv.imageHeight - botH - 6);

            // Shared 9-column scrollable bag grid
            int bagAreaX = rx + 6;
            int bagAreaY = inv.topPos + 28;
            int bagAreaW = rw - 12;
            int bagAreaH = Math.max(24, bagPanelH - 34);
            lastBagLayout = SHARED_BAG_GRID.compute(bagAreaX, bagAreaY, bagAreaW, bagAreaH, unlockedBagSlots());
            SHARED_BAG_GRID.applyVanillaBagSlots(inv.getMenu(), lastBagLayout, inv.leftPos, inv.topPos);

            // Magic slots (1 x 12) + Hotbar (1 x 9) clearly separated in bottom-right frame
            int botTop = inv.topPos + inv.imageHeight - botH;
            int hbSlotSize = Math.max(18, Math.min(26, lastBagLayout.slotSize()));
            lastHotbarSlotSize = hbSlotSize;
            int hbPitch = hbSlotSize + 2;
            int hbTotalW = 9 * hbSlotSize + 8 * 2;
            int hbStartX = rx + Math.max(6, (rw - hbTotalW) / 2);
            int hbY = inv.topPos + inv.imageHeight - hbSlotSize - 6;

            if (IronsSpellbooksCompat.isLoaded()) {
                int magicAreaX = rx + 6;
                int magicAreaY = botTop + 13;
                int magicAreaW = rw - 12;
                int magicAreaH = Math.max(16, (hbY - 14) - magicAreaY);
                lastMagicLayout = MagicSlotsGrid.computeLayout(magicAreaX, magicAreaY, magicAreaW, magicAreaH, 12, 1, 2, 24);
            } else {
                lastMagicLayout = null;
            }

            int hbPad = Math.max(1, (hbSlotSize - 16) / 2);
            for (Slot slot : inv.getMenu().slots) {
                int idx = slot.index;
                if (idx >= 0 && idx <= 4) {
                    slot.x = -10000;
                    slot.y = -10000;
                } else if (idx >= 5 && idx <= 8) {
                    slot.x = 7;
                    slot.y = LEFT_BODY_OFFSET_Y + 1 + (idx - 5) * 20;
                } else if (idx == 45) {
                    slot.x = 7;
                    slot.y = LEFT_BODY_OFFSET_Y + 1 + 80;
                } else if (idx >= 36 && idx <= 44) {
                    int c = idx - 36;
                    slot.x = hbStartX - inv.leftPos + c * hbPitch + hbPad;
                    slot.y = hbY - inv.topPos + hbPad;
                }
            }
        } else {
            // Crafting tab: responsive width left of JEI, full freed space given to SharedBagGrid
            int jeiReserve = inv.width >= 520 ? 186 : Math.max(110, inv.width / 3);
            inv.leftPos = 6;
            inv.topPos = 26;
            inv.imageWidth = Math.max(204, inv.width - jeiReserve - 12);
            inv.imageHeight = Math.max(176, inv.height - 32);

            int craftSlotSize = Math.max(18, Math.min(24, (inv.imageWidth - 52) / 9));
            lastCraftSlotSize = craftSlotSize;
            int craftPitch = craftSlotSize + 2;
            int craftPad = Math.max(1, (craftSlotSize - 16) / 2);
            int craftBlockW = craftPitch * 2 + 24 + craftSlotSize;
            int craftStartX = Math.max(12, (inv.imageWidth - craftBlockW) / 2);
            int craftStartY = 8;

            // Hotbar pinned to bottom of Crafting panel
            int hbSlotSize = Math.max(18, Math.min(26, (inv.imageWidth - 22 - 8 * 2) / 9));
            int hbY = inv.topPos + inv.imageHeight - hbSlotSize - 6;

            // Shared 9-column bag fills ALL freed space between 2x2 craft and hotbar!
            int bagAreaX = inv.leftPos + 6;
            int bagAreaY = inv.topPos + craftStartY + craftPitch * 2 + 18;
            int bagAreaW = inv.imageWidth - 12;
            int bagAreaH = Math.max(24, (hbY - 10) - bagAreaY);
            lastBagLayout = SHARED_BAG_GRID.compute(bagAreaX, bagAreaY, bagAreaW, bagAreaH, unlockedBagSlots());
            SHARED_BAG_GRID.applyVanillaBagSlots(inv.getMenu(), lastBagLayout, inv.leftPos, inv.topPos);
            lastMagicLayout = null;

            hbSlotSize = lastBagLayout.slotSize();
            lastHotbarSlotSize = hbSlotSize;
            int hbPitch = hbSlotSize + 2;
            int hbTotalW = 9 * hbSlotSize + 8 * 2;
            int hbStartX = inv.leftPos + Math.max(6, (inv.imageWidth - hbTotalW) / 2);
            int hbPad = Math.max(1, (hbSlotSize - 16) / 2);

            for (Slot slot : inv.getMenu().slots) {
                int idx = slot.index;
                if (idx == 0) {
                    slot.x = craftStartX + craftPitch * 2 + 22 + craftPad;
                    slot.y = craftStartY + craftPitch / 2 + craftPad;
                } else if (idx >= 1 && idx <= 4) {
                    int r = (idx - 1) / 2;
                    int c = (idx - 1) % 2;
                    slot.x = craftStartX + c * craftPitch + craftPad;
                    slot.y = craftStartY + r * craftPitch + craftPad;
                } else if ((idx >= 5 && idx <= 8) || idx == 45) {
                    slot.x = -10000;
                    slot.y = -10000;
                } else if (idx >= 36 && idx <= 44) {
                    int c = idx - 36;
                    slot.x = hbStartX - inv.leftPos + c * hbPitch + hbPad;
                    slot.y = hbY - inv.topPos + hbPad;
                }
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onScreenInitPost(ScreenEvent.Init.Post event) {
        Screen screen = event.getScreen();
        if (isStyledContainer(screen)) {
            Minecraft mc = Minecraft.getInstance();
            boolean isCraftScreen = screen instanceof CraftingScreen;
            if (!isCraftScreen && screen instanceof InventoryScreen inv) {
                applyInventoryLayout(inv);
                hideForeignWidgets(inv);
            }

            boolean invTabActive = !isCraftScreen && !craftingMode;
            boolean craftTabActive = isCraftScreen || craftingMode;
            event.addListener(new InventoryTabWidget(
                () -> 0, () -> 0, 4, 2, 62, 20,
                ProgressionLocalization.tr("tab.swampwanderer.inventory"), invTabActive, InventoryThemeConfig.border(),
                () -> {
                    craftingMode = false;
                    if (isCraftScreen && mc.player != null) {
                        mc.setScreen(new InventoryScreen(mc.player));
                    } else if (screen instanceof InventoryScreen inv) {
                        inv.init(mc, inv.width, inv.height);
                    }
                }
            ));
            event.addListener(new InventoryTabWidget(
                () -> 0, () -> 0, 68, 2, 66, 20,
                ProgressionLocalization.tr("tab.swampwanderer.crafting"), craftTabActive, InventoryThemeConfig.accent(),
                () -> {
                    craftingMode = true;
                    if (isCraftScreen) {
                        return;
                    }
                    if (screen instanceof InventoryScreen inv) {
                        inv.init(mc, inv.width, inv.height);
                    } else if (mc.player != null) {
                        mc.setScreen(new InventoryScreen(mc.player));
                    }
                }
            ));
            event.addListener(new InventoryTabWidget(
                () -> 0, () -> 0, 136, 2, 74, 20,
                ProgressionLocalization.tr("tab.swampwanderer.progression_short"), false, InventoryThemeConfig.accent(),
                () -> mc.setScreen(new ProgressionScreen(Tab.PASSIVE))
            ));
            event.addListener(new InventoryTabWidget(
                () -> 0, () -> 0, 212, 2, 48, 20,
                ProgressionLocalization.tr("tab.swampwanderer.theme"), false, InventoryThemeConfig.accent(),
                () -> mc.setScreen(new InventoryThemeScreen(screen))
            ));
        } else if (screen instanceof CreativeModeInventoryScreen creative) {
            Minecraft mc = Minecraft.getInstance();
            event.addListener(new InventoryTabWidget(
                creative::getGuiLeft,
                creative::getGuiTop,
                -72,
                4,
                68,
                20,
                ProgressionLocalization.tr("tab.swampwanderer.progression_short"),
                false,
                InventoryThemeConfig.accent(),
                () -> mc.setScreen(new ProgressionScreen(Tab.PASSIVE))
            ));
        }
    }

    @SubscribeEvent
    public static void onScreenRenderPre(ScreenEvent.Render.Pre event) {
        Screen screen = event.getScreen();
        if (!isStyledContainer(screen)) {
            return;
        }
        if (screen instanceof InventoryScreen inv) {
            hideForeignWidgets(inv);
        }
        GuiGraphics g = event.getGuiGraphics();
        ProgressionUi.drawFtbOverlayBackdrop(g, screen.width, screen.height, TOP_BAR_H, RAIL_W);
    }

    @SubscribeEvent
    public static void onContainerBackground(ContainerScreenEvent.Render.Background event) {
        AbstractContainerScreen<?> screen = event.getContainerScreen();
        if (!isStyledContainer(screen)) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        GuiGraphics g = event.getGuiGraphics();
        int left = screen.getGuiLeft();
        int top = screen.getGuiTop();
        int w = screen.getXSize();
        int h = screen.getYSize();

        if (screen instanceof InventoryScreen inv) {
            if (!craftingMode) {
                // Frame 1 (Left): Top Progress Header + Armor + Player + Curios + Grouped Stats
                ProgressionUi.drawBoxFrame(g, left, top, LEFT_FRAME_W, h);

                // Witcher-style progression header at the TOP of the left panel
                int rpgLvl = ProgressionClientState.getRpgLevel();
                int rpgXp = ProgressionClientState.getRpgXp();
                int rpgNext = ProgressionClientState.getRpgXpNext();
                int pts = ProgressionClientState.getSkillPoints();
                int progX = left + 5;
                int progY = top + 5;
                int progW = LEFT_FRAME_W - 10;
                g.fill(progX, progY, progX + progW, progY + LEFT_PROGRESS_H, InventoryThemeConfig.panelAlt());
                g.renderOutline(progX, progY, progW, LEFT_PROGRESS_H, InventoryThemeConfig.borderSoft(0xBB));
                g.drawString(mc.font, "Рів. " + rpgLvl, progX + 4, progY + 2, InventoryThemeConfig.accent());
                String ptsStr = "Очки: " + pts;
                g.drawString(mc.font, ptsStr, progX + progW - mc.font.width(ptsStr) - 4, progY + 2, InventoryThemeConfig.textBright());
                g.drawString(mc.font, "Досвід: " + rpgXp + "/" + rpgNext, progX + 4, progY + 12, InventoryThemeConfig.xpText());
                int trackX = progX + 3;
                int trackY = progY + LEFT_PROGRESS_H - 4;
                int trackW = progW - 6;
                g.fill(trackX, trackY, trackX + trackW, trackY + 2, InventoryThemeConfig.xpBarTrack());
                float xpPct = Math.max(0.0f, Math.min(1.0f, (float) rpgXp / Math.max(1, rpgNext)));
                int xpFillW = Math.round(trackW * xpPct);
                if (xpFillW > 0) {
                    g.fill(trackX, trackY, trackX + xpFillW, trackY + 2, InventoryThemeConfig.xpBarFill());
                }
                g.fill(left + 6, top + 33, left + LEFT_FRAME_W - 6, top + 34, InventoryThemeConfig.divider());

                int px = left + 27;
                int py = top + LEFT_BODY_OFFSET_Y;
                int pw = 66;
                int ph = LEFT_ENTITY_H;
                g.fill(px, py, px + pw, py + ph, InventoryThemeConfig.slotBg());
                g.renderOutline(px, py, pw, ph, InventoryThemeConfig.border());
                if (mc.player != null) {
                    int entityScale = Math.max(28, Math.min(44, (ph - 8) / 2));
                    InventoryScreen.renderEntityInInventoryFollowsMouse(
                        g, px, py, px + pw, py + ph, entityScale, 0.0625F,
                        event.getMouseX(), event.getMouseY(), mc.player
                    );
                }

                // Curios slot boxes right next to player model (behavior untouched)
                List<CurioSlotEntry> curios = collectCurioSlots(mc.player);
                int curioMaxRows = 5;
                int maxCurioScroll = Math.max(0, (curios.size() + 1) / 2 - curioMaxRows);
                curioScrollRow = Math.max(0, Math.min(maxCurioScroll, curioScrollRow));
                int curioStart = curioScrollRow * 2;
                int curioShow = Math.min(curioMaxRows * 2, Math.max(0, curios.size() - curioStart));
                for (int i = 0; i < curioShow; i++) {
                    int cx = left + 97 + (i % 2) * 20;
                    int cy = top + LEFT_BODY_OFFSET_Y + (i / 2) * 20;
                    drawSlotBox(g, cx, cy);
                }

                // Grouped stats below player model (scrollable when height is tight)
                int statDivY = py + ph + 4;
                g.fill(left + 6, statDivY, left + LEFT_FRAME_W - 6, statDivY + 1, InventoryThemeConfig.divider());
                if (mc.player != null) {
                    renderGroupedStats(g, mc, left + 6, statDivY + 3, LEFT_FRAME_W - 12, Math.max(20, top + h - 5 - (statDivY + 3)), event.getMouseX(), event.getMouseY());
                }

                // Frame 2 (Top-Right): Shared 9-column Scrollable Bag
                int rx = left + rightFrameX();
                int rw = w - rightFrameX();
                int botH = computeBottomPanelHeight(rw, h);
                int bagPanelH = Math.max(54, h - botH - 6);
                ProgressionUi.drawPanelFrame(g, rx, top, rw, bagPanelH);
                int usedBag = countUsedBagSlots(mc.player);
                String bagTitle = ProgressionLocalization.tr("screen.swampwanderer.bag_header").getString()
                    + " (" + usedBag + "/" + unlockedBagSlots() + ")";
                g.drawString(mc.font, bagTitle, rx + 8, top + 7, InventoryThemeConfig.text());

                if (lastBagLayout != null) {
                    SHARED_BAG_GRID.renderBackground(g, lastBagLayout, event.getMouseX(), event.getMouseY());
                }

                // Frame 3 (Bottom-Right): Magic Slots (1 x 12) visually separated and labeled above Hotbar
                int botY = top + h - botH;
                ProgressionUi.drawBoxFrame(g, rx, botY, rw, botH);
                int hbY = top + h - lastHotbarSlotSize - 6;
                int divY = hbY - 12;
                if (IronsSpellbooksCompat.isLoaded()) {
                    String mLabel = "Магічні слоти (" + ProgressionClientState.getUnlockedSpellSlotCount() + "/" + MagicSlotsGrid.TOTAL_SLOTS + ")";
                    g.drawString(mc.font, mLabel, rx + 8, botY + 3, InventoryThemeConfig.accent());
                    g.fill(rx + 6, divY, rx + rw - 6, divY + 1, InventoryThemeConfig.divider());
                    g.fill(rx + 6, divY + 1, rx + rw - 6, divY + 2, InventoryThemeConfig.shadow(0x66));
                }
                g.drawString(mc.font, "Хотбар", rx + 8, hbY - 9, InventoryThemeConfig.textMuted());
            } else {
                // Crafting mode: no duplicate header, no "Доступні крафти", full freed space to SharedBagGrid
                ProgressionUi.drawBoxFrame(g, left, top, w, h);
                int craftPitch = lastCraftSlotSize + 2;
                int craftBlockW = craftPitch * 2 + 24 + lastCraftSlotSize;
                int craftStartX = Math.max(12, (w - craftBlockW) / 2);
                int craftStartY = 8;
                g.drawString(
                    mc.font,
                    "→",
                    left + craftStartX + craftPitch * 2 + 6,
                    top + craftStartY + craftPitch - 4,
                    InventoryThemeConfig.accent()
                );

                // Divider between 2x2 craft and shared bag
                int bagHeaderY = top + craftStartY + craftPitch * 2 + 6;
                g.fill(left + 6, bagHeaderY, left + w - 6, bagHeaderY + 1, InventoryThemeConfig.divider());
                int usedBag = countUsedBagSlots(mc.player);
                g.drawString(
                    mc.font,
                    ProgressionLocalization.tr("screen.swampwanderer.bag_header").getString()
                        + " (" + usedBag + "/" + unlockedBagSlots() + ")",
                    left + 8, bagHeaderY + 3, InventoryThemeConfig.text()
                );

                if (lastBagLayout != null) {
                    SHARED_BAG_GRID.renderBackground(g, lastBagLayout, event.getMouseX(), event.getMouseY());
                }

                // Divider above hotbar
                int hbY = top + h - lastHotbarSlotSize - 6;
                g.fill(left + 6, hbY - 4, left + w - 6, hbY - 3, InventoryThemeConfig.divider());
            }
        } else {
            // CraftingScreen or CuriosScreen frame
            RenderSystem.disableDepthTest();
            ProgressionUi.drawPanelFrame(g, left - 4, top - 4, w + 8, h + 8);
            g.fill(left, top, left + w, top + h, InventoryThemeConfig.panelAlt());
            RenderSystem.enableDepthTest();
        }

        // Draw dark FTB-styled slots for non-bag visible slots (bag slots 9..35 are drawn by SharedBagGrid)
        for (Slot slot : screen.getMenu().slots) {
            if (slot.x < -1000 || slot.y < -1000) {
                continue;
            }
            if (screen instanceof InventoryScreen && slot.index >= 9 && slot.index <= 35) {
                continue;
            }
            if (screen instanceof InventoryScreen && slot.index >= 36 && slot.index <= 44) {
                int pad = Math.max(1, (lastHotbarSlotSize - 16) / 2);
                drawSlotBox(g, left + slot.x - pad, top + slot.y - pad, lastHotbarSlotSize);
            } else if (screen instanceof InventoryScreen && craftingMode && slot.index >= 0 && slot.index <= 4) {
                int pad = Math.max(1, (lastCraftSlotSize - 16) / 2);
                drawSlotBox(g, left + slot.x - pad, top + slot.y - pad, lastCraftSlotSize);
            } else {
                drawSlotBox(g, left + slot.x - 1, top + slot.y - 1, 18);
            }
        }
    }

    private static void renderGroupedStats(
        GuiGraphics g, Minecraft mc, int areaX, int areaY, int areaW, int areaH, int mouseX, int mouseY
    ) {
        if (mc.player == null || areaH <= 8) {
            return;
        }
        int hp = Math.round(mc.player.getHealth());
        int maxHp = Math.round(mc.player.getMaxHealth());
        int armor = mc.player.getArmorValue();
        double physDrPct = com.swampwanderer.event.ArmorDefenseHandler.getPhysicalDamageReduction(mc.player) * 100.0;
        double magicDrPct = com.swampwanderer.event.ArmorDefenseHandler.getMagicDamageReduction(mc.player) * 100.0;
        String physDrStr = Math.abs(physDrPct) < 0.05 ? "0%" : String.format(java.util.Locale.ROOT, "-%.1f%%", physDrPct);
        String magicDrStr = Math.abs(magicDrPct) < 0.05 ? "0%" : String.format(java.util.Locale.ROOT, "-%.1f%%", magicDrPct);

        int stamina = BuiltInRegistries.ATTRIBUTE.getHolder(ResourceLocation.fromNamespaceAndPath("epicfight", "stamina"))
            .map(attr -> (int) Math.round(mc.player.getAttributeValue(attr)))
            .orElse(0);
        int maxMana = BuiltInRegistries.ATTRIBUTE.getHolder(ResourceLocation.fromNamespaceAndPath("irons_spellbooks", "max_mana"))
            .map(attr -> (int) Math.round(mc.player.getAttributeValue(attr)))
            .orElse(0);
        int curMana = Math.max(0, Math.min(maxMana, IronsSpellbooksCompat.getClientMana()));

        double atkDmg = mc.player.getAttributeValue(Attributes.ATTACK_DAMAGE);
        double atkSpd = mc.player.getAttributeValue(Attributes.ATTACK_SPEED);
        double critPct = com.swampwanderer.progression.ProgressionEvents.computeCritChance(
            mc.player,
            ProgressionClientState.getData(),
            ProgressionClientState.getConfig(),
            false
        );
        double spellPowerPct = IronsSpellbooksCompat.isLoaded()
            ? BuiltInRegistries.ATTRIBUTE.getHolder(ResourceLocation.fromNamespaceAndPath("irons_spellbooks", "spell_power"))
                .map(attr -> mc.player.getAttributeValue(attr) * 100.0)
                .orElse(100.0)
            : 0.0;
        int moveSpdPct = (int) Math.round((mc.player.getAttributeValue(Attributes.MOVEMENT_SPEED) / 0.10) * 100.0);
        boolean showMoveSpd = moveSpdPct != 100;
        int kbResistPct = (int) Math.round(mc.player.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) * 100.0);
        boolean showKbResist = kbResistPct >= 1;
        var armorWeight = com.swampwanderer.combat.ArmorWeightSystem.getWeightClass(mc.player);
        double gearAffinity = com.swampwanderer.combat.ArmorWeightSystem.computeClassGearAffinity(mc.player, ProgressionClientState.getClassData());
        boolean showGearAffinity = ProgressionClientState.getClassData().getCenterClass() != null && gearAffinity < 0.99;
        double externalLifeSteal = BuiltInRegistries.ATTRIBUTE
            .getHolder(ResourceLocation.fromNamespaceAndPath("apothic_attributes", "life_steal"))
            .map(mc.player::getAttribute)
            .map(inst -> Math.max(0.0, inst.getValue() - inst.getBaseValue()))
            .orElse(0.0);
        double reforgeLifeSteal = com.swampwanderer.reforge.ReforgeHelper.collectEquippedBonuses(mc.player).lifestealRatio();
        double totalLifeStealPct = (externalLifeSteal + reforgeLifeSteal) * 100.0;
        boolean showLifeSteal = totalLifeStealPct >= 0.05;
        double luckVal = mc.player.getAttributeValue(Attributes.LUCK);
        boolean showLuck = Math.abs(luckVal) >= 0.05;
        int equippedCurios = 0;
        int equippedRelicsOrArtifacts = 0;
        var curiosOpt = CuriosApi.getCuriosInventory(mc.player);
        if (curiosOpt.isPresent()) {
            for (ICurioStacksHandler handler : curiosOpt.get().getCurios().values()) {
                IDynamicStackHandler stacks = handler.getStacks();
                for (int i = 0; i < stacks.getSlots(); i++) {
                    ItemStack curioStack = stacks.getStackInSlot(i);
                    if (!curioStack.isEmpty()) {
                        equippedCurios++;
                        String ns = BuiltInRegistries.ITEM.getKey(curioStack.getItem()).getNamespace();
                        if ("relics".equals(ns) || "artifacts".equals(ns)) {
                            equippedRelicsOrArtifacts++;
                        }
                    }
                }
            }
        }
        boolean showRelicsSection = equippedCurios > 0 || showLuck;

        int usedBag = countUsedBagSlots(mc.player);
        int unlockedBag = unlockedBagSlots();
        int maxBag = maxBagSlots();

        // Compute content height dynamically for smooth scissor/scrolling
        int contentH = 0;
        contentH += 10 + 10 + 10 + (maxMana > 0 ? 10 : 0) + (showMoveSpd ? 10 : 0) + 2; // Основні
        contentH += 10 + 10 + (magicDrPct >= 0.05 ? 10 : 0) + (showKbResist ? 10 : 0) + 10 + (showGearAffinity ? 10 : 0) + 2; // Захист
        contentH += 10 + 10 + 10 + (IronsSpellbooksCompat.isLoaded() ? 10 : 0) + (showLifeSteal ? 10 : 0) + 2; // Атака
        if (showRelicsSection) {
            contentH += 10 + (equippedCurios > 0 ? 10 : 0) + (showLuck ? 10 : 0) + 2; // Артефакти / Реліквії
        }
        contentH += 10 + 10; // Вантажність

        statsMaxScroll = Math.max(0, contentH - areaH);
        statsScroll = Math.max(0, Math.min(statsMaxScroll, statsScroll));

        g.enableScissor(areaX, areaY, areaX + areaW, areaY + areaH);
        int y = areaY - statsScroll;
        int accent = InventoryThemeConfig.accent();
        int text = InventoryThemeConfig.text();
        int dim = InventoryThemeConfig.textDim();

        // 1) Основні
        g.drawString(mc.font, "Основні", areaX + 2, y, accent); y += 10;
        g.drawString(mc.font, "HP: " + hp + "/" + maxHp, areaX + 4, y, InventoryThemeConfig.hpText()); y += 10;
        g.drawString(mc.font, "Витрив.: " + stamina, areaX + 4, y, InventoryThemeConfig.staminaText()); y += 10;
        if (maxMana > 0) {
            g.drawString(mc.font, "Мана: " + curMana + "/" + maxMana, areaX + 4, y, InventoryThemeConfig.manaText()); y += 10;
        }
        if (showMoveSpd) {
            g.drawString(mc.font, Component.translatable("ui.swampwanderer.inv.move_speed", moveSpdPct), areaX + 4, y, text); y += 10;
        }
        y += 2;

        // 2) Захист
        g.drawString(mc.font, "Захист", areaX + 2, y, accent); y += 10;
        g.drawString(mc.font, "Броня: " + armor + " (" + physDrStr + ")", areaX + 4, y, text); y += 10;
        if (magicDrPct >= 0.05) {
            g.drawString(mc.font, "Маг. опір: " + magicDrStr, areaX + 4, y, InventoryThemeConfig.manaText()); y += 10;
        }
        if (showKbResist) {
            g.drawString(mc.font, Component.translatable("ui.swampwanderer.inv.kb_resist", kbResistPct), areaX + 4, y, text); y += 10;
        }
        Component weightLabel = Component.translatable("ui.swampwanderer.weight." + armorWeight.name().toLowerCase(java.util.Locale.ROOT));
        g.drawString(mc.font, Component.translatable("ui.swampwanderer.inv.armor_weight", weightLabel), areaX + 4, y, dim); y += 10;
        if (showGearAffinity) {
            g.drawString(mc.font, Component.translatable("ui.swampwanderer.inv.gear_affinity", Math.round(gearAffinity * 100.0)), areaX + 4, y, InventoryThemeConfig.statusWarning()); y += 10;
        }
        y += 2;

        // 3) Атака
        g.drawString(mc.font, "Атака", areaX + 2, y, accent); y += 10;
        g.drawString(mc.font, String.format(java.util.Locale.ROOT, "Шкода: %.1f  Шв.: %.1f", atkDmg, atkSpd), areaX + 4, y, text); y += 10;
        double critCap = com.swampwanderer.classes.ClassConfigManager.get().critChanceCapPercent;
        double critUncapped = com.swampwanderer.progression.ProgressionEvents.computeUncappedCritChance(
            mc.player,
            ProgressionClientState.getData(),
            ProgressionClientState.getConfig()
        );
        String critLine = critUncapped >= critCap
            ? String.format(java.util.Locale.ROOT, "Крит: %.1f%% (макс. %d%%)", critPct, (int) Math.round(critCap))
            : String.format(java.util.Locale.ROOT, "Крит: %.1f%%", critPct);
        g.drawString(mc.font, critLine, areaX + 4, y, InventoryThemeConfig.statusWarning()); y += 10;
        if (IronsSpellbooksCompat.isLoaded()) {
            g.drawString(mc.font, String.format(java.util.Locale.ROOT, "Сила магії: %d%%", Math.round(spellPowerPct)), areaX + 4, y, InventoryThemeConfig.xpText()); y += 10;
        }
        if (showLifeSteal) {
            g.drawString(
                mc.font,
                Component.translatable("ui.swampwanderer.inv.lifesteal", String.format(java.util.Locale.ROOT, "%.1f", totalLifeStealPct)),
                areaX + 4, y, InventoryThemeConfig.hpText()
            );
            y += 10;
        }
        y += 2;

        // 4) Артефакти / Реліквії (Curios, Relics, Artifacts)
        if (showRelicsSection) {
            g.drawString(mc.font, Component.translatable("ui.swampwanderer.inv.section.relics"), areaX + 2, y, accent); y += 10;
            if (equippedCurios > 0) {
                Component eqLine = equippedRelicsOrArtifacts > 0
                    ? Component.translatable("ui.swampwanderer.inv.curios_equipped_detail", equippedCurios, equippedRelicsOrArtifacts)
                    : Component.translatable("ui.swampwanderer.inv.curios_equipped", equippedCurios);
                g.drawString(mc.font, eqLine, areaX + 4, y, text); y += 10;
            }
            if (showLuck) {
                String sign = luckVal > 0 ? "+" : "";
                g.drawString(
                    mc.font,
                    Component.translatable("ui.swampwanderer.inv.luck", sign + String.format(java.util.Locale.ROOT, "%.1f", luckVal)),
                    areaX + 4, y, InventoryThemeConfig.xpText()
                );
                y += 10;
            }
            y += 2;
        }

        // 5) Вантажність
        g.drawString(mc.font, "Вантажність", areaX + 2, y, accent); y += 10;
        g.drawString(mc.font, "Слоти: " + usedBag + "/" + unlockedBag + " (макс. " + maxBag + ")", areaX + 4, y, dim);

        g.disableScissor();

        if (statsMaxScroll > 0) {
            boolean sbHov = ProgressionUi.contains(areaX + areaW - 5, areaY, 5, areaH, mouseX, mouseY);
            ProgressionUi.drawScrollbar(
                g, areaX + areaW - 5, areaY, 4, areaH, statsScroll, statsMaxScroll, areaH, contentH, sbHov
            );
        }
    }

    private static void drawSlotBox(GuiGraphics g, int sx, int sy) {
        drawSlotBox(g, sx, sy, 18);
    }

    private static void drawSlotBox(GuiGraphics g, int sx, int sy, int size) {
        ProgressionUi.drawRecessedSlot(g, sx, sy, size, InventoryThemeConfig.slotBorder());
    }

    @SubscribeEvent
    public static void onScreenRenderPost(ScreenEvent.Render.Post event) {
        Screen screen = event.getScreen();
        if (!isInventoryOrCurios(screen)) {
            return;
        }
        AbstractContainerScreen<?> container = (AbstractContainerScreen<?>) screen;
        Minecraft mc = Minecraft.getInstance();
        GuiGraphics g = event.getGuiGraphics();
        int mouseX = event.getMouseX();
        int mouseY = event.getMouseY();

        if (!craftingMode && screen instanceof InventoryScreen) {
            int left = container.getGuiLeft();
            int top = container.getGuiTop();
            int h = container.getYSize();

            // 1) Curios slots right next to player model (behavior & yellow/red dot untouched)
            List<CurioSlotEntry> curios = collectCurioSlots(mc.player);
            int curioMaxRows = 5;
            int curioStart = curioScrollRow * 2;
            int curioShow = Math.min(curioMaxRows * 2, Math.max(0, curios.size() - curioStart));
            for (int i = 0; i < curioShow; i++) {
                CurioSlotEntry entry = curios.get(curioStart + i);
                int cx = left + 97 + (i % 2) * 20;
                int cy = top + LEFT_BODY_OFFSET_Y + (i / 2) * 20;
                boolean hovered = ProgressionUi.contains(cx, cy, 18, 18, mouseX, mouseY);
                if (hovered) {
                    g.fill(cx + 1, cy + 1, cx + 17, cy + 17, InventoryThemeConfig.hoverFill());
                }
                if (!entry.stack().isEmpty()) {
                    g.renderItem(entry.stack(), cx + 1, cy + 1);
                    g.renderItemDecorations(mc.font, entry.stack(), cx + 1, cy + 1);
                } else {
                    ResourceLocation icon = CuriosApi.getSlotIcon(entry.identifier());
                    if (icon != null) {
                        RenderSystem.enableBlend();
                        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 0.45F);
                        TextureAtlasSprite sprite = mc.getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(icon);
                        if (sprite != null && !sprite.contents().name().equals(MissingTextureAtlasSprite.getLocation())) {
                            g.blit(cx + 1, cy + 1, 0, 16, 16, sprite);
                        } else {
                            ResourceLocation tex = icon.getPath().endsWith(".png")
                                ? icon
                                : ResourceLocation.fromNamespaceAndPath(icon.getNamespace(), "textures/" + icon.getPath() + ".png");
                            g.blit(tex, cx + 1, cy + 1, 0, 0, 16, 16, 16, 16);
                        }
                        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
                    }
                }
                // Visibility indicator dot (top-right corner: yellow/gold = visible, red = hidden)
                g.fill(cx + 13, cy + 2, cx + 16, cy + 5, entry.rendered() ? InventoryThemeConfig.curioVisibleDot() : InventoryThemeConfig.curioHiddenDot());
                if (hovered) {
                    List<Component> lines = new ArrayList<>();
                    if (!entry.stack().isEmpty()) {
                        lines.addAll(Screen.getTooltipFromItem(mc, entry.stack()));
                    } else {
                        lines.add(entry.slotName());
                    }
                    lines.add(Component.literal(
                        entry.rendered() ? "Відображення: Увімк. (ПКМ — сховати)" : "Відображення: Приховано (ПКМ — показати)"
                    ).withStyle(entry.rendered() ? ChatFormatting.GOLD : ChatFormatting.RED));
                    g.renderComponentTooltip(mc.font, lines, mouseX, mouseY);
                }
            }

            // 2) Extra Bag items inside shared scrollable grid
            if (lastBagLayout != null) {
                SHARED_BAG_GRID.renderExtraItemsAndTooltip(g, mc, lastBagLayout, mouseX, mouseY);
            }

            // 3) Shared Magic Slots component (1 x 12)
            if (IronsSpellbooksCompat.isLoaded() && lastMagicLayout != null) {
                List<net.minecraft.util.FormattedCharSequence> tip = MagicSlotsGrid.render(
                    g, mc.font, lastMagicLayout, getSpellsById(), screen.width, mouseX, mouseY,
                    "ЛКМ — обрати · ПКМ — зняти",
                    "Призначається у Прокачка → Магія"
                );
                if (tip != null) {
                    g.renderTooltip(mc.font, tip, mouseX, mouseY);
                }
            }
        } else if (craftingMode && screen instanceof InventoryScreen) {
            // Crafting mode: extra bag items rendered via the SAME shared grid (NO "Доступні крафти")
            if (lastBagLayout != null) {
                SHARED_BAG_GRID.renderExtraItemsAndTooltip(g, mc, lastBagLayout, mouseX, mouseY);
            }
        }
    }

    @SubscribeEvent
    public static void onScreenMousePressed(ScreenEvent.MouseButtonPressed.Pre event) {
        Screen screen = event.getScreen();
        if (!(screen instanceof InventoryScreen inv)) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        int left = inv.getGuiLeft();
        int top = inv.getGuiTop();
        int h = inv.getYSize();
        double mx = event.getMouseX();
        double my = event.getMouseY();

        // 0) Shared bag scrollbar drag start (both Inventory and Crafting!)
        if (SHARED_BAG_GRID.onMousePressed(lastBagLayout, mx, my, event.getButton())) {
            applyInventoryLayout(inv);
            event.setCanceled(true);
            return;
        }

        // 1) Curios slot click (Inventory mode only)
        if (!craftingMode) {
            List<CurioSlotEntry> curios = collectCurioSlots(mc.player);
            int curioMaxRows = 5;
            int curioStart = curioScrollRow * 2;
            int curioShow = Math.min(curioMaxRows * 2, Math.max(0, curios.size() - curioStart));
            for (int i = 0; i < curioShow; i++) {
                int cx = left + 97 + (i % 2) * 20;
                int cy = top + LEFT_BODY_OFFSET_Y + (i / 2) * 20;
                if (ProgressionUi.contains(cx, cy, 18, 18, mx, my)) {
                    CurioSlotEntry entry = curios.get(curioStart + i);
                    if (event.getButton() == 1) {
                        PacketDistributor.sendToServer(new CPacketToggleRender(entry.identifier(), entry.index()));
                    } else {
                        PacketDistributor.sendToServer(new CurioSwapPayload(entry.identifier(), entry.index(), event.getButton()));
                    }
                    mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
                    event.setCanceled(true);
                    return;
                }
            }
        }

        // 2) Extra Bag slot click (both Inventory and Crafting!)
        int extraIdx = SHARED_BAG_GRID.hitTestExtraSlot(lastBagLayout, mx, my);
        if (extraIdx >= 0) {
            PacketDistributor.sendToServer(new ExtraBagClickPayload(extraIdx, event.getButton(), Screen.hasShiftDown()));
            event.setCanceled(true);
            return;
        }

        // 2b) Shift+LMB from vanilla inventory/hotbar into Extra Bag when vanilla destination is full
        if (Screen.hasShiftDown() && event.getButton() == 0 && ProgressionClientState.getUnlockedExtraBagSlots() > 0 && mc.player != null) {
            Slot hovered = inv.getSlotUnderMouse();
            if (hovered != null && hovered.hasItem() && hovered.index >= 9 && hovered.index <= 44) {
                ItemStack stack = hovered.getItem();
                int start = hovered.index >= 36 ? 9 : 0;
                int end = hovered.index >= 36 ? 36 : 9;
                boolean vanillaHasRoom = false;
                for (int i = start; i < end; i++) {
                    ItemStack dst = mc.player.getInventory().items.get(i);
                    if (dst.isEmpty() || (ItemStack.isSameItemSameComponents(dst, stack) && dst.getCount() < dst.getMaxStackSize())) {
                        vanillaHasRoom = true;
                        break;
                    }
                }
                if (!vanillaHasRoom) {
                    PacketDistributor.sendToServer(new com.swampwanderer.progression.ProgressionNetwork.ExtraBagActionPayload(
                        hovered.getContainerSlot(),
                        com.swampwanderer.progression.ProgressionNetwork.ExtraBagActionPayload.ACTION_DEPOSIT_VANILLA,
                        0
                    ));
                    event.setCanceled(true);
                    return;
                }
            }
        }

        // 3) Shared Magic Slots click (Inventory mode only)
        if (!craftingMode && IronsSpellbooksCompat.isLoaded() && lastMagicLayout != null) {
            int slotIdx = MagicSlotsGrid.hitTest(lastMagicLayout, mx, my);
            int maxSlots = ProgressionClientState.getUnlockedSpellSlotCount();
            if (slotIdx >= 0 && slotIdx < maxSlots) {
                if (event.getButton() == 1) {
                    PacketDistributor.sendToServer(new EquipBuiltInSpellPayload(slotIdx, EquipBuiltInSpellPayload.EMPTY_ID));
                    mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
                    event.setCanceled(true);
                    return;
                }
                if (event.getButton() == 0) {
                    ProgressionClientState.setSelectedSpellSlotLocal(slotIdx);
                    mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
                    event.setCanceled(true);
                    return;
                }
            }
        }
    }

    @SubscribeEvent
    public static void onScreenMouseDragged(ScreenEvent.MouseDragged.Pre event) {
        if (!(event.getScreen() instanceof InventoryScreen inv)) {
            return;
        }
        if (SHARED_BAG_GRID.onMouseDragged(lastBagLayout, event.getMouseY())) {
            applyInventoryLayout(inv);
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onScreenMouseReleased(ScreenEvent.MouseButtonReleased.Pre event) {
        SHARED_BAG_GRID.onMouseReleased();
    }

    @SubscribeEvent
    public static void onScreenKeyPressed(ScreenEvent.KeyPressed.Pre event) {
        if (!(event.getScreen() instanceof InventoryScreen inv)) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }
        double mx = mc.mouseHandler.xpos() * mc.getWindow().getGuiScaledWidth() / Math.max(1, mc.getWindow().getScreenWidth());
        double my = mc.mouseHandler.ypos() * mc.getWindow().getGuiScaledHeight() / Math.max(1, mc.getWindow().getScreenHeight());
        int extraIdx = SHARED_BAG_GRID.hitTestExtraSlot(lastBagLayout, mx, my);
        if (extraIdx < 0) {
            return;
        }
        if (mc.options.keyDrop.matches(event.getKeyCode(), event.getScanCode())) {
            int action = Screen.hasControlDown()
                ? com.swampwanderer.progression.ProgressionNetwork.ExtraBagActionPayload.ACTION_DROP_STACK
                : com.swampwanderer.progression.ProgressionNetwork.ExtraBagActionPayload.ACTION_DROP_ONE;
            PacketDistributor.sendToServer(new com.swampwanderer.progression.ProgressionNetwork.ExtraBagActionPayload(extraIdx, action, 0));
            event.setCanceled(true);
            return;
        }
        if (mc.options.keySwapOffhand.matches(event.getKeyCode(), event.getScanCode())) {
            PacketDistributor.sendToServer(new com.swampwanderer.progression.ProgressionNetwork.ExtraBagActionPayload(
                extraIdx,
                com.swampwanderer.progression.ProgressionNetwork.ExtraBagActionPayload.ACTION_SWAP_OFFHAND,
                0
            ));
            event.setCanceled(true);
            return;
        }
        for (int i = 0; i < 9; i++) {
            if (mc.options.keyHotbarSlots[i].matches(event.getKeyCode(), event.getScanCode())) {
                PacketDistributor.sendToServer(new com.swampwanderer.progression.ProgressionNetwork.ExtraBagActionPayload(
                    extraIdx,
                    com.swampwanderer.progression.ProgressionNetwork.ExtraBagActionPayload.ACTION_SWAP_HOTBAR,
                    i
                ));
                event.setCanceled(true);
                return;
            }
        }
    }

    @SubscribeEvent
    public static void onScreenMouseScrolled(ScreenEvent.MouseScrolled.Pre event) {
        if (!(event.getScreen() instanceof InventoryScreen inv)) {
            return;
        }
        double mx = event.getMouseX();
        double my = event.getMouseY();

        if (SHARED_BAG_GRID.onMouseScrolled(lastBagLayout, mx, my, event.getScrollDeltaY())) {
            applyInventoryLayout(inv);
            event.setCanceled(true);
            return;
        }
        if (lastBagLayout != null && ProgressionUi.contains(lastBagLayout.areaX(), lastBagLayout.areaY(), lastBagLayout.areaW(), lastBagLayout.areaH(), mx, my)) {
            event.setCanceled(true);
            return;
        }

        if (!craftingMode) {
            int left = inv.getGuiLeft();
            int top = inv.getGuiTop();
            int h = inv.getYSize();
            int delta = event.getScrollDeltaY() > 0 ? -1 : 1;

            if (ProgressionUi.contains(left + 95, top + LEFT_BODY_OFFSET_Y - 2, 48, LEFT_ENTITY_H + 4, mx, my)) {
                List<CurioSlotEntry> curios = collectCurioSlots(Minecraft.getInstance().player);
                int curioMaxRows = 5;
                int maxCurioRows = Math.max(0, (curios.size() + 1) / 2 - curioMaxRows);
                curioScrollRow = Math.max(0, Math.min(maxCurioRows, curioScrollRow + delta));
                event.setCanceled(true);
                return;
            }
            int statTop = top + LEFT_BODY_OFFSET_Y + LEFT_ENTITY_H + 7;
            if (statsMaxScroll > 0 && ProgressionUi.contains(left + 4, statTop, LEFT_FRAME_W - 8, top + h - statTop, mx, my)) {
                statsScroll = Math.max(0, Math.min(statsMaxScroll, statsScroll + delta * 12));
                event.setCanceled(true);
            }
        }
    }

    private static boolean shouldShowBottomLeftHud(Minecraft mc) {
        if (mc.player == null || !IronsSpellbooksCompat.isLoaded()) {
            return false;
        }
        int maxSlots = ProgressionClientState.getUnlockedSpellSlotCount();
        for (int i = 0; i < maxSlots; i++) {
            if (ProgressionClientState.getEquippedSpellInSlot(i) != null) {
                return true;
            }
        }
        boolean holdingFangs = mc.player.getMainHandItem().getItem() instanceof com.swampwanderer.item.TwinBogIronFangsItem
            || mc.player.getOffhandItem().getItem() instanceof com.swampwanderer.item.TwinBogIronFangsOffhandItem;
        return holdingFangs || isHoldingHiveCrook(mc) || !getHeldGenericIronsStaff(mc).isEmpty();
    }

    private static void drawSymmetricHudBar(
        GuiGraphics g,
        net.minecraft.client.gui.Font font,
        int x,
        int y,
        int barW,
        int barH,
        float current,
        float max,
        float absorption,
        int fillTop,
        int fillBottom,
        int trackBg,
        String label
    ) {
        float safeMax = Math.max(1.0f, max);
        float pct = Math.max(0.0f, Math.min(1.0f, current / safeMax));
        int innerW = barW - 4;
        int fillW = Math.round(innerW * pct);

        // Clean themed beveled frame
        g.fill(x, y, x + barW, y + barH, InventoryThemeConfig.outlineDark());
        g.fill(x + 1, y + 1, x + barW - 1, y + 2, InventoryThemeConfig.accentSoft(0x77));
        g.fill(x + 1, y + barH - 2, x + barW - 1, y + barH - 1, InventoryThemeConfig.borderDim());
        g.fill(x + 1, y + 2, x + 2, y + barH - 2, InventoryThemeConfig.border());
        g.fill(x + barW - 2, y + 2, x + barW - 1, y + barH - 2, InventoryThemeConfig.border());
        g.fill(x + 2, y + 2, x + barW - 2, y + barH - 2, trackBg);

        if (fillW > 0) {
            g.fillGradient(x + 2, y + 2, x + 2 + fillW, y + barH - 2, fillTop, fillBottom);
            g.fill(x + 2, y + 2, x + 2 + fillW, y + 3, InventoryThemeConfig.accentSoft(0x44));
            g.fill(x + 2, y + barH - 3, x + 2 + fillW, y + barH - 2, InventoryThemeConfig.shadow(0x66));
        }
        for (int sx = x + 10; sx < x + barW - 3; sx += 8) {
            g.fill(sx, y + 2, sx + 1, y + barH - 2, InventoryThemeConfig.shadow(sx < x + 2 + fillW ? 0x55 : 0x77));
        }
        if (absorption > 0.0f) {
            int absW = Math.max(2, Math.round(innerW * Math.min(1.0f, absorption / safeMax)));
            g.fill(x + 2, y + barH - 3, x + 2 + absW, y + barH - 2, InventoryThemeConfig.absorptionBar());
        }

        g.pose().pushPose();
        float scale = 0.75f;
        g.pose().scale(scale, scale, 1.0f);
        int textW = font.width(label);
        float tx = ((x + barW * 0.5f) / scale) - textW * 0.5f;
        float ty = ((y + 2.0f) / scale);
        g.drawString(font, label, Math.round(tx), Math.round(ty), InventoryThemeConfig.textBright(), true);
        g.pose().popPose();
    }

    @SubscribeEvent
    public static void onRenderGuiPre(net.neoforged.neoforge.client.event.RenderGuiEvent.Pre event) {
        manaBarDrawnThisFrame = false;
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onRenderGuiLayerPre(net.neoforged.neoforge.client.event.RenderGuiLayerEvent.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui) {
            return;
        }
        ResourceLocation layer = event.getName();

        // Shift vanilla chat above the bottom-left spell icon so they never overlap
        if (layer.equals(net.neoforged.neoforge.client.gui.VanillaGuiLayers.CHAT)) {
            if (shouldShowBottomLeftHud(mc) && !chatPoseShifted) {
                event.getGuiGraphics().pose().pushPose();
                event.getGuiGraphics().pose().translate(0.0f, -24.0f, 0.0f);
                chatPoseShifted = true;
            }
            return;
        }

        if (mc.gameMode == null || !mc.gameMode.canHurtPlayer()) {
            return;
        }

        // Hide Iron's Spellbooks' duplicate mana overlay (rendered symmetrically above hotbar instead)
        if (layer.equals(ISS_MANA_OVERLAY_ID)) {
            event.setCanceled(true);
            return;
        }

        GuiGraphics g = event.getGuiGraphics();
        int screenW = mc.getWindow().getGuiScaledWidth();
        int screenH = mc.getWindow().getGuiScaledHeight();
        int barW = 81;
        int barH = 10;

        if (layer.equals(net.neoforged.neoforge.client.gui.VanillaGuiLayers.PLAYER_HEALTH)) {
            event.setCanceled(true);
            int x = screenW / 2 - 91;
            int y = screenH - mc.gui.leftHeight - 1;
            float hp = Math.max(0.0f, mc.player.getHealth());
            float maxHp = Math.max(1.0f, mc.player.getMaxHealth());
            float abs = Math.max(0.0f, mc.player.getAbsorptionAmount());
            String label = abs > 0.5f
                ? (Math.round(hp) + "+" + Math.round(abs) + "/" + Math.round(maxHp))
                : (Math.round(hp) + "/" + Math.round(maxHp));
            drawSymmetricHudBar(
                g, mc.font, x, y, barW, barH, hp, maxHp, abs,
                InventoryThemeConfig.hpBarTop(), InventoryThemeConfig.hpBarBottom(), InventoryThemeConfig.hpBarTrack(),
                label
            );
            mc.gui.leftHeight += 11;
            return;
        }

        if (!manaBarDrawnThisFrame
                && (layer.equals(APPLESKIN_FOOD_OFFSET_ID) || layer.equals(net.neoforged.neoforge.client.gui.VanillaGuiLayers.FOOD_LEVEL))
                && IronsSpellbooksCompat.isLoaded()) {
            manaBarDrawnThisFrame = true;
            int maxMana = BuiltInRegistries.ATTRIBUTE.getHolder(ResourceLocation.fromNamespaceAndPath("irons_spellbooks", "max_mana"))
                .map(attr -> (int) Math.round(mc.player.getAttributeValue(attr)))
                .orElse(0);
            if (maxMana > 0) {
                int curMana = Math.max(0, Math.min(maxMana, IronsSpellbooksCompat.getClientMana()));
                int x = screenW / 2 + 10;
                int y = screenH - mc.gui.rightHeight - 1;
                String label = curMana + "/" + maxMana;
                drawSymmetricHudBar(
                    g, mc.font, x, y, barW, barH, curMana, maxMana, 0.0f,
                    InventoryThemeConfig.manaBarTop(), InventoryThemeConfig.manaBarBottom(), InventoryThemeConfig.manaBarTrack(),
                    label
                );
                // Raise rightHeight BEFORE vanilla FOOD_LEVEL renders so food/air/toughness stack cleanly above Mana
                mc.gui.rightHeight += 11;
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onRenderGuiLayerPost(net.neoforged.neoforge.client.event.RenderGuiLayerEvent.Post event) {
        if (chatPoseShifted && event.getName().equals(net.neoforged.neoforge.client.gui.VanillaGuiLayers.CHAT)) {
            event.getGuiGraphics().pose().popPose();
            chatPoseShifted = false;
        }
    }

    private static final ResourceLocation HUD_BACKSTAB_ICON =
        ResourceLocation.fromNamespaceAndPath(SwampWandererMod.MODID, "textures/gui/hud_backstab.png");
    private static final ResourceLocation HUD_CRIT_ICON =
        ResourceLocation.fromNamespaceAndPath(SwampWandererMod.MODID, "textures/gui/hud_crit.png");
    private static final ResourceLocation HUD_CRIT_BACKSTAB_ICON =
        ResourceLocation.fromNamespaceAndPath(SwampWandererMod.MODID, "textures/gui/hud_crit_backstab.png");

    private static long lastCritGameTime = -100L;
    private static boolean lastCritBackstab = false;
    private static float lastCritMultiplier = 2.0f;

    public static void notifyCritHit(boolean backstab, float multiplier) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null) {
            lastCritGameTime = mc.level.getGameTime();
            lastCritBackstab = backstab;
            lastCritMultiplier = multiplier;
        }
    }

    @SubscribeEvent
    public static void onRenderHud(RenderGuiEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui || mc.screen != null) {
            return;
        }
        GuiGraphics g = event.getGuiGraphics();

        // Minimalist Lich Katana Step Distance indicator: 4 tiny vertical strips bottom-to-top right of revolver cylinder
        if (mc.player.getMainHandItem().getItem() instanceof com.swampwanderer.item.LichBlackKatanaItem) {
            int sw = mc.getWindow().getGuiScaledWidth();
            int sh = mc.getWindow().getGuiScaledHeight();
            // Revolver cylinder is at x = sw/2 - 119, w = 24 (right edge = sw/2 - 95); hotbar starts at sw/2 - 91
            int bx = sw / 2 - 94;
            int baseY = sh - 5;
            int accent = InventoryThemeConfig.accent();
            for (int i = 0; i < 4; i++) {
                int py = baseY - i * 5;
                boolean filled = i < lichStepDistance;
                g.fill(bx, py - 3, bx + 2, py, filled ? accent : 0x55FFFFFF);
            }
        }

        if (mc.level != null) {
            long critAge = mc.level.getGameTime() - lastCritGameTime;
            if (critAge >= 0 && critAge <= 18) {
                float alpha = critAge <= 10 ? 1.0f : Math.max(0.0f, 1.0f - (critAge - 10) / 8.0f);
                int sw = mc.getWindow().getGuiScaledWidth();
                int sh = mc.getWindow().getGuiScaledHeight();
                com.mojang.blaze3d.systems.RenderSystem.enableBlend();
                g.setColor(1.0f, 1.0f, 1.0f, alpha);
                g.blit(lastCritBackstab ? HUD_CRIT_BACKSTAB_ICON : HUD_CRIT_ICON, sw / 2 - 8, sh / 2 - 26, 0, 0, 16, 16, 16, 16);
                g.setColor(1.0f, 1.0f, 1.0f, 1.0f);
            }
        }

        // Assassin Backstab Zone Indicator near crosshair (cached in onClientTick)
        if (cachedBackstabIndicator) {
            int sw = mc.getWindow().getGuiScaledWidth();
            int sh = mc.getWindow().getGuiScaledHeight();
            com.mojang.blaze3d.systems.RenderSystem.enableBlend();
            g.blit(HUD_BACKSTAB_ICON, sw / 2 - 8, sh / 2 + 12, 0, 0, 16, 16, 16, 16);
        }

        if (!IronsSpellbooksCompat.isLoaded()) {
            return;
        }
        int maxSlots = ProgressionClientState.getUnlockedSpellSlotCount();
        boolean anyEquipped = false;
        for (int i = 0; i < maxSlots; i++) {
            if (ProgressionClientState.getEquippedSpellInSlot(i) != null) {
                anyEquipped = true;
                break;
            }
        }
        boolean holdingFangs = mc.player.getMainHandItem().getItem() instanceof com.swampwanderer.item.TwinBogIronFangsItem
            || mc.player.getOffhandItem().getItem() instanceof com.swampwanderer.item.TwinBogIronFangsOffhandItem;
        boolean holdingHiveCrook = isHoldingHiveCrook(mc);
        ItemStack genericStaff = holdingHiveCrook ? ItemStack.EMPTY : getHeldGenericIronsStaff(mc);
        boolean holdingGenericStaff = !genericStaff.isEmpty();
        if (!anyEquipped && !holdingFangs && !holdingHiveCrook && !holdingGenericStaff) {
            return;
        }

        int screenH = mc.getWindow().getGuiScaledHeight();
        int boxSize = 36;
        int sx = 10;
        int sy = screenH - boxSize - 10;
        int border = InventoryThemeConfig.accent();

        if (anyEquipped) {
            int selected = ProgressionClientState.getSelectedSpellSlot();
            ResourceLocation spellId = ProgressionClientState.getEquippedSpellInSlot(selected);
            MagicSpellView view = spellId != null ? getSpellsById().get(spellId) : null;
            // Only the frame changes with theme; the icon is strictly the selected spell's texture
            ProgressionUi.drawBoxFrame(g, sx, sy, boxSize, boxSize);
            ProgressionUi.drawRecessedSlot(g, sx + 3, sy + 3, boxSize - 6, border);

            if (view != null && view.texture() != null) {
                g.blit(view.texture(), sx + 5, sy + 5, 26, 26, 0.0f, 0.0f, 16, 16, 16, 16);
                float cdPct = IronsSpellbooksCompat.getClientCooldownPercent(spellId);
                if (cdPct > 0.001f) {
                    drawClockwiseCooldownSweep(g, sx + 4, sy + 4, boxSize - 8, 1.0f - Math.min(1.0f, cdPct));
                }
            } else {
                g.drawCenteredString(mc.font, String.valueOf(selected + 1), sx + boxSize / 2, sy + boxSize / 2 - 4, InventoryThemeConfig.textDim());
            }
        }

        if (holdingFangs) {
            int wx = anyEquipped ? (sx + boxSize + 6) : sx;
            ResourceLocation rootId = ResourceLocation.fromNamespaceAndPath("irons_spellbooks", "root");
            ResourceLocation rootTex = ResourceLocation.fromNamespaceAndPath("swampwanderer", "textures/gui/weapon_ability_root.png");
            ProgressionUi.drawBoxFrame(g, wx, sy, boxSize, boxSize);
            ProgressionUi.drawRecessedSlot(g, wx + 3, sy + 3, boxSize - 6, InventoryThemeConfig.border());
            g.blit(rootTex, wx + 5, sy + 5, 26, 26, 0.0f, 0.0f, 32, 32, 32, 32);
            float cdPct = IronsSpellbooksCompat.getClientCooldownPercent(rootId);
            if (cdPct > 0.001f) {
                drawClockwiseCooldownSweep(g, wx + 4, sy + 4, boxSize - 8, 1.0f - Math.min(1.0f, cdPct));
            }
            String keyLbl = shortKeyLabel(WEAPON_ABILITY_KEY);
            int kw = mc.font.width(keyLbl);
            g.drawString(mc.font, keyLbl, wx + boxSize - kw - 3, sy + boxSize - 10, InventoryThemeConfig.textBright(), true);
        }

        if (holdingHiveCrook) {
            int hx = sx + (anyEquipped ? (boxSize + 6) : 0) + (holdingFangs ? (boxSize + 6) : 0);
            int idx = Math.max(0, Math.min(IronsSpellbooksCompat.HIVE_CROOK_SPELLS.size() - 1, selectedHiveCrookSpell));
            ResourceLocation spellId = IronsSpellbooksCompat.HIVE_CROOK_SPELLS.get(idx);
            MagicSpellView view = spellId != null ? getSpellsById().get(spellId) : null;
            ResourceLocation iconTex = (view != null && view.texture() != null)
                ? view.texture()
                : (spellId != null ? IronsSpellbooksCompat.getSpellIcon(spellId) : null);
            ProgressionUi.drawBoxFrame(g, hx, sy, boxSize, boxSize);
            ProgressionUi.drawRecessedSlot(g, hx + 3, sy + 3, boxSize - 6, InventoryThemeConfig.border());
            if (iconTex != null) {
                g.blit(iconTex, hx + 5, sy + 5, 26, 26, 0.0f, 0.0f, 16, 16, 16, 16);
                float cdPct = IronsSpellbooksCompat.getClientCooldownPercent(spellId);
                if (cdPct > 0.001f) {
                    drawClockwiseCooldownSweep(g, hx + 4, sy + 4, boxSize - 8, 1.0f - Math.min(1.0f, cdPct));
                }
            }
            String wheelLbl = shortKeyLabel(WEAPON_ABILITY_KEY);
            g.drawString(mc.font, wheelLbl, hx + 3, sy + 2, InventoryThemeConfig.accent(), true);
            String castLbl = shortKeyLabel(BACKSTAB_STRIKE_KEY);
            int kw = mc.font.width(castLbl);
            g.drawString(mc.font, castLbl, hx + boxSize - kw - 3, sy + boxSize - 10, InventoryThemeConfig.textBright(), true);
        }

        if (holdingGenericStaff) {
            int gx = sx + (anyEquipped ? (boxSize + 6) : 0) + (holdingFangs ? (boxSize + 6) : 0);
            int idx = IronsSpellbooksCompat.getStaffSelectedSlot(genericStaff);
            List<ResourceLocation> bound = IronsSpellbooksCompat.getStaffBoundSpells(genericStaff);
            ResourceLocation spellId = idx < bound.size() ? bound.get(idx) : null;
            MagicSpellView view = spellId != null ? getSpellsById().get(spellId) : null;
            ResourceLocation iconTex = (view != null && view.texture() != null)
                ? view.texture()
                : (spellId != null ? IronsSpellbooksCompat.getSpellIcon(spellId) : null);
            ProgressionUi.drawBoxFrame(g, gx, sy, boxSize, boxSize);
            ProgressionUi.drawRecessedSlot(g, gx + 3, sy + 3, boxSize - 6, InventoryThemeConfig.border());
            if (iconTex != null) {
                g.blit(iconTex, gx + 5, sy + 5, 26, 26, 0.0f, 0.0f, 16, 16, 16, 16);
                float cdPct = IronsSpellbooksCompat.getClientCooldownPercent(spellId);
                if (cdPct > 0.001f) {
                    drawClockwiseCooldownSweep(g, gx + 4, sy + 4, boxSize - 8, 1.0f - Math.min(1.0f, cdPct));
                }
            } else {
                g.drawCenteredString(mc.font, String.valueOf(idx + 1), gx + boxSize / 2, sy + boxSize / 2 - 4, InventoryThemeConfig.textMuted());
            }
            String wheelLbl = shortKeyLabel(WEAPON_ABILITY_KEY);
            g.drawString(mc.font, wheelLbl, gx + 3, sy + 2, InventoryThemeConfig.accent(), true);
            String castLbl = shortKeyLabel(BACKSTAB_STRIKE_KEY);
            int kw = mc.font.width(castLbl);
            g.drawString(mc.font, castLbl, gx + boxSize - kw - 3, sy + boxSize - 10, InventoryThemeConfig.textBright(), true);
        }
    }

    private static void drawClockwiseCooldownSweep(GuiGraphics g, int x, int y, int size, float progress) {
        g.enableScissor(x, y, x + size, y + size);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.disableDepthTest();
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.setShader(net.minecraft.client.renderer.GameRenderer::getPositionColorShader);

        org.joml.Matrix4f pose = g.pose().last().pose();
        Tesselator tesselator = Tesselator.getInstance();
        float cx = x + size * 0.5f;
        float cy = y + size * 0.5f;
        float radius = size * 0.85f;
        int steps = 48;
        int filledSteps = Math.max(0, Math.min(steps, Math.round(progress * steps)));

        if (filledSteps > 0) {
            int c = InventoryThemeConfig.cooldownSweepFill();
            int ca = (c >>> 24) & 0xFF, cr = (c >>> 16) & 0xFF, cg = (c >>> 8) & 0xFF, cb = c & 0xFF;
            BufferBuilder fillBuf = tesselator.begin(VertexFormat.Mode.TRIANGLE_FAN, DefaultVertexFormat.POSITION_COLOR);
            fillBuf.addVertex(pose, cx, cy, 10.0f).setColor(cr, cg, cb, ca);
            for (int i = 0; i <= filledSteps; i++) {
                double ang = -Math.PI / 2.0 + (2.0 * Math.PI * i) / steps;
                fillBuf.addVertex(pose, cx + (float) Math.cos(ang) * radius, cy + (float) Math.sin(ang) * radius, 10.0f)
                    .setColor(cr, cg, cb, ca);
            }
            BufferUploader.drawWithShader(fillBuf.buildOrThrow());
        }
        if (filledSteps < steps) {
            int c = InventoryThemeConfig.cooldownSweepDark();
            int ca = (c >>> 24) & 0xFF, cr = (c >>> 16) & 0xFF, cg = (c >>> 8) & 0xFF, cb = c & 0xFF;
            BufferBuilder darkBuf = tesselator.begin(VertexFormat.Mode.TRIANGLE_FAN, DefaultVertexFormat.POSITION_COLOR);
            darkBuf.addVertex(pose, cx, cy, 10.0f).setColor(cr, cg, cb, ca);
            for (int i = filledSteps; i <= steps; i++) {
                double ang = -Math.PI / 2.0 + (2.0 * Math.PI * i) / steps;
                darkBuf.addVertex(pose, cx + (float) Math.cos(ang) * radius, cy + (float) Math.sin(ang) * radius, 10.0f)
                    .setColor(cr, cg, cb, ca);
            }
            BufferUploader.drawWithShader(darkBuf.buildOrThrow());
        }

        RenderSystem.enableDepthTest();
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
        g.disableScissor();
    }
}
