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
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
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

    public static final KeyMapping QUEN_KEY = new KeyMapping(
        "key.swampwanderer.quen",
        KeyConflictContext.IN_GAME,
        InputConstants.Type.KEYSYM,
        GLFW.GLFW_KEY_G,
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

    private static final int TOTAL_BAG_SLOTS = 54;
    private static final int LEFT_FRAME_W = 148;
    private static final int LARGE_SLOT_SIZE = 22;
    private static final int LARGE_SLOT_PAD = (LARGE_SLOT_SIZE - 16) / 2;

    private static boolean craftingMode = false;
    private static int bagScrollRow = 0;
    private static int curioScrollRow = 0;
    private static long lastDodgeTapMs = 0L;
    private static Map<ResourceLocation, MagicSpellView> cachedSpellsById = Map.of();
    private static List<ItemStack> cachedCraftables = List.of();
    private static int cachedCraftablesTick = -100;
    private static int cachedCraftablesInvHash = 0;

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
        event.register(QUEN_KEY);
        event.register(CAST_BUILTIN_SPELL_KEY);
        event.register(CYCLE_BUILTIN_SPELL_KEY);
        for (KeyMapping km : SPELL_SLOT_KEYS) {
            event.register(km);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onClientTickPre(ClientTickEvent.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.screen != null || !EpicFightSkillBridge.isLoaded()) {
            return;
        }
        while (yesman.epicfight.client.input.EpicFightKeyMappings.DODGE.consumeClick()) {
            long now = System.currentTimeMillis();
            boolean isDoubleTap = (now - lastDodgeTapMs) <= 380L;
            lastDodgeTapMs = isDoubleTap ? 0L : now;
            if (isDoubleTap) {
                net.minecraft.client.sounds.SoundManager sm = mc.getSoundManager();
                for (ResourceLocation soundId : EpicFightSkillBridge.getDodgeSoundIds()) {
                    sm.stop(soundId, net.minecraft.sounds.SoundSource.PLAYERS);
                }
            }
            net.minecraft.nbt.CompoundTag args = new net.minecraft.nbt.CompoundTag();
            yesman.epicfight.client.world.capabilites.entitypatch.player.LocalPlayerPatch localPatch =
                yesman.epicfight.world.capabilities.EpicFightCapabilities.getEntityPatch(
                    mc.player,
                    yesman.epicfight.client.world.capabilites.entitypatch.player.LocalPlayerPatch.class
                );
            if (localPatch != null) {
                yesman.epicfight.skill.SkillContainer dodgeSlot = localPatch.getSkill(yesman.epicfight.skill.SkillSlots.DODGE);
                ResourceLocation targetId;
                if (isDoubleTap) {
                    ResourceLocation preciseRollId = ResourceLocation.fromNamespaceAndPath("wom", "precise_roll");
                    com.swampwanderer.progression.ProgressionConfig.ActiveRule preciseRule =
                        ProgressionClientState.getConfig().getActiveRule(preciseRollId);
                    boolean preciseEnabled = yesman.epicfight.registry.EpicFightRegistries.SKILL.get(preciseRollId) != null
                        && preciseRule.mode() != com.swampwanderer.progression.ProgressionConfig.SkillAvailability.DISABLED
                        && (preciseRule.mode() == com.swampwanderer.progression.ProgressionConfig.SkillAvailability.ALWAYS_ACTIVE
                            || ProgressionClientState.getActiveRank(preciseRollId) > 0);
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
                if (dodgeSlot != null && gatherSkill != null) {
                    gatherSkill.gatherArguments(
                        dodgeSlot,
                        yesman.epicfight.client.events.engine.ControlEngine.getInstance(),
                        args
                    );
                }
            }
            PacketDistributor.sendToServer(new GodOfWarDodgePayload(isDoubleTap, args));
        }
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
        while (QUEN_KEY.consumeClick()) {
            if (mc.screen == null) {
                PacketDistributor.sendToServer(new ActivateQuenPayload());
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

    private static int bagCols(int rw) {
        return Math.max(9, Math.min(13, (rw - 28) / 26));
    }

    private static int bagPitch(int rw, int cols) {
        return Math.max(24, Math.min(30, (rw - 28) / cols));
    }

    private static int bagTotalRows(int cols) {
        return (TOTAL_BAG_SLOTS + cols - 1) / cols;
    }

    private static int bagVisibleRows(int bagH, int pitch) {
        return Math.max(2, (bagH - 36) / pitch);
    }

    private static int bagGridX(int imageWidth, int cols, int pitch) {
        int rx = rightFrameX();
        int rw = imageWidth - rx;
        int gridW = (cols - 1) * pitch + LARGE_SLOT_SIZE;
        return rx + Math.max(8, (rw - gridW - 8) / 2);
    }

    private static int bagGridY(int bagH, int visRows, int pitch) {
        int gridH = (visRows - 1) * pitch + LARGE_SLOT_SIZE;
        return 28 + Math.max(4, (bagH - 34 - gridH) / 2);
    }

    private static int hotbarPitch(int rw) {
        return Math.min(28, Math.max(24, (rw - 28) / 9));
    }

    private static int hotbarX(int imageWidth) {
        int rx = rightFrameX();
        int rw = imageWidth - rx;
        int hp = hotbarPitch(rw);
        int hbW = 8 * hp + 16;
        return rx + Math.max(8, (rw - hbW) / 2);
    }

    private static int craftPitch(int imageWidth, int imageHeight) {
        int px = (imageWidth - 24) / 9;
        int py = (imageHeight - 104) / 5;
        return Math.max(25, Math.min(34, Math.min(px, py)));
    }

    private static int craftStartX(int imageWidth, int pitch) {
        int totalW = 8 * pitch + 16;
        return Math.max(14, (imageWidth - totalW) / 2);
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
            inv.imageWidth = Math.max(380, inv.width - 12);
            inv.imageHeight = Math.max(180, inv.height - 32);

            int rx = rightFrameX();
            int rw = inv.imageWidth - rx;
            int bagH = inv.imageHeight - 80;
            int cols = bagCols(rw);
            int pitch = bagPitch(rw, cols);
            int totalRows = bagTotalRows(cols);
            int visRows = bagVisibleRows(bagH, pitch);
            int maxScroll = Math.max(0, totalRows - visRows);
            bagScrollRow = Math.max(0, Math.min(maxScroll, bagScrollRow));

            int bagX = bagGridX(inv.imageWidth, cols, pitch);
            int bagY = bagGridY(bagH, visRows, pitch);
            int hbPitch = hotbarPitch(rw);
            int hbX = hotbarX(inv.imageWidth);
            int hbY = inv.imageHeight - 26;

            for (Slot slot : inv.getMenu().slots) {
                int idx = slot.index;
                if (idx >= 0 && idx <= 4) {
                    slot.x = -10000;
                    slot.y = -10000;
                } else if (idx >= 5 && idx <= 8) {
                    slot.x = 8;
                    slot.y = 30 + (idx - 5) * 20;
                } else if (idx == 45) {
                    slot.x = 8;
                    slot.y = 112;
                } else if (idx >= 9 && idx <= 35) {
                    int bagIdx = idx - 9;
                    int r = bagIdx / cols;
                    int c = bagIdx % cols;
                    int visRow = r - bagScrollRow;
                    if (visRow >= 0 && visRow < visRows) {
                        slot.x = bagX + c * pitch;
                        slot.y = bagY + visRow * pitch;
                    } else {
                        slot.x = -10000;
                        slot.y = -10000;
                    }
                } else if (idx >= 36 && idx <= 44) {
                    int c = idx - 36;
                    slot.x = hbX + c * hbPitch;
                    slot.y = hbY;
                }
            }
        } else {
            // Crafting tab: fill all available space left of JEI
            inv.leftPos = 8;
            inv.topPos = 28;
            inv.imageWidth = Math.max(220, inv.width - 200);
            inv.imageHeight = Math.max(180, inv.height - 36);

            int cp = craftPitch(inv.imageWidth, inv.imageHeight);
            int cx0 = craftStartX(inv.imageWidth, cp);
            int gridX = cx0 + cp * 2;
            int outX = gridX + cp * 2 + 24;

            for (Slot slot : inv.getMenu().slots) {
                int idx = slot.index;
                if (idx == 0) {
                    slot.x = outX;
                    slot.y = 32 + cp / 2;
                } else if (idx >= 1 && idx <= 4) {
                    int r = (idx - 1) / 2;
                    int c = (idx - 1) % 2;
                    slot.x = gridX + c * cp;
                    slot.y = 32 + r * cp;
                } else if ((idx >= 5 && idx <= 8) || idx == 45) {
                    slot.x = -10000;
                    slot.y = -10000;
                } else if (idx >= 9 && idx <= 35) {
                    int r = (idx - 9) / 9;
                    int c = (idx - 9) % 9;
                    slot.x = cx0 + c * cp;
                    slot.y = 40 + cp * 2 + r * cp;
                } else if (idx >= 36 && idx <= 44) {
                    int c = idx - 36;
                    slot.x = cx0 + c * cp;
                    slot.y = 48 + cp * 5;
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
                ProgressionLocalization.tr("tab.swampwanderer.inventory"), invTabActive, 0xFFB89B62,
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
                ProgressionLocalization.tr("tab.swampwanderer.crafting"), craftTabActive, 0xFFD49A4A,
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
                ProgressionLocalization.tr("tab.swampwanderer.progression_short"), false, 0xFFD4AF37,
                () -> mc.setScreen(new ProgressionScreen(Tab.PASSIVE))
            ));
        } else if (screen instanceof CreativeModeInventoryScreen creative) {
            Minecraft mc = Minecraft.getInstance();
            event.addListener(new InventoryTabWidget(
                () -> creative.getGuiLeft() + creative.getXSize(),
                creative::getGuiTop,
                4,
                4,
                68,
                20,
                ProgressionLocalization.tr("tab.swampwanderer.progression_short"),
                false,
                0xFFC8A252,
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

        if (screen instanceof InventoryScreen) {
            if (!craftingMode) {
                // Frame 1 (Left): Armor + Player + Curios + Player Stats
                ProgressionUi.drawPanelFrame(g, left, top, LEFT_FRAME_W, h);
                g.drawString(mc.font, ProgressionLocalization.tr("tab.swampwanderer.inventory"), left + 8, top + 7, 0xFFD4AF37);

                int px = left + 29;
                int py = top + 29;
                int pw = 64;
                int ph = Math.max(92, h - 109);
                g.fill(px, py, px + pw, py + ph, 0xFF08080C);
                g.fill(px, py, px + pw, py + 1, 0xFF7D6129);
                g.fill(px, py + ph - 1, px + pw, py + ph, 0xFF7D6129);
                g.fill(px, py, px + 1, py + ph, 0xFF7D6129);
                g.fill(px + pw - 1, py, px + pw, py + ph, 0xFF7D6129);
                if (mc.player != null) {
                    int entityScale = Math.max(32, Math.min(48, ph / 3));
                    InventoryScreen.renderEntityInInventoryFollowsMouse(
                        g, px, py, px + pw, py + ph, entityScale, 0.0625F,
                        event.getMouseX(), event.getMouseY(), mc.player
                    );
                }

                // Curios slot boxes right next to player model (2 cols x up to 6 rows)
                List<CurioSlotEntry> curios = collectCurioSlots(mc.player);
                int curioMaxRows = Math.max(5, Math.min(7, (ph + 2) / 20));
                int maxCurioScroll = Math.max(0, (curios.size() + 1) / 2 - curioMaxRows);
                curioScrollRow = Math.max(0, Math.min(maxCurioScroll, curioScrollRow));
                int curioStart = curioScrollRow * 2;
                int curioShow = Math.min(curioMaxRows * 2, Math.max(0, curios.size() - curioStart));
                for (int i = 0; i < curioShow; i++) {
                    int cx = left + 98 + (i % 2) * 20;
                    int cy = top + 29 + (i / 2) * 20;
                    drawSlotBox(g, cx, cy);
                }

                // Stats below player model
                int statDivY = top + 29 + ph + 6;
                g.fill(left + 6, statDivY, left + LEFT_FRAME_W - 6, statDivY + 1, 0xFF5A451E);
                if (mc.player != null) {
                    int hp = Math.round(mc.player.getHealth());
                    int maxHp = Math.round(mc.player.getMaxHealth());
                    int armor = mc.player.getArmorValue();
                    int stamina = BuiltInRegistries.ATTRIBUTE.getHolder(ResourceLocation.fromNamespaceAndPath("epicfight", "stamina"))
                        .map(attr -> (int) Math.round(mc.player.getAttributeValue(attr)))
                        .orElse(0);
                    int mana = BuiltInRegistries.ATTRIBUTE.getHolder(ResourceLocation.fromNamespaceAndPath("irons_spellbooks", "max_mana"))
                        .map(attr -> (int) Math.round(mc.player.getAttributeValue(attr)))
                        .orElse(0);

                    int sy = statDivY + 8;
                    g.drawString(mc.font, "HP: " + hp + "/" + maxHp, left + 8, sy, 0xFFE06C6C);
                    g.drawString(mc.font, "Витрив.: " + stamina, left + 8, sy + 13, 0xFF7BE08A);
                    g.drawString(mc.font, "Мана: " + mana, left + 8, sy + 26, 0xFF74C0FC);
                    g.drawString(mc.font, "Броня: " + armor, left + 8, sy + 39, 0xFFD4AF37);
                }

                // Frame 2 (Top-Right): 54-slot Stretched Scrollable Bag
                int rx = left + rightFrameX();
                int rw = w - rightFrameX();
                int bagH = h - 80;
                ProgressionUi.drawPanelFrame(g, rx, top, rw, bagH);
                g.drawString(mc.font, ProgressionLocalization.tr("screen.swampwanderer.bag_header"), rx + 8, top + 7, 0xFFD4AF37);

                int cols = bagCols(rw);
                int pitch = bagPitch(rw, cols);
                int totalRows = bagTotalRows(cols);
                int visRows = bagVisibleRows(bagH, pitch);
                int bagX = left + bagGridX(w, cols, pitch);
                int bagY = top + bagGridY(bagH, visRows, pitch);

                for (int r = 0; r < visRows; r++) {
                    int actualRow = r + bagScrollRow;
                    if (actualRow >= totalRows) {
                        break;
                    }
                    for (int c = 0; c < cols; c++) {
                        int bagIdx = actualRow * cols + c;
                        if (bagIdx >= 27 && bagIdx < TOTAL_BAG_SLOTS) {
                            drawSlotBox(g, bagX + c * pitch - LARGE_SLOT_PAD, bagY + r * pitch - LARGE_SLOT_PAD, LARGE_SLOT_SIZE);
                        }
                    }
                }
                // Scrollbar if rows exceed visible area
                int maxScroll = Math.max(0, totalRows - visRows);
                if (maxScroll > 0) {
                    int sbX = bagX + (cols - 1) * pitch + LARGE_SLOT_SIZE + 3;
                    int sbY = bagY - LARGE_SLOT_PAD;
                    int sbH = (visRows - 1) * pitch + LARGE_SLOT_SIZE;
                    g.fill(sbX, sbY, sbX + 4, sbY + sbH, 0xFF07070A);
                    int thumbH = Math.max(16, sbH * visRows / totalRows);
                    int thumbY = sbY + (sbH - thumbH) * bagScrollRow / maxScroll;
                    g.fill(sbX, thumbY, sbX + 4, thumbY + thumbH, 0xFFD4AF37);
                }

                // Frame 3 (Bottom-Center/Right): Magic Slots (single horizontal line) + Hotbar
                int botY = top + h - 74;
                int botH = 74;
                ProgressionUi.drawBoxFrame(g, rx, botY, rw, botH);
                g.fill(rx + 6, top + h - 37, rx + rw - 6, top + h - 36, 0xFF5A451E);
                g.fill(rx + 6, top + h - 36, rx + rw - 6, top + h - 35, 0x66000000);
            } else {
                ProgressionUi.drawPanelFrame(g, left, top, w, h);
                g.drawString(mc.font, ProgressionLocalization.tr("tab.swampwanderer.crafting"), left + 12, top + 8, 0xFFD4AF37);
                int cp = craftPitch(w, h);
                int cx0 = craftStartX(w, cp);
                int gridX = cx0 + cp * 2;
                g.drawString(mc.font, "→", left + gridX + cp + (cp + 24) / 2, top + 36 + cp / 2, 0xFFD4AF37);
            }
        } else {
            // CraftingScreen or CuriosScreen frame
            RenderSystem.disableDepthTest();
            ProgressionUi.drawPanelFrame(g, left - 4, top - 4, w + 8, h + 8);
            g.fill(left, top, left + w, top + h, 0xFF171820);
            RenderSystem.enableDepthTest();
        }

        // Draw dark FTB-styled slots for every visible slot
        for (Slot slot : screen.getMenu().slots) {
            if (slot.x < -1000 || slot.y < -1000) {
                continue;
            }
            boolean useLarge = screen instanceof InventoryScreen && (craftingMode || (slot.index >= 9 && slot.index <= 44));
            if (useLarge) {
                drawSlotBox(g, left + slot.x - LARGE_SLOT_PAD, top + slot.y - LARGE_SLOT_PAD, LARGE_SLOT_SIZE);
            } else {
                drawSlotBox(g, left + slot.x - 1, top + slot.y - 1, 18);
            }
        }
    }

    private static void drawSlotBox(GuiGraphics g, int sx, int sy) {
        drawSlotBox(g, sx, sy, 18);
    }

    private static void drawSlotBox(GuiGraphics g, int sx, int sy, int size) {
        ProgressionUi.drawRecessedSlot(g, sx, sy, size, 0xFF5A451E);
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
            int w = container.getXSize();
            int h = container.getYSize();

            // 1) Curios slots right next to player model (with translucent placeholder icons when empty)
            int ph = Math.max(92, h - 109);
            List<CurioSlotEntry> curios = collectCurioSlots(mc.player);
            int curioMaxRows = Math.max(5, Math.min(7, (ph + 2) / 20));
            int curioStart = curioScrollRow * 2;
            int curioShow = Math.min(curioMaxRows * 2, Math.max(0, curios.size() - curioStart));
            for (int i = 0; i < curioShow; i++) {
                CurioSlotEntry entry = curios.get(curioStart + i);
                int cx = left + 98 + (i % 2) * 20;
                int cy = top + 29 + (i / 2) * 20;
                boolean hovered = ProgressionUi.contains(cx, cy, 18, 18, mouseX, mouseY);
                if (hovered) {
                    g.fill(cx + 1, cy + 1, cx + 17, cy + 17, 0x33D4AF37);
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
                // Visibility indicator dot (top-right corner: gold = visible, red = hidden)
                g.fill(cx + 13, cy + 2, cx + 16, cy + 5, entry.rendered() ? 0xFFD4AF37 : 0xFFAA3A3A);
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

            // 2) Extra 27 Bag slots (indices 27..53) in the stretched scrollable right bag
            int rw = w - rightFrameX();
            int bagH = h - 80;
            int cols = bagCols(rw);
            int pitch = bagPitch(rw, cols);
            int totalRows = bagTotalRows(cols);
            int visRows = bagVisibleRows(bagH, pitch);
            int bagX = left + bagGridX(w, cols, pitch);
            int bagY = top + bagGridY(bagH, visRows, pitch);

            for (int r = 0; r < visRows; r++) {
                int actualRow = r + bagScrollRow;
                if (actualRow >= totalRows) {
                    break;
                }
                for (int c = 0; c < cols; c++) {
                    int bagIdx = actualRow * cols + c;
                    if (bagIdx < 27 || bagIdx >= TOTAL_BAG_SLOTS) {
                        continue;
                    }
                    int extraIdx = bagIdx - 27;
                    int sx = bagX + c * pitch - LARGE_SLOT_PAD;
                    int sy = bagY + r * pitch - LARGE_SLOT_PAD;
                    ItemStack stack = ProgressionClientState.getExtraBagStack(extraIdx);
                    boolean hovered = ProgressionUi.contains(sx, sy, LARGE_SLOT_SIZE, LARGE_SLOT_SIZE, mouseX, mouseY);
                    if (hovered) {
                        g.fill(sx + 1, sy + 1, sx + LARGE_SLOT_SIZE - 1, sy + LARGE_SLOT_SIZE - 1, 0x33D4AF37);
                    }
                    if (!stack.isEmpty()) {
                        g.renderItem(stack, sx + LARGE_SLOT_PAD, sy + LARGE_SLOT_PAD);
                        g.renderItemDecorations(mc.font, stack, sx + LARGE_SLOT_PAD, sy + LARGE_SLOT_PAD);
                    }
                    if (hovered && !stack.isEmpty()) {
                        g.renderTooltip(mc.font, stack, mouseX, mouseY);
                    }
                }
            }

            // 3) Built-in Magic Slots in ONE horizontal line right above Hotbar
            if (IronsSpellbooksCompat.isLoaded()) {
                int maxSlots = ProgressionClientState.getUnlockedSpellSlotCount();
                int selected = ProgressionClientState.getSelectedSpellSlot();
                int magicCount = Math.max(1, maxSlots);
                int magicPitch = Math.min(26, Math.max(24, (rw - 24) / magicCount));
                int magicGridW = (magicCount - 1) * magicPitch + LARGE_SLOT_SIZE;
                int magicStartX = left + rightFrameX() + Math.max(6, (rw - magicGridW) / 2);
                int magicY = top + h - 64;
                Map<ResourceLocation, MagicSpellView> spells = getSpellsById();

                for (int i = 0; i < maxSlots; i++) {
                    int sx = magicStartX + i * magicPitch;
                    int sy = magicY;
                    boolean isSel = i == selected;
                    boolean hovered = ProgressionUi.contains(sx, sy, LARGE_SLOT_SIZE, LARGE_SLOT_SIZE, mouseX, mouseY);
                    ResourceLocation spellId = ProgressionClientState.getEquippedSpellInSlot(i);
                    MagicSpellView view = spellId != null ? spells.get(spellId) : null;

                    int border = isSel ? 0xFFFFD875 : (hovered ? 0xFFD4AF37 : 0xFF5A451E);
                    ProgressionUi.drawRecessedSlot(g, sx, sy, LARGE_SLOT_SIZE, border);
                    if (hovered) {
                        g.fill(sx + 1, sy + 1, sx + LARGE_SLOT_SIZE - 1, sy + LARGE_SLOT_SIZE - 1, 0x22FFD875);
                    }

                    if (view != null && view.texture() != null) {
                        g.blit(view.texture(), sx + LARGE_SLOT_PAD, sy + LARGE_SLOT_PAD, 16, 16, 0.0f, 0.0f, 16, 16, 16, 16);
                    } else {
                        g.drawCenteredString(mc.font, String.valueOf(i + 1), sx + LARGE_SLOT_SIZE / 2, sy + LARGE_SLOT_SIZE / 2 - 4, 0xFF6B5B3E);
                    }

                    if (hovered) {
                        List<Component> tip = view != null
                            ? List.of(
                                view.displayName().copy().withStyle(ChatFormatting.GOLD),
                                ProgressionLocalization.tr("tooltip.swampwanderer.slot_hint_filled", i + 1).withStyle(ChatFormatting.GRAY)
                            )
                            : List.of(
                                ProgressionLocalization.tr("tooltip.swampwanderer.slot_empty", i + 1).withStyle(ChatFormatting.GRAY)
                            );
                        g.renderComponentTooltip(mc.font, tip, mouseX, mouseY);
                    }
                }
            }
        } else if (craftingMode && screen instanceof InventoryScreen inv && mc.level != null && mc.player != null) {
            // Available 2x2 crafts below the stretched hotbar in Crafting mode
            int cp = craftPitch(inv.getXSize(), inv.getYSize());
            int ax = inv.getGuiLeft() + 12;
            int ay = inv.getGuiTop() + 48 + cp * 5 + 26;
            int availH = inv.getGuiTop() + inv.getYSize() - ay - 6;
            if (availH >= 24) {
                g.drawString(mc.font, ProgressionLocalization.tr("screen.swampwanderer.available_crafts"), ax, ay, 0xFFD4AF37);
                List<ItemStack> craftables = findAvailable2x2Crafts(mc.player);
                int iconSize = 18;
                int cols = Math.max(1, (inv.getXSize() - 24) / (iconSize + 2));
                int maxRows = Math.max(1, (availH - 12) / (iconSize + 2));
                int maxShow = Math.min(craftables.size(), cols * maxRows);
                for (int i = 0; i < maxShow; i++) {
                    int r = i / cols;
                    int c = i % cols;
                    int ix = ax + c * (iconSize + 2);
                    int iy = ay + 12 + r * (iconSize + 2);
                    ItemStack out = craftables.get(i);
                    boolean hovered = ProgressionUi.contains(ix, iy, iconSize, iconSize, mouseX, mouseY);
                    g.fill(ix, iy, ix + iconSize, iy + iconSize, hovered ? 0xFF2B2E3A : 0xFF14151C);
                    g.renderItem(out, ix + 1, iy + 1);
                    if (hovered) {
                        g.renderTooltip(mc.font, out, mouseX, mouseY);
                    }
                }
            }
        }
    }

    private static List<ItemStack> findAvailable2x2Crafts(Player player) {
        if (player == null || player.level() == null) {
            return List.of();
        }
        int invHash = 1;
        for (ItemStack st : player.getInventory().items) {
            if (!st.isEmpty()) {
                invHash = invHash * 31 + BuiltInRegistries.ITEM.getId(st.getItem()) * 17 + st.getCount();
            } else {
                invHash = invHash * 31;
            }
        }
        if (invHash == cachedCraftablesInvHash && Math.abs(player.tickCount - cachedCraftablesTick) < 10) {
            return cachedCraftables;
        }
        List<ItemStack> out = new ArrayList<>();
        List<ItemStack> invStacks = new ArrayList<>();
        for (ItemStack st : player.getInventory().items) {
            if (!st.isEmpty()) {
                invStacks.add(st.copy());
            }
        }
        for (RecipeHolder<CraftingRecipe> holder : player.level().getRecipeManager().getAllRecipesFor(RecipeType.CRAFTING)) {
            CraftingRecipe recipe = holder.value();
            if (!recipe.canCraftInDimensions(2, 2)) {
                continue;
            }
            List<Ingredient> ings = recipe.getIngredients();
            if (ings.isEmpty()) {
                continue;
            }
            if (canSatisfyIngredients(ings, invStacks)) {
                ItemStack result = recipe.getResultItem(player.level().registryAccess());
                if (!result.isEmpty()) {
                    out.add(result);
                    if (out.size() >= 24) {
                        break;
                    }
                }
            }
        }
        cachedCraftablesInvHash = invHash;
        cachedCraftablesTick = player.tickCount;
        cachedCraftables = List.copyOf(out);
        return cachedCraftables;
    }

    private static boolean canSatisfyIngredients(List<Ingredient> ings, List<ItemStack> invStacks) {
        int[] used = new int[invStacks.size()];
        for (Ingredient ing : ings) {
            if (ing.isEmpty()) {
                continue;
            }
            boolean found = false;
            for (int i = 0; i < invStacks.size(); i++) {
                ItemStack st = invStacks.get(i);
                if (st.getCount() - used[i] > 0 && ing.test(st)) {
                    used[i]++;
                    found = true;
                    break;
                }
            }
            if (!found) {
                return false;
            }
        }
        return true;
    }

    @SubscribeEvent
    public static void onScreenMousePressed(ScreenEvent.MouseButtonPressed.Pre event) {
        Screen screen = event.getScreen();
        if (!(screen instanceof InventoryScreen inv) || craftingMode) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        int left = inv.getGuiLeft();
        int top = inv.getGuiTop();
        int w = inv.getXSize();
        int h = inv.getYSize();
        double mx = event.getMouseX();
        double my = event.getMouseY();

        // 1) Curios slot click
        int ph = Math.max(92, h - 109);
        List<CurioSlotEntry> curios = collectCurioSlots(mc.player);
        int curioMaxRows = Math.max(5, Math.min(7, (ph + 2) / 20));
        int curioStart = curioScrollRow * 2;
        int curioShow = Math.min(curioMaxRows * 2, Math.max(0, curios.size() - curioStart));
        for (int i = 0; i < curioShow; i++) {
            int cx = left + 98 + (i % 2) * 20;
            int cy = top + 29 + (i / 2) * 20;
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

        // 2) Extra 27 Bag slot click
        int rw = w - rightFrameX();
        int bagH = h - 80;
        int cols = bagCols(rw);
        int pitch = bagPitch(rw, cols);
        int totalRows = bagTotalRows(cols);
        int visRows = bagVisibleRows(bagH, pitch);
        int bagX = left + bagGridX(w, cols, pitch);
        int bagY = top + bagGridY(bagH, visRows, pitch);
        for (int r = 0; r < visRows; r++) {
            int actualRow = r + bagScrollRow;
            if (actualRow >= totalRows) {
                break;
            }
            for (int c = 0; c < cols; c++) {
                int bagIdx = actualRow * cols + c;
                if (bagIdx < 27 || bagIdx >= TOTAL_BAG_SLOTS) {
                    continue;
                }
                int extraIdx = bagIdx - 27;
                int sx = bagX + c * pitch - LARGE_SLOT_PAD;
                int sy = bagY + r * pitch - LARGE_SLOT_PAD;
                if (ProgressionUi.contains(sx, sy, LARGE_SLOT_SIZE, LARGE_SLOT_SIZE, mx, my)) {
                    PacketDistributor.sendToServer(new ExtraBagClickPayload(extraIdx, event.getButton(), Screen.hasShiftDown()));
                    mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
                    event.setCanceled(true);
                    return;
                }
            }
        }

        // 3) Single-row Magic Slots click
        if (IronsSpellbooksCompat.isLoaded()) {
            int maxSlots = ProgressionClientState.getUnlockedSpellSlotCount();
            int magicCount = Math.max(1, maxSlots);
            int magicPitch = Math.min(26, Math.max(24, (rw - 24) / magicCount));
            int magicGridW = (magicCount - 1) * magicPitch + LARGE_SLOT_SIZE;
            int magicStartX = left + rightFrameX() + Math.max(6, (rw - magicGridW) / 2);
            int magicY = top + h - 64;
            for (int i = 0; i < maxSlots; i++) {
                int sx = magicStartX + i * magicPitch;
                int sy = magicY;
                if (ProgressionUi.contains(sx, sy, LARGE_SLOT_SIZE, LARGE_SLOT_SIZE, mx, my)) {
                    if (event.getButton() == 1) {
                        PacketDistributor.sendToServer(new EquipBuiltInSpellPayload(i, EquipBuiltInSpellPayload.EMPTY_ID));
                        mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
                        event.setCanceled(true);
                        return;
                    }
                    if (event.getButton() == 0) {
                        ProgressionClientState.setSelectedSpellSlotLocal(i);
                        mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
                        event.setCanceled(true);
                        return;
                    }
                }
            }
        }
    }

    @SubscribeEvent
    public static void onScreenMouseScrolled(ScreenEvent.MouseScrolled.Pre event) {
        if (!(event.getScreen() instanceof InventoryScreen inv) || craftingMode) {
            return;
        }
        int left = inv.getGuiLeft();
        int top = inv.getGuiTop();
        int w = inv.getXSize();
        int h = inv.getYSize();
        double mx = event.getMouseX();
        double my = event.getMouseY();
        int delta = event.getScrollDeltaY() > 0 ? -1 : 1;

        int rx = left + rightFrameX();
        int rw = w - rightFrameX();
        int bagH = h - 80;
        if (ProgressionUi.contains(rx, top, rw, bagH, mx, my)) {
            int cols = bagCols(rw);
            int pitch = bagPitch(rw, cols);
            int totalRows = bagTotalRows(cols);
            int visRows = bagVisibleRows(bagH, pitch);
            int maxScroll = Math.max(0, totalRows - visRows);
            int next = Math.max(0, Math.min(maxScroll, bagScrollRow + delta));
            if (next != bagScrollRow) {
                bagScrollRow = next;
                applyInventoryLayout(inv);
            }
            event.setCanceled(true);
            return;
        }

        int ph = Math.max(96, h - 102);
        if (ProgressionUi.contains(left + 96, top + 18, 46, ph + 6, mx, my)) {
            List<CurioSlotEntry> curios = collectCurioSlots(Minecraft.getInstance().player);
            int curioMaxRows = Math.max(5, Math.min(7, (ph + 2) / 20));
            int maxCurioRows = Math.max(0, (curios.size() + 1) / 2 - curioMaxRows);
            curioScrollRow = Math.max(0, Math.min(maxCurioRows, curioScrollRow + delta));
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onRenderHud(RenderGuiEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui || mc.screen != null || !IronsSpellbooksCompat.isLoaded()) {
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
        if (!anyEquipped) {
            return;
        }

        GuiGraphics g = event.getGuiGraphics();
        int screenW = mc.getWindow().getGuiScaledWidth();
        int screenH = mc.getWindow().getGuiScaledHeight();
        int selected = ProgressionClientState.getSelectedSpellSlot();
        ResourceLocation spellId = ProgressionClientState.getEquippedSpellInSlot(selected);
        MagicSpellView view = spellId != null ? getSpellsById().get(spellId) : null;

        int boxSize = 36;
        int sx = 10;
        int sy = screenH - boxSize - 10;
        int border = 0xFFD4AF37;
        ProgressionUi.drawRecessedSlot(g, sx, sy, boxSize, border);

        if (view != null && view.texture() != null) {
            g.blit(view.texture(), sx + 5, sy + 5, 26, 26, 0.0f, 0.0f, 16, 16, 16, 16);
            float cdPct = IronsSpellbooksCompat.getClientCooldownPercent(spellId);
            if (cdPct > 0.001f) {
                drawClockwiseCooldownSweep(g, sx + 2, sy + 2, boxSize - 4, 1.0f - Math.min(1.0f, cdPct));
            }
        } else {
            g.drawCenteredString(mc.font, String.valueOf(selected + 1), sx + boxSize / 2, sy + boxSize / 2 - 4, 0xFF7D6129);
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
            BufferBuilder fillBuf = tesselator.begin(VertexFormat.Mode.TRIANGLE_FAN, DefaultVertexFormat.POSITION_COLOR);
            fillBuf.addVertex(pose, cx, cy, 10.0f).setColor(0xD4, 0xAF, 0x37, 0x48);
            for (int i = 0; i <= filledSteps; i++) {
                double ang = -Math.PI / 2.0 + (2.0 * Math.PI * i) / steps;
                fillBuf.addVertex(pose, cx + (float) Math.cos(ang) * radius, cy + (float) Math.sin(ang) * radius, 10.0f)
                    .setColor(0xD4, 0xAF, 0x37, 0x48);
            }
            BufferUploader.drawWithShader(fillBuf.buildOrThrow());
        }
        if (filledSteps < steps) {
            BufferBuilder darkBuf = tesselator.begin(VertexFormat.Mode.TRIANGLE_FAN, DefaultVertexFormat.POSITION_COLOR);
            darkBuf.addVertex(pose, cx, cy, 10.0f).setColor(0x06, 0x06, 0x0C, 0xAA);
            for (int i = filledSteps; i <= steps; i++) {
                double ang = -Math.PI / 2.0 + (2.0 * Math.PI * i) / steps;
                darkBuf.addVertex(pose, cx + (float) Math.cos(ang) * radius, cy + (float) Math.sin(ang) * radius, 10.0f)
                    .setColor(0x06, 0x06, 0x0C, 0xAA);
            }
            BufferUploader.drawWithShader(darkBuf.buildOrThrow());
        }

        RenderSystem.enableDepthTest();
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
        g.disableScissor();
    }
}
