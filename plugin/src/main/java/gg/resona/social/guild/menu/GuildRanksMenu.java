package gg.resona.social.guild.menu;

import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.core.util.Formats;
import gg.resona.social.GuildService;
import gg.resona.social.Social;
import gg.resona.social.common.Icons;
import gg.resona.social.common.Lore;
import gg.resona.social.common.SocialContext;
import gg.resona.social.guild.Guild;
import gg.resona.social.guild.GuildMember;
import gg.resona.social.guild.GuildPermission;
import gg.resona.social.guild.GuildRank;
import gg.resona.social.guild.RankSettings;
import gg.resona.ui.menu.Button;
import gg.resona.ui.menu.Menu;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

/**
 * Rank permissions ({@code menu.bg.settings}, 5 rows): 8 entries per page in two columns (icon r·9+1 / r·9+5, toggle
 * r·9+3 / r·9+7); 36 back, 39 / 41 page, 40 rank (click: next rank), 44 help. The master edits, everyone else reads.
 * Entries: the twelve grantable permissions, then the daily bank stack limit and the daily treasury limit.
 */
public final class GuildRanksMenu extends Menu {

    private static final GuildRank[] EDITABLE = {GuildRank.OFFICER, GuildRank.MEMBER, GuildRank.RECRUIT};
    private static final int PER_PAGE = 8;

    private final Social social;
    private final Runnable back;
    private int rankIndex;
    private int page;

    public GuildRanksMenu(Player viewer, Social social, Runnable back) {
        super(viewer, 5);
        this.social = social;
        this.back = back;
    }

    @Override
    protected Component title() {
        return Menu.title(Icons.background("menu.bg.settings", "menu.bg.generic_5"), Messages.get("social.guild.ranks.title"));
    }

    private List<Object> entries() {
        List<Object> out = new ArrayList<>();
        for (GuildPermission p : GuildPermission.VALUES) if (!p.masterOnly()) out.add(p);
        out.add("bank");
        out.add("treasury");
        return out;
    }

