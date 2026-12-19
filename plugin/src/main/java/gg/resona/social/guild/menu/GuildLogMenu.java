package gg.resona.social.guild.menu;

import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.core.util.Formats;
import gg.resona.social.GuildService;
import gg.resona.social.Social;
import gg.resona.social.common.Icons;
import gg.resona.social.common.Lore;
import gg.resona.social.guild.GuildPermission;
import gg.resona.social.guild.GuildRank;
import gg.resona.social.guild.GuildRepository;
import gg.resona.ui.menu.Button;
import gg.resona.ui.menu.Menu;
import gg.resona.ui.menu.Paginator;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Guild history ({@code menu.bg.generic_6}): newest first, 45 per page (0–44); NAV6. */
public final class GuildLogMenu extends Menu {

    private static final Map<String, Material> ICONS = Map.ofEntries(
            Map.entry("create", Material.WHITE_BANNER), Map.entry("join", Material.LIME_DYE), Map.entry("leave", Material.GRAY_DYE),
            Map.entry("kick", Material.RED_DYE), Map.entry("promote", Material.GOLD_NUGGET), Map.entry("demote", Material.IRON_NUGGET),
            Map.entry("transfer", Material.GOLDEN_HELMET), Map.entry("motd", Material.OAK_SIGN), Map.entry("bank_in", Material.CHEST),
            Map.entry("bank_out", Material.CHEST_MINECART), Map.entry("gold_in", Material.GOLD_INGOT), Map.entry("gold_out", Material.RAW_GOLD),
            Map.entry("goal", Material.TARGET), Map.entry("level", Material.EXPERIENCE_BOTTLE), Map.entry("rank_edit", Material.COMPARATOR));

    private final Social social;
    private final Runnable back;
    private final Paginator<GuildRepository.LogRow> pages;

    public GuildLogMenu(Player viewer, Social social, List<GuildRepository.LogRow> rows, Runnable back) {
        super(viewer, 6);
        this.social = social;
        this.back = back;
        this.pages = new Paginator<>(rows, 45);
    }

    @Override
    protected Component title() {
        return Menu.title(Icons.background("menu.bg.guild_log", "menu.bg.generic_6"), Messages.get("social.guild.log.title"));
    }

    @Override
    protected void render() {
        List<GuildRepository.LogRow> list = pages.current();
        for (int i = 0; i < list.size(); i++) {
            GuildRepository.LogRow r = list.get(i);
            String kind = ICONS.containsKey(r.kind()) ? r.kind() : "other";
            List<Component> lore = new ArrayList<>();
            lore.add(Messages.item("social.guild.log.at", Text.ph("date", GuildUi.stamp(social, r.at()))));
            Component detail = detail(kind, r.detail());
            if (detail != null) lore.add(detail);
            Component target = "rank_edit".equals(kind) ? rankName(r.target()) : Text.mm(Text.escape(nz(r.target())));
            Component line = Messages.item("social.guild.log.kind." + kind, Text.ph("actor", nz(r.actor())), Text.ph("target", target),
                    Text.ph("amount", Formats.integer(r.amount())));
            set(i, Button.display(Icons.icon("", ICONS.getOrDefault(kind, Material.PAPER), line, lore)));
        }
        if (list.isEmpty()) set(22, Button.display(Icons.icon("gui/slot_empty", Material.PAPER, Messages.item("social.guild.log.empty"), List.of())));
        set(45, GuildUi.back(back, viewer));
        if (pages.hasPrev()) set(48, Button.of(Icons.icon("gui/arrow_prev", Material.ARROW, Messages.item("social.common.prev"), List.of()), c -> {
            pages.prev();
            refresh();
        }));
        set(49, Button.display(Icons.icon("gui/page", Material.PAPER, Messages.item("social.common.page", Text.ph("page", pages.page() + 1),
                Text.ph("pages", Math.max(1, pages.pages()))), List.of(Messages.item("social.guild.log.keep",
                Text.ph("days", social.ctx().config().guild().logDays()))))));
        if (pages.hasNext()) set(50, Button.of(Icons.icon("gui/arrow_next", Material.ARROW, Messages.item("social.common.next"), List.of()), c -> {
            pages.next();
            refresh();
        }));
        set(53, Button.display(Icons.icon("gui/info", Material.BOOK, Messages.item("social.guild.log.help"), Lore.lines("social.guild.log.help_lore"))));
    }

    /** The stored detail of a row as a readable line, or null when there is nothing to add. */
    private static Component detail(String kind, String d) {
        if (d == null || d.isEmpty()) return null;
        switch (kind) {
            case "motd":
                return Messages.item("social.guild.log.detail.motd", Text.ph("text", d));
            case "create":
                return Messages.item("social.guild.log.detail.tag", Text.ph("tag", d));
            case "bank_in", "bank_out": {
                String n = d.replaceAll("\\D", "");
                return n.isEmpty() ? null : Messages.item("social.guild.log.detail.tab", Text.ph("tab", n));
            }
            case "promote", "demote": {
                int i = d.indexOf('>');
                if (i < 0) return null;
                return Messages.item("social.guild.log.detail.rank", Text.ph("from", rankName(d.substring(0, i))),
                        Text.ph("to", rankName(d.substring(i + 1))));
            }
            case "transfer":
                return "auto".equals(d) ? Messages.item("social.guild.log.detail.auto") : null;
            case "rank_edit": {
                int i = d.indexOf('=');
                if (i < 0) return null;
                String what = d.substring(0, i);
                String value = d.substring(i + 1);
                if (what.equals("bank_items") || what.equals("treasury")) {
                    long v;
                    try {
                        v = Long.parseLong(value);
                    } catch (NumberFormatException e) {
                        return null;
                    }
                    Component shown = v < 0 ? Messages.get("social.guild.log.detail.unlimited") : Text.mm(Formats.integer(v));
                    return Messages.item(what.equals("treasury") ? "social.guild.log.detail.treasury_limit" : "social.guild.log.detail.bank_limit",
                            Text.ph("value", shown));
                }
                for (GuildPermission p : GuildPermission.VALUES) {
                    if (p.id().equals(what)) {
                        return Messages.item(Boolean.parseBoolean(value) ? "social.guild.log.detail.perm_on" : "social.guild.log.detail.perm_off",
                                Text.ph("perm", Messages.get("social.guild.perm." + p.id())));
                    }
                }
                return null;
            }
            default:
                return null;
        }
    }

    private static Component rankName(String id) {
        GuildRank r = id == null ? null : GuildRank.parse(id);
        return r == null ? Text.mm(Text.escape(nz(id))) : GuildService.rankName(r);
    }

    private static String nz(String s) {
        return s == null ? "" : s;
    }
}
