package de.itzrizzy.hugoauction.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** Auktion starten: Item in der Hand, Mindestgebot, Dauer, Einstellungen */
public class CreateScreen extends Screen {
    final Screen parent;
    EditBox minBid, duration;
    Component error = Component.empty();

    public CreateScreen(Screen parent) { super(Component.literal("Auktion erstellen")); this.parent = parent; }

    static String onOff(boolean b) { return b ? "AN" : "AUS"; }

    @Override
    protected void init() {
        int cx = width / 2, y0 = height / 2 - 95;
        minBid = new EditBox(font, cx - 100, y0 + 28, 200, 20, Component.literal("Mindestgebot"));
        minBid.setHint(Component.literal("Mindestgebot (z.B. 5000)"));
        minBid.setFilter(s -> s.matches("\\d{0,12}"));
        duration = new EditBox(font, cx - 100, y0 + 52, 200, 20, Component.literal("Dauer"));
        duration.setHint(Component.literal("Dauer (z.B. 30s, 10m, 2h)"));
        duration.setMaxLength(8);
        addRenderableWidget(minBid);
        addRenderableWidget(duration);

        for (int i = 0; i < 3; i++) {
            final String sc = Settings.d.shortcuts[i];
            addRenderableWidget(Button.builder(Component.literal(sc), b -> duration.setValue(sc))
                .bounds(cx - 100 + i * 68, y0 + 76, 64, 20).build());
        }

        Button announce = Button.builder(Component.literal("Auto-Ansage im Chat: " + onOff(Settings.d.autoAnnounce)), b -> {
            Settings.d.autoAnnounce = !Settings.d.autoAnnounce;
            b.setMessage(Component.literal("Auto-Ansage im Chat: " + onOff(Settings.d.autoAnnounce)));
        }).bounds(cx - 100, y0 + 100, 200, 20).build();
        addRenderableWidget(announce);

        Button same = Button.builder(Component.literal("Zahlungen addieren: " + onOff(Settings.d.addSamePlayer)), b -> {
            Settings.d.addSamePlayer = !Settings.d.addSamePlayer;
            b.setMessage(Component.literal("Zahlungen addieren: " + onOff(Settings.d.addSamePlayer)));
        }).bounds(cx - 100, y0 + 124, 200, 20).build();
        addRenderableWidget(same);

        if (AuctionState.running) {
            addRenderableWidget(Button.builder(Component.literal("Auktion abbrechen"), b -> { AuctionState.stop(); onClose(); })
                .bounds(cx - 100, y0 + 152, 98, 20).build());
        } else {
            addRenderableWidget(Button.builder(Component.literal("Starten"), b -> submit())
                .bounds(cx - 100, y0 + 152, 98, 20).build());
        }
        addRenderableWidget(Button.builder(Component.literal("Zurück"), b -> onClose())
            .bounds(cx + 2, y0 + 152, 98, 20).build());
    }

    void submit() {
        ItemStack held = minecraft.player.getMainHandItem();
        String mb = minBid.getValue().trim();
        long sec = AuctionState.parseDuration(duration.getValue());
        if (held.isEmpty()) { error = Component.literal("Halte ein Item in der Hand!"); return; }
        if (mb.isEmpty() || mb.equals("0")) { error = Component.literal("Bitte ein Mindestgebot eintragen."); return; }
        if (sec < 5 || sec > 7 * 86400) { error = Component.literal("Dauer ungültig (z.B. 30s, 10m, 2h, 1d)."); return; }
        Settings.save();
        minecraft.setScreen(null);
        AuctionState.start(held, Long.parseLong(mb), sec);
    }

    @Override
    public void onClose() { Settings.save(); minecraft.setScreen(parent); }

    @Override
    public void render(GuiGraphics g, int mx, int my, float delta) {
        Panel.draw(g, font, width, height, "Auktion erstellen", "Made by ItzRizzy_", 240, 240);
        super.render(g, mx, my, delta);
        int cx = width / 2, y0 = height / 2 - 95;
        ItemStack show = AuctionState.running ? AuctionState.item : minecraft.player.getMainHandItem();
        if (!show.isEmpty()) {
            g.renderItem(show, cx - 100, y0 + 2);
            String t = (AuctionState.running ? "Läuft: " : "") + show.getCount() + "x " + show.getHoverName().getString();
            g.drawString(font, t, cx - 78, y0 + 6, 0xFFFFFFFF);
        } else {
            g.drawString(font, "Kein Item in der Hand", cx - 100, y0 + 6, 0xFFFF5555);
        }
        g.drawCenteredString(font, error, cx, y0 + 176, 0xFFFF5555);
        g.drawCenteredString(font, Component.literal("Auktionen: " + Settings.d.auctionsDone + "  |  Umsatz: " + AuctionState.fmt(Settings.d.turnover)),
            cx, y0 + 188, 0xFFAAAAAA);
    }
}
