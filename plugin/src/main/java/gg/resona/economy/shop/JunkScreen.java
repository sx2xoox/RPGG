package gg.resona.economy.shop;

import gg.resona.core.economy.Currency;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.economy.EconomyData;
import gg.resona.economy.ShopService;
import gg.resona.economy.common.Ui;
import gg.resona.profile.PlayerSession;
import gg.resona.ui.screen.Art;
import gg.resona.ui.screen.Canvas;
import gg.resona.ui.screen.Grid;
import gg.resona.ui.screen.Screen;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

/**
 * Junk sale: two rarity toggles (common / uncommon gear, remembered per account), a live count and total, and
 * sell / cancel plates. Locked, bound, enhanced, socketed, crafted and set gear and the held item are never included.
 * Selling re-scans the inventory, so items moved after the screen opened are skipped.
 */
final class JunkScreen extends Screen {

    private static final int TOGGLE_ROW = 1;
    private static final int COMMON_COL = 0;
    private static final int UNCOMMON_COL = 5;
    private static final int BUTTON_ROW = 5;
    private static final int SELL_COL = 1;
    private static final int CANCEL_COL = 5;

    private final ShopService shops;
    private final ShopDef shop;
    private final ShopMenu.State back;
    /** The shop's own way back (NPC dialogue), kept when returning to the shop; may be null. */
    private final Runnable exit;

    JunkScreen(Player viewer, ShopService shops, ShopDef shop, ShopMenu.State back, Runnable exit) {
        super(viewer, Frame.INVENTORY);
        this.shops = shops;
        this.shop = shop;
        this.back = back;
        this.exit = exit;
    }

    static Component filterText(EconomyData.Prefs p) {
        if (p.junkCommon && p.junkUncommon) return Messages.get("economy.shop.junk.filter.both");
        if (p.junkCommon) return Messages.get("economy.shop.junk.filter.common");
        if (p.junkUncommon) return Messages.get("economy.shop.junk.filter.uncommon");
        return Messages.get("economy.shop.junk.filter.none");
    }

    private EconomyData.Prefs prefs() {
        PlayerSession s = shops.plugin().sessions().active(viewer);
        return s == null ? new EconomyData.Prefs() : s.account().data().get(EconomyData.PREFS);
    }

    private List<ShopService.JunkItem> list() {
        EconomyData.Prefs p = prefs();
        return shops.junk(viewer, shop, p.junkCommon, p.junkUncommon);
    }

    @Override
    protected void compose(Canvas c) {
        EconomyData.Prefs p = prefs();
        List<ShopService.JunkItem> junk = list();
        long gold = junk.stream().mapToLong(ShopService.JunkItem::gold).sum();
        header(c, Messages.get("economy.shop.junk.title"), null);
        c.text(fonts.body(), Grid.rowTop(0), Grid.CENTER, fit(Messages.get("economy.shop.junk.intro"), Grid.TEXT_WIDTH - 40),
                Canvas.Align.CENTER);
        toggleArt(c, COMMON_COL, p.junkCommon, Messages.get("economy.shop.junk.common"));
        toggleArt(c, UNCOMMON_COL, p.junkUncommon, Messages.get("economy.shop.junk.uncommon"));
        c.text(fonts.body(), Grid.rowTop(3), Grid.CENTER, fit(Messages.get("economy.shop.junk.summary", Text.ph("count", junk.size()),
                Text.ph("gold", Ui.amount(Currency.GOLD, gold))), Grid.TEXT_WIDTH - 40), Canvas.Align.CENTER);
        c.text(fonts.body(), Grid.rowTop(4), Grid.CENTER, fit(Messages.get("economy.shop.junk.excluded"), Grid.TEXT_WIDTH - 40),
                Canvas.Align.CENTER);
        boolean can = !junk.isEmpty();
        c.glyph(Art.button(3, can ? Art.Style.PRIMARY : Art.Style.DISABLED, BUTTON_ROW), Grid.slotX(SELL_COL));
        c.glyph(Art.button(3, Art.Style.NORMAL, BUTTON_ROW), Grid.slotX(CANCEL_COL));
        c.text(fonts.body(), Grid.rowTop(BUTTON_ROW), Grid.slotX(SELL_COL) + 27,
                fit(Messages.get(can ? "economy.shop.junk.sell" : "economy.shop.junk.sell_none"), 48), Canvas.Align.CENTER);
        c.text(fonts.body(), Grid.rowTop(BUTTON_ROW), Grid.slotX(CANCEL_COL) + 27, fit(Messages.get("economy.ui.cancel"), 48),
                Canvas.Align.CENTER);
    }

