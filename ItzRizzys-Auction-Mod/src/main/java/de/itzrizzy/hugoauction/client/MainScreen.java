package de.itzrizzy.hugoauction.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public class MainScreen extends Screen {
    public MainScreen() { super(Component.literal("ItzRizzy's Auction Mod")); }

    @Override
    protected void init() {
        int cx = width / 2, y = height / 2 - 30;
        addRenderableWidget(Button.builder(Component.literal("Auktionshaus öffnen"), b -> {
            onClose();
            Minecraft.getInstance().player.connection.sendCommand("auction");
        }).bounds(cx - 100, y, 200, 20).build());

        // Auktion erstellen  |  Design
        addRenderableWidget(Button.builder(Component.literal("Auktion erstellen"),
            b -> minecraft.setScreen(new CreateScreen(this))).bounds(cx - 100, y + 26, 98, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Design"),
            b -> minecraft.setScreen(new DesignScreen(this))).bounds(cx + 2, y + 26, 98, 20).build());

        addRenderableWidget(Button.builder(Component.literal("Schließen"), b -> onClose())
            .bounds(cx - 100, y + 60, 200, 20).build());
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float delta) {
        Panel.draw(g, font, width, height, "ItzRizzy's Auction Mod", "Made by ItzRizzy_", 230, 140);
        super.render(g, mx, my, delta);
    }
}
