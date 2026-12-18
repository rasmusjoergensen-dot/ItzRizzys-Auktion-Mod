package de.itzrizzy.hugoauction;

import com.google.gson.*;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.serialization.JsonOps;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/** ItzRizzy's Auction Mod */
public class AuctionMod implements ModInitializer {
    public static final String MADE_BY = "ItzRizzy_";
    public static final String MOD_NAME = "ItzRizzy's Auction Mod";

    static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    static MinecraftServer server;
    static Config cfg = new Config();
    static final Map<Integer, Auction> auctions = new LinkedHashMap<>();
    static final Map<UUID, Long> balances = new HashMap<>();
    static final Map<UUID, List<ItemStack>> pending = new HashMap<>();
    static int nextId = 1;
    static Path dir;

    static class Config {
        int minDurationSec = 30;
        int maxDurationSec = 259200;      // 3 Tage
        int antiSnipeWindowSec = 10;      // Gebot in den letzten X Sekunden ...
        int antiSnipeExtendSec = 10;      // ... setzt den Timer wieder auf X Sekunden
        long minIncrement = 1;            // Mindest-Erhöhung beim Überbieten
        double feePercent = 0.0;          // Gebühr für den Verkäufer in %
        int maxActivePerPlayer = 3;
        String currency = "$";
    }

    static class Auction {
        int id;
        UUID seller; String sellerName;
        ItemStack item;
        long minBid, highBid;
        UUID bidder; String bidderName;
        long endAt;
    }

    @Override
    public void onInitialize() {
        dir = FabricLoader.getInstance().getConfigDir().resolve("itzrizzys_auction_mod");
        ServerLifecycleEvents.SERVER_STARTED.register(s -> { server = s; load(); });
        ServerLifecycleEvents.SERVER_STOPPING.register(s -> save());
        ServerTickEvents.END_SERVER_TICK.register(s -> { if (s.getTickCount() % 20 == 0) tick(); });
        ServerPlayConnectionEvents.JOIN.register((handler, sender, s) -> deliverPending(handler.player));
        CommandRegistrationCallback.EVENT.register((d, ra, env) -> registerCommands(d));
    }

