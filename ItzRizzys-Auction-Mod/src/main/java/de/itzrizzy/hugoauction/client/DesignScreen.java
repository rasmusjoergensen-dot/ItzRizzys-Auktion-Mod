package de.itzrizzy.hugoauction.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.function.IntConsumer;

/** Design-Menü: Farbe + HUD-Größe/-Position + Vorschau */
public class DesignScreen extends Screen {
    final Screen parent;

    public DesignScreen(Screen parent) { super(Component.literal("Design")); this.parent = parent; }

    @Override
    protected void init() {
        int cx = width / 2, y = height / 2 - 112, bw = 38;
        for (int i = 0; i < Theme.NAMES.length; i++) {
            final int idx = i;
            addRenderableWidget(Button.builder(Component.literal(Theme.NAMES[i]), b -> { Theme.preset(idx); rebuildWidgets(); })
                .bounds(cx - 100 + i * (bw + 2), y, bw, 20).build());
        }
        addRenderableWidget(new ValueSlider(cx - 100, y + 26, 200, "Rot", Theme.r, 255, v -> Theme.r = v));
        addRenderableWidget(new ValueSlider(cx - 100, y + 50, 200, "Grün", Theme.g, 255, v -> Theme.g = v));
        addRenderableWidget(new ValueSlider(cx - 100, y + 74, 200, "Blau", Theme.b, 255, v -> Theme.b = v));
        addRenderableWidget(new ValueSlider(cx - 100, y + 102, 200, "Klein: links/rechts %", Settings.d.hudX, 100, v -> Settings.d.hudX = v));
        addRenderableWidget(new ValueSlider(cx - 100, y + 126, 200, "Klein: oben/unten %", Settings.d.hudY, 100, v -> Settings.d.hudY = v));
        addRenderableWidget(Button.builder(Component.literal("HUD-Größe: " + AuctionHud.MODES[Settings.d.hudMode]), b -> {
            Settings.d.hudMode = (Settings.d.hudMode + 1) % 3;
            b.setMessage(Component.literal("HUD-Größe: " + AuctionHud.MODES[Settings.d.hudMode]));
        }).bounds(cx - 100, y + 150, 200, 20).build());
        addRenderableWidget(Button.builder(Component.literal("HUD: " + (Settings.d.hudEnabled ? "AN" : "AUS")), b -> {
            Settings.d.hudEnabled = !Settings.d.hudEnabled;
            b.setMessage(Component.literal("HUD: " + (Settings.d.hudEnabled ? "AN" : "AUS")));
        }).bounds(cx - 100, y + 174, 98, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Vorschau (8s)"), b -> {
            Theme.save(); Settings.save();
            AuctionHud.demoUntil = System.currentTimeMillis() + 8000;
            minecraft.setScreen(null);
        }).bounds(cx + 2, y + 174, 98, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Speichern & Zurück"), b -> onClose())
            .bounds(cx - 100, y + 200, 200, 20).build());
    }

    @Override
    public void onClose() { Theme.save(); Settings.save(); minecraft.setScreen(parent); }

    @Override
    public void render(GuiGraphics g, int mx, int my, float delta) {
        Panel.draw(g, font, width, height, "Design", "Made by ItzRizzy_", 230, 264);
        super.render(g, mx, my, delta);
    }

    static class ValueSlider extends AbstractSliderButton {
        final String label; final int max; final IntConsumer cb;
        ValueSlider(int x, int y, int w, String label, int init, int max, IntConsumer cb) {
            super(x, y, w, 20, Component.empty(), init / (double) max);
            this.label = label; this.max = max; this.cb = cb;
            updateMessage();
        }
        @Override protected void updateMessage() { setMessage(Component.literal(String.valueOf(label) + ": " + Math.round(value * max))); }
        @Override protected void applyValue() { cb.accept((int) Math.round(value * max)); }
    }
}
