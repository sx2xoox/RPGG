package gg.resona.economy.bank;

import gg.resona.core.economy.Currency;
import gg.resona.core.text.Glyphs;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Palette;
import gg.resona.core.text.Text;
import gg.resona.core.util.Formats;
import gg.resona.economy.BankService;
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
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Storage window ({@code menu.bg.bank}, ART §14.2): 0–44 stored stacks of the current page, 45 close, 46 character
 * storage tab, 47 account-shared storage tab, 48/50 pages, 49 gold vault, 51 sort, 52 buy the next page, 53 help.
 * Click an inventory item to store it; click a stored stack to take it (right click: one item).
 */
public final class BankMenu extends Menu {

    static final int CLOSE = 45;
    static final int TAB_CHARACTER = 46;
    static final int TAB_SHARED = 47;
    static final int PREV = 48;
    static final int VAULT = 49;
    static final int NEXT = 50;
    static final int SORT = 51;
    static final int BUY = 52;
    static final int HELP = 53;
    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("MM.dd HH:mm");

    private final BankService bank;
    private final BankView view;
    /** Reopens the screen this window came from (the hub); null = slot 45 closes. Kept across tabs and pages. */
    private final Runnable back;

    public BankMenu(Player viewer, BankService bank, BankView view) {
        this(viewer, bank, view, null);
    }

    public BankMenu(Player viewer, BankService bank, BankView view, Runnable back) {
        super(viewer, 6);
        this.bank = bank;
        this.view = view;
        this.back = back;
    }

    @Override
    protected Component title() {
        Component text = Messages.get(view.shared() ? "economy.bank.title_shared" : "economy.bank.title",
                Text.ph("page", view.page() + 1), Text.ph("pages", pages()));
        return Glyphs.has("menu.bg.bank") ? Menu.title("menu.bg.bank", text) : text.colorIfAbsent(Palette.DARK);
    }

    private int pages() {
        return view.pages(bank.storage(view));
    }

    private static boolean plain(ClickContext ctx) {
        ClickType c = ctx.click();
        return c == ClickType.LEFT || c == ClickType.SHIFT_LEFT || c == ClickType.RIGHT || c == ClickType.SHIFT_RIGHT;
    }

    /** Redraws in place when still open; otherwise reopens (title shows the page, so page changes reopen). */
    private void again() {
        if (!viewer.isOnline()) return;
        if (viewer.getOpenInventory().getTopInventory().getHolder(false) == this) refresh();
        else new BankMenu(viewer, bank, view, back).open();
    }

    private void reopen() {
        if (viewer.isOnline()) new BankMenu(viewer, bank, view, back).open();
    }

    @Override
    protected void render() {
        PlayerSession s = bank.plugin().sessions().active(viewer);
        if (s == null) return;
        int pages = pages();
        if (view.page() >= pages) view.page(pages - 1);
        int page = view.page();
        for (int slot = 0; slot < BankView.PAGE_SIZE; slot++) {
            BankRepository.Row r = view.row(BankView.key(page, slot));
            if (r == null) continue;
            ItemStack real = view.item(r);
            int key = BankView.key(page, slot);
            if (real.isEmpty()) {
                set(slot, Button.display(Ui.icon("gui/info", Material.BARRIER, Ui.line("economy.bank.broken"), List.of())));
                continue;
            }
            List<Component> lore = new ArrayList<>();
            lore.add(Ui.line("economy.bank.lore.take"));
            if (real.getAmount() > 1) lore.add(Ui.line("economy.bank.lore.take_one"));
            set(slot, Button.of(Ui.display(real, bank.items(), viewer, lore), ctx -> {
                if (!plain(ctx) || bank.busy(viewer)) return;
                boolean one = ctx.click() == ClickType.RIGHT || ctx.click() == ClickType.SHIFT_RIGHT;
                bank.withdraw(viewer, view, key, one, this::again);
            }));
        }
        renderBar(s, page, pages);
    }

