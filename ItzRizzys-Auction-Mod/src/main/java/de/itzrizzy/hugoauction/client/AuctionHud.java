package de.itzrizzy.hugoauction.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** HUD: Item, Höchstgebot, Countdown */
public class AuctionHud {
    public static void render(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        if (!Settings.d.hudEnabled || mc.player == null || mc.options.hideGui) return;
        boolean preview = mc.screen instanceof DesignScreen;
        if (!AuctionState.running && !preview) return;

        ItemStack stack = AuctionState.running ? AuctionState.item : new ItemStack(Items.DIAMOND);
        String name = AuctionState.running ? AuctionState.itemText() : "Beispiel-Item";
        String bid; String time;
        if (AuctionState.running) {
            bid = AuctionState.highBidder == null ? "Min: " + AuctionState.fmt(AuctionState.minBid)
                : AuctionState.fmt(AuctionState.highBid) + " (" + AuctionState.highBidder + ")";
            time = AuctionState.time(AuctionState.endAt - System.currentTimeMillis());
        } else { bid = "100.000 (Franz)"; time = "05:00"; }
        if (name.length() > 24) name = name.substring(0, 24) + "…";
        if (bid.length() > 28) bid = bid.substring(0, 28) + "…";

        int w = 170, h = 58;
        int x = (int) ((mc.getWindow().getGuiScaledWidth() - w) * Settings.d.hudX / 100.0);
        int y = (int) ((mc.getWindow().getGuiScaledHeight() - h) * Settings.d.hudY / 100.0);
        int c = Theme.accent();

        g.fill(x - 1, y - 1, x + w + 1, y + h + 1, c);
        g.fill(x, y, x + w, y + h, 0xCC101010);
        g.renderItem(stack, x + 4, y + 4);
        g.drawString(mc.font, "ItzRizzy's Auktion", x + 26, y + 5, c);
        g.drawString(mc.font, name, x + 26, y + 16, 0xFFFFFFFF);
        g.drawString(mc.font, "Gebot: " + bid, x + 4, y + 31, 0xFFFFFF55);
        boolean low = AuctionState.running && AuctionState.endAt - System.currentTimeMillis() < 10_000;
        g.drawString(mc.font, "Zeit: " + time, x + 4, y + 44, low ? 0xFFFF5555 : 0xFF55FFFF);
    }
}