    @Override
    protected void render() {
        GuildService gs = social.guilds();
        Guild g = gs.guild(viewer).orElse(null);
        GuildMember me = gs.member(viewer).orElse(null);
        set(36, GuildUi.back(back, viewer));
        if (g == null || me == null) return;
        boolean edit = me.rank() == GuildRank.MASTER;
        GuildRank rank = EDITABLE[rankIndex];
        RankSettings rs = g.ranks().get(rank);
        List<Object> all = entries();
        int pages = (all.size() + PER_PAGE - 1) / PER_PAGE;
        page = Math.clamp(page, 0, pages - 1);
        for (int i = 0; i < PER_PAGE; i++) {
            int idx = page * PER_PAGE + i;
            if (idx >= all.size()) break;
            int row = i / 2;
            int col = i % 2;
            int iconSlot = row * 9 + (col == 0 ? 1 : 5);
            int toggleSlot = row * 9 + (col == 0 ? 3 : 7);
            Object e = all.get(idx);
            if (e instanceof GuildPermission perm) {
                boolean on = rs.has(perm);
                set(iconSlot, Button.display(Icons.icon("gui/feature/settings", Material.NAME_TAG, Messages.item("social.guild.perm." + perm.id()),
                        List.of(Messages.item("social.guild.perm_desc." + perm.id())))));
                set(toggleSlot, Button.of(toggle(on, edit), c -> {
                    if (!edit) {
                        SocialContext.deny(viewer);
                        return;
                    }
                    gs.setPermission(viewer, rank, perm, !on);
                    refresh();
                }));
            } else if ("bank".equals(e)) {
                int v = rs.bankItemsPerDay();
                set(iconSlot, Button.display(Icons.icon("gui/feature/bank", Material.CHEST, Messages.item("social.guild.ranks.bank_limit"),
                        List.of(Messages.item("social.guild.ranks.bank_limit_desc")))));
                set(toggleSlot, Button.of(Icons.icon("gui/sort", Material.HOPPER, limitName(v, false), edit ? Lore.lines("social.guild.ranks.limit_click") : List.of()), c -> {
                    if (!edit) {
                        SocialContext.deny(viewer);
                        return;
                    }
                    if (c.right()) {
                        gs.setBankLimit(viewer, rank, -1);
                        refresh();
                        return;
                    }
                    GuildUi.amountInput(viewer, Messages.get("social.guild.ranks.bank_limit"), Messages.get("social.guild.ranks.limit_label"),
                            0, 100_000, n -> {
                                gs.setBankLimit(viewer, rank, (int) Math.min(Integer.MAX_VALUE, n));
                                reopen();
                            }, q -> reopen());
                }));
            } else {
                long v = rs.treasuryPerDay();
                set(iconSlot, Button.display(Icons.icon("gui/feature/market", Material.GOLD_INGOT, Messages.item("social.guild.ranks.treasury_limit"),
                        List.of(Messages.item("social.guild.ranks.treasury_limit_desc")))));
                set(toggleSlot, Button.of(Icons.icon("gui/sort", Material.HOPPER, limitName(v, true), edit ? Lore.lines("social.guild.ranks.limit_click") : List.of()), c -> {
                    if (!edit) {
                        SocialContext.deny(viewer);
                        return;
                    }
                    if (c.right()) {
                        gs.setTreasuryLimit(viewer, rank, -1);
                        refresh();
                        return;
                    }
                    GuildUi.amountInput(viewer, Messages.get("social.guild.ranks.treasury_limit"), Messages.get("social.guild.ranks.limit_label"),
                            0, social.ctx().config().guild().treasuryMax(), n -> {
                                gs.setTreasuryLimit(viewer, rank, n);
                                reopen();
                            }, q -> reopen());
                }));
            }
        }
        if (page > 0) set(39, Button.of(Icons.icon("gui/arrow_prev", Material.ARROW, Messages.item("social.common.prev"), List.of()), c -> {
            page--;
            refresh();
        }));
        List<Component> rankLore = new ArrayList<>();
        for (GuildRank r : EDITABLE) rankLore.add(Messages.item(r == rank ? "social.guild.ranks.rank_current" : "social.guild.ranks.rank_other",
                Text.ph("rank", GuildService.rankName(r))));
        rankLore.add(Messages.item("social.guild.ranks.rank_click"));
        set(40, Button.of(Icons.icon("gui/feature/guild", Material.WHITE_BANNER, Messages.item("social.guild.ranks.rank",
                Text.ph("rank", GuildService.rankName(rank))), rankLore), c -> {
            rankIndex = (rankIndex + 1) % EDITABLE.length;
            refresh();
        }));
        if (page < pages - 1) set(41, Button.of(Icons.icon("gui/arrow_next", Material.ARROW, Messages.item("social.common.next"), List.of()), c -> {
            page++;
            refresh();
        }));
        set(44, Button.display(Icons.icon("gui/info", Material.BOOK, Messages.item("social.guild.ranks.help"),
                Lore.lines(edit ? "social.guild.ranks.help_master" : "social.guild.ranks.help_read"))));
    }

    private void reopen() {
        GuildRanksMenu m = new GuildRanksMenu(viewer, social, back);
        m.rankIndex = rankIndex;
        m.page = page;
        m.open();
    }

    private static org.bukkit.inventory.ItemStack toggle(boolean on, boolean edit) {
        return Icons.icon(on ? "gui/toggle_on" : "gui/toggle_off", on ? Material.LIME_DYE : Material.GRAY_DYE,
                Messages.item(on ? "social.common.on" : "social.common.off"),
                edit ? List.of(Messages.item("social.common.click_toggle")) : List.of());
    }

    private static Component limitName(long v, boolean gold) {
        if (v < 0) return Messages.item("social.guild.ranks.limit_none");
        return Messages.item(gold ? "social.guild.ranks.limit_gold" : "social.guild.ranks.limit_items", Text.ph("value", Formats.integer(v)));
    }
}
