package de.itzrizzy.hugoauction.client;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;

/** Farb-Design der Mod-Menüs (pro Spieler, gespeichert auf dem eigenen PC) */
public class Theme {
    public static int r = 255, g = 170, b = 0;   // Standard: Gold

    public static final String[] NAMES = {"Gold", "Blau", "Grün", "Lila", "Rot"};
    static final int[][] PRESETS = {{255,170,0},{60,140,255},{60,220,100},{170,80,255},{240,60,60}};

    public static int accent() { return 0xFF000000 | (r << 16) | (g << 8) | b; }
    public static void preset(int i) { r = PRESETS[i][0]; g = PRESETS[i][1]; b = PRESETS[i][2]; }

    static Path file() { return FabricLoader.getInstance().getConfigDir().resolve("itzrizzys_auction_mod").resolve("theme.json"); }

    public static void save() {
        try {
            Files.createDirectories(file().getParent());
            JsonObject o = new JsonObject();
            o.addProperty("r", r); o.addProperty("g", g); o.addProperty("b", b);
            Files.writeString(file(), new Gson().toJson(o));
        } catch (Exception e) { e.printStackTrace(); }
    }

    public static void load() {
        try {
            if (!Files.exists(file())) return;
            JsonObject o = new Gson().fromJson(Files.readString(file()), JsonObject.class);
            r = o.get("r").getAsInt(); g = o.get("g").getAsInt(); b = o.get("b").getAsInt();
        } catch (Exception e) { e.printStackTrace(); }
    }
}
