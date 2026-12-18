package de.itzrizzy.hugoauction;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;

import java.util.*;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/** Chest-GUI Design - ItzRizzy's Auction Mod */
public class AuctionGui {
    static final int[] INNER = new int[28];
    static {
        int i = 0;
        for (int r = 1; r <= 4; r++) for (int c = 1; c <= 7; c++) INNER[i++] = r * 9 + c;
    }

    // ------------------------------------------------------------ Menu
    public static class Menu extends ChestMenu {
        final int rows;
        final SimpleContainer box;
        final Map<Integer, BiConsumer<ServerPlayer, ClickType>> actions = new HashMap<>();
        Consumer<Menu> builder;
        boolean live = false;
        int page = 0;

        Menu(int id, Inventory inv, SimpleContainer box, int rows) {
            super(rows == 6 ? MenuType.GENERIC_9x6 : MenuType.GENERIC_9x3, id, inv, box, rows);
            this.box = box; this.rows = rows;
        }

        void set(int slot, ItemStack stack, BiConsumer<ServerPlayer, ClickType> action) {
            box.setItem(slot, stack);
            if (action != null) actions.put(slot, action);
        }

        void refresh() {
            box.clearContent(); actions.clear();
            builder.accept(this);
            broadcastChanges();
        }

        @Override
        public void clicked(int slot, int button, ClickType type, Player player) {
            if (slot >= 0 && slot < rows * 9 && player instanceof ServerPlayer sp) {
                BiConsumer<ServerPlayer, ClickType> a = actions.get(slot);
                lastButton = button;
                if (a != null) a.accept(sp, type);
            }
            // Nichts darf aus dem Menü genommen werden -> Client wieder synchronisieren
            if (player.containerMenu == this) { setCarried(ItemStack.EMPTY); sendAllDataToRemote(); }
        }

        @Override
        public ItemStack quickMoveStack(Player player, int index) { return ItemStack.EMPTY; }
    }

    static void open(ServerPlayer p, Component title, int rows, int page, boolean live, Consumer<Menu> builder) {
        SimpleContainer box = new SimpleContainer(rows * 9);
        p.openMenu(new SimpleMenuProvider((id, inv, pl) -> {
            Menu m = new Menu(id, inv, box, rows);
            m.builder = builder; m.live = live; m.page = page;
            builder.accept(m);
            return m;
        }, title));
    }

    // ------------------------------------------------------------ Item helpers
    static Component plain(String s, ChatFormatting f) {
        return Component.literal(s).withStyle(f).withStyle(st -> st.withItalic(false));
    }

    static ItemStack named(Item item, Component name, Component... lore) {
        ItemStack s = new ItemStack(item);
        s.set(DataComponents.CUSTOM_NAME, name);
        if (lore.length > 0) s.set(DataComponents.LORE, new ItemLore(List.of(lore)));
        return s;
    }

    static ItemStack pane(Item item) { return named(item, Component.literal(" ")); }

    static void frame(Menu m, int rows) {
        ItemStack dark = pane(Items.BLACK_STAINED_GLASS_PANE), gold = pane(Items.ORANGE_STAINED_GLASS_PANE);
        for (int i = 0; i < rows * 9; i++) {
            boolean edge = i < 9 || i >= (rows - 1) * 9 || i % 9 == 0 || i % 9 == 8;
            if (edge) m.set(i, (i < 9 || i >= (rows - 1) * 9) && (i % 2 == 0) ? gold.copy() : dark.copy(), null);
        }
    }

