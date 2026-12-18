package gg.resona.progression.ui;

import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.core.util.Formats;
import gg.resona.item.model.ItemDef;
import gg.resona.profile.PlayerSession;
import gg.resona.progression.Progression;
import gg.resona.progression.season.SeasonClock;
import gg.resona.progression.season.SeasonData;
import gg.resona.progression.season.SeasonDef;
import gg.resona.progression.season.SeasonService;
import gg.resona.progression.title.TitleDef;
import gg.resona.ui.menu.Button;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Season record (시즌 기록), laid out on {@code menu.bg.season}: season header (slot 4), this week's objectives
 * (row 1), the tier rail (row 2, nine tiers per page) with each tier's rewards right below it (row 3), and the
 * season-long objectives (row 4).
 */
public final class SeasonMenu extends ProgressionMenu {

    private static final int TRACK = 9;
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy.MM.dd");
    private int trackPage = -1;

    public SeasonMenu(Player viewer, Progression pg, @Nullable Runnable back) {
        super(viewer, pg, "menu.bg.season", back);
    }

    @Override
    protected Component heading() {
        SeasonDef d = pg.seasons().active();
        return d == null ? Messages.get("progression.season.menu.title_none")
                : Messages.get("progression.season.menu.title", Text.ph("season", Text.mm(d.name())));
    }

    private String date(long millis) {
        return DATE.format(Instant.ofEpochMilli(millis).atZone(pg.ctx().config().zone()));
    }

    @Override
    protected void render(PlayerSession s) {
        SeasonService ss = pg.seasons();
        backButton();
        set(53, archiveButton(s));
        SeasonDef d = ss.active();
        if (d == null) {
            SeasonDef next = ss.next();
            List<Component> lore = next == null ? List.of(Messages.item("progression.season.menu.none_planned"))
                    : List.of(Messages.item("progression.season.menu.next", Text.ph("season", Text.mm(next.name())), Text.ph("date", date(next.start()))));
            set(22, Button.display(Ui.icon("gui/feature/season", Material.CLOCK, Messages.item("progression.season.menu.no_season"), lore)));
            return;
        }
        ss.sync(s);
        long now = System.currentTimeMillis();
        long points = ss.points(s);
        int tier = ss.tier(s);
        int max = d.maxTier();
        int week = ss.week(d);
        List<Component> head = new ArrayList<>();
        head.addAll(Ui.content(List.of(d.description().split("<newline>")), "muted"));
        head.add(Component.empty());
        head.add(Messages.item("progression.season.menu.dates", Text.ph("start", date(d.start())), Text.ph("end", date(d.end() - 1))));
        head.add(Messages.item("progression.season.menu.remaining", Text.ph("time", Formats.duration(SeasonClock.remaining(now, d.end()) / 1000))));
        head.add(Messages.item("progression.season.menu.week", Text.ph("week", week + 1), Text.ph("weeks", SeasonClock.weeks(d.start(), d.end())),
                Text.ph("time", Formats.duration(Math.max(0, ss.weekEnds(d) - now) / 1000))));
        head.add(Component.empty());
        head.add(Messages.item("progression.season.menu.tier", Text.ph("tier", tier), Text.ph("max", max)));
        long inTier = tier >= max ? d.pointsPerTier() : points - (long) tier * d.pointsPerTier();
        head.add(Messages.item("progression.season.menu.points", Text.ph("bar", Ui.bar((double) inTier / d.pointsPerTier(), 10)),
                Text.ph("have", Formats.integer(Math.min(inTier, d.pointsPerTier()))), Text.ph("need", Formats.integer(d.pointsPerTier())),
                Text.ph("total", Formats.integer(points))));
        head.add(Component.empty());
        head.addAll(Ui.lines("progression.season.menu.no_power"));
        set(4, Button.display(Ui.icon("gui/feature/season", Material.CLOCK, Text.item("<c:primary>" + Text.escape(Text.plain(Text.mm(d.name()))) + "</c:primary>"),
                head, true)));

        int weekly = 9;
        int seasonal = 37;
        for (SeasonService.ObjectiveView o : ss.objectives(s)) {
            if (o.weekly() && weekly <= 17) set(weekly++, objective(o));
            else if (!o.weekly() && seasonal <= 43) set(seasonal++, objective(o));
        }

        int pages = Math.max(1, (max + TRACK - 1) / TRACK);
        if (trackPage < 0) trackPage = Math.min(pages - 1, Math.max(0, tier) / TRACK);
        trackPage = Math.clamp(trackPage, 0, pages - 1);
        for (int i = 0; i < TRACK; i++) {
            int t = trackPage * TRACK + i + 1;
            if (t > max) break;
            set(18 + i, reward(d, t, tier));
            Button prize = prize(d, t, tier);
            if (prize != null) set(27 + i, prize);
        }
        if (trackPage > 0) set(48, Button.of(Ui.icon("gui/arrow_prev", Material.ARROW, Messages.item("progression.season.menu.track_prev"), List.of()), ctx -> {
            trackPage--;
            click();
            refresh();
        }));
        set(49, Button.display(Ui.icon("gui/season_progress", Material.EXPERIENCE_BOTTLE,
                Messages.item("progression.season.menu.track", Text.ph("from", trackPage * TRACK + 1), Text.ph("to", Math.min(max, (trackPage + 1) * TRACK))),
                Ui.lines("progression.season.menu.track_help"))));
        if (trackPage < pages - 1) set(50, Button.of(Ui.icon("gui/arrow_next", Material.ARROW, Messages.item("progression.season.menu.track_next"), List.of()), ctx -> {
            trackPage++;
            click();
            refresh();
        }));
    }