    // ---------------------------------------------------------------- Commands
    static void registerCommands(CommandDispatcher<CommandSourceStack> d) {
        var auctionNode = d.register(Commands.literal("auction")
            .executes(c -> { AuctionGui.openBrowse(c.getSource().getPlayerOrException(), 0); return 1; })
            .then(Commands.literal("help").executes(c -> help(c.getSource())))
            .then(Commands.literal("create")
                .then(Commands.argument("mindestgebot", LongArgumentType.longArg(1))
                    .then(Commands.argument("dauer", StringArgumentType.word())
                        .executes(c -> create(c.getSource().getPlayerOrException(),
                            LongArgumentType.getLong(c, "mindestgebot"),
                            StringArgumentType.getString(c, "dauer"))))))
            .then(Commands.literal("bid")
                .then(Commands.argument("id", IntegerArgumentType.integer(1))
                    .then(Commands.argument("betrag", LongArgumentType.longArg(1))
                        .executes(c -> bid(c.getSource().getPlayerOrException(),
                            IntegerArgumentType.getInteger(c, "id"),
                            LongArgumentType.getLong(c, "betrag"))))))
            .then(Commands.literal("list").executes(c -> list(c.getSource())))
            .then(Commands.literal("cancel")
                .then(Commands.argument("id", IntegerArgumentType.integer(1))
                    .executes(c -> cancel(c.getSource().getPlayerOrException(),
                        IntegerArgumentType.getInteger(c, "id")))))
            // Nur Konsole: Geld vergeben
            .then(Commands.literal("eco").requires(s -> s.getEntity() == null)
                .then(Commands.literal("give")
                    .then(Commands.argument("spieler", EntityArgument.player())
                        .then(Commands.argument("betrag", LongArgumentType.longArg(1))
                            .executes(c -> {
                                ServerPlayer t = EntityArgument.getPlayer(c, "spieler");
                                long amt = LongArgumentType.getLong(c, "betrag");
                                addBal(t.getUUID(), amt);
                                save();
                                c.getSource().sendSuccess(() -> Component.literal("OK: " + money(amt) + " an " + t.getGameProfile().name()), false);
                                return 1;
                            }))))));

        d.register(Commands.literal("ah").redirect(auctionNode));

        d.register(Commands.literal("bal").executes(c -> {
            ServerPlayer p = c.getSource().getPlayerOrException();
            tell(p, "Kontostand: " + money(bal(p.getUUID())), ChatFormatting.GREEN);
            return 1;
        }));

        d.register(Commands.literal("pay")
            .then(Commands.argument("spieler", EntityArgument.player())
                .then(Commands.argument("betrag", LongArgumentType.longArg(1))
                    .executes(c -> {
                        ServerPlayer from = c.getSource().getPlayerOrException();
                        ServerPlayer to = EntityArgument.getPlayer(c, "spieler");
                        long amt = LongArgumentType.getLong(c, "betrag");
                        if (from.getUUID().equals(to.getUUID())) { tell(from, "Du kannst dir nicht selbst zahlen.", ChatFormatting.RED); return 0; }
                        if (bal(from.getUUID()) < amt) { tell(from, "Nicht genug Geld.", ChatFormatting.RED); return 0; }
                        addBal(from.getUUID(), -amt); addBal(to.getUUID(), amt); save();
                        tell(from, "Du hast " + to.getGameProfile().name() + " " + money(amt) + " gezahlt.", ChatFormatting.GREEN);
                        tell(to, from.getGameProfile().name() + " hat dir " + money(amt) + " gezahlt.", ChatFormatting.GREEN);
                        return 1;
                    }))));
    }

    static int help(CommandSourceStack src) {
        src.sendSuccess(() -> Component.literal("=== " + MOD_NAME + " (Made by " + MADE_BY + ") ===").withStyle(ChatFormatting.GOLD), false);
        for (String l : new String[]{
            "/auction oder /ah  (Menü öffnen)",
            "/auction create <mindestgebot> <dauer>  (Item in der Hand, z.B. 10m, 2h, 1d)",
            "/auction bid <id> <betrag>", "/auction list", "/auction cancel <id>", "/bal  /pay <spieler> <betrag>"})
            src.sendSuccess(() -> Component.literal(l).withStyle(ChatFormatting.YELLOW), false);
        return 1;
    }

    // ---------------------------------------------------------------- Logic
    static int create(ServerPlayer p, long minBid, String dur) {
        ItemStack held = p.getMainHandItem();
        if (held.isEmpty()) { tell(p, "Halte das Item in der Hand, das du versteigern willst.", ChatFormatting.RED); return 0; }
        long sec = parseDuration(dur);
        if (sec < cfg.minDurationSec || sec > cfg.maxDurationSec) {
            tell(p, "Dauer muss zwischen " + fmtTime(cfg.minDurationSec * 1000L) + " und " + fmtTime(cfg.maxDurationSec * 1000L) + " liegen (z.B. 30s, 10m, 2h, 1d).", ChatFormatting.RED);
            return 0;
        }
        long active = auctions.values().stream().filter(a -> a.seller.equals(p.getUUID())).count();
        if (active >= cfg.maxActivePerPlayer) { tell(p, "Du hast schon " + active + " aktive Auktionen.", ChatFormatting.RED); return 0; }

        Auction a = new Auction();
        a.id = nextId++;
        a.seller = p.getUUID(); a.sellerName = p.getGameProfile().name();
        a.item = held.copy();
        a.minBid = minBid;
        a.endAt = System.currentTimeMillis() + sec * 1000;
        p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        auctions.put(a.id, a);
        save();

        MutableComponent msg = Component.literal("[Auktion #" + a.id + "] ").withStyle(ChatFormatting.GOLD)
            .append(Component.literal(a.sellerName + " versteigert ").withStyle(ChatFormatting.YELLOW))
            .append(itemName(a.item).copy().withStyle(ChatFormatting.AQUA))
            .append(Component.literal(" | Mindestgebot " + money(minBid) + " | " + fmtTime(sec * 1000) + " ").withStyle(ChatFormatting.YELLOW))
            .append(Component.literal("[Bieten]").withStyle(Style.EMPTY.withColor(ChatFormatting.GREEN).withBold(true)
                .withClickEvent(new ClickEvent.SuggestCommand("/auction bid " + a.id + " "))));
        broadcast(msg);
        return 1;
    }

