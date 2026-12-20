package gg.resona.economy.shop;

import gg.resona.core.economy.Currency;
import gg.resona.core.text.Glyphs;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Palette;
import gg.resona.core.text.Text;
import gg.resona.core.util.Formats;
import gg.resona.economy.EconomyData;
import gg.resona.economy.ShopService;
import gg.resona.economy.common.EconomyText;
import gg.resona.economy.common.ItemCodec;
import gg.resona.economy.common.Ui;
import gg.resona.item.ItemService;
import gg.resona.item.model.ItemDef;
import gg.resona.profile.PlayerSession;
import gg.resona.ui.menu.Button;
import gg.resona.ui.menu.ClickContext;
import gg.resona.ui.menu.Menu;
import gg.resona.ui.screen.Art;
import gg.resona.ui.screen.ConfirmScreen;
import gg.resona.ui.screen.Screen;
import gg.resona.ui.screen.TextInputScreen;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * Vendor window ({@code menu.bg.shop}, ART §14.2): products 1–7 · 10–16 · 19–25 · 28–34, buyback tray 37–41 (latest five),
 * 43 junk sale, 45 close (back to the caller when opened from dialogue), 46/47/51 category tabs, 48/50 pages,
 * 49 wallet, 52 buyback tab, 53 help.
 *
 * <p>Products: left click buys one unit, shift + left click a full stack, right click asks for a quantity. Clicking an
 * item in the player inventory sells it (left / shift = the whole stack, right = one). Expensive purchases and precious
 * sales go through a confirmation screen that re-checks everything when confirmed.
 */
public final class ShopMenu extends Menu {

    /** View state kept across confirmation screens. */
    public record State(int category, int page, boolean buyback) {
        public static State initial() {
            return new State(0, 0, false);
        }
    }

    static final int[] GRID = {1, 2, 3, 4, 5, 6, 7, 10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25, 28, 29, 30, 31, 32, 33, 34};
    static final int[] TRAY = {37, 38, 39, 40, 41};
    static final int JUNK = 43;
    static final int CLOSE = 45;
    static final int[] TABS = {46, 47, 51};
    static final int PREV = 48;
    static final int WALLET = 49;
    static final int NEXT = 50;
    static final int BUYBACK_TAB = 52;
    static final int HELP = 53;

    private static final Set<ClickType> PLAIN = EnumSet.of(ClickType.LEFT, ClickType.SHIFT_LEFT, ClickType.RIGHT, ClickType.SHIFT_RIGHT);

    private final ShopService shops;
    private final ItemService items;
    private final ShopDef shop;
    /** Reopens the screen this window came from (NPC dialogue); null = slot 45 closes. */
    private final Runnable exit;
    private State state;

    public ShopMenu(Player viewer, ShopService shops, ShopDef shop, State state) {
        this(viewer, shops, shop, state, null);
    }

    public ShopMenu(Player viewer, ShopService shops, ShopDef shop, State state, Runnable exit) {
        super(viewer, 6);
        this.shops = shops;
        this.items = shops.items();
        this.shop = shop;
        this.exit = exit;
        int cat = Math.clamp(state.category(), 0, Math.max(0, shop.categories().size() - 1));
        this.state = new State(cat, Math.max(0, state.page()), state.buyback() && shop.buys());
    }

    @Override
    protected Component title() {
        Component text = Messages.get("economy.shop.title", Text.ph("name", Text.escape(shop.name())));
        return Glyphs.has("menu.bg.shop") ? Menu.title("menu.bg.shop", text) : text.colorIfAbsent(Palette.DARK);
    }

    private PlayerSession session() {
        return shops.plugin().sessions().active(viewer);
    }

    private void reopen(State next) {
        PlayerSession s = session();
        if (s == null) {
            viewer.closeInventory();
            return;
        }
        ShopDef fresh = shops.shop(shop.id()).orElse(null);
        if (fresh == null) {
            viewer.closeInventory();
            return;
        }
        new ShopMenu(viewer, shops, fresh, next, exit).open();
    }

    // ------------------------------------------------------------------ render

    @Override
    protected void render() {
        PlayerSession s = session();
        if (s == null) return;
        if (state.buyback()) renderBuybackGrid(s);
        else renderProducts(s);
        renderTray(s);
        renderFrame(s);
    }

