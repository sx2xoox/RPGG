package gg.resona.economy.market;

import gg.resona.core.economy.Currency;
import gg.resona.core.text.Glyphs;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Palette;
import gg.resona.core.text.Text;
import gg.resona.core.util.Formats;
import gg.resona.economy.EconomyData;
import gg.resona.economy.MarketService;
import gg.resona.economy.common.EconomyText;
import gg.resona.economy.common.Ui;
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
import java.util.List;

/**
 * Market window ({@code menu.bg.market}, ART §14.2): category tabs 0 · 9 · 18 · 27 · 36, listings in columns 2–8 of
 * rows 0–4 (35 per page), 45 close, 46 my listings, 47 sell mode, 48/50 pages, 49 filter, 51 sort, 53 help.
 * In sell mode, clicking an inventory item starts a listing (price input, then a confirmation with fee and payout).
 */
public final class MarketMenu extends Menu {

    /** What the grid shows. */
    public enum Mode { BROWSE, MINE, SELL }

    /** Window state kept between screens and opens. */
    public record State(MarketFilter filter, int page, Mode mode) {
        public static State initial(MarketFilter f) {
            return new State(f, 0, Mode.BROWSE);
        }

        State page(int p) {
            return new State(filter, Math.max(0, p), mode);
        }

        State mode(Mode m) {
            return new State(filter, 0, m);
        }

        State filter(MarketFilter f) {
            return new State(f, 0, Mode.BROWSE);
        }
    }

    static final int[] TABS = {0, 9, 18, 27, 36};
    static final int CLOSE = 45;
    static final int MINE = 46;
    static final int SELL = 47;
    static final int PREV = 48;
    static final int FILTER = 49;
    static final int NEXT = 50;
    static final int SORT = 51;
    static final int HELP = 53;
    static final int PER_PAGE = 35;

    private final MarketService market;
    private State state;
    /** Reopens the screen this window came from (the hub); null = slot 45 closes. Kept across modes and filters. */
    private final Runnable exit;

    public MarketMenu(Player viewer, MarketService market, State state) {
        this(viewer, market, state, null);
    }

    public MarketMenu(Player viewer, MarketService market, State state, Runnable exit) {
        super(viewer, 6);
        this.market = market;
        this.state = state;
        this.exit = exit;
    }

    static int gridSlot(int i) {
        return (i / 7) * 9 + 2 + (i % 7);
    }

    @Override
    protected Component title() {
        Component text = Messages.get("economy.market.title." + state.mode().name().toLowerCase(java.util.Locale.ROOT));
        return Glyphs.has("menu.bg.market") ? Menu.title("menu.bg.market", text) : text.colorIfAbsent(Palette.DARK);
    }

    private PlayerSession session() {
        return market.plugin().sessions().active(viewer);
    }

    private void go(State next) {
        market.remember(viewer, next);
        if (viewer.isOnline()) new MarketMenu(viewer, market, next, exit).open();
    }

    private static boolean plain(ClickContext ctx) {
        ClickType c = ctx.click();
        return c == ClickType.LEFT || c == ClickType.SHIFT_LEFT || c == ClickType.RIGHT || c == ClickType.SHIFT_RIGHT;
    }

    @Override
    protected void render() {
        PlayerSession s = session();
        if (s == null) return;
        market.remember(viewer, state);
        List<Listing> list = state.mode() == Mode.BROWSE ? market.browse(state.filter()) : market.mine(s.character().id());
        int pages = Math.max(1, (list.size() + PER_PAGE - 1) / PER_PAGE);
        if (state.page() >= pages) state = state.page(pages - 1);
        int from = state.page() * PER_PAGE;
        for (int i = 0; i < PER_PAGE && from + i < list.size(); i++) {
            Listing l = list.get(from + i);
            set(gridSlot(i), listingButton(s, l));
        }
        if (list.isEmpty()) {
            String key = state.mode() == Mode.BROWSE ? (state.filter().narrowed() ? "economy.market.empty.filtered" : "economy.market.empty.browse")
                    : state.mode() == Mode.SELL ? "economy.market.empty.sell" : "economy.market.empty.mine";
            set(22, Button.display(Ui.icon("gui/slot_empty", Material.PAPER, Ui.line(key + "_name"), Ui.lines(key + "_lore"))));
        }
        renderTabs();
        renderBar(s, pages);
    }

