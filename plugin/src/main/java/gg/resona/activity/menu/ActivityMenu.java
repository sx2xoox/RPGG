package gg.resona.activity.menu;

import gg.resona.activity.Act;
import gg.resona.activity.ActivityService;
import gg.resona.activity.arena.ArenaService;
import gg.resona.activity.board.Leaderboards;
import gg.resona.activity.data.ActivityAccount;
import gg.resona.activity.data.ActivityData;
import gg.resona.activity.explore.ExploreService;
import gg.resona.activity.fishing.TournamentDirector;
import gg.resona.activity.logic.ArenaMath;
import gg.resona.activity.logic.Days;
import gg.resona.activity.logic.FishSize;
import gg.resona.activity.logic.RaceCheck;
import gg.resona.activity.logic.TournamentScore;
import gg.resona.activity.model.ActReward;
import gg.resona.activity.model.CommissionDef;
import gg.resona.activity.model.FishSpecies;
import gg.resona.activity.model.MilestoneDef;
import gg.resona.activity.model.RaceDef;
import gg.resona.activity.model.TournamentDef;
import gg.resona.adventure.fx.Displays;
import gg.resona.core.economy.Currency;
import gg.resona.core.economy.WalletService;
import gg.resona.core.text.Glyphs;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.core.util.Formats;
import gg.resona.core.util.ItemBuilder;
import gg.resona.hud.HudService;
import gg.resona.hud.MarkerKind;
import gg.resona.item.ItemService;
import gg.resona.profile.PlayerSession;
import gg.resona.ui.menu.Button;
import gg.resona.ui.menu.Menu;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 활동 수첩 ({@code /활동}): commissions, fishing, races, arena and exploration on the catalog background
 * {@code menu.bg.activity} (tab column 0, entry grid columns 2-8, bottom bar row 5).
 */
public final class ActivityMenu extends Menu {

    public enum Tab {
        COMMISSIONS, FISHING, RACES, ARENA, EXPLORE;

        public String id() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }

