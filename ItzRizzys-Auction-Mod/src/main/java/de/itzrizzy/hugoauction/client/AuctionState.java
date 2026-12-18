package de.itzrizzy.hugoauction.client;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.world.item.ItemStack;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Logik: Zahlungen im Chat erkennen = Gebote */
public class AuctionState {
    public static boolean running;
    public static ItemStack item = ItemStack.EMPTY;
    public static long minBid, highBid, endAt;
    public static String highBidder;
    static final Map<String, Long> paid = new HashMap<>();
    public static final java.util.ArrayList<String> history = new java.util.ArrayList<>();

    // ------------------------------------------------------------ Helpers
    static Minecraft mc() { return Minecraft.getInstance(); }
    static String me() { return mc().player.getName().getString(); }
    public static String fmt(long n) { return String.format(Locale.GERMANY, "%,d", n); }
    public static String itemText() { return item.getCount() + "x " + item.getHoverName().getString(); }

    public static String time(long ms) {
        long s = Math.max(0, ms / 1000);
        if (s >= 3600) return (s / 3600) + "h " + ((s % 3600) / 60) + "m";
        return String.format("%02d:%02d", s / 60, s % 60);
    }

    public static long parseDuration(String s) {
        try {
            s = s.trim();
            long n = Long.parseLong(s.substring(0, s.length() - 1));
            return switch (Character.toLowerCase(s.charAt(s.length() - 1))) {
                case 's' -> n; case 'm' -> n * 60; case 'h' -> n * 3600; case 'd' -> n * 86400; default -> -1;
            };
        } catch (Exception e) { return -1; }
    }

    static long parseAmount(String raw) {
        try {
            String s = raw.trim().toLowerCase(Locale.ROOT);
            long mult = 1;
            if (s.endsWith("k")) { mult = 1_000; s = s.substring(0, s.length() - 1); }
            else if (s.endsWith("m")) { mult = 1_000_000; s = s.substring(0, s.length() - 1); }
            s = s.replaceAll("[^0-9.,]", "");
            if (mult > 1) return Math.round(Double.parseDouble(s.replace(',', '.')) * mult);
            return Long.parseLong(s.replaceAll("[^0-9]", ""));
        } catch (Exception e) { return -1; }
    }

    static void local(Component c) { if (mc().player != null) mc().player.displayClientMessage(c, false); }
    static void localText(String s, ChatFormatting f) { local(Component.literal("[Auktion] " + s).withStyle(f)); }

    /** Ansage in den Chat (automatisch oder als Klick-Vorschlag) */
    static void announce(String text) {
        if (text.length() > 250) text = text.substring(0, 250);
        if (Settings.d.autoAnnounce) {
            mc().player.connection.sendChat(text);
        } else {
            final String t = text;
            local(Component.literal("[Auktion] Ansage: ").withStyle(ChatFormatting.GOLD)
                .append(Component.literal("[In Chat einfügen]").withStyle(Style.EMPTY.withColor(ChatFormatting.GREEN)
                    .withClickEvent(new ClickEvent.SuggestCommand(t)))));
        }
    }

    static void refundPrompt(String player, long amount, String reason) {
        if (amount <= 0) return;
        local(Component.literal("[Auktion] " + player + " (" + reason + "): ").withStyle(ChatFormatting.YELLOW)
            .append(Component.literal("[" + fmt(amount) + " zurückzahlen]").withStyle(Style.EMPTY.withColor(ChatFormatting.GREEN).withBold(true)
                .withClickEvent(new ClickEvent.SuggestCommand("/pay " + player + " " + amount)))));
    }

    // ------------------------------------------------------------ Steuerung
    public static void start(ItemStack stack, long min, long sec) {
        item = stack.copy(); minBid = min; highBid = 0; highBidder = null; paid.clear(); history.clear();
        endAt = System.currentTimeMillis() + sec * 1000;
        running = true;
        announce("[Auktion] " + itemText() + " | Mindestgebot " + fmt(min) + " | Dauer " + time(sec * 1000) + " | Gebot = /pay " + me() + " <Betrag>");
    }