    static int bid(ServerPlayer p, int id, long amount) {
        Auction a = auctions.get(id);
        long now = System.currentTimeMillis();
        if (a == null || now >= a.endAt) { tell(p, "Diese Auktion gibt es nicht (mehr).", ChatFormatting.RED); return 0; }
        if (a.seller.equals(p.getUUID())) { tell(p, "Du kannst nicht auf deine eigene Auktion bieten.", ChatFormatting.RED); return 0; }
        long min = a.bidder == null ? a.minBid : a.highBid + cfg.minIncrement;
        if (amount < min) { tell(p, "Mindestens " + money(min) + " nötig.", ChatFormatting.RED); return 0; }

        boolean self = p.getUUID().equals(a.bidder);
        long available = bal(p.getUUID()) + (self ? a.highBid : 0);
        if (available < amount) { tell(p, "Nicht genug Geld (" + money(bal(p.getUUID())) + ").", ChatFormatting.RED); return 0; }

        UUID prev = a.bidder; long prevBid = a.highBid;
        if (prev != null) addBal(prev, prevBid);       // Geld des alten Höchstbietenden zurück
        addBal(p.getUUID(), -amount);                  // neues Gebot reservieren
        a.bidder = p.getUUID(); a.bidderName = p.getGameProfile().name(); a.highBid = amount;

        if (prev != null && !self) {
            ServerPlayer old = server.getPlayerList().getPlayer(prev);
            if (old != null) tell(old, "Du wurdest bei Auktion #" + id + " überboten! Dein Geld (" + money(prevBid) + ") ist zurück.", ChatFormatting.RED);
        }
        String extra = "";
        if (a.endAt - now <= cfg.antiSnipeWindowSec * 1000L) {
            a.endAt = Math.max(a.endAt, now + cfg.antiSnipeExtendSec * 1000L);
            extra = " (Anti-Snipe: Timer verlängert)";
        }
        save();
        broadcast(Component.literal("[Auktion #" + id + "] " + a.bidderName + " bietet " + money(amount) + extra).withStyle(ChatFormatting.GOLD));
        return 1;
    }

    static int list(CommandSourceStack src) {
        if (auctions.isEmpty()) { src.sendSuccess(() -> Component.literal("Keine aktiven Auktionen.").withStyle(ChatFormatting.GRAY), false); return 1; }
        long now = System.currentTimeMillis();
        for (Auction a : auctions.values()) {
            String top = a.bidder == null ? "kein Gebot (min. " + money(a.minBid) + ")" : money(a.highBid) + " von " + a.bidderName;
            MutableComponent line = Component.literal("#" + a.id + " ").withStyle(ChatFormatting.GOLD)
                .append(itemName(a.item).copy().withStyle(ChatFormatting.AQUA))
                .append(Component.literal(" | " + top + " | noch " + fmtTime(a.endAt - now) + " | Verkäufer " + a.sellerName + " ").withStyle(ChatFormatting.YELLOW))
                .append(Component.literal("[Bieten]").withStyle(Style.EMPTY.withColor(ChatFormatting.GREEN)
                    .withClickEvent(new ClickEvent.SuggestCommand("/auction bid " + a.id + " "))));
            src.sendSuccess(() -> line, false);
        }
        return 1;
    }