    private List<ShopEntry> entries() {
        return shop.categories().isEmpty() ? List.of() : shop.categories().get(state.category()).entries();
    }

    private int pages(int size) {
        return Math.max(1, (size + GRID.length - 1) / GRID.length);
    }

    private void renderProducts(PlayerSession s) {
        List<ShopEntry> list = entries();
        int pages = pages(list.size());
        int page = Math.min(state.page(), pages - 1);
        if (page != state.page()) state = new State(state.category(), page, false);
        int from = page * GRID.length;
        for (int i = 0; i < GRID.length && from + i < list.size(); i++) {
            ShopEntry e = list.get(from + i);
            ItemStack icon = productIcon(s, e);
            if (icon == null) continue;
            set(GRID[i], Button.of(icon, ctx -> productClick(ctx, e)));
        }
        renderPaging(page, pages);
    }

    private void renderPaging(int page, int pages) {
        if (page > 0) {
            set(PREV, Button.of(Ui.icon("gui/arrow_prev", Material.ARROW, Ui.line("economy.ui.prev"), List.of()), ctx -> {
                if (plain(ctx)) reopen(new State(state.category(), page - 1, state.buyback()));
            }));
        }
        if (page + 1 < pages) {
            set(NEXT, Button.of(Ui.icon("gui/arrow_next", Material.ARROW, Ui.line("economy.ui.next"), List.of()), ctx -> {
                if (plain(ctx)) reopen(new State(state.category(), page + 1, state.buyback()));
            }));
        }
    }

    private ItemStack productIcon(PlayerSession s, ShopEntry e) {
        ItemDef def = items.def(e.itemId()).orElse(null);
        if (def == null) return null;
        ItemStack base;
        int ilvl = 1;
        if (e.gear()) {
            ilvl = shops.itemLevel(s, e);
            base = shops.preview(shop, e, def, ilvl);
        } else {
            base = items.create(def.id(), e.amount());
        }
        List<Component> lore = new ArrayList<>();
        Price unit = e.unitPrice(ilvl);
        boolean afford = shops.canAfford(s, unit);
        lore.add(Ui.line(afford ? "economy.shop.lore.price" : "economy.shop.lore.price_short", Text.ph("price", Ui.price(unit))));
        if (!e.gear() && e.amount() > 1) lore.add(Ui.line("economy.shop.lore.bundle", Text.ph("count", e.amount())));
        if (e.gear()) lore.add(Ui.line("economy.shop.lore.gear_roll", Text.ph("ilvl", ilvl)));
        int remaining = shops.remaining(s, shop, e);
        if (e.limit() != null) {
            String when = ShopService.until(shops.nextReset(e));
            lore.add(Ui.line(remaining > 0 ? "economy.shop.lore.limit" : "economy.shop.lore.limit_out",
                    Text.ph("left", remaining), Text.ph("max", e.limit().amount()),
                    Text.ph("period", Messages.get("economy.shop.period." + e.limit().period().id())),
                    Text.ph("reset", when)));
        }
        lore.addAll(requirementLines(s, e.requirement()));
        lore.add(Component.empty());
        String unmet = shops.unmetRequirement(s, e.requirement());
        if (unmet != null) {
            lore.add(Ui.line("economy.shop.lore.locked", Text.ph("reason", Messages.get("economy.shop.refuse." + unmet))));
        } else if (remaining <= 0) {
            lore.add(Ui.line("economy.shop.lore.sold_out"));
        } else {
            lore.add(Ui.line("economy.shop.lore.click_one"));
            if (!e.gear() && def.stackSize() / e.amount() > 1) {
                lore.add(Ui.line("economy.shop.lore.click_stack", Text.ph("count", (def.stackSize() / e.amount()) * e.amount())));
            }
            lore.add(Ui.line("economy.shop.lore.click_quantity"));
        }
        return Ui.display(base, items, viewer, lore);
    }

