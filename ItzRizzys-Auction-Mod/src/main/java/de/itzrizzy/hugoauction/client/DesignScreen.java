package de.itzrizzy.hugoauction.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.function.IntConsumer;

/** Design-Menü: Farbe der Mod selbst einstellen (Presets + RGB-Regler) */
public class DesignScreen extends Screen {
    final Screen parent;

    public DesignScreen(Screen parent) { super(Component.literal("Design")); this.parent = parent; }

    @Override
    protected void init() {
        int cx = width / 2, y = height / 2 - 40;
        // Presets
        int bw = 38;
        for (int i = 0; i < Theme.NAMES.length; i++) {
            final int idx = i;
            addRenderableWidget(Button.builder(Component.literal(Theme.NAMES[i]), b -> { Theme.preset(idx); rebuildWidgets(); })
                .bounds(cx - 100 + i * (bw + 2), y, bw, 20).build());
        }
        // RGB
        addRenderableWidget(new ColorSlider(cx - 100, y + 26, 200, "Rot", Theme.r, v -> Theme.r = v));
        addRenderableWidget(new ColorSlider(cx - 100, y + 50, 200, "Grün", Theme.g, v -> Theme.g = v));
        addRenderableWidget(new ColorSlider(cx - 100, y + 74, 200, "Blau", Theme.b, v -> Theme.b = v));

        addRenderableWidget(Button.builder(Component.literal("Speichern & Zurück"), b -> onClose())
            .bounds(cx - 100, y + 104, 200, 20).build());
    }

    @Override
    public void onClose() { Theme.save(); minecraft.setScreen(parent); }

    @Override
    public void render(GuiGraphics g, int mx, int my, float delta) {
        Panel.draw(g, font, width, height, "Design", "Made by ItzRizzy_", 230, 170);
        super.render(g, mx, my, delta);
    }

    static class ColorSlider extends AbstractSliderButton {
        final String label; final IntConsumer cb;
        ColorSlider(int x, int y, int w, String label, int init, IntConsumer cb) {
            super(x, y, w, 20, Component.empty(), init / 255.0);
            this.label = label; this.cb = cb;
            updateMessage();
        }
        @Override protected void updateMessage() { setMessage(Component.literal(String.valueOf(label) + ": " + Math.round(value * 255))); }
        @Override protected void applyValue() { cb.accept((int) Math.round(value * 255)); }
    }
}
