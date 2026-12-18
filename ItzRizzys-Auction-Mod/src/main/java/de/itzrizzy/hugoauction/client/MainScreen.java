package de.itzrizzy.hugoauction.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public class MainScreen extends Screen {
    public MainScreen() { super(Component.literal("ItzRizzy's Auction Mod")); }

    @Override
    protected void init() {
        int cx = width / 2, y = height / 2 - 20;
        // Auktion erstellen  |  Design
        addRenderableWidget(Button.builder(Component.literal("Auktion erstellen"),
            b -> minecraft.setScreen(new CreateScreen(this))).bounds(cx - 100, y, 98, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Design"),
            b -> minecraft.setScreen(new DesignScreen(this))).bounds(cx + 2, y, 98, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Schließen"), b -> onClose())
            .bounds(cx - 100, y + 30, 200, 20).build());
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float delta) {
        Panel.draw(g, font, width, height, "ItzRizzy's Auction Mod", "Made by ItzRizzy_", 230, 110);
        super.render(g, mx, my, delta);
        String st = AuctionState.running ? "Auktion läuft: " + AuctionState.itemText() : "Keine Auktion aktiv";
        g.drawCenteredString(font, Component.literal(st), width / 2, height / 2 - 40, 0xFFAAAAAA);
    }
}
