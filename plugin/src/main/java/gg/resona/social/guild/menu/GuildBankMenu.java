package gg.resona.social.guild.menu;

import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.social.GuildService;
import gg.resona.social.Social;
import gg.resona.social.common.Icons;
import gg.resona.social.common.Lore;
import gg.resona.social.common.SocialContext;
import gg.resona.social.guild.Guild;
import gg.resona.social.guild.GuildBank;
import gg.resona.social.guild.GuildMember;
import gg.resona.social.guild.GuildPermission;
import gg.resona.ui.menu.Button;
import gg.resona.ui.menu.ClickContext;
import gg.resona.ui.menu.Menu;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Guild bank ({@code menu.bg.guild_bank}, falls back to the storage background {@code menu.bg.bank}): one tab of 45
 * slots (0–44); 45 back, 48 / 50 tab, 49 tab number, 51 today's limit, 52 next locked tab, 53 help. Left click takes
 * a stack, right click one item; clicking a stack in the own inventory deposits it. The window shows copies only.
 */
public final class GuildBankMenu extends Menu {

    private final Social social;
    private final Runnable back;
    private int tab;

    public GuildBankMenu(Player viewer, Social social, int tab, Runnable back) {
        super(viewer, 6);
        this.social = social;
        this.back = back;
        this.tab = tab;
    }

    @Override
    protected Component title() {
        Guild g = social.guilds().guild(viewer).orElse(null);
        int tabs = g == null ? 1 : social.guilds().bankTabs(g);
        return Menu.title(Icons.background("menu.bg.guild_bank", "menu.bg.bank"),
                Messages.get("social.guild.bank.title", Text.ph("tab", tab + 1), Text.ph("tabs", tabs)));
    }

    @Override
    protected void render() {
        GuildService gs = social.guilds();
        Guild g = gs.guild(viewer).orElse(null);
        GuildMember me = gs.member(viewer).orElse(null);
        if (g == null || me == null || !g.has(me, GuildPermission.BANK_VIEW)) {
            set(45, GuildUi.back(back, viewer));
            return;
        }
        int tabs = gs.bankTabs(g);
        tab = Math.clamp(tab, 0, tabs - 1);
        gs.withBank(viewer, bank -> draw(g, me, bank, tabs));
    }

    private void draw(Guild g, GuildMember me, GuildBank bank, int tabs) {
        GuildService gs = social.guilds();
        boolean canTake = g.has(me, GuildPermission.BANK_WITHDRAW);
        int left = gs.bankItemsLeft(g, me);
        var items = social.ctx().items();
        for (int i = 0; i < GuildBank.TAB_SIZE; i++) {
            GuildBank.Slot s = bank.get(tab, i);
            if (s == null) continue;
            int slot = i;
            if (s.item() == null) {
                set(i, Button.display(Icons.icon("gui/slot_locked", Material.BARRIER, Messages.item("social.guild.bank.damaged"),
                        List.of(Messages.item("social.guild.bank.damaged_lore")))));
                continue;
            }
            List<Component> extra = new ArrayList<>();
            if (bank.busy(tab, i)) extra.add(Messages.item("social.guild.bank.busy"));
            else if (!canTake) extra.add(Messages.item("social.guild.bank.no_withdraw"));
            else if (left <= 0) extra.add(Messages.item("social.guild.bank.limit_reached"));
            else extra.add(Messages.item(s.item().getAmount() > 1 ? "social.guild.bank.click_take_stack" : "social.guild.bank.click_take"));
            set(i, Button.of(Icons.display(s.item(), items, viewer, extra), c -> {
                if (!canTake || bank.busy(tab, slot)) {
                    SocialContext.deny(viewer);
                    return;
                }
                gs.bankWithdraw(viewer, tab, slot, c.right(), this::refresh);
            }));
        }
        set(45, GuildUi.back(back, viewer));
        if (tab > 0) set(48, Button.of(Icons.icon("gui/arrow_prev", Material.ARROW, Messages.item("social.guild.bank.prev_tab"), List.of()), c -> {
            tab--;
            reopen();
        }));
        set(49, Button.display(Icons.icon("gui/sort", Material.PAPER, Messages.item("social.guild.bank.tab", Text.ph("tab", tab + 1),
                Text.ph("tabs", tabs)), List.of(Messages.item("social.guild.bank.tab_count", Text.ph("count", bank.count(tab)),
                Text.ph("max", GuildBank.TAB_SIZE))))));
        if (tab < tabs - 1) set(50, Button.of(Icons.icon("gui/arrow_next", Material.ARROW, Messages.item("social.guild.bank.next_tab"), List.of()), c -> {
            tab++;
            reopen();
        }));
        var limit = g.ranks().get(me.rank()).bankItemsPerDay();
        Component limitLine = !canTake ? Messages.item("social.guild.bank.no_withdraw")
                : limit < 0 ? Messages.item("social.guild.bank.limit_unlimited")
                : Messages.item("social.guild.bank.limit_left", Text.ph("left", left), Text.ph("max", limit));
        set(51, Button.display(Icons.icon("gui/activity/commission_clock", Material.CLOCK, Messages.item("social.guild.bank.limit"),
                List.of(limitLine, Messages.item(g.has(me, GuildPermission.BANK_DEPOSIT) ? "social.guild.bank.deposit_hint" : "social.guild.bank.no_deposit")))));
        int maxTabs = social.ctx().config().guild().maxBankTabs();
        if (tabs < maxTabs) {
            int need = nextTabLevel(g, tabs);
            set(52, Button.display(Icons.icon("gui/slot_locked", Material.IRON_BARS, Messages.item("social.guild.bank.locked_tab"),
                    List.of(need > 0 ? Messages.item("social.guild.bank.locked_tab_level", Text.ph("level", need))
                            : Messages.item("social.guild.bank.locked_tab_none")))));
        }
        set(53, Button.display(Icons.icon("gui/info", Material.BOOK, Messages.item("social.guild.bank.help"), Lore.lines("social.guild.bank.help_lore"))));
    }

    /** Guild level whose perk adds the next tab, or 0 when no perk does. */
    private int nextTabLevel(Guild g, int tabs) {
        int n = social.ctx().config().guild().baseBankTabs();
        for (var p : social.guilds().perks()) {
            n += p.bankTabs();
            if (p.bankTabs() > 0 && n > tabs && p.level() > g.level()) return p.level();
        }
        return 0;
    }

    private void reopen() {
        new GuildBankMenu(viewer, social, tab, back).open();
    }

    @Override
    protected void onPlayerInventoryClick(ClickContext ctx, int playerSlot, ItemStack item) {
        if (item == null || item.isEmpty() || playerSlot < 0 || playerSlot > 35) return;
        social.guilds().bankDeposit(viewer, tab, playerSlot, item, ctx.right(), this::refresh);
    }
}