    private Button objective(SeasonService.ObjectiveView o) {
        SeasonDef.Objective ob = o.objective();
        List<Component> lore = new ArrayList<>();
        lore.add(Messages.item(o.weekly() ? "progression.season.menu.weekly" : "progression.season.menu.seasonal"));
        lore.add(Messages.item("progression.season.menu.reward_points", Text.ph("points", Formats.integer(ob.points()))));
        lore.add(Component.empty());
        long p = Math.min(o.progress(), ob.goal());
        lore.add(o.done() ? Messages.item("progression.season.menu.objective_done")
                : Messages.item("progression.season.menu.objective_progress", Text.ph("bar", Ui.bar((double) p / ob.goal(), 10)),
                Text.ph("have", Formats.integer(p)), Text.ph("goal", Formats.integer(ob.goal()))));
        Component name = Text.noItalic(Text.mm((o.done() ? "<c:success>" : "<c:text>") + ob.text(), Text.ph("goal", Formats.integer(ob.goal()))));
        String model = o.done() ? "gui/quest/completed" : o.weekly() ? "gui/quest/weekly" : "gui/quest/main";
        Material mat = o.done() ? Material.LIME_DYE : o.weekly() ? Material.PAPER : Material.MAP;
        return Button.display(Ui.icon(model, mat, name, lore, o.done()));
    }

    private Button reward(SeasonDef d, int t, int tier) {
        boolean got = t <= tier;
        List<Component> lore = new ArrayList<>();
        List<SeasonDef.Reward> rewards = d.rewardsAt(t);
        if (rewards.isEmpty()) lore.add(Messages.item("progression.season.menu.reward_none"));
        Material mat = got ? Material.LIME_STAINED_GLASS_PANE : Material.GRAY_STAINED_GLASS_PANE;
        for (SeasonDef.Reward r : rewards) lore.add(rewardLine(r));
        if (t == d.maxTier() && d.finishTitle() != null) {
            TitleDef td = pg.titles().def(d.finishTitle());
            if (td != null) lore.add(Messages.item("progression.season.menu.reward_title", Text.ph("title", pg.titles().name(td))));
        }
        lore.add(Component.empty());
        lore.add(Messages.item(got ? "progression.season.menu.reward_got" : "progression.season.menu.reward_need",
                Text.ph("points", Formats.integer((long) t * d.pointsPerTier()))));
        String model = got ? "gui/season_progress" : "gui/season_progress_empty";
        Component name = Messages.item(got ? "progression.season.menu.tier_got" : "progression.season.menu.tier_name", Text.ph("tier", t));
        return Button.display(Ui.icon(model, mat, name, lore, t == tier && got));
    }