    private List<Component> requirementLines(PlayerSession s, Requirement r) {
        List<Component> out = new ArrayList<>();
        if (r.minLevel() > 1) {
            out.add(Ui.line(s.level() >= r.minLevel() ? "economy.shop.lore.req_level" : "economy.shop.lore.req_level_unmet",
                    Text.ph("level", r.minLevel())));
        }
        if (!r.classes().isEmpty()) {
            List<String> names = new ArrayList<>();
            for (String c : r.classes()) names.add(EconomyText.className(c));
            boolean ok = s.classId() != null && r.classes().contains(s.classId());
            out.add(Ui.line(ok ? "economy.shop.lore.req_class" : "economy.shop.lore.req_class_unmet",
                    Text.ph("classes", String.join(", ", names))));
        }
        if (r.faction() != null) {
            ShopService.ReputationHook hook = shops.reputationHook();
            Component faction = hook != null ? hook.factionName(r.faction()) : EconomyText.factionName(r.faction());
            boolean ok = hook != null && hook.meets(s, r.faction(), r.rank());
            out.add(Ui.line(ok ? "economy.shop.lore.req_rep" : "economy.shop.lore.req_rep_unmet",
                    Text.ph("faction", faction), Text.ph("rank", r.rank())));
        }
        return out;
    }

    private void renderBuybackGrid(PlayerSession s) {
        List<EconomyData.Sold> list = shops.buyback(s);
        for (int i = 0; i < GRID.length && i < list.size(); i++) {
            EconomyData.Sold e = list.get(i);
            ItemStack icon = buybackIcon(s, e);
            if (icon != null) set(GRID[i], Button.of(icon, ctx -> buybackClick(ctx, e)));
        }
    }

    private void renderTray(PlayerSession s) {
        if (!shop.buys()) return;
        List<EconomyData.Sold> list = shops.buyback(s);
        for (int i = 0; i < TRAY.length && i < list.size(); i++) {
            EconomyData.Sold e = list.get(i);
            ItemStack icon = buybackIcon(s, e);
            if (icon != null) set(TRAY[i], Button.of(icon, ctx -> buybackClick(ctx, e)));
        }
        // empty tray wells explain themselves on hover (an invisible tooltip carrier; ART §17.1)
        for (int i = list.size(); i < TRAY.length; i++) {
            set(TRAY[i], Button.display(gg.resona.ui.screen.Art.blank(Ui.line("economy.shop.buyback_empty.name"),
                    List.of(Ui.line("economy.shop.buyback_empty.lore", Text.ph("count", TRAY.length))))));
        }
    }

    private ItemStack buybackIcon(PlayerSession s, EconomyData.Sold e) {
        ItemStack stack = ItemCodec.fromBase64(e.item, "buyback");
        if (stack == null) return null;
        boolean afford = shops.wallet().has(s, Currency.GOLD, e.gold);
        List<Component> lore = new ArrayList<>();
        lore.add(Ui.line(afford ? "economy.shop.lore.buyback_price" : "economy.shop.lore.buyback_price_short",
                Text.ph("price", Ui.amount(Currency.GOLD, e.gold))));
        lore.add(Ui.line("economy.shop.lore.buyback_ago", Text.ph("ago", Formats.duration((System.currentTimeMillis() - e.soldAt) / 1000))));
        lore.add(Component.empty());
        lore.add(Ui.line("economy.shop.lore.buyback_click"));
        return Ui.display(stack, items, viewer, lore);
    }

    private void renderFrame(PlayerSession s) {
        set(CLOSE, Ui.closeOrBack(viewer, exit));
        if (shop.categories().size() > 1) {
            for (int i = 0; i < shop.categories().size() && i < TABS.length; i++) {
                ShopCategory c = shop.categories().get(i);
                boolean current = !state.buyback() && i == state.category();
                int idx = i;
                List<Component> lore = List.of(Ui.line(current ? "economy.ui.tab_current" : "economy.ui.tab_open"));
                ItemStack icon = Ui.icon(c.icon(), Material.CHEST, Text.item(c.name()), lore, current);
                set(TABS[i], Button.of(icon, ctx -> {
                    if (plain(ctx) && !current) reopen(new State(idx, 0, false));
                }));
            }
        }
        if (shop.buys()) {
            int n = shops.buyback(s).size();
            List<Component> lore = new ArrayList<>(Ui.lines("economy.shop.buyback_tab.lore", Text.ph("count", n),
                    Text.ph("max", shops.config().shop().buybackSize())));
            lore.add(Component.empty());
            lore.add(Ui.line(state.buyback() ? "economy.ui.tab_current" : "economy.ui.tab_open"));
            set(BUYBACK_TAB, Button.of(Ui.icon("gui/shop/buyback", Material.HOPPER, Ui.line("economy.shop.buyback_tab.name"), lore,
                    state.buyback()), ctx -> {
                if (plain(ctx) && !state.buyback()) reopen(new State(state.category(), 0, true));
            }));
            renderJunk(s);
        }
        List<Component> wl = new ArrayList<>();
        Set<Currency> used = EnumSet.of(Currency.GOLD);
        for (ShopCategory c : shop.categories()) for (ShopEntry e : c.entries()) {
            used.addAll(e.price().amounts().keySet());
            used.addAll(e.pricePerLevel().amounts().keySet());
        }
        for (Currency c : used) wl.add(Ui.line("economy.shop.wallet_line", Text.ph("amount", Ui.amount(c, shops.wallet().balance(s, c)))));
        if (!shop.greeting().isEmpty()) {
            wl.add(Component.empty());
            wl.add(Text.item(shop.greeting()));
        }
        set(WALLET, Button.display(Ui.currencyPile(Currency.GOLD, Ui.line("economy.shop.wallet"), wl)));
        set(HELP, Button.display(Ui.icon("gui/info", Material.BOOK, Ui.line("economy.shop.help.name"),
                Ui.lines(shop.buys() ? "economy.shop.help.lore" : "economy.shop.help.lore_no_buy"))));
    }