    private static final String[] TAB_MODELS = {"gui/market/tab_all", "gui/market/tab_weapon", "gui/market/tab_armor",
            "gui/market/tab_accessory", "gui/market/tab_other"};
    private static final Material[] TAB_FALLBACK = {Material.CHEST, Material.IRON_SWORD, Material.IRON_CHESTPLATE, Material.GOLD_NUGGET,
            Material.PAPER};

    private void renderTabs() {
        MarketFilter.Tab[] tabs = MarketFilter.Tab.values();
        for (int i = 0; i < tabs.length && i < TABS.length; i++) {
            MarketFilter.Tab t = tabs[i];
            boolean cur = state.mode() == Mode.BROWSE && state.filter().tab() == t;
            ItemStack icon = Ui.icon(TAB_MODELS[i], TAB_FALLBACK[i], Ui.line("economy.market.tab." + t.id()),
                    List.of(Ui.line(cur ? "economy.ui.tab_current" : "economy.ui.tab_open")), cur);
            set(TABS[i], Button.of(icon, ctx -> {
                if (plain(ctx) && !cur) go(new State(state.filter().withTab(t), 0, Mode.BROWSE));
            }));
        }
    }

    private ItemStack listingIcon(PlayerSession s, Listing l, List<Component> extra) {
        ItemStack real = market.item(l);
        if (real.isEmpty()) return Ui.icon("gui/info", Material.BARRIER, Ui.line("economy.market.broken"), extra);
        List<Component> lore = new ArrayList<>();
        boolean afford = market.wallet().has(s, Currency.GOLD, l.price());
        lore.add(Ui.line(afford ? "economy.market.lore.price" : "economy.market.lore.price_short", Text.ph("price", Ui.amount(Currency.GOLD, l.price()))));
        if (l.amount() > 1) lore.add(Ui.line("economy.market.lore.unit", Text.ph("price", Ui.amount(Currency.GOLD, l.unitPrice()))));
        long[] med = market.median(l.historyKey());
        if (med[0] > 0) {
            lore.add(Ui.line("economy.market.lore.median", Text.ph("price", Ui.amount(Currency.GOLD, med[0])), Text.ph("count", med[1])));
        } else {
            lore.add(Ui.line("economy.market.lore.no_median"));
        }
        lore.add(Ui.line("economy.market.lore.seller", Text.ph("name", EconomyText.safe(l.sellerName()))));
        lore.add(Ui.line("economy.market.lore.left", Text.ph("left", EconomyText.span(l.expiresAt() - System.currentTimeMillis()))));
        lore.addAll(extra);
        return Ui.display(real, market.items(), viewer, lore);
    }

    private Button listingButton(PlayerSession s, Listing l) {
        boolean own = l.seller().equals(s.account().uuid());
        boolean mineChar = l.sellerChar() == s.character().id();
        List<Component> extra = new ArrayList<>();
        extra.add(Component.empty());
        if (mineChar) extra.add(Ui.line("economy.market.lore.click_cancel"));
        else if (own) extra.add(Ui.line("economy.market.lore.own_other"));
        else extra.add(Ui.line("economy.market.lore.click_buy"));
        ItemStack icon = listingIcon(s, l, extra);
        return Button.of(icon, ctx -> {
            if (!plain(ctx) || market.busy(viewer)) return;
            if (mineChar) confirmCancel(l);
            else if (!own) confirmBuy(l);
        });
    }