        public static Tab parse(String raw) {
            if (raw == null) return COMMISSIONS;
            for (Tab t : values()) if (t.id().equalsIgnoreCase(raw)) return t;
            return switch (raw) {
                case "의뢰" -> COMMISSIONS;
                case "낚시" -> FISHING;
                case "경주" -> RACES;
                case "투기장" -> ARENA;
                case "탐험" -> EXPLORE;
                default -> COMMISSIONS;
            };
        }
    }

    private static final int[] TAB_SLOTS = {0, 9, 18, 27, 36};
    private static final int[] GRID = grid();
    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("M/d HH:mm");

    private static int[] grid() {
        int[] out = new int[35];
        int n = 0;
        for (int r = 0; r < 5; r++) for (int c = 2; c < 9; c++) out[n++] = r * 9 + c;
        return out;
    }

    private final ActivityService svc;
    private final Act act;
    /** Reopens the screen this window came from (hub tile, NPC dialogue); null = slot 45 closes. */
    private final Runnable back;
    private Tab tab;
    private int page;

    public ActivityMenu(Player viewer, ActivityService svc, Tab tab) {
        this(viewer, svc, tab, null);
    }

    public ActivityMenu(Player viewer, ActivityService svc, Tab tab, Runnable back) {
        super(viewer, 6);
        this.svc = svc;
        this.act = svc.act;
        this.tab = tab;
        this.back = back;
    }

    @Override
    protected Component title() {
        String bg = Glyphs.has("menu.bg.activity") ? "menu.bg.activity" : "menu.bg.generic_6";
        return Menu.title(bg, Messages.get("activity.menu.title." + tab.id()));
    }

    static ItemStack icon(String model, Material fallback, Component name, List<Component> lore, boolean glint) {
        boolean has = Displays.hasModel(model);
        ItemBuilder b = ItemBuilder.of(has ? Material.PAPER : fallback).name(name).hideVanillaTooltip().menuItem();
        if (lore != null && !lore.isEmpty()) b.lore(lore);
        if (has) b.model(model);
        if (glint) b.glint(true);
        return b.build();
    }

    static List<Component> lines(String key, TagResolver... r) {
        List<Component> out = new ArrayList<>();
        for (String l : Messages.raw(key).split("<newline>")) out.add(Text.item(l, r));
        return out;
    }

    /** Ten-segment text bar. */
    static Component bar(int have, int need) {
        int full = need <= 0 ? 10 : (int) Math.floor(10.0 * Math.min(have, need) / need);
        return Text.item("<c:gold>" + "■".repeat(full) + "<c:dark>" + "■".repeat(10 - full));
    }

    @Override
    protected void render() {
        PlayerSession s = act.session(viewer);
        if (s == null) {
            act.plugin.sync(viewer::closeInventory);
            return;
        }
        for (Tab t : Tab.values()) {
            boolean on = t == tab;
            Material mat = switch (t) {
                case COMMISSIONS -> Material.WRITABLE_BOOK;
                case FISHING -> Material.FISHING_ROD;
                case RACES -> Material.LEATHER_BOOTS;
                case ARENA -> Material.IRON_SWORD;
                case EXPLORE -> Material.COMPASS;
            };
            set(TAB_SLOTS[t.ordinal()], Button.of(icon("gui/activity/tab_" + t.id() + (on ? "_on" : ""), mat,
                    Messages.item("activity.menu.tab." + t.id()), lines("activity.menu.tab_help." + t.id()), on), ctx -> {
                if (tab == t) return;
                tab = t;
                page = 0;
                gg.resona.ui.menu.MenuService.ownSound();
                viewer.playSound(viewer.getLocation(), Sound.UI_BUTTON_CLICK, 0.5f, 1.2f);
                new ActivityMenu(viewer, svc, tab, back).open();
            }));
        }
        switch (tab) {
            case COMMISSIONS -> commissions(s);
            case ARENA -> arena(s);
            default -> {
                List<Button> entries = switch (tab) {
                    case FISHING -> fishing(s);
                    case RACES -> races(s);
                    default -> explore(s);
                };
                paged(entries);
            }
        }
        if (back == null) {
            set(45, Button.of(icon("gui/close", Material.BARRIER, Messages.item("activity.menu.close"), List.of(), false),
                    ctx -> viewer.closeInventory()));
        } else {
            set(45, Button.of(icon("gui/back", Material.ARROW, Messages.item("activity.menu.back"), List.of(), false),
                    ctx -> {
                        viewer.closeInventory();
                        back.run();
                    }));
        }
        set(53, Button.display(icon("gui/activity/ledger", Material.BOOK, Messages.item("activity.menu.summary.name"), summary(s), false)));
    }

    private void paged(List<Button> entries) {
        int pages = Math.max(1, (entries.size() + GRID.length - 1) / GRID.length);
        page = Math.clamp(page, 0, pages - 1);
        for (int i = 0; i < GRID.length; i++) {
            int idx = page * GRID.length + i;
            if (idx < entries.size()) set(GRID[i], entries.get(idx));
        }
        if (page > 0) set(48, Button.of(icon("gui/arrow_prev", Material.ARROW, Messages.item("activity.menu.prev"), List.of(), false), ctx -> {
            page--;
            refresh();
        }));
        if (pages > 1) set(49, Button.display(icon("gui/page", Material.BOOK, Messages.item("activity.menu.page",
                Text.ph("page", page + 1), Text.ph("pages", pages)), List.of(), false)));
        if (page < pages - 1) set(50, Button.of(icon("gui/arrow_next", Material.ARROW, Messages.item("activity.menu.next"), List.of(), false), ctx -> {
            page++;
            refresh();
        }));
    }

    private List<Component> summary(PlayerSession s) {
        ActivityData d = act.peek(s);
        List<Component> out = new ArrayList<>();
        WalletService w = act.find(WalletService.class).orElse(null);
        long seals = w == null ? 0 : w.balance(s, Currency.ARTISAN_SEAL);
        out.add(Messages.item("activity.menu.summary.seals", Text.ph("amount", Formats.integer(seals))));
        long total = 0;
        for (long v : d.xp.values()) total += v;
        out.add(Messages.item("activity.menu.summary.xp", Text.ph("amount", Formats.integer(total))));
        for (String src : List.of("commission", "tournament", "race", "arena", "explore")) {
            long v = d.xp.getOrDefault(src, 0L);
            if (v > 0) out.add(Messages.item("activity.menu.summary.xp_line", Text.ph("source", Messages.get("activity.menu.source." + src)),
                    Text.ph("amount", Formats.integer(v))));
        }
        out.add(Component.empty());
        out.addAll(lines("activity.menu.summary.help"));
        return out;
    }

    private Component rewardLine(ActReward r, int level) {
        List<Component> parts = new ArrayList<>();
        long xp = Act.xpFor(r.xp(), level);
        if (xp > 0) parts.add(Messages.get("activity.reward.xp", Text.ph("amount", Formats.integer(xp))));
        if (r.goldMax() > 0) parts.add(Messages.get("activity.reward.gold", Text.ph("amount",
                r.goldMax() > r.goldMin() ? Formats.integer(r.goldMin()) + "~" + Formats.integer(r.goldMax()) : Formats.integer(r.goldMin()))));
        if (r.seals() > 0) parts.add(Messages.get("activity.reward.seals", Text.ph("amount", Formats.integer(r.seals()))));
        ItemService items = act.find(ItemService.class).orElse(null);
        for (Map.Entry<String, Integer> e : r.items().entrySet()) {
            Component name = items == null ? Component.text(e.getKey()) : items.def(e.getKey()).map(dd -> Text.mm(dd.name())).orElse(Component.text(e.getKey()));
            parts.add(Messages.get("activity.reward.item", Text.ph("item", name), Text.ph("amount", e.getValue())));
        }
        return parts.isEmpty() ? Messages.get("activity.menu.none") : Act.join(parts);
    }

    // ------------------------------------------------------------------ commissions

    private void commissions(PlayerSession s) {
        List<ActivityData.Slot> daily = svc.commissions.slots(s, CommissionDef.Cadence.DAILY);
        List<ActivityData.Slot> weekly = svc.commissions.slots(s, CommissionDef.Cadence.WEEKLY);
        int[] dailySlots = daily.size() <= 3 ? new int[]{12, 14, 16} : new int[]{11, 13, 15, 17, 29, 31};
        set(4 + 1, Button.display(icon("gui/activity/commission_header", Material.PAPER, Messages.item("activity.menu.commission.daily_header"),
                lines("activity.menu.commission.daily_help", Text.ph("rerolls", svc.commissions.rerollsLeft(s))), false)));
        for (int i = 0; i < daily.size() && i < dailySlots.length; i++) {
            final int index = i;
            set(dailySlots[i], card(s, daily.get(i), true, ctx -> {
                if (!ctx.right()) return;
                if (svc.commissions.reroll(s, index, false)) {
                    viewer.playSound(viewer.getLocation(), Sound.ITEM_BOOK_PAGE_TURN, 0.7f, 1.0f);
                    Messages.send(viewer, "activity.commission.rerolled");
                } else {
                    viewer.playSound(viewer.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 0.6f, 0.7f);
                    Messages.send(viewer, "activity.commission.no_reroll");
                }
                refresh();
            }));
        }
        set(23, Button.display(icon("gui/activity/commission_header_weekly", Material.PAPER, Messages.item("activity.menu.commission.weekly_header"),
                lines("activity.menu.commission.weekly_help"), false)));
        int[] weeklySlots = {32, 30, 34};
        for (int i = 0; i < weekly.size() && i < weeklySlots.length; i++) {
            set(weeklySlots[i], card(s, weekly.get(i), false, ctx -> {
            }));
        }
        String day = Days.day(act.now(), act.config.zone());
        set(40, Button.display(icon("gui/activity/commission_clock", Material.CLOCK, Messages.item("activity.menu.commission.reset"),
                lines("activity.menu.commission.reset_help", Text.ph("day", day)), false)));
    }

    private Button card(PlayerSession s, ActivityData.Slot slot, boolean daily, java.util.function.Consumer<gg.resona.ui.menu.ClickContext> click) {
        CommissionDef def = svc.commissions.def(slot.id);
        if (def == null) return Button.display(icon("gui/activity/commission_done", Material.PAPER, Component.text(slot.id), List.of(), false));
        List<Component> lore = new ArrayList<>();
        lore.add(Messages.item("activity.menu.commission.from", Text.ph("who", Text.mm(def.requester())),
                Text.ph("profession", Messages.get("profession.name." + def.profession()))));
        lore.add(Component.empty());
        for (String l : def.text()) lore.add(Text.item("<c:muted>" + l));
        lore.add(Component.empty());
        lore.add(Messages.item("activity.menu.commission.goal." + def.kind().id(), Text.ph("count", def.count()),
                Text.ph("what", goalWhat(def))));
        if (def.kind() == CommissionDef.Kind.CRAFT && def.minQuality() > 0) {
            lore.add(Messages.item("activity.menu.commission.quality", Text.ph("quality", Messages.get("item.quality.q" + def.minQuality()))));
        }
        if (def.kind() == CommissionDef.Kind.FISH && def.minLength() > 0) {
            lore.add(Messages.item("activity.menu.commission.length", Text.ph("cm", Formats.decimal(def.minLength()))));
        }
        lore.add(Messages.item("activity.menu.commission.progress", Text.ph("bar", bar(slot.progress, def.count())),
                Text.ph("have", slot.progress), Text.ph("need", def.count())));
        lore.add(Messages.item("activity.menu.commission.reward", Text.ph("reward", rewardLine(def.rewards(), s.level()))));
        if (def.kind() == CommissionDef.Kind.CRAFT) lore.add(Messages.item("activity.menu.commission.masterwork"));
        if (slot.paid) {
            lore.add(Component.empty());
            lore.add(Messages.item("activity.menu.commission.paid"));
        } else if (daily) {
            lore.add(Component.empty());
            lore.add(Messages.item("activity.menu.commission.reroll", Text.ph("left", svc.commissions.rerollsLeft(s))));
        }
        String model = slot.paid ? "gui/activity/commission_done" : "gui/activity/commission_" + def.kind().id() + (daily ? "" : "_weekly");
        Material mat = switch (def.kind()) {
            case CRAFT -> Material.CRAFTING_TABLE;
            case GATHER -> Material.IRON_PICKAXE;
            case FISH -> Material.COD;
        };
        return Button.of(icon(model, slot.paid ? Material.MAP : mat, Text.mm(def.name()), lore, slot.masterwork && !slot.paid), click);
    }

    private Component goalWhat(CommissionDef def) {
        if (def.keys().isEmpty()) return Messages.get("activity.menu.commission.any", Text.ph("profession", Messages.get("profession.name." + def.profession())));
        List<Component> names = new ArrayList<>();
        for (String k : def.keys().stream().sorted().toList()) {
            names.add(keyName(def, k));
            if (names.size() >= 3) break;
        }
        Component out = Component.join(net.kyori.adventure.text.JoinConfiguration.separator(Component.text(", ")), names);
        if (def.keys().size() > 3) out = out.append(Messages.get("activity.menu.commission.and_more", Text.ph("n", def.keys().size() - 3)));
        return out;
    }

    /** What a key makes or yields: recipe output, node's main yield, or the fish. */
    private Component keyName(CommissionDef def, String key) {
        ItemService items = act.find(ItemService.class).orElse(null);
        if (def.kind() == CommissionDef.Kind.CRAFT) {
            var rd = act.plugin.content().registry("recipes").flatMap(r -> r.find(key)).orElse(null);
            if (rd instanceof gg.resona.profession.model.RecipeDef r && r.name() != null && !r.name().isBlank()) return Text.mm(r.name());
        }
        String item = switch (def.kind()) {
            case FISH -> key;
            case CRAFT -> act.plugin.content().registry("recipes").flatMap(r -> r.find(key))
                    .map(o -> o instanceof gg.resona.profession.model.RecipeDef rd ? rd.output().item() : null).orElse(null);
            case GATHER -> act.plugin.content().registry("gathering_nodes").flatMap(r -> r.find(key))
                    .map(o -> o instanceof gg.resona.profession.model.NodeDef nd ? mainYield(nd) : null).orElse(null);
        };
        if (item != null && items != null) {
            var d = items.def(item);
            if (d.isPresent()) return Text.mm(d.get().name());
        }
        return Component.text(key);
    }

    private static String mainYield(gg.resona.profession.model.NodeDef nd) {
        for (var y : nd.yields()) if (!y.rare() && y.chance() >= 1 && !y.items().isEmpty()) return y.items().getFirst();
        return nd.yields().isEmpty() || nd.yields().getFirst().items().isEmpty() ? null : nd.yields().getFirst().items().getFirst();
    }

    // ------------------------------------------------------------------ fishing

    private List<Button> fishing(PlayerSession s) {
        List<Button> out = new ArrayList<>();
        long now = act.now();
        for (TournamentDef d : act.tournaments.all().stream().sorted(Comparator.comparing(TournamentDef::id)).toList()) {
            TournamentDirector.Running r = svc.tournaments.runningIn(d.zone());
            List<Component> lore = new ArrayList<>();
            lore.add(Messages.item("activity.menu.tournament.zone", Text.ph("zone", act.zoneName(d.zone()))));
            for (String l : d.description()) lore.add(Text.item("<c:muted>" + l));
            lore.add(Component.empty());
            boolean live = r != null && r.def == d;
            if (live) {
                lore.add(Messages.item("activity.menu.tournament.live", Text.ph("time", Formats.duration((r.end - now) / 1000))));
                List<UUID> rank = r.ranking();
                for (int i = 0; i < Math.min(3, rank.size()); i++) {
                    TournamentScore sc = r.cards.get(rank.get(i));
                    lore.add(Messages.item("activity.menu.tournament.place", Text.ph("place", i + 1),
                            Text.ph("player", r.names.getOrDefault(rank.get(i), "?")), Text.ph("score", sc == null ? 0 : sc.score())));
                }
                int mine = rank.indexOf(viewer.getUniqueId());
                if (mine >= 0) lore.add(Messages.item("activity.menu.tournament.mine", Text.ph("place", mine + 1)));
            } else {
                long next = svc.tournaments.nextStart(d, now);
                lore.add(Messages.item("activity.menu.tournament.next", Text.ph("when",
                        next < 0 ? Messages.get("activity.menu.none") : Component.text(WHEN.format(Instant.ofEpochMilli(next).atZone(act.config.zone()))))));
                lore.add(Messages.item("activity.menu.tournament.length", Text.ph("minutes", d.durationSeconds() / 60)));
            }
            lore.add(Messages.item("activity.menu.tournament.rule", Text.ph("min", d.minCatches())));
            if (!d.places().isEmpty()) lore.add(Messages.item("activity.menu.tournament.first",
                    Text.ph("reward", rewardLine(d.places().getFirst(), act.zoneLevel(d.zone())))));
            if (act.peek(s).tourney.firstWins.contains(d.id())) lore.add(Messages.item("activity.menu.tournament.won_before"));
            out.add(Button.of(icon("gui/activity/tournament" + (live ? "_live" : ""), Material.FISHING_ROD,
                    Text.mm(d.name()), lore, live), ctx -> waypoint("tournament", d.zone(), null)));
        }
        ActivityAccount acc = s.account().data().get(Act.ACCOUNT);
        ItemService items = act.find(ItemService.class).orElse(null);
        List<FishSpecies> fish = new ArrayList<>(act.fish.all());
        fish.sort(Comparator.comparingDouble(FishSpecies::maxCm).thenComparing(FishSpecies::id));
        for (FishSpecies f : fish) {
            ActivityAccount.FishRecord rec = acc.fish.get(f.id());
            boolean seen = rec != null && rec.caught > 0;
            List<Component> lore = new ArrayList<>();
            lore.add(Messages.item("activity.menu.fish.range", Text.ph("min", Formats.decimal(f.minCm())), Text.ph("max", Formats.decimal(f.maxCm()))));
            FishSize.Grade bestGrade = seen ? FishSize.grade(f, rec.best) : FishSize.Grade.NORMAL;
            if (seen) {
                lore.add(Messages.item("activity.menu.fish.best", Text.ph("cm", Formats.decimal(rec.best))));
                if (bestGrade != FishSize.Grade.NORMAL) lore.add(Messages.item("activity.menu.fish.trophy." + bestGrade.id()));
                lore.add(Messages.item("activity.menu.fish.caught", Text.ph("count", rec.caught), Text.ph("big", rec.big),
                        Text.ph("trophies", rec.trophies)));
                if (rec.records > 0) lore.add(Messages.item("activity.menu.fish.records", Text.ph("count", rec.records)));
            } else {
                lore.add(Messages.item("activity.menu.fish.unseen"));
            }
            List<Leaderboards.Entry> top = act.boards.top("fish:" + f.id(), 3, false, this::refreshLater);
            if (!top.isEmpty()) {
                lore.add(Component.empty());
                lore.add(Messages.item("activity.menu.fish.server"));
                for (int i = 0; i < top.size(); i++) lore.add(Messages.item("activity.menu.fish.server_line", Text.ph("place", i + 1),
                        Text.ph("player", top.get(i).name()), Text.ph("cm", Formats.decimal(top.get(i).score() / 10.0))));
            }
            ItemStack base = items == null ? null : items.create(f.id(), 1);
            ItemStack shown;
            Component name = svc.fishing.fishName(f.id());
            if (seen && bestGrade != FishSize.Grade.NORMAL) {
                // the trophy wall: the best catch's size tier as a mounted plaque (bronze / silver / gold)
                shown = icon("gui/activity/fish_plaque_" + bestGrade.id(), Material.COD, name, lore, bestGrade == FishSize.Grade.RECORD);
            } else if (base != null && seen) {
                shown = ItemBuilder.of(base).name(name).lore(lore).hideVanillaTooltip().menuItem().build();
            } else {
                shown = icon("gui/activity/fish_unknown", Material.COD, seen ? name : Messages.item("activity.menu.fish.unknown_name"), lore, false);
            }
            out.add(Button.display(shown));
        }
        return out;
    }

    private boolean refreshQueued;

    private void refreshLater() {
        if (refreshQueued) return;
        refreshQueued = true;
        act.plugin.sync(() -> {
            refreshQueued = false;
            if (viewer.getOpenInventory().getTopInventory().getHolder() == this) refresh();
        });
    }

    private void waypoint(String kind, String zone, Location at) {
        HudService hud = act.hud();
        Location to = at;
        if (to == null) {
            gg.resona.zone.ZoneService zs = act.zones();
            if (zs == null) return;
            to = zs.pois().stream().filter(p -> p.zone().equals(zone)).findFirst()
                    .map(p -> new Location(zs.world(p), p.x(), Double.isNaN(p.y()) ? 64 : p.y(), p.z())).orElse(null);
        }
        if (hud == null || to == null || to.getWorld() == null) return;
        hud.setMarker(viewer, "activity:" + kind, MarkerKind.WAYPOINT, to);
        Messages.send(viewer, "activity.menu.waypoint_set");
        viewer.playSound(viewer.getLocation(), Sound.UI_CARTOGRAPHY_TABLE_TAKE_RESULT, 0.6f, 1.2f);
    }

    // ------------------------------------------------------------------ races

    private List<Button> races(PlayerSession s) {
        List<Button> out = new ArrayList<>();
        ActivityData d = act.peek(s);
        List<RaceDef> all = new ArrayList<>(act.races.all());
        all.sort(Comparator.comparingInt(RaceDef::level).thenComparing(RaceDef::id));
        String today = Days.day(act.now(), act.config.zone());
        for (RaceDef r : all) {
            ActivityData.RaceRecord rec = d.races.get(r.id());
            List<Component> lore = new ArrayList<>();
            lore.add(Messages.item("activity.menu.race.zone", Text.ph("zone", act.zoneName(r.zone())),
                    Text.ph("mode", Messages.get("activity.race.mode." + r.mode().id()))));
            lore.add(Messages.item("activity.menu.race.shape", Text.ph("count", r.checkpoints().size()), Text.ph("laps", r.laps())));
            for (String l : r.description()) lore.add(Text.item("<c:muted>" + l));
            lore.add(Component.empty());
            lore.add(Messages.item("activity.menu.race.medals", Text.ph("t_gold", RaceCheck.format(r.medals()[0])),
                    Text.ph("t_silver", RaceCheck.format(r.medals()[1])), Text.ph("t_bronze", RaceCheck.format(r.medals()[2]))));
            if (rec != null && rec.best > 0) lore.add(Messages.item("activity.menu.race.best", Text.ph("time", RaceCheck.format(rec.best)),
                    Text.ph("medal", Messages.get("activity.race.medal." + rec.medal))));
            if (rec != null && rec.bestOpen > 0) lore.add(Messages.item("activity.menu.race.best_open", Text.ph("time", RaceCheck.format(rec.bestOpen))));
            if (rec == null || (rec.best == 0 && rec.bestOpen == 0)) lore.add(Messages.item("activity.menu.race.never"));
            List<Leaderboards.Entry> top = act.boards.top("race:" + r.id(), 3, true, this::refreshLater);
            if (!top.isEmpty()) {
                lore.add(Messages.item("activity.menu.race.server"));
                for (int i = 0; i < top.size(); i++) lore.add(Messages.item("activity.menu.race.server_line", Text.ph("place", i + 1),
                        Text.ph("player", top.get(i).name()), Text.ph("time", RaceCheck.format(top.get(i).score()))));
            }
            int runsToday = rec != null && today.equals(rec.day) ? rec.today : 0;
            lore.add(Messages.item("activity.menu.race.reward", Text.ph("reward",
                    rewardLine(r.rewards().scaled(runsToday == 0 ? 1 : act.config.raceRepeatShare()), Math.min(r.level(), s.level() + 5)))));
            lore.add(Component.empty());
            lore.addAll(lines("activity.menu.race.click"));
            int medal = rec == null ? 3 : rec.medal;
            String model = medal < 3 ? "gui/activity/medal_" + new String[]{"gold", "silver", "bronze"}[medal] : "gui/activity/race_" + r.mode().id();
            out.add(Button.of(icon(model, Material.LEATHER_BOOTS, Text.mm(r.name()), lore, medal == 0), ctx -> {
                Location start = svc.races.startLocation(r);
                if (start == null) {
                    double[] p = svc.races.resolve(r.start());
                    var w = svc.races.world(r);
                    if (w != null) start = new Location(w, p[0], 64, p[1]);
                }
                if (start != null && start.getWorld() == viewer.getWorld() && start.distanceSquared(viewer.getLocation()) <= 64) {
                    viewer.closeInventory();
                    svc.races.start(viewer, r, false);
                } else {
                    waypoint("race", r.zone(), start);
                }
            }));
        }
        return out;
    }

    // ------------------------------------------------------------------ arena

    private void arena(PlayerSession s) {
        ArenaService a = svc.arena;
        ArenaService.Mode queued = a.queued(viewer);
        boolean in = a.inMatch(viewer);
        int slot = 11;
        for (ArenaService.Mode m : ArenaService.Mode.values()) {
            int rating = a.rating(s, m);
            ActivityData.Arena ad = act.peek(s).arena;
            boolean season = a.season().equals(ad.season);
            int wins = season ? ad.wins.getOrDefault(m.id, 0) : 0, losses = season ? ad.losses.getOrDefault(m.id, 0) : 0;
            List<Component> lore = new ArrayList<>(lines("activity.menu.arena.about." + m.id));
            lore.add(Component.empty());
            lore.add(Messages.item("activity.menu.arena.rating", Text.ph("rating", rating),
                    Text.ph("rank", Messages.get("activity.arena.rank." + ArenaMath.rank(rating)))));
            lore.add(Messages.item("activity.menu.arena.record", Text.ph("wins", wins), Text.ph("losses", losses)));
            lore.add(Messages.item("activity.menu.arena.queue", Text.ph("count", a.queueSize(m))));
            lore.add(Component.empty());
            lore.add(Messages.item(queued == m ? "activity.menu.arena.click_leave" : in ? "activity.menu.arena.in_match" : "activity.menu.arena.click_join"));
            final ArenaService.Mode mode = m;
            set(slot, Button.of(icon("gui/activity/arena_" + m.id + (queued == m ? "_on" : ""), Material.IRON_SWORD,
                    Messages.item("activity.arena.mode." + m.id), lore, queued == m), ctx -> {
                if (a.queued(viewer) == mode) a.leaveQueue(viewer);
                else if (a.queued(viewer) == null && !a.inMatch(viewer)) a.join(viewer, mode);
                refresh();
            }));
            slot += 2;
        }
        set(15, Button.display(icon("gui/activity/arena_rules", Material.BOOK, Messages.item("activity.menu.arena.rules_name"),
                lines(act.config.normalized() ? "activity.menu.arena.rules_normalized" : "activity.menu.arena.rules_bracketed",
                        Text.ph("share", Formats.percent(act.config.normalizedShare())), Text.ph("seconds", act.config.matchSeconds()),
                        Text.ph("full", act.config.fullMatches())), false)));
        int rank = act.peek(s).arena.bestRank;
        set(17, Button.display(icon("gui/activity/rank_" + rank, Material.GOLD_NUGGET, Messages.item("activity.menu.arena.badge",
                Text.ph("rank", Messages.get("activity.arena.rank." + rank))), lines("activity.menu.arena.badge_help"), rank > 0)));
        // season boards
        int[] boardSlots = {29, 33};
        int bi = 0;
        for (ArenaService.Mode m : ArenaService.Mode.values()) {
            List<Leaderboards.Entry> top = act.boards.top("arena:" + a.season() + ":" + m.id, 8, false, this::refreshLater);
            List<Component> lore = new ArrayList<>();
            if (top.isEmpty()) lore.add(Messages.item("activity.menu.arena.board_empty"));
            for (int i = 0; i < top.size(); i++) lore.add(Messages.item("activity.menu.arena.board_line", Text.ph("place", i + 1),
                    Text.ph("player", top.get(i).name()), Text.ph("rating", top.get(i).score())));
            set(boardSlots[bi++], Button.display(icon("gui/activity/arena_board", Material.PAINTING, Messages.item("activity.menu.arena.board",
                    Text.ph("mode", Messages.get("activity.arena.mode." + m.id)), Text.ph("season", a.season())), lore, false)));
        }
        if (in) set(31, Button.of(icon("gui/activity/arena_forfeit", Material.WHITE_BANNER, Messages.item("activity.menu.arena.forfeit"),
                lines("activity.menu.arena.forfeit_help"), false), ctx -> {
            a.forfeit(viewer);
            viewer.closeInventory();
        }));
    }

    // ------------------------------------------------------------------ exploration

    private List<Button> explore(PlayerSession s) {
        List<Button> out = new ArrayList<>();
        ExploreService ex = svc.explore;
        for (MilestoneDef d : ex.ordered()) {
            ExploreService.Progress pr = ex.progress(s, d);
            List<Component> lore = new ArrayList<>();
            Component where = d.kind() == MilestoneDef.Kind.POIS ? act.zoneName(d.region()) : Messages.get("activity.menu.explore.everywhere");
            lore.add(Messages.item("activity.menu.explore.kind." + d.kind().id(), Text.ph("where", where), Text.ph("count", pr.need())));
            lore.add(Messages.item("activity.menu.explore.progress", Text.ph("bar", bar(pr.have(), pr.need())),
                    Text.ph("have", pr.have()), Text.ph("need", pr.need())));
            int level = d.kind() == MilestoneDef.Kind.POIS ? Math.min(act.zoneLevel(d.region()), s.level() + 5) : s.level();
            lore.add(Messages.item("activity.menu.explore.reward", Text.ph("reward", rewardLine(d.rewards(), Math.max(1, level)))));
            if (d.xpBonus() > 0) lore.add(Messages.item("activity.menu.explore.bonus", Text.ph("bonus", Formats.percent(d.xpBonus()))));
            if (pr.paid()) lore.add(Messages.item("activity.menu.explore.done"));
            String model = pr.paid() ? "gui/activity/explore_done" : "gui/activity/explore_" + d.kind().id();
            Material mat = switch (d.kind()) {
                case POIS -> Material.FILLED_MAP;
                case ZONES -> Material.COMPASS;
                case LORE -> Material.WRITTEN_BOOK;
            };
            out.add(Button.display(icon(model, mat, Text.mm(d.name()), lore, pr.paid())));
        }
        out.add(Button.display(icon("gui/activity/explore_bonus", Material.EXPERIENCE_BOTTLE, Messages.item("activity.menu.explore.total_name"),
                lines("activity.menu.explore.total", Text.ph("bonus", Formats.percent(ex.bonus(s))),
                        Text.ph("cap", Formats.percent(act.config.exploreBonusCap()))), false)));
        return out;
    }
}
