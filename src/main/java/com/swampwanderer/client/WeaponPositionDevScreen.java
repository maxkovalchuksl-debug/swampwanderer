package com.swampwanderer.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.swampwanderer.SwampWandererMod;
import com.swampwanderer.item.WeaponTransformConfig;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Dedicated Dev Menu (F7) for tweaking weapon Position (X/Y/Z), Rotation (RX/RY/RZ),
 * and Scale separately for Right and Left hands, styled identically to the Inventory UI.
 */
public class WeaponPositionDevScreen extends Screen {
    private record WeaponEntry(String id, String label, ItemStack stack) {}

    @FunctionalInterface
    private interface FloatSetter {
        void set(float value);
    }

    @FunctionalInterface
    private interface FloatGetter {
        float get();
    }

    private record SliderRow(
        String label,
        int rowX, int rowY, int rowW, int boxH,
        int slotX, int slotY, int slotW, int slotH,
        int trackX, int trackY, int trackW, int trackH,
        float min, float max,
        EditBox box,
        FloatGetter getter,
        FloatSetter setter
    ) {}

    private static final int PAD = 10;
    private static final int LEFT_W = 136;
    private static final int RIGHT_W = 216;
    private static final int TOP_BAR_H = 26;
    private static final int TOP_Y = 30;

    private final List<WeaponEntry> weapons = new ArrayList<>();
    private final List<SliderRow> sliders = new ArrayList<>();
    private int selectedWeaponIdx = 0;
    private boolean editRightHand = true;

    private EditBox posXBox, posYBox, posZBox;
    private EditBox rotXBox, rotYBox, rotZBox;
    private EditBox scaleBox;
    private boolean syncingBoxes = false;

    private float previewYaw = 25.0f;
    private float itemSpin = 0.0f;
    private boolean draggingPreview = false;
    private int activeSliderIdx = -1;
    private int twinNoteY = 0;

    public WeaponPositionDevScreen() {
        super(Component.literal("Позиція зброї (Dev)"));
        weapons.add(new WeaponEntry("lich_black_katana", "Катана Ліча", new ItemStack(SwampWandererMod.LICH_BLACK_KATANA.get())));
        weapons.add(new WeaponEntry("lich_walker_revolver", "Револьвер Ліча", new ItemStack(SwampWandererMod.LICH_WALKER_REVOLVER.get())));
        weapons.add(new WeaponEntry("twin_bog_iron_fangs", "Болотні Ікла", new ItemStack(SwampWandererMod.TWIN_BOG_IRON_FANGS.get())));
        weapons.add(new WeaponEntry("chimera_yamato", "Ямато Хімери", new ItemStack(SwampWandererMod.CHIMERA_YAMATO.get())));
        weapons.add(new WeaponEntry("bloodsand_bastion", "Бастіон Пісків", new ItemStack(SwampWandererMod.BLOODSAND_BASTION.get())));
        weapons.add(new WeaponEntry("hive_crook", "Посох Вулика", new ItemStack(SwampWandererMod.HIVE_CROOK.get())));
        weapons.add(new WeaponEntry("shadow_tanto", "Тіньове Танто", new ItemStack(SwampWandererMod.SHADOW_TANTO.get())));
        weapons.add(new WeaponEntry("gladiator_hatchets", "Топірики Гладіатора", new ItemStack(SwampWandererMod.GLADIATOR_HATCHETS.get())));
        weapons.add(new WeaponEntry("goblin_slayer_partisan", "Партизан і Щит", new ItemStack(SwampWandererMod.GOBLIN_SLAYER_PARTISAN.get())));
    }

    private boolean isTwinFangsSelected() {
        String id = weapons.get(selectedWeaponIdx).id();
        return "twin_bog_iron_fangs".equals(id) || "shadow_tanto".equals(id) || "gladiator_hatchets".equals(id) || "goblin_slayer_partisan".equals(id);
    }

