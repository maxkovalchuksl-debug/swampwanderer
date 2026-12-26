package com.swampwanderer.client;

import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.util.Mth;

/**
 * Interactive Drag & Drop HUD Layout Editor (#38).
 * - LMB drag moves a widget
 * - Scroll wheel scales (0.6x..1.6x)
 * - RMB toggles widget enabled/disabled
 * Uses strictly InventoryThemeConfig colors and bundled Ukrainian translations.
 */
public class HudLayoutEditorScreen extends Screen {
    private record BoxDef(String id, String labelKey, int baseW, int baseH) {}

    private static final BoxDef[] BOXES = {
        new BoxDef(ClientHudConfig.W_PARTY, "hud.swampwanderer.editor.party", 118, 52),
        new BoxDef(ClientHudConfig.W_PROCS, "hud.swampwanderer.editor.procs", 92, 29),
        new BoxDef(ClientHudConfig.W_HINTS, "hud.swampwanderer.editor.hints", 82, 26),
        new BoxDef(ClientHudConfig.W_POSTURE, "hud.swampwanderer.editor.posture", 110, 12),
        new BoxDef(ClientHudConfig.W_DUMMY, "hud.swampwanderer.editor.dummy", 150, 120)
    };

    private final Screen parent;
    private final Map<String, int[]> lastRects = new LinkedHashMap<>();
    private String draggingId = null;
    private int dragOffX = 0;
    private int dragOffY = 0;

    public HudLayoutEditorScreen(Screen parent) {
        super(ProgressionLocalization.tr("screen.swampwanderer.hud_editor.title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int btnW = 88;
        int cy = this.height - 26;
        int cx = this.width / 2;
        this.addRenderableWidget(Button.builder(
            ProgressionLocalization.tr("screen.swampwanderer.hud_editor.reset"),
            b -> {
                ClientHudConfig.get().widgets = ClientHudConfig.defaultWidgets();
                ClientHudConfig.save();
            }
        ).bounds(cx - btnW - 4, cy, btnW, 20).build());
        this.addRenderableWidget(Button.builder(
            ProgressionLocalization.tr("screen.swampwanderer.hud_editor.done"),
            b -> {
                ClientHudConfig.save();
                if (this.minecraft != null) {
                    this.minecraft.setScreen(this.parent);
                }
            }
        ).bounds(cx + 4, cy, btnW, 20).build());
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fill(0, 0, this.width, this.height, InventoryThemeConfig.withAlpha(InventoryThemeConfig.panelAlt(), 0x80));
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(g, mouseX, mouseY, partialTick);
        g.drawCenteredString(this.font, ProgressionLocalization.tr("screen.swampwanderer.hud_editor.help"), this.width / 2, 8, InventoryThemeConfig.textBright());

        ClientHudConfig cfg = ClientHudConfig.get();
        String offLabel = ProgressionLocalization.tr("screen.swampwanderer.settings.off").getString();
        lastRects.clear();
        for (BoxDef box : BOXES) {
            ClientHudConfig.WidgetLayout wl = cfg.layout(box.id());
            int w = Math.round(box.baseW() * Mth.clamp(wl.scale, 0.6f, 1.6f));
            int h = Math.round(box.baseH() * Mth.clamp(wl.scale, 0.6f, 1.6f));
            int[] pos = cfg.resolvePos(box.id(), this.width, this.height, w, h);
            lastRects.put(box.id(), new int[]{pos[0], pos[1], w, h});

            boolean hov = mouseX >= pos[0] && mouseX <= pos[0] + w && mouseY >= pos[1] && mouseY <= pos[1] + h;
            int bg = wl.enabled
                ? InventoryThemeConfig.withAlpha(InventoryThemeConfig.panelTop(), hov ? 0xD8 : 0xB0)
                : InventoryThemeConfig.withAlpha(InventoryThemeConfig.statusNegativeBg(), 0x90);
            int br = box.id().equals(draggingId) || hov ? InventoryThemeConfig.accent()
                : (wl.enabled ? InventoryThemeConfig.border() : InventoryThemeConfig.statusNegative());

            g.fill(pos[0], pos[1], pos[0] + w, pos[1] + h, bg);
            g.fill(pos[0], pos[1], pos[0] + w, pos[1] + 1, br);
            g.fill(pos[0], pos[1] + h - 1, pos[0] + w, pos[1] + h, br);
            g.fill(pos[0], pos[1], pos[0] + 1, pos[1] + h, br);
            g.fill(pos[0] + w - 1, pos[1], pos[0] + w, pos[1] + h, br);

            String label = ProgressionLocalization.tr(box.labelKey()).getString();
            String scaleTxt = String.format(java.util.Locale.ROOT, "%.1fx", wl.scale);
            g.drawCenteredString(this.font, label, pos[0] + w / 2, pos[1] + Math.max(2, h / 2 - 8),
                wl.enabled ? InventoryThemeConfig.textBright() : InventoryThemeConfig.textDim());
            if (h >= 22) {
                g.drawCenteredString(this.font, scaleTxt + (wl.enabled ? "" : " (" + offLabel + ")"),
                    pos[0] + w / 2, pos[1] + Math.max(10, h / 2 + 2), InventoryThemeConfig.accent());
            }
        }
        for (var r : this.renderables) {
            r.render(g, mouseX, mouseY, partialTick);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (super.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }
        for (BoxDef box : BOXES) {
            int[] r = lastRects.get(box.id());
            if (r == null) continue;
            if (mouseX >= r[0] && mouseX <= r[0] + r[2] && mouseY >= r[1] && mouseY <= r[1] + r[3]) {
                if (button == 1) {
                    ClientHudConfig.WidgetLayout wl = ClientHudConfig.get().layout(box.id());
                    wl.enabled = !wl.enabled;
                    return true;
                }
                if (button == 0) {
                    draggingId = box.id();
                    dragOffX = (int) mouseX - r[0];
                    dragOffY = (int) mouseY - r[1];
                    return true;
                }
            }
        }
        return false;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (draggingId != null && button == 0) {
            int[] r = lastRects.get(draggingId);
            if (r != null) {
                ClientHudConfig.get().setFromScreenPos(draggingId, (int) mouseX - dragOffX, (int) mouseY - dragOffY, this.width, this.height, r[2], r[3]);
            }
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (draggingId != null && button == 0) {
            draggingId = null;
            ClientHudConfig.save();
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        for (BoxDef box : BOXES) {
            int[] r = lastRects.get(box.id());
            if (r == null) continue;
            if (mouseX >= r[0] && mouseX <= r[0] + r[2] && mouseY >= r[1] && mouseY <= r[1] + r[3]) {
                ClientHudConfig.WidgetLayout wl = ClientHudConfig.get().layout(box.id());
                wl.scale = Mth.clamp(wl.scale + (scrollY > 0 ? 0.1f : -0.1f), 0.6f, 1.6f);
                return true;
            }
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public void onClose() {
        ClientHudConfig.save();
        if (this.minecraft != null) {
            this.minecraft.setScreen(this.parent);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
