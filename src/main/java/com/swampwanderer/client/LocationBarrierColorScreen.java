package com.swampwanderer.client;

import com.swampwanderer.progression.ProgressionNetwork.SetLocationBarrierColorPayload;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Crisp black-and-gold color picker popup (no blur/bloom) for Location Barrier blocks.
 */
public class LocationBarrierColorScreen extends Screen {
    private static final int PANEL_W = 264;
    private static final int PANEL_H = 226;
    private static final int[] PRESETS = {
        0xCD34FF, 0xE040FB, 0x8E24AA, 0xFF3E7F, 0xE52B2B, 0xFF7D1A, 0xF5C42E, 0x7AE52A,
        0x1ED16A, 0x1CD4C0, 0x2DB6FF, 0x355CFF, 0x7B4DFF, 0xEABFFF, 0xFFFFFF, 0x4A166B
    };

    private final BlockPos blockPos;
    private int red;
    private int green;
    private int blue;
    private boolean applyConnected = true;
    private int draggingSlider = -1;
    private EditBox hexBox;
    private boolean updatingHex = false;

    public LocationBarrierColorScreen(BlockPos blockPos, int initialRgb) {
        super(Component.literal("Налаштування бар'єру локацій"));
        this.blockPos = blockPos;
        setRgb(initialRgb);
    }

    private void setRgb(int rgb) {
        this.red = (rgb >> 16) & 0xFF;
        this.green = (rgb >> 8) & 0xFF;
        this.blue = rgb & 0xFF;
        if (this.hexBox != null && !this.updatingHex) {
            this.updatingHex = true;
            this.hexBox.setValue(String.format("#%06X", getRgb()));
            this.updatingHex = false;
        }
    }

    private int getRgb() {
        return ((this.red & 0xFF) << 16) | ((this.green & 0xFF) << 8) | (this.blue & 0xFF);
    }

    @Override
    protected void init() {
        int left = (this.width - PANEL_W) / 2;
        int top = (this.height - PANEL_H) / 2;

        this.hexBox = new EditBox(this.font, left + 168, top + 28, 80, 18, Component.literal("HEX"));
        this.hexBox.setMaxLength(7);
        this.hexBox.setValue(String.format("#%06X", getRgb()));
        this.hexBox.setResponder(text -> {
            if (this.updatingHex) {
                return;
            }
            String clean = text.startsWith("#") ? text.substring(1) : text;
            if (clean.length() == 6) {
                try {
                    int parsed = Integer.parseInt(clean, 16) & 0xFFFFFF;
                    this.updatingHex = true;
                    setRgb(parsed);
                    this.updatingHex = false;
                } catch (NumberFormatException ignored) {
                }
            }
        });
        addRenderableWidget(this.hexBox);

        addRenderableWidget(createFlatButton(
            left + 16, top + 168, 232, 20,
            connectedLabel(),
            btn -> {
                this.applyConnected = !this.applyConnected;
                btn.setMessage(connectedLabel());
            }
        ));

        addRenderableWidget(createFlatButton(
            left + 16, top + 194, 112, 20,
            Component.literal("Застосувати"),
            btn -> {
                PacketDistributor.sendToServer(new SetLocationBarrierColorPayload(this.blockPos, getRgb(), this.applyConnected));
                onClose();
            }
        ));

        addRenderableWidget(createFlatButton(
            left + 136, top + 194, 112, 20,
            Component.literal("Скасувати"),
            btn -> onClose()
        ));
    }

    private Button createFlatButton(int x, int y, int w, int h, Component text, Button.OnPress onPress) {
        return new Button(x, y, w, h, text, onPress, supplier -> supplier.get().copy()) {
            @Override
            protected void renderWidget(GuiGraphics gfx, int mouseX, int mouseY, float partialTick) {
                int bg = this.isHoveredOrFocused() ? 0xFF282433 : 0xFF1B1922;
                int border = this.isHoveredOrFocused() ? 0xFFA68842 : 0xFF6B582D;
                gfx.fill(getX(), getY(), getX() + getWidth(), getY() + getHeight(), bg);
                gfx.renderOutline(getX(), getY(), getWidth(), getHeight(), border);
                gfx.drawCenteredString(
                    LocationBarrierColorScreen.this.font,
                    getMessage(),
                    getX() + getWidth() / 2,
                    getY() + (getHeight() - 8) / 2,
                    0xFFDAD2BE
                );
            }
        };
    }

    private Component connectedLabel() {
        return Component.literal("До всіх з'єднаних: " + (this.applyConnected ? "ТАК" : "НІ"));
    }

    @Override
    public void renderBackground(GuiGraphics gfx, int mouseX, int mouseY, float partialTick) {
        // Plain dark backdrop without vanilla blur/bloom
        gfx.fill(0, 0, this.width, this.height, 0x9007070B);
    }