    @Override
    protected void init() {
        this.clearWidgets();
        this.sliders.clear();

        int leftX = PAD;
        int rightX = this.width - RIGHT_W - PAD;
        int panelBottom = this.height - 8;
        int bottomBtnY = panelBottom - 24;

        // Top tab bar matching Inventory UI
        int tabX = PAD;
        int tabH = 20;
        addRenderableWidget(ThemedDevButton.createTab(tabX, 4, 96, tabH, "Конфіг моду", b -> {
            if (minecraft != null) minecraft.setScreen(new SwampDevConfigScreen());
        }, false));
        tabX += 100;
        addRenderableWidget(ThemedDevButton.createTab(tabX, 4, 108, tabH, "Позиції зброї", b -> {}, true));
        tabX += 112;
        addRenderableWidget(ThemedDevButton.createTab(tabX, 4, 72, tabH, "Закрити", b -> this.onClose(), false));

        // Left: Weapon list
        int wy = TOP_Y + 23;
        for (int i = 0; i < weapons.size(); i++) {
            final int idx = i;
            boolean sel = (i == selectedWeaponIdx);
            addRenderableWidget(ThemedDevButton.create(leftX + 5, wy, LEFT_W - 10, 18, (sel ? "▸ " : "") + weapons.get(i).label(), b -> {
                selectedWeaponIdx = idx;
                rebuildWidgets();
            }, sel));
            wy += 21;
        }

        // Left: Hand selector
        wy += 8;
        addRenderableWidget(ThemedDevButton.create(leftX + 5, wy, LEFT_W - 10, 18, (editRightHand ? "▸ " : "") + "Права рука", b -> {
            editRightHand = true;
            rebuildWidgets();
        }, editRightHand));
        addRenderableWidget(ThemedDevButton.create(leftX + 5, wy + 21, LEFT_W - 10, 18, (!editRightHand ? "▸ " : "") + "Ліва рука", b -> {
            editRightHand = false;
            rebuildWidgets();
        }, !editRightHand));
        twinNoteY = wy + 44;

        // Right: Transform numeric EditBoxes + -/+ + draggable slider underneath each row
        // Dynamically compute row height so all 7 rows ALWAYS fit cleanly above Save / Reset on any GUI scale.
        int fy = TOP_Y + 24;
        int availFieldsH = (bottomBtnY - 6) - fy;
        int groupGap = availFieldsH >= 196 ? 4 : 1;
        int stepH = Mth.clamp((availFieldsH - groupGap * 2) / 7, 18, 28);
        int boxH = Mth.clamp(stepH - 8, 12, 15);
        int trackH = 4;

        posXBox = addFieldRow("Pos X",     rightX + 6, fy, RIGHT_W - 12, boxH, trackH, -1.5f,   1.5f,   0.02f, () -> currentTransform().posX, v -> { currentTransform().posX = v; syncTwinOther(); }); fy += stepH;
        posYBox = addFieldRow("Pos Y",     rightX + 6, fy, RIGHT_W - 12, boxH, trackH, -1.5f,   1.5f,   0.02f, () -> currentTransform().posY, v -> { currentTransform().posY = v; syncTwinOther(); }); fy += stepH;
        posZBox = addFieldRow("Pos Z",     rightX + 6, fy, RIGHT_W - 12, boxH, trackH, -1.5f,   1.5f,   0.02f, () -> currentTransform().posZ, v -> { currentTransform().posZ = v; syncTwinOther(); }); fy += stepH + groupGap;
        rotXBox = addFieldRow("Rot X (°)", rightX + 6, fy, RIGHT_W - 12, boxH, trackH, -180.0f, 180.0f, 2.0f,  () -> currentTransform().rotX, v -> { currentTransform().rotX = v; syncTwinOther(); }); fy += stepH;
        rotYBox = addFieldRow("Rot Y (°)", rightX + 6, fy, RIGHT_W - 12, boxH, trackH, -180.0f, 180.0f, 2.0f,  () -> currentTransform().rotY, v -> { currentTransform().rotY = v; syncTwinOther(); }); fy += stepH;
        rotZBox = addFieldRow("Rot Z (°)", rightX + 6, fy, RIGHT_W - 12, boxH, trackH, -180.0f, 180.0f, 2.0f,  () -> currentTransform().rotZ, v -> { currentTransform().rotZ = v; syncTwinOther(); }); fy += stepH + groupGap;
        scaleBox = addFieldRow("Scale",    rightX + 6, fy, RIGHT_W - 12, boxH, trackH,  0.1f,   3.0f,   0.05f, () -> currentTransform().scale, v -> { currentTransform().scale = Math.max(0.05f, v); syncTwinOther(); });

        // Bottom actions inside right panel
        int btnW = (RIGHT_W - 16) / 2;
        addRenderableWidget(ThemedDevButton.create(rightX + 6, bottomBtnY, btnW, 19, "Зберегти", b -> {
            WeaponTransformConfig.save();
            if (minecraft != null && minecraft.player != null) {
                minecraft.player.displayClientMessage(Component.literal("§aПозиції зброї збережено!"), true);
            }
        }, false));
        addRenderableWidget(ThemedDevButton.create(rightX + 10 + btnW, bottomBtnY, btnW, 19, "Скинути", b -> {
            WeaponTransformConfig.resetDefaults();
            syncBoxesFromConfig();
        }, false));

        // Left bottom close button
        addRenderableWidget(ThemedDevButton.create(leftX + 5, bottomBtnY, LEFT_W - 10, 19, "Закрити", b -> this.onClose(), false));

        syncBoxesFromConfig();
    }

