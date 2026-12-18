package gg.resona.activity.fishing;

import gg.resona.activity.Act;
import gg.resona.activity.data.ActivityData;
import gg.resona.activity.logic.FishSize;
import gg.resona.activity.logic.TournamentScore;
import gg.resona.activity.model.ActReward;
import gg.resona.activity.model.FishSpecies;
import gg.resona.activity.model.TournamentDef;
import gg.resona.core.event.Activity;
import gg.resona.core.event.RpgActivityEvent;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.core.util.Formats;
import gg.resona.hud.Toast;
import gg.resona.item.ItemService;
import gg.resona.profile.PlayerSession;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Fishing tournaments (docs/modules/diversity_activities.md §2): announces, runs and settles tournaments at their
 * scheduled times. State lives in memory; stopping the server settles a tournament past half time and voids one
 * before it.
 */
public final class TournamentDirector {

    /** One running tournament. */
    public static final class Running {
        public final TournamentDef def;
        public final long start;
        public final long end;
        public final LinkedHashMap<UUID, TournamentScore> cards = new LinkedHashMap<>();
        public final Map<UUID, String> names = new HashMap<>();
        final BossBar bar;
        final Set<UUID> viewers = new HashSet<>();
        long lastBroadcast;

        Running(TournamentDef def, long start, long end, BossBar bar) {
            this.def = def;
            this.start = start;
            this.end = end;
            this.bar = bar;
            this.lastBroadcast = start;
        }

        public List<UUID> ranking() {
            return TournamentScore.rank(cards);
        }
    }

    private final Act act;
    private final Map<String, Running> running = new LinkedHashMap<>();
    /** Slots already started or announced (id@startMillis). */
    private final Set<String> started = new HashSet<>();
    private final Set<String> announced = new HashSet<>();
    private final long bootedAt = System.currentTimeMillis();

    public TournamentDirector(Act act) {
        this.act = act;
    }

    public Collection<Running> running() {
        return running.values();
    }

    public @Nullable Running runningIn(String zone) {
        for (Running r : running.values()) if (r.def.zone().equals(zone)) return r;
        return null;
    }

    /** Start of the next slot of a tournament at or after {@code from} (ms), or -1. */
    public long nextStart(TournamentDef d, long from) {
        ZonedDateTime now = Instant.ofEpochMilli(from).atZone(act.config.zone());
        for (int day = 0; day < 8; day++) {
            LocalDate date = now.toLocalDate().plusDays(day);
            if (!d.days().contains(date.getDayOfWeek())) continue;
            long best = -1;
            for (var t : d.times()) {
                long at = date.atTime(t).atZone(act.config.zone()).toInstant().toEpochMilli();
                if (at >= from && (best < 0 || at < best)) best = at;
            }
            if (best >= 0) return best;
        }
        return -1;
    }

    /** One-second tick: schedule, timers, broadcasts and settling. */
    public void tick() {
        long now = act.now();
        if (act.config.tournamentsEnabled()) {
            for (TournamentDef d : act.tournaments.all()) {
                if (running.containsKey(d.id())) continue;
                // slot that started within the last minute (late boot or a tick hiccup), else the next one
                long recent = nextStart(d, now - 60_000);
                if (recent >= 0 && recent <= now && recent >= bootedAt - 60_000) {
                    String key = d.id() + "@" + recent;
                    if (started.add(key)) start(d, now, recent + d.durationSeconds() * 1000L);
                    continue;
                }
                long next = nextStart(d, now);
                if (next >= 0 && next - now <= d.warnSeconds() * 1000L && announced.add(d.id() + "@" + next)) {
                    announce(d, next - now);
                }
            }
        }
        for (Running r : List.copyOf(running.values())) {
            if (now >= r.end) {
                settle(r, true);
                continue;
            }
            updateBar(r, now);
            if (now - r.lastBroadcast >= act.config.tournamentBroadcastSeconds() * 1000L) {
                r.lastBroadcast = now;
                broadcastTop(r);
            }
        }
    }

    private void announce(TournamentDef d, long inMillis) {
        Component msg = Messages.get("activity.tournament.announce", Text.ph("name", Text.mm(d.name())),
                Text.ph("zone", act.zoneName(d.zone())), Text.ph("minutes", Math.max(1, Math.round(inMillis / 60000.0))));
        for (Player p : Bukkit.getOnlinePlayers()) p.sendMessage(msg);
    }