    /** The reward of tier {@code t} as its own icon under the rail; null when the tier gives nothing. */
    private @Nullable Button prize(SeasonDef d, int t, int tier) {
        List<SeasonDef.Reward> rewards = d.rewardsAt(t);
        boolean finish = t == d.maxTier() && d.finishTitle() != null && pg.titles().def(d.finishTitle()) != null;
        if (rewards.isEmpty() && !finish) return null;
        boolean got = t <= tier;
        List<Component> lore = new ArrayList<>();
        for (SeasonDef.Reward r : rewards) lore.add(rewardLine(r));
        if (finish) lore.add(Messages.item("progression.season.menu.reward_title", Text.ph("title", pg.titles().name(pg.titles().def(d.finishTitle())))));
        lore.add(Component.empty());
        lore.add(Messages.item(got ? "progression.season.menu.reward_got" : "progression.season.menu.reward_need",
                Text.ph("points", Formats.integer((long) t * d.pointsPerTier()))));
        SeasonDef.Reward first = rewards.isEmpty() ? null : rewards.getFirst();
        String kind = first == null ? "title" : first.kind().name().toLowerCase(java.util.Locale.ROOT);
        Material mat = first == null ? Material.NAME_TAG : switch (first.kind()) {
            case GOLD -> Material.GOLD_NUGGET;
            case BOUNTY_TOKEN -> Material.EMERALD;
            case ITEM -> itemMaterial(first.id());
            case TITLE -> Material.NAME_TAG;
        };
        Component name = Messages.item(got ? "progression.season.menu.tier_got" : "progression.season.menu.tier_name", Text.ph("tier", t));
        return Button.display(Ui.icon("gui/season/reward_" + kind, mat, name, lore, false));
    }

    private Material itemMaterial(String id) {
        ItemDef def = pg.ctx().items == null ? null : pg.ctx().items.def(id).orElse(null);
        Material m = def == null || def.material() == null ? null : Material.matchMaterial(def.material());
        return m == null || !m.isItem() || m.isAir() ? Material.CHEST : m;
    }

    private Component rewardLine(SeasonDef.Reward r) {
        return switch (r.kind()) {
            case GOLD -> Messages.item("progression.season.menu.reward_gold", Text.ph("amount", Formats.integer(r.amount())));
            case BOUNTY_TOKEN -> Messages.item("progression.season.menu.reward_token", Text.ph("amount", Formats.integer(r.amount())));
            case ITEM -> {
                ItemDef def = pg.ctx().items == null ? null : pg.ctx().items.def(r.id()).orElse(null);
                yield Messages.item("progression.season.menu.reward_item", Text.ph("item", def == null ? r.id() : def.name()),
                        Text.ph("amount", r.amount()));
            }
            case TITLE -> {
                TitleDef td = pg.titles().def(r.id());
                yield Messages.item("progression.season.menu.reward_title", Text.ph("title", td == null ? Component.text(r.id()) : pg.titles().name(td)));
            }
        };
    }

    private Button archiveButton(PlayerSession s) {
        List<SeasonData.Archived> arch = pg.seasons().archive(s);
        List<Component> lore = new ArrayList<>();
        if (arch.isEmpty()) lore.add(Messages.item("progression.season.menu.archive_empty"));
        for (SeasonData.Archived a : arch) {
            SeasonDef d = pg.seasons().season(a.season);
            Component name = d == null ? Component.text(a.season) : Text.mm(d.name());
            lore.add(Messages.item("progression.season.menu.archive_line", Text.ph("season", name), Text.ph("tier", a.tier),
                    Text.ph("points", Formats.integer(a.points)), Text.ph("date", date(a.endedAt))));
        }
        return Button.display(Ui.icon("gui/journal/tab_completed", Material.BOOKSHELF, Messages.item("progression.season.menu.archive"), lore));
    }
}