    /**
     * When editing Twin Bog-Iron Fangs, mirror every transform parameter onto the opposite hand
     * so scale, position, and rotation always affect both blades together.
     */
    private void syncTwinOther() {
        if (!isTwinFangsSelected()) {
            return;
        }
        WeaponTransformConfig.WeaponPairTransform pair = WeaponTransformConfig.get().getWeapon(weapons.get(selectedWeaponIdx).id());
        WeaponTransformConfig.HandTransform src = editRightHand ? pair.rightHand : pair.leftHand;
        WeaponTransformConfig.HandTransform dst = editRightHand ? pair.leftHand : pair.rightHand;
        dst.posX = -src.posX;
        dst.posY = src.posY;
        dst.posZ = src.posZ;
        dst.rotX = src.rotX;
        dst.rotY = -src.rotY;
        dst.rotZ = -src.rotZ;
        dst.scale = src.scale;
    }

    private EditBox addFieldRow(String label, int x, int y, int totalW, int slotH, int trackH, float min, float max, float step, FloatGetter getter, FloatSetter setter) {
        int labelW = 60;
        int btnW = 16;
        int gap = 2;
        int slotX = x + labelW;
        int slotW = totalW - labelW - (btnW * 2 + gap * 2);

        EditBox box = new EditBox(this.font, slotX + 4, y + Math.max(1, (slotH - 8) / 2), slotW - 8, Math.max(9, slotH - 2), Component.literal(label));
        box.setBordered(false);
        box.setMaxLength(12);
        box.setTextColor(0xFFFFEA8A);
        box.setTextColorUneditable(0xFF9E9886);
        box.setResponder(txt -> {
            if (syncingBoxes) return;
            try {
                float v = Float.parseFloat(txt.replace(',', '.'));
                if (Float.isFinite(v)) setter.set(v);
            } catch (NumberFormatException ignored) {}
        });
        addRenderableWidget(box);

        int btnX = slotX + slotW + gap;
        addRenderableWidget(ThemedDevButton.create(btnX, y, btnW, slotH, "-", b -> {
            setter.set(parseOrZero(box.getValue()) - step);
            syncBoxesFromConfig();
        }, false));
        addRenderableWidget(ThemedDevButton.create(btnX + btnW + gap, y, btnW, slotH, "+", b -> {
            setter.set(parseOrZero(box.getValue()) + step);
            syncBoxesFromConfig();
        }, false));

        int trackY = y + slotH + 2;
        sliders.add(new SliderRow(label, x, y, totalW, slotH, slotX, y, slotW, slotH, x, trackY, totalW, trackH, min, max, box, getter, setter));
        return box;
    }