    @Override
    public void render(GuiGraphics gfx, int mouseX, int mouseY, float partialTick) {
        renderBackground(gfx, mouseX, mouseY, partialTick);
        int left = (this.width - PANEL_W) / 2;
        int top = (this.height - PANEL_H) / 2;

        // Crisp black & gold panel (muted tones to avoid shader bloom)
        gfx.fill(left, top, left + PANEL_W, top + PANEL_H, 0xF5121118);
        gfx.renderOutline(left, top, PANEL_W, PANEL_H, 0xFF967936);
        gfx.renderOutline(left + 2, top + 2, PANEL_W - 4, PANEL_H - 4, 0x44967936);

        gfx.drawString(
            this.font,
            this.title,
            left + (PANEL_W - this.font.width(this.title)) / 2,
            top + 10,
            0xFFD4BA72,
            false
        );

        // Preview swatch
        int previewColor = 0xFF000000 | getRgb();
        gfx.fill(left + 16, top + 28, left + 124, top + 46, previewColor);
        gfx.renderOutline(left + 16, top + 28, 108, 18, 0xFF8C7133);
        gfx.drawString(this.font, "HEX:", left + 134, top + 33, 0xFFB8A988, false);

        // 16 color presets (2 rows x 8 cols)
        int presetStartX = left + 16;
        int presetStartY = top + 54;
        int cell = 24;
        int gap = 5;
        for (int i = 0; i < PRESETS.length; i++) {
            int col = i % 8;
            int row = i / 8;
            int px = presetStartX + col * (cell + gap);
            int py = presetStartY + row * (cell + gap);
            int swatch = 0xFF000000 | PRESETS[i];
            gfx.fill(px, py, px + cell, py + cell, swatch);
            boolean selected = (PRESETS[i] & 0xFFFFFF) == getRgb();
            gfx.renderOutline(px, py, cell, cell, selected ? 0xFFD9CBA4 : 0xFF4F4226);
        }

        // RGB sliders
        renderSlider(gfx, left + 16, top + 114, 232, "R", this.red, 0xFFC24040);
        renderSlider(gfx, left + 16, top + 132, 232, "G", this.green, 0xFF3CB85C);
        renderSlider(gfx, left + 16, top + 150, 232, "B", this.blue, 0xFF4278D6);

        super.render(gfx, mouseX, mouseY, partialTick);
    }

    private void renderSlider(GuiGraphics gfx, int x, int y, int width, String label, int value, int barColor) {
        gfx.drawString(this.font, label, x, y + 3, 0xFFC8BC9E, false);
        int trackX = x + 16;
        int trackW = width - 48;
        gfx.fill(trackX, y + 3, trackX + trackW, y + 11, 0xFF1D1B26);
        gfx.renderOutline(trackX, y + 3, trackW, 8, 0xFF5C4E2C);
        int fillW = Math.round((value / 255.0f) * trackW);
        gfx.fill(trackX, y + 3, trackX + fillW, y + 11, barColor);
        int knobX = trackX + Mth.clamp(fillW - 2, 0, trackW - 4);
        gfx.fill(knobX, y + 1, knobX + 4, y + 13, 0xFFC4A762);
        gfx.drawString(this.font, String.valueOf(value), trackX + trackW + 6, y + 3, 0xFFB8A988, false);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            int left = (this.width - PANEL_W) / 2;
            int top = (this.height - PANEL_H) / 2;

            int presetStartX = left + 16;
            int presetStartY = top + 54;
            int cell = 24;
            int gap = 5;
            for (int i = 0; i < PRESETS.length; i++) {
                int col = i % 8;
                int row = i / 8;
                int px = presetStartX + col * (cell + gap);
                int py = presetStartY + row * (cell + gap);
                if (mouseX >= px && mouseX <= px + cell && mouseY >= py && mouseY <= py + cell) {
                    setRgb(PRESETS[i]);
                    return true;
                }
            }

            int sliderTrackX = left + 32;
            int sliderTrackW = 232 - 48;
            int[] sliderYs = {top + 114, top + 132, top + 150};
            for (int s = 0; s < 3; s++) {
                if (mouseX >= sliderTrackX && mouseX <= sliderTrackX + sliderTrackW
                    && mouseY >= sliderYs[s] && mouseY <= sliderYs[s] + 14) {
                    this.draggingSlider = s;
                    updateSliderFromMouse(s, mouseX, sliderTrackX, sliderTrackW);
                    return true;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (button == 0 && this.draggingSlider >= 0) {
            int left = (this.width - PANEL_W) / 2;
            updateSliderFromMouse(this.draggingSlider, mouseX, left + 32, 232 - 48);
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button == 0) {
            this.draggingSlider = -1;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    private void updateSliderFromMouse(int slider, double mouseX, int trackX, int trackW) {
        float frac = Mth.clamp((float) ((mouseX - trackX) / trackW), 0.0f, 1.0f);
        int val = Math.round(frac * 255.0f);
        if (slider == 0) {
            this.red = val;
        } else if (slider == 1) {
            this.green = val;
        } else {
            this.blue = val;
        }
        setRgb(getRgb());
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