    private void toggleArt(Canvas c, int col, boolean on, Component label) {
        c.glyph(Art.choice(on, TOGGLE_ROW), Grid.slotX(col));
        Component text = Messages.get(on ? "economy.shop.junk.toggle_on" : "economy.shop.junk.toggle_off", Text.ph("label", label));
        c.text(fonts.body(), Grid.rowTop(TOGGLE_ROW), Grid.slotX(col) + Art.CHOICE_LABEL_DX, fit(text, Art.CHOICE_LABEL_WIDTH),
                Canvas.Align.LEFT);
    }

    @Override
    protected void render() {
        EconomyData.Prefs p = prefs();
        toggle(COMMON_COL, p.junkCommon, "common", Messages.get("economy.shop.junk.common"), pr -> pr.junkCommon = !pr.junkCommon);
        toggle(UNCOMMON_COL, p.junkUncommon, "uncommon", Messages.get("economy.shop.junk.uncommon"), pr -> pr.junkUncommon = !pr.junkUncommon);

        List<ShopService.JunkItem> junk = list();
        List<Component> tip = new ArrayList<>();
        int shown = 0;
        for (ShopService.JunkItem j : junk) {
            if (shown++ >= 10) {
                tip.add(Ui.line("economy.shop.junk.more", Text.ph("count", junk.size() - 10)));
                break;
            }
            tip.add(Ui.line("economy.shop.junk.entry", Text.ph("item", Ui.name(j.snapshot())),
                    Text.ph("gold", Ui.amount(Currency.GOLD, j.gold()))));
        }
        var sell = action(Art.blank(Messages.get(junk.isEmpty() ? "economy.shop.junk.sell_none" : "economy.shop.junk.sell"), tip), ctx -> {
            long[] r = shops.sellJunk(viewer, shop.id(), p.junkCommon, p.junkUncommon);
            if (r[0] > 0) {
                Messages.send(viewer, "economy.shop.junk.done", Text.ph("count", r[0]), Text.ph("gold", Ui.amount(Currency.GOLD, r[1])));
            } else {
                Messages.send(viewer, "economy.shop.junk.nothing");
            }
            backToShop();
        });
        spanRow(sell, BUTTON_ROW, SELL_COL, SELL_COL + 2);
        var cancel = action(Art.blank(Messages.get("economy.ui.cancel"), List.of()), ctx -> backToShop());
        spanRow(cancel, BUTTON_ROW, CANCEL_COL, CANCEL_COL + 2);
    }

    private void toggle(int col, boolean on, String rarity, Component label, java.util.function.Consumer<EconomyData.Prefs> flip) {
        List<Component> lore = List.of(Ui.line(on ? "economy.shop.junk.click_off" : "economy.shop.junk.click_on"));
        var b = toggle(Ui.icon("gui/rarity/" + rarity, Material.PAPER, label, lore, on), ctx -> {
            PlayerSession s = shops.plugin().sessions().active(viewer);
            if (s == null) return;
            flip.accept(s.account().get(EconomyData.PREFS));
            reopen();
        });
        set(Grid.slot(TOGGLE_ROW, col), b);
        var rest = toggle(Art.blank(label, lore), ctx -> {
            PlayerSession s = shops.plugin().sessions().active(viewer);
            if (s == null) return;
            flip.accept(s.account().get(EconomyData.PREFS));
            reopen();
        });
        spanRow(rest, TOGGLE_ROW, col + 1, col + 3);
    }

    private void backToShop() {
        ShopDef fresh = shops.shop(shop.id()).orElse(null);
        if (fresh == null || shops.plugin().sessions().active(viewer) == null) {
            closeQuietly();
            return;
        }
        new ShopMenu(viewer, shops, fresh, back, exit).open();
    }

    @Override
    protected void onEscape() {
        backToShop();
    }
}