    private void renderBar(PlayerSession s, int page, int pages) {
        set(CLOSE, Ui.closeOrBack(viewer, back));

        boolean shared = view.shared();
        set(TAB_CHARACTER, Button.of(Ui.icon("gui/feature/bank", Material.CHEST, Ui.line("economy.bank.tab.character"),
                List.of(Ui.line(shared ? "economy.ui.tab_open" : "economy.ui.tab_current")), !shared), ctx -> {
            if (plain(ctx) && shared && !bank.busy(viewer)) bank.open(viewer, false, back);
        }));
        set(TAB_SHARED, Button.of(Ui.icon("gui/bank/shared", Material.ENDER_CHEST, Ui.line("economy.bank.tab.shared"),
                List.of(Ui.line("economy.bank.tab.shared_lore"), Ui.line(shared ? "economy.ui.tab_current" : "economy.ui.tab_open")), shared), ctx -> {
            if (plain(ctx) && !shared && !bank.busy(viewer)) bank.open(viewer, true, back);
        }));

        if (page > 0) {
            set(PREV, Button.of(Ui.icon("gui/arrow_prev", Material.ARROW, Ui.line("economy.ui.prev"), List.of()), ctx -> {
                if (!plain(ctx)) return;
                view.page(page - 1);
                reopen();
            }));
        }
        if (page + 1 < pages) {
            set(NEXT, Button.of(Ui.icon("gui/arrow_next", Material.ARROW, Ui.line("economy.ui.next"), List.of()), ctx -> {
                if (!plain(ctx)) return;
                view.page(page + 1);
                reopen();
            }));
        }

        List<Component> vaultLore = new ArrayList<>(Ui.lines("economy.bank.vault.lore",
                Text.ph("balance", Ui.amount(Currency.GOLD, view.vault())),
                Text.ph("max", Ui.amount(Currency.GOLD, bank.config().bank().vaultMax())),
                Text.ph("wallet", Ui.amount(Currency.GOLD, bank.wallet().balance(s, Currency.GOLD)))));
        set(VAULT, Button.of(Ui.currencyPile(Currency.GOLD, Ui.line("economy.bank.vault.name"), vaultLore), this::vaultClick));

        int used = 0;
        for (BankRepository.Row r : view.rows()) if (r.page() == page) used++;
        set(SORT, Button.of(Ui.icon("gui/sort", Material.HOPPER, Ui.line("economy.bank.sort.name"),
                Ui.lines("economy.bank.sort.lore", Text.ph("count", view.rows().size()))), ctx -> {
            if (plain(ctx) && !bank.busy(viewer)) bank.sort(viewer, view, this::reopen);
        }));

        long price = bank.nextPagePrice(view);
        int maxPages = bank.storage(view).maxPages();
        if (price >= 0) {
            boolean afford = bank.wallet().has(s, Currency.GOLD, price);
            set(BUY, Button.of(Ui.icon("gui/slot_locked", Material.IRON_BARS, Ui.line("economy.bank.buy.name", Text.ph("page", pages + 1)),
                    Ui.lines(afford ? "economy.bank.buy.lore" : "economy.bank.buy.lore_short", Text.ph("price", Ui.amount(Currency.GOLD, price)),
                            Text.ph("pages", pages), Text.ph("max", maxPages))), ctx -> {
                if (plain(ctx) && !bank.busy(viewer)) confirmBuy(price, pages + 1);
            }));
        } else {
            set(BUY, Button.display(Ui.icon("gui/slot_locked", Material.IRON_BARS, Ui.line("economy.bank.buy.max_name"),
                    List.of(Ui.line("economy.bank.buy.max_lore", Text.ph("max", pages))))));
        }

        set(HELP, Button.display(Ui.icon("gui/info", Material.BOOK, Ui.line("economy.bank.help.name"),
                Ui.lines(shared ? "economy.bank.help.lore_shared" : "economy.bank.help.lore",
                        Text.ph("used", used), Text.ph("size", BankView.PAGE_SIZE)))));
    }