    static int cancel(ServerPlayer p, int id) {
        Auction a = auctions.get(id);
        if (a == null || !a.seller.equals(p.getUUID())) { tell(p, "Das ist nicht deine Auktion.", ChatFormatting.RED); return 0; }
        if (a.bidder != null) { tell(p, "Es gibt schon ein Gebot, Abbruch nicht mehr möglich.", ChatFormatting.RED); return 0; }
        auctions.remove(id);
        giveItem(a.seller, a.item);
        save();
        tell(p, "Auktion #" + id + " abgebrochen, Item zurück.", ChatFormatting.GREEN);
        return 1;
    }

    static void tick() {
        if (server == null) return;
        long now = System.currentTimeMillis();
        for (Auction a : new ArrayList<>(auctions.values())) if (now >= a.endAt) finish(a);
        for (ServerPlayer p : server.getPlayerList().getPlayers())
            if (p.containerMenu instanceof AuctionGui.Menu m && m.live) m.refresh();
    }

    static void finish(Auction a) {
        auctions.remove(a.id);
        if (a.bidder == null) {
            giveItem(a.seller, a.item);
            notifyUuid(a.seller, "Auktion #" + a.id + " ist ohne Gebot abgelaufen. Item zurück.");
            broadcast(Component.literal("[Auktion #" + a.id + "] Ende ohne Gebote.").withStyle(ChatFormatting.GRAY));
        } else {
            long fee = Math.round(a.highBid * cfg.feePercent / 100.0);
            addBal(a.seller, a.highBid - fee);
            giveItem(a.bidder, a.item);
            notifyUuid(a.seller, "Auktion #" + a.id + " verkauft für " + money(a.highBid) + (fee > 0 ? " (Gebühr " + money(fee) + ")" : "") + ".");
            notifyUuid(a.bidder, "Du hast Auktion #" + a.id + " gewonnen!");
            broadcast(Component.literal("[Auktion #" + a.id + "] " + a.bidderName + " gewinnt für " + money(a.highBid) + "!").withStyle(ChatFormatting.GREEN));
        }
        save();
    }

    // ---------------------------------------------------------------- Helpers
    static long bal(UUID u) { return balances.getOrDefault(u, 0L); }
    static void addBal(UUID u, long x) { balances.merge(u, x, Long::sum); }
    static String money(long n) { return String.format("%,d", n) + cfg.currency; }
    static Component itemName(ItemStack s) { return Component.literal(s.getCount() + "x ").append(s.getHoverName()); }

    static void tell(ServerPlayer p, String s, ChatFormatting f) { p.sendSystemMessage(Component.literal(s).withStyle(f)); }
    static void broadcast(Component c) { server.getPlayerList().broadcastSystemMessage(c, false); }
    static void notifyUuid(UUID u, String s) {
        ServerPlayer p = server.getPlayerList().getPlayer(u);
        if (p != null) tell(p, s, ChatFormatting.GREEN);
    }

    static void giveItem(UUID u, ItemStack stack) {
        ServerPlayer p = server.getPlayerList().getPlayer(u);
        if (p != null) { if (!p.getInventory().add(stack)) p.drop(stack, false); }
        else pending.computeIfAbsent(u, k -> new ArrayList<>()).add(stack);
    }

    static void deliverPending(ServerPlayer p) {
        List<ItemStack> list = pending.remove(p.getUUID());
        if (list == null) return;
        for (ItemStack s : list) if (!p.getInventory().add(s)) p.drop(s, false);
        tell(p, "Du hast Items aus Auktionen erhalten!", ChatFormatting.GREEN);
        save();
    }

    static long parseDuration(String s) {
        try {
            long n = Long.parseLong(s.substring(0, s.length() - 1));
            return switch (Character.toLowerCase(s.charAt(s.length() - 1))) {
                case 's' -> n; case 'm' -> n * 60; case 'h' -> n * 3600; case 'd' -> n * 86400; default -> -1;
            };
        } catch (Exception e) { return -1; }
    }