    // ------------------------------------------------------------ Browse
    static void openBrowse(ServerPlayer p, int page) {
        Component title = Component.literal("★ ItzRizzy's Auctions ★").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD);
        open(p, title, 6, page, true, m -> buildBrowse(m, p));
    }

    static void buildBrowse(Menu m, ServerPlayer viewer) {
        frame(m, 6);
        List<AuctionMod.Auction> all = new ArrayList<>(AuctionMod.auctions.values());
        all.sort(Comparator.comparingLong(a -> a.endAt));
        int pages = Math.max(1, (all.size() + INNER.length - 1) / INNER.length);
        m.page = Math.max(0, Math.min(m.page, pages - 1));

        m.set(4, named(Items.NETHER_STAR, plain("ItzRizzy's Auction Mod", ChatFormatting.GOLD),
            plain("Made by " + AuctionMod.MADE_BY, ChatFormatting.GRAY),
            plain("Aktive Auktionen: " + all.size(), ChatFormatting.YELLOW)), null);

        long now = System.currentTimeMillis();
        int start = m.page * INNER.length;
        for (int i = 0; i < INNER.length && start + i < all.size(); i++) {
            AuctionMod.Auction a = all.get(start + i);
            boolean own = a.seller.equals(viewer.getUUID());
            long left = a.endAt - now;
            ItemStack show = a.item.copy();

            List<Component> lore = new ArrayList<>(show.getOrDefault(DataComponents.LORE, ItemLore.EMPTY).lines());
            lore.add(Component.literal(" "));
            lore.add(plain("──────────────", ChatFormatting.DARK_GRAY));
            lore.add(plain("Auktion #" + a.id + (own ? "  (Deine)" : ""), ChatFormatting.GOLD));
            lore.add(plain("Verkäufer: " + a.sellerName, ChatFormatting.GRAY));
            if (a.bidder == null) lore.add(plain("Mindestgebot: " + AuctionMod.money(a.minBid), ChatFormatting.YELLOW));
            else {
                lore.add(plain("Höchstgebot: " + AuctionMod.money(a.highBid), ChatFormatting.GREEN));
                lore.add(plain("Von: " + a.bidderName, ChatFormatting.GRAY));
            }
            lore.add(plain("Endet in: " + AuctionMod.fmtTime(left), left < 60_000 ? ChatFormatting.RED : ChatFormatting.AQUA));
            lore.add(plain("──────────────", ChatFormatting.DARK_GRAY));
            if (own) {
                lore.add(plain("Rechtsklick: Abbrechen (nur ohne Gebot)", ChatFormatting.RED));
            } else {
                long next = a.bidder == null ? a.minBid : a.highBid + AuctionMod.cfg.minIncrement;
                lore.add(plain("Linksklick: Bieten (" + AuctionMod.money(next) + ")", ChatFormatting.GREEN));
                lore.add(plain("Rechtsklick: Eigenes Gebot", ChatFormatting.YELLOW));
            }
            show.set(DataComponents.LORE, new ItemLore(lore));

            final int id = a.id;
            m.set(INNER[i], show, (sp, click) -> {
                AuctionMod.Auction cur = AuctionMod.auctions.get(id);
                if (cur == null) { m.refresh(); return; }
                if (cur.seller.equals(sp.getUUID())) {
                    if (lastButton == 1) { AuctionMod.cancel(sp, id); m.refresh(); }
                    return;
                }
                if (lastButton == 1) {
                    sp.closeContainer();
                    sp.sendSystemMessage(Component.literal("[Auktion #" + id + "] ").withStyle(ChatFormatting.GOLD)
                        .append(Component.literal("[Eigenes Gebot eingeben]").withStyle(Style.EMPTY.withColor(ChatFormatting.GREEN).withBold(true)
                            .withClickEvent(new ClickEvent.SuggestCommand("/auction bid " + id + " ")))));
                } else {
                    long next = cur.bidder == null ? cur.minBid : cur.highBid + AuctionMod.cfg.minIncrement;
                    openConfirm(sp, id, next, m.page);
                }
            });
        }
        if (all.isEmpty())
            m.set(22, named(Items.BARRIER, plain("Keine aktiven Auktionen", ChatFormatting.RED),
                plain("Starte eine mit /auction create", ChatFormatting.GRAY)), null);

        final int pg = m.page;
        if (pg > 0) m.set(45, named(Items.ARROW, plain("◀ Vorherige Seite", ChatFormatting.YELLOW)), (sp, c) -> { m.page--; m.refresh(); });
        if (pg < pages - 1) m.set(53, named(Items.ARROW, plain("Nächste Seite ▶", ChatFormatting.YELLOW)), (sp, c) -> { m.page++; m.refresh(); });
        m.set(48, named(Items.PAPER, plain("Seite " + (pg + 1) + " / " + pages, ChatFormatting.WHITE)), null);
        m.set(49, named(Items.WRITABLE_BOOK, plain("＋ Auktion erstellen", ChatFormatting.GREEN),
            plain("Halte ein Item in der Hand und", ChatFormatting.GRAY),
            plain("klicke hier, dann Mindestgebot + Dauer", ChatFormatting.GRAY)),
            (sp, c) -> {
                sp.closeContainer();
                sp.sendSystemMessage(Component.literal("[Auktion] ").withStyle(ChatFormatting.GOLD)
                    .append(Component.literal("[Hier klicken: Auktion erstellen]").withStyle(Style.EMPTY.withColor(ChatFormatting.GREEN).withBold(true)
                        .withClickEvent(new ClickEvent.SuggestCommand("/auction create ")))));
                sp.sendSystemMessage(Component.literal("Format: /auction create <mindestgebot> <dauer>  z.B. 5000 10m").withStyle(ChatFormatting.GRAY));
            });
        m.set(50, named(Items.GOLD_INGOT, plain("Kontostand", ChatFormatting.GOLD),
            plain(AuctionMod.money(AuctionMod.bal(viewer.getUUID())), ChatFormatting.YELLOW)), null);
    }

    // ------------------------------------------------------------ Confirm
    static void openConfirm(ServerPlayer p, int id, long amount, int backPage) {
        Component title = Component.literal("Gebot bestätigen").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD);
        open(p, title, 3, backPage, false, m -> {
            AuctionMod.Auction a = AuctionMod.auctions.get(id);
            for (int i = 0; i < 27; i++) m.set(i, pane(Items.GRAY_STAINED_GLASS_PANE), null);
            if (a == null) {
                m.set(13, named(Items.BARRIER, plain("Auktion nicht mehr verfügbar", ChatFormatting.RED)), (sp, c) -> openBrowse(sp, backPage));
                return;
            }
            ItemStack show = a.item.copy();
            show.set(DataComponents.LORE, new ItemLore(List.of(
                plain("Auktion #" + id + " von " + a.sellerName, ChatFormatting.GRAY),
                plain("Dein Gebot: " + AuctionMod.money(amount), ChatFormatting.GREEN))));
            m.set(13, show, null);
            m.set(11, named(Items.LIME_STAINED_GLASS_PANE, plain("✔ Bestätigen", ChatFormatting.GREEN),
                plain("Biete " + AuctionMod.money(amount), ChatFormatting.YELLOW)),
                (sp, c) -> { AuctionMod.bid(sp, id, amount); openBrowse(sp, backPage); });
            m.set(15, named(Items.RED_STAINED_GLASS_PANE, plain("✘ Abbrechen", ChatFormatting.RED)),
                (sp, c) -> openBrowse(sp, backPage));
        });
    }

    // Mausbutton des letzten Klicks (0 = links, 1 = rechts)
    static int lastButton = 0;
}
