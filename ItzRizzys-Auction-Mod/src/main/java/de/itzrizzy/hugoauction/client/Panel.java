package de.itzrizzy.hugoauction.client;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/** Zeichnet das gemeinsame Panel-Design in der Theme-Farbe */
class Panel {
    /** Text in beliebiger Größe */
    static void text(GuiGraphics g, Font f, String t, float x, float y, float sc, int col) {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(sc, sc);
        g.drawString(f, t, 0, 0, col);
        g.pose().popMatrix();
    }

    static void draw(GuiGraphics g, Font font, int w, int h, String title, String sub, int pw, int ph) {
        int l = w / 2 - pw / 2, t = h / 2 - ph / 2 - 10, r = l + pw, b = t + ph + 20;
        int c = Theme.accent();
        g.fill(l - 2, t - 2, r + 2, b + 2, c);            // Rahmen
        g.fill(l, t, r, b, 0xE0101010);                   // Hintergrund
        g.fill(l, t, r, t + 22, (c & 0x00FFFFFF) | 0x55000000); // Titelleiste
        g.drawCenteredString(font, Component.literal(title), w / 2, t + 7, c);
        g.drawCenteredString(font, Component.literal(sub), w / 2, b - 12, 0xFF888888);
    }
}