    private void renderBar(PlayerSession s, int pages) {
        set(CLOSE, Ui.closeOrBack(viewer, exit));

        int mineCount = market.activeCount(s.character().id());
        int max = market.config().market().maxListings();
        boolean inMine = state.mode() == Mode.MINE;
        set(MINE, Button.of(Ui.icon("gui/market/my_listings", Material.BOOKSHELF, Ui.line("economy.market.mine.name"),
                Ui.lines("economy.market.mine.lore", Text.ph("count", mineCount), Text.ph("max", max)), inMine), ctx -> {
            if (plain(ctx)) go(state.mode(inMine ? Mode.BROWSE : Mode.MINE));
        }));
        boolean selling = state.mode() == Mode.SELL;
        set(SELL, Button.of(Ui.icon("gui/market/sell", Material.WRITABLE_BOOK, Ui.line(selling ? "economy.market.sell.name_on" : "economy.market.sell.name"),
                Ui.lines(selling ? "economy.market.sell.lore_on" : "economy.market.sell.lore",
                        Text.ph("fee", Formats.percent(market.config().market().listingFee())),
                        Text.ph("tax", Formats.percent(market.config().market().saleTax())),
                        Text.ph("hours", market.config().market().durationHours()), Text.ph("count", mineCount), Text.ph("max", max)), selling),
                ctx -> {
                    if (plain(ctx)) go(state.mode(selling ? Mode.BROWSE : Mode.SELL));
                }));

        int page = state.page();
        if (page > 0) {
            set(PREV, Button.of(Ui.icon("gui/arrow_prev", Material.ARROW, Ui.line("economy.ui.prev"), List.of()), ctx -> {
                if (plain(ctx)) go(state.page(page - 1));
            }));
        }
        if (page + 1 < pages) {
            set(NEXT, Button.of(Ui.icon("gui/arrow_next", Material.ARROW, Ui.line("economy.ui.next"), List.of()), ctx -> {
                if (plain(ctx)) go(state.page(page + 1));
            }));
        }

        MarketFilter f = state.filter();
        List<Component> fl = new ArrayList<>();
        fl.add(Ui.line("economy.market.filter.page", Text.ph("page", page + 1), Text.ph("pages", pages)));
        fl.addAll(MarketFilterScreen.summary(f, market));
        fl.add(Component.empty());
        fl.add(Ui.line("economy.market.filter.click"));
        if (f.narrowed()) fl.add(Ui.line("economy.market.filter.click_clear"));
        set(FILTER, Button.of(Ui.icon("gui/market/filter", Material.SPYGLASS, Ui.line("economy.market.filter.name"), fl, f.narrowed()), ctx -> {
            if (!plain(ctx)) return;
            if ((ctx.click() == ClickType.RIGHT || ctx.click() == ClickType.SHIFT_RIGHT) && f.narrowed()) {
                go(state.filter(f.cleared()));
                return;
            }
            new MarketFilterScreen(viewer, market, state.filter(f), exit).show();
        }));

        set(SORT, Button.of(Ui.icon("gui/sort", Material.HOPPER, Ui.line("economy.market.sort.name"),
                List.of(Ui.line("economy.market.sort.current", Text.ph("sort", Messages.get("economy.market.sort." + f.sort().id()))),
                        Ui.line("economy.market.sort.click", Text.ph("next", Messages.get("economy.market.sort." + f.sort().next().id()))))),
                ctx -> {
                    if (!plain(ctx)) return;
                    MarketFilter.Sort next = f.sort().next();
                    PlayerSession now = session();
                    if (now != null) now.account().get(EconomyData.PREFS).marketSort = next.id();
                    go(new State(f.withSort(next), 0, state.mode()));
                }));

        set(HELP, Button.display(Ui.icon("gui/info", Material.BOOK, Ui.line("economy.market.help.name"),
                Ui.lines("economy.market.help.lore", Text.ph("fee", Formats.percent(market.config().market().listingFee())),
                        Text.ph("tax", Formats.percent(market.config().market().saleTax())),
                        Text.ph("hours", market.config().market().durationHours()), Text.ph("max", max),
                        Text.ph("total", market.totalActive())))));
    }

    // ------------------------------------------------------------------ buy / cancel

    private void refuse(MarketService.Result r) {
        Messages.send(viewer, "economy.market.refused", Text.ph("reason", Messages.get("economy.market.refuse." + r.reason())));
        viewer.playSound(Sound.sound(org.bukkit.Sound.BLOCK_NOTE_BLOCK_BASS, Sound.Source.MASTER, 0.5f, 0.7f));
    }

    private void confirmBuy(Listing l) {
        MarketService.Result r = market.buyCheck(viewer, l);
        if (!r.ok()) {
            refuse(r);
            if (r.reason().equals("gone")) go(state);
            return;
        }
        State back = state;
        PlayerSession s = session();
        ConfirmScreen.builder(viewer)
                .frame(Screen.Frame.INVENTORY)
                .title(Messages.get("economy.market.buy.title"))
                .icon(listingIcon(s, l, List.of()))
                .heading(Messages.get("economy.market.buy.heading", Text.ph("item", market.displayName(l)), Text.ph("count", l.amount())))
                .body(Messages.get("economy.market.buy.body", Text.ph("price", Ui.amount(Currency.GOLD, l.price())),
                        Text.ph("seller", EconomyText.safe(l.sellerName()))))
                .note(Messages.get("economy.market.buy.note"))
                .confirm(Messages.get("economy.market.buy.ok"), Art.Style.PRIMARY, p -> market.buy(p, l.id(), l.price(), res -> {
                    if (!res.ok()) refuse(res);
                    go(back);
                }))
                .cancel(Messages.get("economy.ui.cancel"), p -> go(back))
                .build().show();
    }

