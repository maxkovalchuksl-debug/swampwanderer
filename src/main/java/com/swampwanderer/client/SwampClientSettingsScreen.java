package com.swampwanderer.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Unified Client Settings screen (#39) — opens via key O.
 * Toggles floating damage numbers, Party HUD mode, Proc bar, key hints, screen flash,
 * combat audio volume, and launches the Drag & Drop HUD Layout Editor (#38).
 * Uses strictly InventoryThemeConfig colors and bundled Ukrainian translations.
 */
public class SwampClientSettingsScreen extends Screen {
    private static final int PANEL_W = 246;
    private static final int PANEL_H = 222;

    public SwampClientSettingsScreen() {
        super(ProgressionLocalization.tr("screen.swampwanderer.settings.title"));
    }

    @Override
    protected void init() {
        rebuildButtons();
    }

    private void rebuildButtons() {
        this.clearWidgets();
        ClientHudConfig cfg = ClientHudConfig.get();
        int px = (this.width - PANEL_W) / 2;
        int py = (this.height - PANEL_H) / 2;
        int bx = px + 14;
        int bw = PANEL_W - 28;
        int y = py + 28;

        this.addRenderableWidget(toggleBtn(bx, y, bw, "screen.swampwanderer.settings.dmg_nums", cfg.showDamageNumbers, () -> {
            cfg.showDamageNumbers = !cfg.showDamageNumbers;
            rebuildButtons();
        }));
        y += 22;
        this.addRenderableWidget(toggleBtn(bx, y, bw, "screen.swampwanderer.settings.party_hud", cfg.showPartyHud, () -> {
            cfg.showPartyHud = !cfg.showPartyHud;
            rebuildButtons();
        }));
        y += 22;
        this.addRenderableWidget(toggleBtn(bx, y, bw, "screen.swampwanderer.settings.party_compact", cfg.partyHudCompact, () -> {
            cfg.partyHudCompact = !cfg.partyHudCompact;
            rebuildButtons();
        }));
        y += 22;
        this.addRenderableWidget(toggleBtn(bx, y, bw, "screen.swampwanderer.settings.proc_bar", cfg.showProcBar, () -> {
            cfg.showProcBar = !cfg.showProcBar;
            rebuildButtons();
        }));
        y += 22;
        this.addRenderableWidget(toggleBtn(bx, y, bw, "screen.swampwanderer.settings.key_hints", cfg.showKeyHints, () -> {
            cfg.showKeyHints = !cfg.showKeyHints;
            rebuildButtons();
        }));
        y += 22;
        this.addRenderableWidget(toggleBtn(bx, y, bw, "screen.swampwanderer.settings.screen_flash", cfg.screenFlashEnabled, () -> {
            cfg.screenFlashEnabled = !cfg.screenFlashEnabled;
            rebuildButtons();
        }));
        y += 22;
        this.addRenderableWidget(Button.builder(
            ProgressionLocalization.tr("screen.swampwanderer.settings.open_editor"),
            b -> {
                ClientHudConfig.save();
                if (this.minecraft != null) {
                    this.minecraft.setScreen(new HudLayoutEditorScreen(this));
                }
            }
        ).bounds(bx, y, bw, 20).build());
        y += 26;

        int half = (bw - 6) / 2;
        this.addRenderableWidget(Button.builder(
            ProgressionLocalization.tr("screen.swampwanderer.hud_editor.reset"),
            b -> {
                cfg.resetAll();
                rebuildButtons();
            }
        ).bounds(bx, y, half, 20).build());
        this.addRenderableWidget(Button.builder(
            ProgressionLocalization.tr("screen.swampwanderer.hud_editor.done"),
            b -> {
                ClientHudConfig.save();
                if (this.minecraft != null) {
                    this.minecraft.setScreen(null);
                }
            }
        ).bounds(bx + half + 6, y, half, 20).build());
    }

    private Button toggleBtn(int x, int y, int w, String key, boolean state, Runnable action) {
        Component stateTxt = ProgressionLocalization.tr(state ? "screen.swampwanderer.settings.on" : "screen.swampwanderer.settings.off");
        Component label = ProgressionLocalization.tr(key, stateTxt);
        return Button.builder(label, b -> action.run()).bounds(x, y, w, 20).build();
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        int px = (this.width - PANEL_W) / 2;
        int py = (this.height - PANEL_H) / 2;
        g.fill(0, 0, this.width, this.height, InventoryThemeConfig.withAlpha(InventoryThemeConfig.panelAlt(), 0x70));
        g.fillGradient(px, py, px + PANEL_W, py + PANEL_H, InventoryThemeConfig.panelTop(), InventoryThemeConfig.panelBottom());
        int br = InventoryThemeConfig.border();
        g.fill(px, py, px + PANEL_W, py + 1, br);
        g.fill(px, py + PANEL_H - 1, px + PANEL_W, py + PANEL_H, br);
        g.fill(px, py, px + 1, py + PANEL_H, br);
        g.fill(px + PANEL_W - 1, py, px + PANEL_W, py + PANEL_H, br);
        g.drawCenteredString(this.font, this.title, this.width / 2, py + 10, InventoryThemeConfig.accent());
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(g, mouseX, mouseY, partialTick);
        for (var r : this.renderables) {
            r.render(g, mouseX, mouseY, partialTick);
        }
    }

    @Override
    public void onClose() {
        ClientHudConfig.save();
        super.onClose();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