    /** Starts a tournament now (admin or schedule). */
    public boolean start(TournamentDef d, long now, long end) {
        if (running.containsKey(d.id())) return false;
        BossBar bar = BossBar.bossBar(Component.empty(), 1f, BossBar.Color.BLUE, BossBar.Overlay.NOTCHED_12);
        Running r = new Running(d, now, end, bar);
        running.put(d.id(), r);
        Component msg = Messages.get("activity.tournament.start", Text.ph("name", Text.mm(d.name())),
                Text.ph("zone", act.zoneName(d.zone())), Text.ph("minutes", Math.round((end - now) / 60000.0)));
        for (Player p : Bukkit.getOnlinePlayers()) p.sendMessage(msg);
        updateBar(r, now);
        return true;
    }

    public void onCatch(Player p, PlayerSession s, String zone, String table, FishSpecies f, double cm) {
        Running r = runningIn(zone);
        if (r == null) return;
        if (!r.def.tables().isEmpty() && !r.def.tables().contains(table)) return;
        TournamentScore card = r.cards.computeIfAbsent(p.getUniqueId(), k -> new TournamentScore(act.config.tournamentGapSeconds() * 1000L));
        boolean first = card.count() == 0;
        r.names.put(p.getUniqueId(), p.getName());
        double pts = FishSize.points(f, cm);
        if (!card.add(new TournamentScore.Catch(f.id(), cm, pts), act.now())) {
            act.toast(p, Toast.Kind.WARN, Messages.get("activity.tournament.too_fast"), "activity.tournament", 1800);
            return;
        }
        if (first) Messages.send(p, "activity.tournament.joined", Text.ph("name", Text.mm(r.def.name())));
        int place = r.ranking().indexOf(p.getUniqueId()) + 1;
        act.toast(p, Toast.Kind.QUEST, Messages.get("activity.tournament.catch", Text.ph("points", Formats.decimal(pts)),
                Text.ph("score", Formats.decimal(card.score())), Text.ph("place", place)), "activity.tournament", 3000);
    }

