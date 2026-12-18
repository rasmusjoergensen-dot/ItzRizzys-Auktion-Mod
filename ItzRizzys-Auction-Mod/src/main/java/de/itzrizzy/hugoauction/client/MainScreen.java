package de.itzrizzy.hugoauction.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Hauptmenü: dunkles Panel mit Seitenleiste in der Theme-Farbe */
public class MainScreen extends Screen {
    static final int W = 320, H = 190;
    Button hudBtn;

    public MainScreen() { super(Component.literal("ItzRizzy's Auction Mod")); }

    int left() { return width / 2 - W / 2; }
    int top() { return height / 2 - H / 2; }

    @Override
    protected void init() {
        int bx = left() + 122, bw = 186, t = top();
        addRenderableWidget(Button.builder(Component.literal("      Auktion erstellen"),
            b -> minecraft.setScreen(new CreateScreen(this))).bounds(bx, t + 36, bw, 22).build());
        addRenderableWidget(Button.builder(Component.literal("      Design"),
            b -> minecraft.setScreen(new DesignScreen(this))).bounds(bx, t + 64, bw, 22).build());
        hudBtn = Button.builder(Component.literal("      HUD: " + AuctionHud.MODES[Settings.d.hudMode]), b -> {
            Settings.d.hudMode = (Settings.d.hudMode + 1) % 3;
            Settings.save();
            b.setMessage(Component.literal("      HUD: " + AuctionHud.MODES[Settings.d.hudMode]));
        }).bounds(bx, t + 92, bw, 22).build();
        addRenderableWidget(hudBtn);
        addRenderableWidget(Button.builder(Component.literal("      Schließen"), b -> onClose())
            .bounds(bx, t + 120, bw, 22).build());
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float delta) {
        int l = left(), t = top(), r = l + W, b = t + H;
        int c = Theme.accent();
        int tint = c & 0x00FFFFFF;

        g.fillGradient(0, 0, width, height, 0xB0101018, 0xE0000000);
        g.fill(l - 5, t - 5, r + 5, b + 5, 0x55000000);          // Schatten
        g.fill(l - 1, t - 1, r + 1, b + 1, c);                   // Rahmen
        g.fill(l, t, r, b, 0xFF121218);                          // Hintergrund
        g.fill(l, t, l + 110, b, 0xFF0C0C12);                    // Seitenleiste
        g.fill(l + 110, t, l + 111, b, c);                       // Trennlinie
        g.fill(l, t, r, t + 3, c);                               // Akzent oben
        g.fill(l + 111, t + 3, r, t + 26, tint | 0x22000000);    // Kopfzeile rechts

        // Seitenleiste
        g.pose().pushMatrix();
        g.pose().translate(l + 31, t + 22);
        g.pose().scale(3f, 3f);
        g.renderItem(new ItemStack(Items.NETHER_STAR), 0, 0);
        g.pose().popMatrix();
        Panel.text(g, font, "ItzRizzy's", l + 12, t + 80, 1.5f, c);
        Panel.text(g, font, "Auction Mod", l + 12, t + 96, 1.2f, 0xFFFFFFFF);
        Panel.text(g, font, "Made by ItzRizzy_", l + 12, b - 20, 1f, 0xFF888888);

        // Kopfzeile
        Panel.text(g, font, "MENÜ", l + 122, t + 11, 1.3f, 0xFFFFFFFF);

        super.render(g, mx, my, delta);

        // Icons auf den Buttons
        int bx = left() + 126;
        g.renderItem(new ItemStack(Items.GOLD_INGOT), bx, t + 39);
        g.renderItem(new ItemStack(Items.PAINTING), bx, t + 67);
        g.renderItem(new ItemStack(Items.COMPASS), bx, t + 95);
        g.renderItem(new ItemStack(Items.BARRIER), bx, t + 123);

        // Status
        String st = AuctionState.running ? "Auktion läuft: " + AuctionState.itemText() : "Keine Auktion aktiv";
        g.drawString(font, st, l + 122, t + 152, AuctionState.running ? 0xFF55FF55 : 0xFFAAAAAA);
        g.drawString(font, "Auktionen: " + Settings.d.auctionsDone + "  |  Umsatz: " + AuctionState.fmt(Settings.d.turnover),
            l + 122, t + 166, 0xFF888888);
    }
}