    private void confirmCancel(Listing l) {
        State back = state;
        PlayerSession s = session();
        ConfirmScreen.builder(viewer)
                .frame(Screen.Frame.INVENTORY)
                .title(Messages.get("economy.market.cancel.title"))
                .icon(listingIcon(s, l, List.of()))
                .heading(Messages.get("economy.market.cancel.heading", Text.ph("item", market.displayName(l))))
                .body(Messages.get("economy.market.cancel.body", Text.ph("fee", Ui.amount(Currency.GOLD, l.fee()))))
                .confirm(Messages.get("economy.market.cancel.ok"), Art.Style.DANGER, p -> market.cancel(p, l.id(), res -> {
                    if (!res.ok()) refuse(res);
                    go(back);
                }))
                .cancel(Messages.get("economy.ui.cancel"), p -> go(back))
                .build().show();
    }

    // ------------------------------------------------------------------ sell

    @Override
    protected void onPlayerInventoryClick(ClickContext ctx, int slot, ItemStack item) {
        if (!plain(ctx) || item == null || item.isEmpty() || market.busy(viewer)) return;
        if (state.mode() != Mode.SELL) {
            Messages.send(viewer, "economy.market.sell.hint");
            return;
        }
        String why = market.listRefusal(viewer, slot, item);
        if (why != null) {
            refuse(new MarketService.Result(false, why));
            return;
        }
        askPrice(slot, item.clone());
    }

    private void askPrice(int slot, ItemStack snapshot) {
        State back = state;
        long min = Math.max(1, market.config().market().minPrice());
        long max = market.config().market().maxPrice();
        String key = market.historyKey(snapshot);
        long[] med = key == null ? new long[]{-1, 0} : market.median(key);
        Component hint = med[0] > 0
                ? Messages.get("economy.market.price.hint", Text.ph("price", Ui.amount(Currency.GOLD, med[0] * Math.max(1, snapshot.getAmount()))),
                Text.ph("unit", Ui.amount(Currency.GOLD, med[0])), Text.ph("count", med[1]))
                : Messages.get("economy.market.price.no_hint");
        TextInputScreen.builder(viewer)
                .title(Messages.get("economy.market.price.title"))
                .label(Messages.get("economy.market.price.label"))
                .prompt(Messages.get("economy.market.price.prompt", Text.ph("hint", hint), Text.ph("count", snapshot.getAmount())))
                .subject(Ui.display(snapshot, market.items(), viewer, List.of()))
                .initial(med[0] > 0 ? Long.toString(med[0] * Math.max(1, snapshot.getAmount())) : "")
                .coverInventory(false)
                .validator(t -> {
                    Long v = EconomyText.parseAmount(t);
                    if (v == null) return Messages.get("economy.input.not_number");
                    if (v < min || v > max) return Messages.get("economy.input.range", Text.ph("min", Formats.integer(min)),
                            Text.ph("max", Formats.integer(max)));
                    return null;
                })
                .onSubmit((p, t) -> {
                    Long v = EconomyText.parseAmount(t);
                    if (v == null) return;
                    confirmList(slot, snapshot, v, back);
                })
                .onCancel(p -> go(back))
                .build().show();
    }

    private void confirmList(int slot, ItemStack snapshot, long price, State back) {
        long fee = market.fee(price);
        long payout = market.payout(price);
        ConfirmScreen.builder(viewer)
                .frame(Screen.Frame.INVENTORY)
                .title(Messages.get("economy.market.list.title"))
                .icon(Ui.display(snapshot, market.items(), viewer, List.of()))
                .heading(Messages.get("economy.market.list.heading", Text.ph("item", Ui.name(snapshot)), Text.ph("count", snapshot.getAmount())))
                .body(Messages.get("economy.market.list.body", Text.ph("price", Ui.amount(Currency.GOLD, price)),
                        Text.ph("fee", Ui.amount(Currency.GOLD, fee)), Text.ph("payout", Ui.amount(Currency.GOLD, payout)),
                        Text.ph("hours", market.config().market().durationHours())))
                .note(Messages.get("economy.market.list.note", Text.ph("hours", market.config().market().durationHours())))
                .confirm(Messages.get("economy.market.list.ok"), Art.Style.PRIMARY, p -> market.list(p, slot, snapshot, price, res -> {
                    if (!res.ok()) refuse(res);
                    go(back);
                }))
                .cancel(Messages.get("economy.ui.cancel"), p -> go(back))
                .build().show();
    }
}
