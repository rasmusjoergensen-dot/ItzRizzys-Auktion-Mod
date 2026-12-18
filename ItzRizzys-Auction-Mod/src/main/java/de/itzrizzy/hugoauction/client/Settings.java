package de.itzrizzy.hugoauction.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Einstellungen + Statistik (config/itzrizzys_auction_mod/settings.json) */
public class Settings {
    public static class PayPattern {
        public String regex; public int player = 1; public int amount = 2;
        public PayPattern() {}
        public PayPattern(String r, int p, int a) { regex = r; player = p; amount = a; }
    }

    public static class Data {
        public boolean hudEnabled = true;
        public int hudX = 2, hudY = 30;            // Position in Prozent (nur Klein)
        public int hudMode = 1;                    // 0 = Klein, 1 = Groß (Mitte), 2 = Vollbild (Mitte)
        public boolean autoAnnounce = true;        // Ansagen automatisch in den Chat schreiben
        public boolean addSamePlayer = true;       // mehrere Zahlungen vom selben Spieler addieren
        public int antiSnipeWindowSec = 10;        // Gebot in den letzten X Sekunden ...
        public int antiSnipeExtendSec = 10;        // ... setzt den Timer wieder auf X Sekunden
        public String[] shortcuts = {"5m", "10m", "30m"};
        // Chat-Zeilen, an denen erkannt wird, dass dir jemand Geld gezahlt hat.
        // WICHTIG: an die Zahlungs-Nachricht auf Hugo SMP anpassen!
        public List<PayPattern> patterns = new ArrayList<>(List.of(
            new PayPattern("(?i)(\\w{3,16})\\s+(?:hat dir|has sent you|paid you|sent you)\\s+\\$?\\s*([\\d.,]+\\s*[kKmM]?)", 1, 2),
            new PayPattern("(?i)(?:du hast|you received)\\s+\\$?\\s*([\\d.,]+\\s*[kKmM]?)\\s*\\$?\\s+(?:von|from)\\s+(\\w{3,16})", 2, 1)
        ));
        public List<String> blacklist = new ArrayList<>();
        public int auctionsDone = 0;
        public long turnover = 0;
    }

    public static Data d = new Data();
    static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    static Path file() { return FabricLoader.getInstance().getConfigDir().resolve("itzrizzys_auction_mod").resolve("settings.json"); }

    public static void load() {
        try {
            if (!Files.exists(file())) { save(); return; }
            Data x = GSON.fromJson(Files.readString(file()), Data.class);
            if (x != null) d = x;
            if (d.patterns == null) d.patterns = new Data().patterns;
            if (d.blacklist == null) d.blacklist = new ArrayList<>();
            if (d.shortcuts == null || d.shortcuts.length < 3) d.shortcuts = new Data().shortcuts;
        } catch (Exception e) { e.printStackTrace(); }
    }

    public static void save() {
        try {
            Files.createDirectories(file().getParent());
            Files.writeString(file(), GSON.toJson(d));
        } catch (Exception e) { e.printStackTrace(); }
    }
}
