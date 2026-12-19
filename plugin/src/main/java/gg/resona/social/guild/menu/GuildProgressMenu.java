package gg.resona.social.guild.menu;

import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.core.util.Formats;
import gg.resona.social.GuildService;
import gg.resona.social.Social;
import gg.resona.social.common.Icons;
import gg.resona.social.common.Lore;
import gg.resona.social.guild.Guild;
import gg.resona.social.guild.GuildPerkDef;
import gg.resona.stat.Stat;
import gg.resona.ui.menu.Button;
import gg.resona.ui.menu.Menu;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Weekly goals and level perks ({@code menu.bg.generic_6}): 4 guild level, goals 10–16, perks 28–34 · 37–43; 45 back,
 * 48 / 50 perk page, 49 reset time, 53 help.
 */
public final class GuildProgressMenu extends Menu {

    private static final int[] GOALS = {10, 11, 12, 13, 14, 15, 16};
    private static final int[] PERKS = {28, 29, 30, 31, 32, 33, 34, 37, 38, 39, 40, 41, 42, 43};

    private final Social social;
    private final Runnable back;
    private int page;

    public GuildProgressMenu(Player viewer, Social social, Runnable back) {
        super(viewer, 6);
        this.social = social;
        this.back = back;
    }

    @Override
    protected Component title() {
        return Menu.title(Icons.background("menu.bg.guild_progress", "menu.bg.generic_6"), Messages.get("social.guild.progress.title"));
    }

    @Override
    protected void render() {
        GuildService gs = social.guilds();
        Guild g = gs.guild(viewer).orElse(null);
        set(45, GuildUi.back(back, viewer));
        if (g == null) return;
        gs.ensureGoals(g, gs.week());
        List<Component> lvl = new ArrayList<>();
        if (g.level() < gs.levels().maxLevel()) {
            lvl.add(Messages.item("social.guild.menu.level", Text.ph("level", g.level()), Text.ph("xp", Formats.integer(g.xp())),
                    Text.ph("next", Formats.integer(gs.levels().toNext(g.level()))), Text.ph("percent", Formats.percent(gs.levels().fraction(g.level(), g.xp())))));
        } else {
            lvl.add(Messages.item("social.guild.menu.level_max", Text.ph("level", g.level())));
        }
        lvl.addAll(Lore.lines("social.guild.progress.xp_sources"));
        set(4, Button.display(Icons.icon("gui/feature/guild", Material.EXPERIENCE_BOTTLE, GuildUi.guildLine(g), lvl, true)));

        List<Guild.Goal> goals = g.goals();
        for (int i = 0; i < goals.size() && i < GOALS.length; i++) {
            Guild.Goal goal = goals.get(i);
            var d = goal.def();
            List<Component> lore = new ArrayList<>();
            if (!d.description().isEmpty()) lore.add(Messages.item("social.guild.progress.desc", Text.ph("text", d.description())));
            lore.add(Messages.item("social.guild.progress.goal_progress", Text.ph("progress", Formats.integer(goal.progress())),
                    Text.ph("target", Formats.integer(d.target())), Text.ph("bar", bar(goal.progress(), d.target()))));
            lore.add(Messages.item("social.guild.progress.goal_reward", Text.ph("xp", Formats.integer(d.rewardXp())),
                    Text.ph("coins", Formats.integer(d.rewardTreasury()))));
            lore.add(Messages.item(goal.completed() ? "social.guild.progress.goal_done" : "social.guild.progress.goal_open"));
            Component name = Messages.item(goal.completed() ? "social.guild.progress.goal_name_done" : "social.guild.progress.goal_name",
                    Text.ph("goal", d.name()));
            set(GOALS[i], Button.display(Icons.icon(d.icon(), goal.completed() ? Material.LIME_DYE : Material.PAPER, name, lore, goal.completed())));
        }
        if (goals.isEmpty()) {
            set(13, Button.display(Icons.icon("gui/slot_empty", Material.PAPER, Messages.item("social.guild.progress.no_goals"), List.of())));
        }

        List<GuildPerkDef> perks = gs.perks();
        int pages = Math.max(1, (perks.size() + PERKS.length - 1) / PERKS.length);
        page = Math.clamp(page, 0, pages - 1);
        int from = page * PERKS.length;
        for (int i = 0; i < PERKS.length && from + i < perks.size(); i++) {
            GuildPerkDef p = perks.get(from + i);
            boolean on = p.level() <= g.level();
            List<Component> lore = new ArrayList<>();
            if (!p.description().isEmpty()) lore.add(Messages.item("social.guild.progress.desc", Text.ph("text", p.description())));
            for (Map.Entry<Stat, Double> e : p.stats().entrySet()) lore.add(Messages.item("social.guild.progress.perk_stat",
                    Text.ph("stat", Messages.get("stat." + e.getKey().name().toLowerCase(Locale.ROOT))), Text.ph("value", statValue(e.getKey(), e.getValue()))));
            if (p.bankTabs() > 0) lore.add(Messages.item("social.guild.progress.perk_tabs", Text.ph("count", p.bankTabs())));
            if (p.memberSlots() > 0) lore.add(Messages.item("social.guild.progress.perk_slots", Text.ph("count", p.memberSlots())));
            lore.add(Messages.item(on ? "social.guild.progress.perk_on" : "social.guild.progress.perk_off", Text.ph("level", p.level())));
            Component name = Messages.item(on ? "social.guild.progress.perk_name_on" : "social.guild.progress.perk_name_off",
                    Text.ph("perk", p.name()), Text.ph("level", p.level()));
            set(PERKS[i], Button.display(Icons.icon(p.icon(), on ? Material.ENCHANTED_BOOK : Material.BOOK, name, lore, on)));
        }
        if (page > 0) set(48, Button.of(Icons.icon("gui/arrow_prev", Material.ARROW, Messages.item("social.common.prev"), List.of()), c -> {
            page--;
            refresh();
        }));
        long reset = social.ctx().config().clock().nextWeek(social.ctx().now());
        set(49, Button.display(Icons.icon("gui/activity/commission_clock", Material.CLOCK, Messages.item("social.guild.progress.reset"),
                List.of(Messages.item("social.guild.progress.reset_in", Text.ph("time", Formats.duration(Math.max(60, (reset - social.ctx().now()) / 1000))))))));
        if (page < pages - 1) set(50, Button.of(Icons.icon("gui/arrow_next", Material.ARROW, Messages.item("social.common.next"), List.of()), c -> {
            page++;
            refresh();
        }));
        set(53, Button.display(Icons.icon("gui/info", Material.BOOK, Messages.item("social.guild.progress.help"), Lore.lines("social.guild.progress.help_lore"))));
    }

    private static String statValue(Stat s, double v) {
        String f = switch (s.format()) {
            case PERCENT -> Formats.percent(v);
            case DECIMAL -> Formats.decimal(v);
            case FLAT -> Formats.integer(v);
        };
        return (v >= 0 ? "+" : "") + f;
    }

    private static Component bar(long progress, long target) {
        int filled = target <= 0 ? 10 : (int) Math.min(10, progress * 10 / target);
        return Messages.get("social.guild.progress.bar", Text.ph("full", "■".repeat(filled)), Text.ph("empty", "■".repeat(10 - filled)));
    }
}
