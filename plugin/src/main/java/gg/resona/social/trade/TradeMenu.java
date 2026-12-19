package gg.resona.social.trade;

import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.core.util.Formats;
import gg.resona.social.TradeService;
import gg.resona.social.common.Icons;
import gg.resona.social.common.Lore;
import gg.resona.ui.menu.Button;
import gg.resona.ui.menu.ClickContext;
import gg.resona.ui.menu.Menu;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Trade window ({@code menu.bg.trade}): my offer 0–3 · 9–12 · 18–21 · 27–30, theirs 5–8 · 14–17 · 23–26 · 32–35;
 * 36 my gold, 38 my confirmation, 40 status, 42 their confirmation, 44 their gold; 45 cancel, 49 confirm, 53 help.
 * Clicking a stack in the own inventory offers it, clicking an offered copy takes it back. The window only shows
 * copies; the real stacks stay in the inventories until the swap.
 */
public final class TradeMenu extends Menu {

    static final int[] MINE = {0, 1, 2, 3, 9, 10, 11, 12, 18, 19, 20, 21, 27, 28, 29, 30};
    static final int[] THEIRS = {5, 6, 7, 8, 14, 15, 16, 17, 23, 24, 25, 26, 32, 33, 34, 35};

    private final TradeService service;
    private final Trade trade;
    private final int side;

    public TradeMenu(Player viewer, TradeService service, Trade trade, int side) {
        super(viewer, 6);
        this.service = service;
        this.trade = trade;
        this.side = side;
    }

    @Override
    protected Component title() {
        return Menu.title(Icons.background("menu.bg.trade", "menu.bg.generic_6"),
                Messages.get("social.trade.menu.title", Text.ph("player", trade.name(1 - side))));
    }

    @Override
    protected void render() {
        TradeState<Trade.Offer> st = trade.state();
        long now = service.ctx().now();
        var items = service.ctx().items();
        Player other = Bukkit.getPlayer(trade.player(1 - side));
        List<Trade.Offer> mine = st.items(side);
        for (int i = 0; i < mine.size() && i < MINE.length; i++) {
            Trade.Offer o = mine.get(i);
            ItemStack live = viewer.getInventory().getItem(o.slot());
            ItemStack show = live != null && !live.isEmpty() ? live : o.snapshot();
            int index = i;
            set(MINE[i], Button.of(Icons.display(show, items, viewer, List.of(Messages.item("social.trade.menu.offer_remove"))),
                    c -> service.removeOffer(viewer, index)));
        }
        List<Trade.Offer> theirs = st.items(1 - side);
        for (int i = 0; i < theirs.size() && i < THEIRS.length; i++) {
            Trade.Offer o = theirs.get(i);
            ItemStack live = other == null ? null : other.getInventory().getItem(o.slot());
            ItemStack show = live != null && !live.isEmpty() ? live : o.snapshot();
            set(THEIRS[i], Button.display(Icons.display(show, items, viewer, List.of(Messages.item("social.trade.menu.offer_theirs")))));
        }
        int free = Math.max(0, service.ctx().config().trade().maxItems() - mine.size());

        long myGold = st.gold(side);
        set(36, Button.of(Icons.icon("gui/feature/bank", Material.GOLD_INGOT, Messages.item("social.trade.menu.my_gold",
                Text.ph("coins", Formats.integer(myGold))), List.of(Messages.item("social.trade.menu.my_gold_lore"))), c -> service.goldInput(viewer)));
        long theirGold = st.gold(1 - side);
        set(44, Button.display(Icons.icon("gui/feature/bank", Material.GOLD_NUGGET, Messages.item("social.trade.menu.their_gold",
                Text.ph("coins", Formats.integer(theirGold))), List.of())));

        boolean meOk = st.confirmed(side);
        boolean themOk = st.confirmed(1 - side);
        set(38, Button.of(Icons.icon(meOk ? "gui/confirm" : "gui/toggle_off", meOk ? Material.LIME_DYE : Material.GRAY_DYE,
                Messages.item(meOk ? "social.trade.menu.me_ready" : "social.trade.menu.me_waiting"),
                List.of(Messages.item(meOk ? "social.trade.menu.click_unready" : "social.trade.menu.click_ready"))), c -> service.toggleConfirm(viewer)));
        set(42, Button.display(Icons.icon(themOk ? "gui/confirm" : "gui/toggle_off", themOk ? Material.LIME_DYE : Material.GRAY_DYE,
                Messages.item(themOk ? "social.trade.menu.them_ready" : "social.trade.menu.them_waiting", Text.ph("player", trade.name(1 - side))),
                List.of())));

        List<Component> status = new ArrayList<>();
        String head;
        if (st.phase() == TradeState.Phase.COUNTDOWN) {
            head = "social.trade.menu.status_countdown";
            status.add(Messages.item("social.trade.menu.status_countdown_lore"));
        } else if (st.lockRemaining(now) > 0) {
            head = "social.trade.menu.status_locked";
        } else if (meOk) {
            head = "social.trade.menu.status_wait_them";
        } else if (st.empty()) {
            head = "social.trade.menu.status_empty";
        } else {
            head = "social.trade.menu.status_open";
        }
        status.add(Messages.item("social.trade.menu.status_slots", Text.ph("free", free)));
        set(40, Button.display(Icons.icon("gui/activity/commission_clock", Material.CLOCK, Messages.item(head,
                Text.ph("seconds", String.format(Locale.ROOT, "%.1f", Math.max(st.countdownRemaining(now), st.lockRemaining(now)) / 1000.0))),
                status)));

        set(45, Button.of(Icons.icon("gui/cancel", Material.BARRIER, Messages.item("social.trade.menu.cancel"),
                List.of(Messages.item("social.trade.menu.cancel_lore"))), c -> service.cancel(viewer)));
        set(49, Button.of(Icons.icon("gui/confirm", Material.EMERALD, Messages.item(meOk ? "social.trade.menu.unconfirm" : "social.trade.menu.confirm"),
                List.of(Messages.item("social.trade.menu.confirm_lore", Text.ph("seconds",
                        String.format(Locale.ROOT, "%.0f", service.ctx().config().trade().countdownMs() / 1000.0))))), c -> service.toggleConfirm(viewer)));
        set(53, Button.display(Icons.icon("gui/info", Material.BOOK, Messages.item("social.trade.menu.help"),
                Lore.lines("social.trade.menu.help_lore"))));
    }

    @Override
    protected void onPlayerInventoryClick(ClickContext ctx, int playerSlot, ItemStack item) {
        if (playerSlot < 0 || playerSlot > 35 || item == null || item.isEmpty()) return;
        service.toggleOffer(viewer, playerSlot);
    }

    @Override
    protected void onClose(InventoryCloseEvent.Reason reason) {
        service.menuClosed(trade, side, this, reason);
    }

}