    private static float parseOrZero(String s) {
        try {
            return Float.parseFloat(s.replace(',', '.'));
        } catch (NumberFormatException e) {
            return 0.0f;
        }
    }

    private WeaponTransformConfig.HandTransform currentTransform() {
        WeaponEntry entry = weapons.get(selectedWeaponIdx);
        WeaponTransformConfig.WeaponPairTransform pair = WeaponTransformConfig.get().getWeapon(entry.id());
        return editRightHand ? pair.rightHand : pair.leftHand;
    }

    private void syncBoxesFromConfig() {
        syncingBoxes = true;
        WeaponTransformConfig.HandTransform t = currentTransform();
        posXBox.setValue(fmt(t.posX));
        posYBox.setValue(fmt(t.posY));
        posZBox.setValue(fmt(t.posZ));
        rotXBox.setValue(fmt(t.rotX));
        rotYBox.setValue(fmt(t.rotY));
        rotZBox.setValue(fmt(t.rotZ));
        scaleBox.setValue(fmt(t.scale));
        syncingBoxes = false;
    }

    private static String fmt(float v) {
        return String.format(Locale.ROOT, "%.3f", v);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        int panel = InventoryThemeConfig.getPanelRgb();
        int r = Math.max(0, ((panel >> 16) & 0xFF) - 8);
        int gr = Math.max(0, ((panel >> 8) & 0xFF) - 8);
        int b = Math.max(0, (panel & 0xFF) - 8);
        g.fill(0, 0, this.width, this.height, 0xF0000000 | (r << 16) | (gr << 8) | b);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(g, mouseX, mouseY, partialTick);
        itemSpin += partialTick * 1.1f;

        int border = InventoryThemeConfig.border();
        int accent = InventoryThemeConfig.accent();

        int leftX = PAD;
        int centerX = PAD + LEFT_W + 8;
        int centerW = this.width - LEFT_W - RIGHT_W - PAD * 2 - 16;
        int rightX = this.width - RIGHT_W - PAD;
        int panelH = this.height - TOP_Y - 8;

        // Top bar backdrop
        g.fill(0, 0, this.width, TOP_BAR_H, InventoryThemeConfig.panelBottom());
        g.hLine(0, this.width, TOP_BAR_H, border);
        g.drawString(this.font, "Позиції зброї в руках", this.width - this.font.width("Позиції зброї в руках") - PAD, 9, InventoryThemeConfig.textDim(), false);

        // Left panel
        ThemedDevButton.drawPanel(g, this.font, leftX, TOP_Y, LEFT_W, panelH, "Зброя / Рука");
        if (isTwinFangsSelected()) {
            g.drawString(this.font, "Синхронно обидва", leftX + 7, twinNoteY, 0xFFE6DFCC, true);
            g.drawString(this.font, "клинки (дзерк.)", leftX + 7, twinNoteY + 10, 0xFFB8B09C, true);
        }

        // Right panel
        ThemedDevButton.drawPanel(g, this.font, rightX, TOP_Y, RIGHT_W, panelH, "Трансформація");

        // Field labels, custom dark bronze-bordered EditBox slots & themed sliders
        for (int i = 0; i < sliders.size(); i++) {
            SliderRow sr = sliders.get(i);
            int labelY = sr.slotY() + Math.max(1, (sr.slotH() - 8) / 2);
            g.drawString(this.font, sr.label(), sr.rowX(), labelY, 0xFFF2EBD8, true);

            // Recessed dark slot box behind borderless EditBox
            int slotBg = InventoryThemeConfig.slotBg();
            int slotOutline = sr.box().isFocused() ? accent : InventoryThemeConfig.slotBorder();
            g.fill(sr.slotX(), sr.slotY(), sr.slotX() + sr.slotW(), sr.slotY() + sr.slotH(), slotBg);
            g.renderOutline(sr.slotX(), sr.slotY(), sr.slotW(), sr.slotH(), slotOutline);

            // Track
            int tx = sr.trackX();
            int ty = sr.trackY();
            int tw = sr.trackW();
            int th = sr.trackH();
            g.fill(tx, ty, tx + tw, ty + th, 0xFF0A0A0F);
            g.renderOutline(tx, ty, tw, th, InventoryThemeConfig.slotBorder());

            float t = Mth.clamp((sr.getter().get() - sr.min()) / Math.max(0.0001f, sr.max() - sr.min()), 0.0f, 1.0f);
            int fillW = Math.round(t * Math.max(0, tw - 2));
            g.fill(tx + 1, ty + 1, tx + 1 + fillW, ty + th - 1, 0xCC000000 | (accent & 0x00FFFFFF));

            // Knob
            int kx = tx + Mth.clamp(Math.round(t * Math.max(0, tw - 5)), 0, Math.max(0, tw - 5));
            int knobCol = (activeSliderIdx == i) ? 0xFFFFFFFF : accent;
            g.fill(kx, ty - 1, kx + 5, ty + th + 1, knobCol);
        }

        // Two center 3D previews
        int boxH1 = Math.max(76, panelH / 2 - 4);
        int boxH2 = Math.max(88, panelH - boxH1 - 8);
        int boxY2 = TOP_Y + boxH1 + 8;

        // Box 1: Standalone 3D Weapon (scissored cleanly below divider)
        ThemedDevButton.drawPanel(g, this.font, centerX, TOP_Y, centerW, boxH1, "3D-модель окремо");
        g.fill(centerX + 4, TOP_Y + 21, centerX + centerW - 4, TOP_Y + boxH1 - 4, InventoryThemeConfig.slotBg());
        g.renderOutline(centerX + 4, TOP_Y + 21, centerW - 8, boxH1 - 25, InventoryThemeConfig.slotBorder());
        g.enableScissor(centerX + 5, TOP_Y + 22, centerX + centerW - 5, TOP_Y + boxH1 - 5);
        renderStandaloneWeapon(g, centerX + centerW / 2.0f, TOP_Y + 21 + (boxH1 - 25) * 0.56f, Math.min(centerW, boxH1 - 22) * 0.34f);
        g.disableScissor();

        // Box 2: 3D Player holding the SELECTED weapon (NOT hotbar!)
        ThemedDevButton.drawPanel(g, this.font, centerX, boxY2, centerW, boxH2, "Гравець");
        g.fill(centerX + 4, boxY2 + 21, centerX + centerW - 4, boxY2 + boxH2 - 4, InventoryThemeConfig.slotBg());
        g.renderOutline(centerX + 4, boxY2 + 21, centerW - 8, boxH2 - 25, InventoryThemeConfig.slotBorder());
        renderPlayerWithSelectedWeapon(g, centerX + centerW / 2.0f, boxY2 + boxH2 - 12.0f, Math.max(26, (int) ((boxH2 - 24) * 0.42f)));

        super.render(g, mouseX, mouseY, partialTick);
    }