    public static void stop() {
        if (!running) return;
        running = false;
        localText("Auktion abgebrochen.", ChatFormatting.RED);
        for (Map.Entry<String, Long> e : paid.entrySet()) refundPrompt(e.getKey(), e.getValue(), "Abbruch");
        paid.clear();
        announce("[Auktion] Die Auktion wurde abgebrochen.");
    }

    static void finish() {
        running = false;
        if (highBidder == null) {
            localText("Ende: keine Gebote.", ChatFormatting.GRAY);
            announce("[Auktion] Ende - keine Gebote auf " + itemText() + ".");
            return;
        }
        Settings.d.auctionsDone++;
        Settings.d.turnover += highBid;
        Settings.save();
        long over = paid.getOrDefault(highBidder, 0L) - highBid;
        localText("Gewinner: " + highBidder + " mit " + fmt(highBid) + " für " + itemText() + ". Gib ihm das Item!", ChatFormatting.GREEN);
        if (over > 0) refundPrompt(highBidder, over, "zu viel gezahlt");
        announce("[Auktion] Ende! Gewinner: " + highBidder + " mit " + fmt(highBid) + " auf " + itemText() + ". Bitte melden!");
    }

    public static void tick() {
        if (running && mc().player != null && System.currentTimeMillis() >= endAt) finish();
    }

    // ------------------------------------------------------------ Chat lesen
    public static void onMessage(String text) {
        if (!running || mc().player == null) return;
        for (Settings.PayPattern p : Settings.d.patterns) {
            Matcher m;
            try { m = Pattern.compile(p.regex).matcher(text); } catch (Exception e) { continue; }
            if (!m.find()) continue;
            try {
                String player = m.group(p.player);
                long amount = parseAmount(m.group(p.amount));
                if (amount > 0 && !player.equalsIgnoreCase(me())) onPayment(player, amount);
            } catch (Exception ignored) {}
            return;
        }
    }

    static void onPayment(String player, long amount) {
        long now = System.currentTimeMillis();
        if (now >= endAt) { refundPrompt(player, amount, "Auktion schon vorbei"); return; }
        for (String b : Settings.d.blacklist) if (b.equalsIgnoreCase(player)) { refundPrompt(player, amount, "Blacklist"); return; }

        long total = paid.merge(player, amount, Long::sum);
        long bid = Settings.d.addSamePlayer ? total : amount;
        boolean valid = highBidder == null ? bid >= minBid : bid > highBid;

        if (!valid) {
            long need = highBidder == null ? minBid : highBid + 1;
            if (Settings.d.addSamePlayer) {
                localText(player + " hat " + fmt(amount) + " gezahlt (Summe " + fmt(total) + ") - noch zu wenig, nötig: " + fmt(need), ChatFormatting.YELLOW);
            } else {
                paid.merge(player, -amount, Long::sum);
                refundPrompt(player, amount, "zu niedrig, nötig " + fmt(need));
            }
            return;
        }

        String prev = highBidder;
        long prevPaid = prev == null ? 0 : paid.getOrDefault(prev, 0L);
        highBidder = player; highBid = bid;
        history.add(0, player + "  " + fmt(bid));
        while (history.size() > 6) history.remove(history.size() - 1);
        if (prev != null && !prev.equalsIgnoreCase(player) && prevPaid > 0) {
            paid.put(prev, 0L);
            refundPrompt(prev, prevPaid, "überboten");
        }
        String extra = "";
        if (endAt - now <= Settings.d.antiSnipeWindowSec * 1000L) {
            endAt = Math.max(endAt, now + Settings.d.antiSnipeExtendSec * 1000L);
            extra = " (Timer verlängert)";
        }
        announce("[Auktion] Neues Höchstgebot: " + player + " mit " + fmt(bid) + extra + " | noch " + time(endAt - now));
    }
}
