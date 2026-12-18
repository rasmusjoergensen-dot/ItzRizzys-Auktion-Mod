package de.itzrizzy.hugoauction.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** Auktion erstellen: Item in der Hand, Mindestgebot + Dauer eintragen */
public class CreateScreen extends Screen {
    final Screen parent;
    EditBox minBid, duration;
    Component error = Component.empty();

    public CreateScreen(Screen parent) { super(Component.literal("Auktion erstellen")); this.parent = parent; }

    @Override
    protected void init() {
        int cx = width / 2, y = height / 2 - 20;
        minBid = new EditBox(font, cx - 100, y, 200, 20, Component.literal("Mindestgebot"));
        minBid.setHint(Component.literal("Mindestgebot (z.B. 5000)"));
        minBid.setFilter(s -> s.matches("\\d{0,12}"));
        duration = new EditBox(font, cx - 100, y + 26, 200, 20, Component.literal("Dauer"));
        duration.setHint(Component.literal("Dauer (z.B. 30s, 10m, 2h, 1d)"));
        duration.setMaxLength(8);
        addRenderableWidget(minBid);
        addRenderableWidget(duration);

        addRenderableWidget(Button.builder(Component.literal("Erstellen"), b -> submit())
            .bounds(cx - 100, y + 56, 98, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Zurück"), b -> minecraft.setScreen(parent))
            .bounds(cx + 2, y + 56, 98, 20).build());
    }

    void submit() {
        ItemStack held = minecraft.player.getMainHandItem();
        String mb = minBid.getValue().trim(), du = duration.getValue().trim();
        if (held.isEmpty()) { error = Component.literal("Halte ein Item in der Hand!"); return; }
        if (mb.isEmpty() || !du.matches("\\d+[smhdSMHD]")) { error = Component.literal("Bitte Mindestgebot und Dauer (z.B. 10m) eintragen."); return; }
        minecraft.player.connection.sendCommand("auction create " + mb + " " + du);
        onClose();
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float delta) {
        Panel.draw(g, font, width, height, "Auktion erstellen", "Made by ItzRizzy_", 230, 150);
        super.render(g, mx, my, delta);
        ItemStack held = minecraft.player.getMainHandItem();
        int cx = width / 2, y = height / 2 - 20;
        if (!held.isEmpty()) {
            g.renderItem(held, cx - 8, y - 44);
            g.drawCenteredString(font, Component.literal(held.getCount() + "x ").append(held.getHoverName()), cx, y - 22, 0xFFFFFFFF);
        } else {
            g.drawCenteredString(font, Component.literal("Kein Item in der Hand"), cx, y - 30, 0xFFFF5555);
        }
        g.drawCenteredString(font, error, cx, y + 82, 0xFFFF5555);
    }
}