    private void updateBar(Running r, long now) {
        long left = Math.max(0, r.end - now);
        List<UUID> rank = r.ranking();
        Component leader = rank.isEmpty() ? Messages.get("activity.tournament.bar_nobody")
                : Messages.get("activity.tournament.bar_leader", Text.ph("player", r.names.getOrDefault(rank.getFirst(), "?")),
                Text.ph("score", Formats.decimal(r.cards.get(rank.getFirst()).score())));
        r.bar.name(Messages.get("activity.tournament.bar", Text.ph("name", Text.mm(r.def.name())),
                Text.ph("time", gg.resona.activity.logic.RaceCheck.format(left).replaceAll("\\.\\d$", "")), Text.ph("leader", leader)));
        r.bar.progress((float) Math.clamp(left / (double) Math.max(1, r.end - r.start), 0, 1));
        Set<UUID> want = new HashSet<>();
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (r.cards.containsKey(p.getUniqueId()) || r.def.zone().equals(act.zoneId(p.getLocation()))) want.add(p.getUniqueId());
        }
        for (UUID u : Set.copyOf(r.viewers)) {
            if (!want.contains(u)) {
                Player p = Bukkit.getPlayer(u);
                if (p != null) p.hideBossBar(r.bar);
                r.viewers.remove(u);
            }
        }
        for (UUID u : want) {
            if (r.viewers.add(u)) {
                Player p = Bukkit.getPlayer(u);
                if (p != null) p.showBossBar(r.bar);
            }
        }
    }

    /** The HUD re-showed its own bars: show ours again so it stays below them. */
    public void reshow(Player p) {
        for (Running r : running.values()) {
            if (r.viewers.contains(p.getUniqueId())) {
                p.hideBossBar(r.bar);
                p.showBossBar(r.bar);
            }
        }
    }

    private void broadcastTop(Running r) {
        List<UUID> rank = r.ranking();
        if (rank.isEmpty()) return;
        List<Component> lines = new ArrayList<>();
        lines.add(Messages.get("activity.tournament.top_header", Text.ph("name", Text.mm(r.def.name()))));
        for (int i = 0; i < Math.min(3, rank.size()); i++) {
            UUID u = rank.get(i);
            lines.add(Messages.get("activity.tournament.top_line", Text.ph("place", i + 1), Text.ph("player", r.names.getOrDefault(u, "?")),
                    Text.ph("score", Formats.decimal(r.cards.get(u).score())), Text.ph("count", r.cards.get(u).count())));
        }
        for (UUID u : r.viewers) {
            Player p = Bukkit.getPlayer(u);
            if (p != null) for (Component l : lines) p.sendMessage(l);
        }
    }

    /** Ends a tournament; {@code pay} false voids it (no rewards). */
    public void settle(Running r, boolean pay) {
        running.remove(r.def.id());
        for (UUID u : r.viewers) {
            Player p = Bukkit.getPlayer(u);
            if (p != null) p.hideBossBar(r.bar);
        }
        r.viewers.clear();
        List<UUID> rank = r.ranking();
        if (!pay) {
            for (UUID u : rank) {
                Player p = Bukkit.getPlayer(u);
                if (p != null) Messages.send(p, "activity.tournament.void", Text.ph("name", Text.mm(r.def.name())));
            }
            act.plugin.getLogger().info("[activity] tournament " + r.def.id() + " voided with " + rank.size() + " anglers");
            return;
        }
        List<Component> podium = new ArrayList<>();
        podium.add(Messages.get("activity.tournament.result_header", Text.ph("name", Text.mm(r.def.name()))));
        for (int i = 0; i < Math.min(3, rank.size()); i++) {
            UUID u = rank.get(i);
            if (r.cards.get(u).count() < r.def.minCatches()) break;
            podium.add(Messages.get("activity.tournament.top_line", Text.ph("place", i + 1), Text.ph("player", r.names.getOrDefault(u, "?")),
                    Text.ph("score", Formats.decimal(r.cards.get(u).score())), Text.ph("count", r.cards.get(u).count())));
        }
        if (podium.size() == 1) podium.add(Messages.get("activity.tournament.result_nobody"));
        int level = act.zoneLevel(r.def.zone());
        int place = 0;
        for (UUID u : rank) {
            place++;
            TournamentScore card = r.cards.get(u);
            Player p = Bukkit.getPlayer(u);
            PlayerSession s = act.session(p);
            if (s == null) continue;
            for (Component l : podium) p.sendMessage(l);
            if (card.count() < r.def.minCatches()) {
                Messages.send(p, "activity.tournament.too_few", Text.ph("count", card.count()), Text.ph("min", r.def.minCatches()));
                continue;
            }
            int lv = Math.max(level, Math.min(s.level(), level + 15));
            ActivityData data = act.data(s);
            data.tourney.entered++;
            List<Component> got = new ArrayList<>(act.pay(s, r.def.participation(), lv, "tournament:" + r.def.id(), "tournament"));
            if (place <= 3 && place <= r.def.places().size()) {
                ActReward pr = r.def.places().get(place - 1);
                got.addAll(act.pay(s, pr, lv, "tournament:" + r.def.id(), "tournament"));
                data.tourney.podiums++;
            }
            if (place == 1) {
                data.tourney.wins++;
                if (data.tourney.firstWins.add(r.def.id()) && r.def.firstWin() != null) {
                    ItemService items = act.find(ItemService.class).orElse(null);
                    ItemStack rod = items == null ? null : items.create(r.def.firstWin(), 1);
                    if (rod != null) {
                        items.give(p, rod);
                        got.add(Messages.get("activity.reward.item", Text.ph("item", Act.itemName(rod)), Text.ph("amount", 1)));
                    }
                }
                if (r.def.winTitle() != null) {
                    got.addAll(act.pay(s, new ActReward(0, 0, 0, 0, Map.of(), List.of(r.def.winTitle()), Map.of()), lv,
                            "tournament:" + r.def.id(), "tournament"));
                }
            }
            Messages.send(p, "activity.tournament.result_you", Text.ph("place", place), Text.ph("score", Formats.decimal(card.score())),
                    Text.ph("rewards", Act.join(got)));
            RpgActivityEvent.fire(p, Activity.INTERACT, "tournament:" + r.def.id(), 1, Map.of("place", Integer.toString(place)));
        }
    }

    /** Server stop: settle tournaments past half time, void the rest. */
    public void stopAll() {
        long now = act.now();
        for (Running r : List.copyOf(running.values())) settle(r, now - r.start >= (r.end - r.start) / 2);
    }

    /** Admin stop: settle now (pay) or void. */
    public boolean stop(String id, boolean pay) {
        Running r = running.get(id);
        if (r == null) return false;
        settle(r, pay);
        return true;
    }
}