    private void renderJunk(PlayerSession s) {
        EconomyData.Prefs prefs = s.account().data().get(EconomyData.PREFS);
        List<ShopService.JunkItem> junk = shops.junk(viewer, shop, prefs.junkCommon, prefs.junkUncommon);
        long gold = junk.stream().mapToLong(ShopService.JunkItem::gold).sum();
        List<Component> lore = new ArrayList<>(Ui.lines("economy.shop.junk.lore", Text.ph("count", junk.size()),
                Text.ph("gold", Ui.amount(Currency.GOLD, gold)), Text.ph("filter", JunkScreen.filterText(prefs))));
        set(JUNK, Button.of(Ui.icon("gui/shop/sell_junk", Material.GOLD_NUGGET, Ui.line("economy.shop.junk.name"), lore), ctx -> {
            if (plain(ctx)) new JunkScreen(viewer, shops, shop, state, exit).show();
        }));
    }

    // ------------------------------------------------------------------ clicks

    private static boolean plain(ClickContext ctx) {
        return PLAIN.contains(ctx.click());
    }

    private void productClick(ClickContext ctx, ShopEntry e) {
        if (!plain(ctx)) return;
        PlayerSession s = session();
        if (s == null) return;
        ItemDef def = items.def(e.itemId()).orElse(null);
        if (def == null) return;
        if (ctx.click() == ClickType.RIGHT || ctx.click() == ClickType.SHIFT_RIGHT) {
            askQuantity(s, e, def);
            return;
        }
        int units = 1;
        if (ctx.click() == ClickType.SHIFT_LEFT && !e.gear()) {
            int perStack = Math.max(1, def.stackSize() / e.amount());
            units = Math.max(1, Math.min(perStack, shops.maxUnits(s, shop, e)));
        }
        attempt(s, e, def, units);
    }

    private void askQuantity(PlayerSession s, ShopEntry e, ItemDef def) {
        int max = shops.maxUnits(s, shop, e);
        if (max < 1) {
            refuse(shops.check(s, shop, e, 1));
            return;
        }
        State back = state;
        TextInputScreen.builder(viewer)
                .title(Messages.get("economy.shop.quantity.title"))
                .label(Messages.get("economy.shop.quantity.label"))
                .prompt(Messages.get("economy.shop.quantity.prompt", Text.ph("item", Text.escape(def.name())), Text.ph("max", max),
                        Text.ph("price", Ui.price(shops.unitPrice(s, e)))))
                .subject(Ui.display(e.gear() ? items.create(def.id(), 1) : items.create(def.id(), e.amount()), items, viewer, List.of()))
                .coverInventory(false)
                .validator(t -> {
                    Integer n = EconomyText.parseCount(t);
                    if (n == null) return Messages.get("economy.input.not_number");
                    if (n < 1 || n > max) return Messages.get("economy.input.range", Text.ph("min", 1), Text.ph("max", max));
                    return null;
                })
                .onSubmit((p, t) -> {
                    PlayerSession now = session();
                    Integer n = EconomyText.parseCount(t);
                    if (now == null || n == null) return;
                    attempt(now, e, def, n);
                })
                .onCancel(p -> reopen(back))
                .build().show();
    }

