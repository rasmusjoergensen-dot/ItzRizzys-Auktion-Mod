package de.itzrizzy.hugoauction.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;

/** HUD: Klein (Ecke), Groß (Mitte, wie ein kleiner Fernseher) oder Vollbild (Mitte) */
public class AuctionHud {
    public static final String[] MODES = {"Klein", "Groß (Mitte)", "Vollbild (Mitte)"};
    static final float[] FRAC = {0f, 0.5f, 0.8f};
    public static long demoUntil = 0;

    public static void render(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        if (!Settings.d.hudEnabled || mc.player == null || mc.options.hideGui) return;
        boolean demo = System.currentTimeMillis() < demoUntil;
        boolean preview = mc.screen instanceof DesignScreen && Settings.d.hudMode == 0;
        boolean live = AuctionState.running;
        if (!live && !demo && !preview) return;

        ItemStack stack; String name, minText, bidAmt, bidder, time; boolean low; List<String> hist;
        if (live) {
            stack = AuctionState.item;
            name = AuctionState.itemText();
            minText = "Mindestgebot: " + AuctionState.fmt(AuctionState.minBid);
            bidAmt = AuctionState.highBidder == null ? "-" : AuctionState.fmt(AuctionState.highBid);
            bidder = AuctionState.highBidder == null ? "Noch kein Gebot" : AuctionState.highBidder;
            long left = AuctionState.endAt - System.currentTimeMillis();
            time = AuctionState.time(left);
            low = left < 10_000;
            hist = AuctionState.history;
        } else {
            stack = new ItemStack(Items.DIAMOND_SWORD);
            name = "1x " + stack.getHoverName().getString();
            minText = "Mindestgebot: 5.000";
            bidAmt = "100.000"; bidder = "Franz"; time = "05:00"; low = false;
            hist = List.of("Franz  100.000", "Anna  80.000", "Max  50.000");
        }
        if (name.length() > 24) name = name.substring(0, 24) + "…";

        if (Settings.d.hudMode == 0) small(g, mc, stack, name, bidAmt, bidder, time, low);
        else big(g, mc, stack, name, minText, bidAmt, bidder, time, low, hist);
    }

    static void small(GuiGraphics g, Minecraft mc, ItemStack stack, String name, String bidAmt, String bidder, String time, boolean low) {
        int w = 170, h = 58;
        int x = (int) ((mc.getWindow().getGuiScaledWidth() - w) * Settings.d.hudX / 100.0);
        int y = (int) ((mc.getWindow().getGuiScaledHeight() - h) * Settings.d.hudY / 100.0);
        int c = Theme.accent();
        g.fill(x - 1, y - 1, x + w + 1, y + h + 1, c);
        g.fill(x, y, x + w, y + h, 0xCC101010);
        g.renderItem(stack, x + 4, y + 4);
        g.drawString(mc.font, "ItzRizzy's Auktion", x + 26, y + 5, c);
        g.drawString(mc.font, name, x + 26, y + 16, 0xFFFFFFFF);
        g.drawString(mc.font, "Gebot: " + bidAmt + " (" + bidder + ")", x + 4, y + 31, 0xFFFFFF55);
        g.drawString(mc.font, "Zeit: " + time, x + 4, y + 44, low ? 0xFFFF5555 : 0xFF55FFFF);
    }

    static void text(GuiGraphics g, Minecraft mc, String t, float x, float y, float sc, int col) {
        Panel.text(g, mc.font, t, x, y, sc, col);
    }

    /** Zeichnet in einer 360x220-Fläche, die auf die gewünschte Bildschirmgröße skaliert wird */
    static void big(GuiGraphics g, Minecraft mc, ItemStack stack, String name, String minText, String bidAmt,
                    String bidder, String time, boolean low, List<String> hist) {
        int sw = mc.getWindow().getGuiScaledWidth(), sh = mc.getWindow().getGuiScaledHeight();
        float frac = FRAC[Math.max(1, Math.min(2, Settings.d.hudMode))];
        float s = Math.min(sw * frac / 360f, sh * frac / 220f);
        float px = (sw - 360 * s) / 2f, py = (sh - 220 * s) / 2f;
        int c = Theme.accent();
        int tint = (c & 0x00FFFFFF);

        g.pose().pushMatrix();
        g.pose().translate(px, py);
        g.pose().scale(s, s);

        g.fill(-2, -2, 362, 222, c);
        g.fill(0, 0, 360, 220, 0xF0101018);
        g.fill(0, 0, 360, 24, tint | 0x66000000);
        text(g, mc, "ItzRizzy's Auktion", 10, 6, 1.5f, c);
        text(g, mc, "Made by ItzRizzy_", 255, 9, 1f, 0xFF999999);

        // Item + Name
        g.fill(10, 34, 66, 90, 0x55000000);
        g.pose().pushMatrix();
        g.pose().translate(14, 38);
        g.pose().scale(3f, 3f);
        g.renderItem(stack, 0, 0);
        g.pose().popMatrix();
        text(g, mc, name, 74, 42, 1.3f, 0xFFFFFFFF);
        text(g, mc, minText, 74, 62, 1f, 0xFFAAAAAA);

        // Timer
        text(g, mc, "ZEIT", 228, 32, 1f, 0xFF999999);
        text(g, mc, time, 228, 44, 3.5f, low ? 0xFFFF5555 : 0xFF55FFFF);

        // Höchstgebot
        text(g, mc, "HÖCHSTGEBOT", 14, 100, 1f, 0xFF999999);
        text(g, mc, bidAmt, 14, 112, 3f, 0xFFFFD84D);
        text(g, mc, bidder, 14, 142, 1.5f, 0xFFFFFFFF);

        // Letzte Gebote
        text(g, mc, "LETZTE GEBOTE", 205, 100, 1f, 0xFF999999);
        for (int i = 0; i < hist.size() && i < 6; i++) {
            String line = hist.get(i);
            if (line.length() > 22) line = line.substring(0, 22);
            text(g, mc, (i + 1) + ". " + line, 205, 113 + i * 12, 1f, i == 0 ? 0xFFFFD84D : 0xFFDDDDDD);
        }

        // Fußzeile
        g.fill(0, 198, 360, 220, tint | 0x33000000);
        text(g, mc, "Gebot: /pay " + mc.player.getName().getString() + " <Betrag>", 10, 205, 1f, 0xFFFFFFFF);

        g.pose().popMatrix();
    }
}