    static String fmtTime(long ms) {
        long s = Math.max(0, ms / 1000);
        if (s >= 86400) return (s / 86400) + "d " + ((s % 86400) / 3600) + "h";
        if (s >= 3600) return (s / 3600) + "h " + ((s % 3600) / 60) + "m";
        if (s >= 60) return (s / 60) + "m " + (s % 60) + "s";
        return s + "s";
    }

    // ---------------------------------------------------------------- Persistence
    static com.mojang.serialization.DynamicOps<JsonElement> ops() {
        return server.registryAccess().createSerializationContext(JsonOps.INSTANCE);
    }
    static JsonElement enc(ItemStack s) { return ItemStack.CODEC.encodeStart(ops(), s).getOrThrow(); }
    static ItemStack dec(JsonElement e) { return ItemStack.CODEC.parse(ops(), e).getOrThrow(); }

    static void save() {
        if (server == null) return;
        try {
            Files.createDirectories(dir);
            JsonObject root = new JsonObject();
            root.addProperty("nextId", nextId);
            JsonObject b = new JsonObject();
            balances.forEach((k, v) -> b.addProperty(k.toString(), v));
            root.add("balances", b);
            JsonArray arr = new JsonArray();
            for (Auction a : auctions.values()) {
                JsonObject o = new JsonObject();
                o.addProperty("id", a.id);
                o.addProperty("seller", a.seller.toString()); o.addProperty("sellerName", a.sellerName);
                o.add("item", enc(a.item));
                o.addProperty("minBid", a.minBid); o.addProperty("highBid", a.highBid);
                if (a.bidder != null) { o.addProperty("bidder", a.bidder.toString()); o.addProperty("bidderName", a.bidderName); }
                o.addProperty("endAt", a.endAt);
                arr.add(o);
            }
            root.add("auctions", arr);
            JsonObject pe = new JsonObject();
            pending.forEach((k, v) -> { JsonArray ja = new JsonArray(); v.forEach(s -> ja.add(enc(s))); pe.add(k.toString(), ja); });
            root.add("pending", pe);
            Files.writeString(dir.resolve("data.json"), GSON.toJson(root));
        } catch (Exception e) { e.printStackTrace(); }
    }

    static void load() {
        try {
            Files.createDirectories(dir);
            Path cf = dir.resolve("config.json");
            if (Files.exists(cf)) cfg = GSON.fromJson(Files.readString(cf), Config.class);
            else Files.writeString(cf, GSON.toJson(cfg));

            Path df = dir.resolve("data.json");
            if (!Files.exists(df)) return;
            JsonObject root = JsonParser.parseString(Files.readString(df)).getAsJsonObject();
            nextId = root.get("nextId").getAsInt();
            root.getAsJsonObject("balances").entrySet().forEach(e -> balances.put(UUID.fromString(e.getKey()), e.getValue().getAsLong()));
            for (JsonElement el : root.getAsJsonArray("auctions")) {
                JsonObject o = el.getAsJsonObject();
                Auction a = new Auction();
                a.id = o.get("id").getAsInt();
                a.seller = UUID.fromString(o.get("seller").getAsString()); a.sellerName = o.get("sellerName").getAsString();
                a.item = dec(o.get("item"));
                a.minBid = o.get("minBid").getAsLong(); a.highBid = o.get("highBid").getAsLong();
                if (o.has("bidder")) { a.bidder = UUID.fromString(o.get("bidder").getAsString()); a.bidderName = o.get("bidderName").getAsString(); }
                a.endAt = o.get("endAt").getAsLong();
                auctions.put(a.id, a);
            }
            root.getAsJsonObject("pending").entrySet().forEach(e -> {
                List<ItemStack> l = new ArrayList<>();
                e.getValue().getAsJsonArray().forEach(x -> l.add(dec(x)));
                pending.put(UUID.fromString(e.getKey()), l);
            });
        } catch (Exception e) { e.printStackTrace(); }
    }
}