    /** Shows this shop again: redrawn in place when it is still open, reopened after another screen. */
    private void back() {
        if (viewer.getOpenInventory().getTopInventory().getHolder(false) == this) refresh();
        else reopen(state);
    }

    /** Buys right away or after a confirmation screen. */
    private void attempt(PlayerSession s, ShopEntry e, ItemDef def, int units) {
        ShopService.Result r = shops.check(s, shop, e, units);
        if (!r.ok()) {
            refuse(r);
            back();
            return;
        }
        Price total = shops.total(s, e, units);
        State back = state;
        if (!shops.needsConfirm(total)) {
            ShopService.Result done = shops.buy(viewer, shop.id(), e.id(), units);
            if (!done.ok()) refuse(done);
            back();
            return;
        }
        int count = e.gear() ? units : units * e.amount();
        ConfirmScreen.builder(viewer)
                .frame(Screen.Frame.INVENTORY)
                .title(Messages.get("economy.shop.confirm.title"))
                .icon(Ui.display(items.create(def.id(), e.gear() ? 1 : Math.min(def.stackSize(), count)), items, viewer, List.of()))
                .heading(Messages.get("economy.shop.confirm.heading", Text.ph("item", Text.escape(def.name())), Text.ph("count", count)))
                .body(Messages.get("economy.shop.confirm.body", Text.ph("price", Ui.price(total))))
                .confirm(Messages.get("economy.shop.confirm.ok"), Art.Style.PRIMARY, p -> {
                    ShopService.Result done = shops.buy(p, shop.id(), e.id(), units);
                    if (!done.ok()) refuse(done);
                    reopen(back);
                })
                .cancel(Messages.get("economy.ui.cancel"), p -> reopen(back))
                .build().show();
    }

    private void refuse(ShopService.Result r) {
        Messages.send(viewer, "economy.shop.refuse_msg", Text.ph("reason", Messages.get("economy.shop.refuse." + r.reason())));
        viewer.playSound(Sound.sound(org.bukkit.Sound.BLOCK_NOTE_BLOCK_BASS, Sound.Source.MASTER, 0.5f, 0.7f));
    }

    private void buybackClick(ClickContext ctx, EconomyData.Sold e) {
        if (!plain(ctx)) return;
        ShopService.Result r = shops.buyBack(viewer, e.token);
        if (!r.ok()) refuse(r);
        refresh();
    }

    @Override
    protected void onPlayerInventoryClick(ClickContext ctx, int slot, ItemStack item) {
        if (!plain(ctx) || item == null || item.isEmpty()) return;
        PlayerSession s = session();
        if (s == null) return;
        String why = shops.sellRefusal(viewer, shop, slot, item);
        if (why != null) {
            refuse(new ShopService.Result(false, why));
            return;
        }
        int amount = ctx.click() == ClickType.RIGHT || ctx.click() == ClickType.SHIFT_RIGHT ? 1 : item.getAmount();
        long gold = shops.sellPrice(shop, item, amount);
        State back = state;
        if (!shops.sellNeedsConfirm(item, gold)) {
            shops.sell(viewer, shop.id(), slot, item, amount);
            refresh();
            return;
        }
        ItemStack snapshot = item.clone();
        ConfirmScreen.builder(viewer)
                .frame(Screen.Frame.INVENTORY)
                .title(Messages.get("economy.shop.sell_confirm.title"))
                .icon(Ui.display(snapshot, items, viewer, List.of()))
                .heading(Messages.get("economy.shop.sell_confirm.heading", Text.ph("item", Ui.name(snapshot)), Text.ph("count", amount)))
                .body(Messages.get("economy.shop.sell_confirm.body", Text.ph("gold", Ui.amount(Currency.GOLD, gold))))
                .note(Messages.get("economy.shop.sell_confirm.note", Text.ph("max", shops.config().shop().buybackSize())))
                .confirm(Messages.get("economy.shop.sell_confirm.ok"), Art.Style.DANGER, p -> {
                    shops.sell(p, shop.id(), slot, snapshot, amount);
                    reopen(back);
                })
                .cancel(Messages.get("economy.ui.cancel"), p -> reopen(back))
                .build().show();
    }
}