    private void renderStandaloneWeapon(GuiGraphics g, float cx, float cy, float size) {
        if (minecraft == null) return;
        WeaponEntry entry = weapons.get(selectedWeaponIdx);
        ItemStack stack = ("goblin_slayer_partisan".equals(entry.id()) && !editRightHand)
            ? new ItemStack(SwampWandererMod.GOBLIN_SLAYER_SHIELD.get())
            : entry.stack();
        WeaponTransformConfig.HandTransform t = currentTransform();
        PoseStack ps = g.pose();
        ps.pushPose();
        ps.translate(cx, cy, 150.0f);
        ps.scale(size, -size, size);
        ps.mulPose(Axis.YP.rotationDegrees(itemSpin));
        t.apply(ps);
        MultiBufferSource.BufferSource buf = minecraft.renderBuffers().bufferSource();
        RenderSystem.enableDepthTest();
        minecraft.getItemRenderer().renderStatic(
            stack,
            editRightHand ? ItemDisplayContext.THIRD_PERSON_RIGHT_HAND : ItemDisplayContext.THIRD_PERSON_LEFT_HAND,
            LightTexture.FULL_BRIGHT,
            OverlayTexture.NO_OVERLAY,
            ps,
            buf,
            minecraft.level,
            0
        );
        buf.endBatch();
        ps.popPose();
    }