    private void confirmBuy(long price, int page) {
        ConfirmScreen.builder(viewer)
                .frame(Screen.Frame.INVENTORY)
                .title(Messages.get("economy.bank.buy.confirm_title"))
                .icon(Ui.icon("gui/slot_locked", Material.IRON_BARS, Ui.line("economy.bank.buy.name", Text.ph("page", page)), List.of()))
                .heading(Messages.get(view.shared() ? "economy.bank.buy.confirm_heading_shared" : "economy.bank.buy.confirm_heading",
                        Text.ph("page", page)))
                .body(Messages.get("economy.bank.buy.confirm_body", Text.ph("price", Ui.amount(Currency.GOLD, price))))
                .confirm(Messages.get("economy.bank.buy.confirm_ok"), Art.Style.PRIMARY, p -> bank.buyPage(p, view, this::reopen))
                .cancel(Messages.get("economy.ui.cancel"), p -> reopen())
                .build().show();
    }

    // ------------------------------------------------------------------ vault

    private void vaultClick(ClickContext ctx) {
        if (!plain(ctx) || bank.busy(viewer)) return;
        PlayerSession s = bank.plugin().sessions().active(viewer);
        if (s == null) return;
        if (ctx.click() == ClickType.SHIFT_LEFT || ctx.click() == ClickType.SHIFT_RIGHT) {
            showHistory(s);
            return;
        }
        boolean deposit = ctx.click() == ClickType.LEFT;
        long max = deposit ? bank.vaultDepositMax(s, view) : bank.vaultWithdrawMax(s, view);
        if (max <= 0) {
            Messages.send(viewer, deposit ? "economy.bank.vault.nothing_in" : "economy.bank.vault.nothing_out");
            return;
        }
        String base = deposit ? "economy.bank.vault.deposit" : "economy.bank.vault.withdraw";
        TextInputScreen.builder(viewer)
                .title(Messages.get(base + ".title"))
                .label(Messages.get(base + ".label"))
                .prompt(Messages.get(base + ".prompt", Text.ph("max", Ui.amount(Currency.GOLD, max)),
                        Text.ph("balance", Ui.amount(Currency.GOLD, view.vault()))))
                .subject(Ui.currencyPile(Currency.GOLD, Ui.line("economy.bank.vault.name"), List.of()))
                .coverInventory(false)
                .validator(t -> {
                    Long v = EconomyText.parseAmount(t);
                    if (v == null) return Messages.get("economy.input.not_number");
                    if (v < 1 || v > max) return Messages.get("economy.input.range", Text.ph("min", 1), Text.ph("max", Formats.integer(max)));
                    return null;
                })
                .onSubmit((p, t) -> {
                    Long v = EconomyText.parseAmount(t);
                    if (v == null) return;
                    if (deposit) bank.vaultDeposit(p, view, v, this::reopen);
                    else bank.vaultWithdraw(p, view, v, this::reopen);
                })
                .onCancel(p -> reopen())
                .build().show();
    }

    private void showHistory(PlayerSession s) {
        ZoneId zone = bank.config().clock().zone();
        bank.vaultHistory(s.account().uuid(), 10, list -> {
            if (!viewer.isOnline()) return;
            if (list.isEmpty()) {
                Messages.send(viewer, "economy.bank.vault.history_empty");
                return;
            }
            Messages.send(viewer, "economy.bank.vault.history_head");
            for (BankRepository.AuditEntry e : list) {
                Messages.send(viewer, e.delta() >= 0 ? "economy.bank.vault.history_in" : "economy.bank.vault.history_out",
                        Text.ph("when", WHEN.format(Instant.ofEpochMilli(e.at()).atZone(zone))),
                        Text.ph("gold", Ui.amount(Currency.GOLD, Math.abs(e.delta()))),
                        Text.ph("balance", Ui.amount(Currency.GOLD, e.balanceAfter())),
                        Text.ph("reason", Messages.get("economy.bank.vault.reason." + e.reason())));
            }
        });
    }

    // ------------------------------------------------------------------ deposit

    @Override
    protected void onPlayerInventoryClick(ClickContext ctx, int slot, ItemStack item) {
        if (!plain(ctx) || item == null || item.isEmpty() || bank.busy(viewer)) return;
        bank.deposit(viewer, view, slot, item, this::again);
    }
}