    private void renderPlayerWithSelectedWeapon(GuiGraphics g, float cx, float cy, int scale) {
        if (minecraft == null || minecraft.player == null) return;
        var p = minecraft.player;
        ItemStack oldMain = p.getItemBySlot(EquipmentSlot.MAINHAND);
        ItemStack oldOff = p.getItemBySlot(EquipmentSlot.OFFHAND);
        try {
            String id = weapons.get(selectedWeaponIdx).id();
            if ("lich_black_katana".equals(id)) {
                p.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(SwampWandererMod.LICH_BLACK_KATANA.get()));
                p.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
            } else if ("lich_walker_revolver".equals(id)) {
                p.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
                p.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(SwampWandererMod.LICH_WALKER_REVOLVER.get()));
            } else if ("chimera_yamato".equals(id) || "bloodsand_bastion".equals(id) || "hive_crook".equals(id)) {
                ItemStack preview = weapons.get(selectedWeaponIdx).stack().copy();
                p.setItemSlot(EquipmentSlot.MAINHAND, editRightHand ? preview : ItemStack.EMPTY);
                p.setItemSlot(EquipmentSlot.OFFHAND, editRightHand ? ItemStack.EMPTY : preview);
            } else {
                p.setItemSlot(EquipmentSlot.MAINHAND, weapons.get(selectedWeaponIdx).stack().copy());
                p.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
            }
            InventoryScreen.renderEntityInInventory(
                g, cx, cy, scale,
                new Vector3f(0.0f, 0.0f, 0.0f),
                new Quaternionf().rotateZ((float) Math.PI).rotateY((float) Math.toRadians(previewYaw)),
                new Quaternionf(),
                p
            );
        } finally {
            p.setItemSlot(EquipmentSlot.MAINHAND, oldMain);
            p.setItemSlot(EquipmentSlot.OFFHAND, oldOff);
        }
    }

    private void applySliderAt(int idx, double mouseX) {
        SliderRow sr = sliders.get(idx);
        float t = (float) Mth.clamp((mouseX - sr.trackX()) / Math.max(1.0, sr.trackW()), 0.0, 1.0);
        float val = sr.min() + t * (sr.max() - sr.min());
        sr.setter().set(val);
        syncBoxesFromConfig();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            for (int i = 0; i < sliders.size(); i++) {
                SliderRow sr = sliders.get(i);
                if (mouseX >= sr.trackX() - 2 && mouseX <= sr.trackX() + sr.trackW() + 2 && mouseY >= sr.trackY() - 2 && mouseY <= sr.trackY() + sr.trackH() + 2) {
                    activeSliderIdx = i;
                    applySliderAt(i, mouseX);
                    return true;
                }
            }
        }
        if (super.mouseClicked(mouseX, mouseY, button)) return true;
        int centerX = PAD + LEFT_W + 8;
        int centerW = this.width - LEFT_W - RIGHT_W - PAD * 2 - 16;
        if (button == 0 && mouseX >= centerX && mouseX <= centerX + centerW) {
            draggingPreview = true;
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (activeSliderIdx >= 0) {
            applySliderAt(activeSliderIdx, mouseX);
            return true;
        }
        if (draggingPreview) {
            previewYaw += (float) dragX * 0.9f;
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        activeSliderIdx = -1;
        draggingPreview = false;
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
