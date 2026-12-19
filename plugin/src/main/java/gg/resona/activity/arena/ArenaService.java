package gg.resona.activity.arena;

import gg.resona.activity.Act;
import gg.resona.activity.data.ActivityData;
import gg.resona.activity.logic.ArenaMath;
import gg.resona.activity.logic.Days;
import gg.resona.activity.model.ActReward;
import gg.resona.combat.CombatService;
import gg.resona.combat.Combatant;
import gg.resona.combat.DamageResult;
import gg.resona.combat.event.RpgDamageEvent;
import gg.resona.combat.hook.PvpRule;
import gg.resona.core.event.Activity;
import gg.resona.core.event.RpgActivityEvent;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.hud.Toast;
import gg.resona.profile.PlayerSession;
import gg.resona.progression.title.TitleService;
import gg.resona.social.GuildService;
import gg.resona.social.PartyService;
import gg.resona.stat.Stat;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The opt-in arena (docs/modules/diversity_activities.md §5): 1v1 and 2v2 queues, rating-window matchmaking, pads in
 * a throwaway void world, normalised or bracketed damage, "downed" instead of death, Elo with repeat-opponent damping.
 */
public final class ArenaService {

    /** Merge key of the live match notification (phase and time left). */
    static final String LIVE = "act:arena-live";

    public enum Mode {
        DUEL("1v1", 1), PAIRS("2v2", 2);

        public final String id;
        public final int size;

        Mode(String id, int size) {
            this.id = id;
            this.size = size;
        }

        public static @Nullable Mode parse(String raw) {
            for (Mode m : values()) if (m.id.equalsIgnoreCase(raw) || m.name().equalsIgnoreCase(raw)) return m;
            return null;
        }
    }

    enum State { PREP, FIGHT, RESULT }

    /** A queue entry: one player, or two party members who queued together for 2v2. */
    static final class Entry {
        final Mode mode;
        final List<UUID> members;
        final long since;
        final int rating;
        final int bracket;

        Entry(Mode mode, List<UUID> members, long since, int rating, int bracket) {
            this.mode = mode;
            this.members = List.copyOf(members);
            this.since = since;
            this.rating = rating;
            this.bracket = bracket;
        }
    }

    final class Match {
        final int pad;
        final Mode mode;
        final List<List<UUID>> teams;
        final Map<UUID, String> names = new HashMap<>();
        final Map<UUID, Integer> ratingAtStart = new HashMap<>();
        final Map<UUID, Double> dealt = new HashMap<>();
        final Set<UUID> downed = new HashSet<>();
        final Set<UUID> forfeited = new HashSet<>();
        final Set<UUID> pendingDown = new HashSet<>();
        final BossBar bar = BossBar.bossBar(Component.empty(), 1f, BossBar.Color.RED, BossBar.Overlay.NOTCHED_10);
        State state = State.PREP;
        /** Last second and state sent as the live notification (the bar can be cut off by the glyph HUD). */
        long liveSec = -1;
        State liveState;
        long stateEnd;
        long fightStart;

        Match(int pad, Mode mode, List<List<UUID>> teams) {
            this.pad = pad;
            this.mode = mode;
            this.teams = teams;
        }

        int team(UUID u) {
            for (int i = 0; i < teams.size(); i++) if (teams.get(i).contains(u)) return i;
            return -1;
        }

        List<UUID> all() {
            List<UUID> out = new ArrayList<>();
            teams.forEach(out::addAll);
            return out;
        }

        boolean out(UUID u) {
            return downed.contains(u) || forfeited.contains(u);
        }
    }

    private final Act act;
    private final ArenaWorld arena;
    private final Map<Mode, List<Entry>> queues = new HashMap<>();
    private final Map<UUID, Match> inMatch = new HashMap<>();
    private final Match[] pads;
    private final Set<UUID> returning = new HashSet<>();
    private PvpRule rule;

    public ArenaService(Act act, ArenaWorld arena) {
        this.act = act;
        this.arena = arena;
        this.pads = new Match[act.config.pads()];
        for (Mode m : Mode.values()) queues.put(m, new ArrayList<>());
    }

    public ArenaWorld world() {
        return arena;
    }

    public void hook() {
        CombatService combat = act.find(CombatService.class).orElse(null);
        if (combat == null) return;
        rule = this::allows;
        combat.addPvpRule(rule);
    }

    public void unhook() {
        CombatService combat = act.find(CombatService.class).orElse(null);
        if (combat != null && rule != null) combat.removePvpRule(rule);
    }

    /** Outside the arena world this rule never vetoes; inside, only opponents of a running match may hit each other. */
    private boolean allows(Player a, Player v) {
        World w = arena.world();
        if (w == null || (a.getWorld() != w && v.getWorld() != w)) return true;
        Match m = inMatch.get(a.getUniqueId());
        if (m == null || m != inMatch.get(v.getUniqueId()) || m.state != State.FIGHT) return false;
        if (m.out(a.getUniqueId()) || m.out(v.getUniqueId())) return false;
        return m.team(a.getUniqueId()) != m.team(v.getUniqueId());
    }

    // ------------------------------------------------------------------ data

    public String season() {
        return Days.season(act.now(), act.config.zone());
    }

    /** Season-rolled arena data of a character (writes). */
    public ActivityData.Arena data(PlayerSession s) {
        ActivityData.Arena a = act.data(s).arena;
        String season = season();
        if (!season.equals(a.season)) {
            a.season = season;
            a.rating.clear();
            a.wins.clear();
            a.losses.clear();
            a.bestRank = 0;
        }
        String day = Days.day(act.now(), act.config.zone());
        if (!day.equals(a.day)) {
            a.day = day;
            a.today = 0;
        }
        return a;
    }

    public int rating(PlayerSession s, Mode m) {
        ActivityData.Arena a = act.peek(s).arena;
        if (!season().equals(a.season)) return ArenaMath.START_RATING;
        return a.rating.getOrDefault(m.id, ArenaMath.START_RATING);
    }

    // ------------------------------------------------------------------ queue

    public @Nullable Mode queued(Player p) {
        for (Map.Entry<Mode, List<Entry>> e : queues.entrySet()) {
            for (Entry en : e.getValue()) if (en.members.contains(p.getUniqueId())) return e.getKey();
        }
        return null;
    }

    public boolean inMatch(Player p) {
        return inMatch.containsKey(p.getUniqueId());
    }

    public int queueSize(Mode m) {
        int n = 0;
        for (Entry e : queues.get(m)) n += e.members.size();
        return n;
    }

    /** {@code /활동 투기장 1대1|2대2}. */
    public void join(Player p, Mode mode) {
        PlayerSession s = act.session(p);
        if (s == null) return;
        if (!act.config.arenaEnabled() || arena.world() == null) {
            Messages.send(p, "activity.arena.disabled");
            return;
        }
        String refusal = refusal(p, s);
        if (refusal != null) {
            Messages.send(p, "activity.arena.refuse." + refusal);
            return;
        }
        List<UUID> members = new ArrayList<>(List.of(p.getUniqueId()));
        if (mode == Mode.PAIRS) {
            PartyService parties = act.find(PartyService.class).orElse(null);
            List<Player> online = parties == null ? List.of() : parties.onlineMembers(p);
            if (online.size() == 2) {
                Player mate = online.get(0).equals(p) ? online.get(1) : online.get(0);
                PlayerSession ms = act.session(mate);
                if (ms != null && refusal(mate, ms) == null) members.add(mate.getUniqueId());
            }
        }
        int rating = 0, bracket = 0;
        for (UUID u : members) {
            Player m = Bukkit.getPlayer(u);
            PlayerSession ms = act.session(m);
            if (ms == null) continue;
            rating += rating(ms, mode);
            bracket = Math.max(bracket, ArenaMath.bracket(ms.level()));
        }
        queues.get(mode).add(new Entry(mode, members, act.now(), rating / members.size(), bracket));
        for (UUID u : members) {
            Player m = Bukkit.getPlayer(u);
            if (m != null) Messages.send(m, members.size() > 1 ? "activity.arena.queued_pair" : "activity.arena.queued",
                    Text.ph("mode", Messages.get("activity.arena.mode." + mode.id)), Text.ph("rating", rating / members.size()));
        }
    }

    private @Nullable String refusal(Player p, PlayerSession s) {
        if (queued(p) != null) return "queued";
        if (inMatch(p)) return "in_match";
        if (s.level() < 10) return "level";
        if (s.inCombat()) return "combat";
        if (s.isDead() || p.isDead()) return "dead";
        if (!act.plugin.isPersistentWorld(p.getWorld())) return "instance";
        return null;
    }

    public void leaveQueue(Player p) {
        boolean any = false;
        for (List<Entry> q : queues.values()) {
            Iterator<Entry> it = q.iterator();
            while (it.hasNext()) {
                Entry e = it.next();
                if (!e.members.contains(p.getUniqueId())) continue;
                it.remove();
                any = true;
                for (UUID u : e.members) {
                    Player m = Bukkit.getPlayer(u);
                    if (m != null) Messages.send(m, "activity.arena.left_queue");
                }
            }
        }
        if (!any) Messages.send(p, "activity.arena.not_queued");
    }

    /** Every second: drop stale entries, make matches, advance match states. */
    public void tick() {
        long now = act.now();
        for (List<Entry> q : queues.values()) {
            q.removeIf(e -> e.members.stream().anyMatch(u -> {
                Player m = Bukkit.getPlayer(u);
                PlayerSession s = act.session(m);
                return m == null || s == null || s.isDead() || inMatch.containsKey(u);
            }));
        }
        matchDuels(now);
        matchPairs(now);
        for (Match m : pads) if (m != null) step(m, now);
    }

    private boolean compatible(Entry a, Entry b, long now) {
        int win = Math.max(ArenaMath.window((int) ((now - a.since) / 1000)), ArenaMath.window((int) ((now - b.since) / 1000)));
        if (Math.abs(a.rating - b.rating) > win) return false;
        if (!act.config.normalized() && a.bracket != b.bracket) return false;
        return !friendly(a.members, b.members);
    }

    /** Party members or guildmates cannot be opponents: the party and guild rules would block their damage. */
    private boolean friendly(List<UUID> a, List<UUID> b) {
        PartyService parties = act.find(PartyService.class).orElse(null);
        GuildService guilds = act.find(GuildService.class).orElse(null);
        for (UUID x : a) for (UUID y : b) {
            if (parties != null && parties.sameParty(x, y)) return true;
            if (guilds != null && guilds.sameGuild(x, y)) return true;
        }
        return false;
    }

    private int freePad() {
        for (int i = 0; i < pads.length; i++) if (pads[i] == null) return i;
        return -1;
    }

    private void matchDuels(long now) {
        List<Entry> q = queues.get(Mode.DUEL);
        for (int i = 0; i < q.size(); i++) {
            for (int j = i + 1; j < q.size(); j++) {
                if (!compatible(q.get(i), q.get(j), now)) continue;
                int pad = freePad();
                if (pad < 0) return;
                Entry a = q.get(i), b = q.get(j);
                q.remove(j);
                q.remove(i);
                begin(pad, Mode.DUEL, List.of(a.members, b.members));
                i--;
                break;
            }
        }
    }

    private void matchPairs(long now) {
        List<Entry> q = queues.get(Mode.PAIRS);
        // teams: queued pairs first, then solos paired by queue order and rating
        List<Entry> teams = new ArrayList<>();
        List<Entry> solos = new ArrayList<>();
        for (Entry e : q) (e.members.size() == 2 ? teams : solos).add(e);
        Map<Entry, List<Entry>> made = new LinkedHashMap<>();
        for (Entry t : teams) made.put(t, List.of(t));
        for (int i = 0; i < solos.size(); i++) {
            for (int j = i + 1; j < solos.size(); j++) {
                Entry a = solos.get(i), b = solos.get(j);
                int win = Math.max(ArenaMath.window((int) ((now - a.since) / 1000)), ArenaMath.window((int) ((now - b.since) / 1000)));
                if (Math.abs(a.rating - b.rating) > win) continue;
                if (!act.config.normalized() && a.bracket != b.bracket) continue;
                List<UUID> both = new ArrayList<>(a.members);
                both.addAll(b.members);
                made.put(new Entry(Mode.PAIRS, both, Math.min(a.since, b.since), (a.rating + b.rating) / 2, Math.max(a.bracket, b.bracket)), List.of(a, b));
                solos.remove(j);
                solos.remove(i);
                i--;
                break;
            }
        }
        List<Entry> ts = new ArrayList<>(made.keySet());
        for (int i = 0; i < ts.size(); i++) {
            for (int j = i + 1; j < ts.size(); j++) {
                if (!compatible(ts.get(i), ts.get(j), now)) continue;
                int pad = freePad();
                if (pad < 0) return;
                Entry a = ts.get(i), b = ts.get(j);
                q.removeAll(made.get(a));
                q.removeAll(made.get(b));
                ts.remove(j);
                ts.remove(i);
                begin(pad, Mode.PAIRS, List.of(a.members, b.members));
                i--;
                break;
            }
        }
    }

    // ------------------------------------------------------------------ match lifecycle

    private void begin(int pad, Mode mode, List<List<UUID>> teams) {
        Match m = new Match(pad, mode, teams);
        pads[pad] = m;
        arena.build(pad);
        long now = act.now();
        m.state = State.PREP;
        m.stateEnd = now + act.config.prepSeconds() * 1000L;
        CombatService combat = act.find(CombatService.class).orElse(null);
        for (int t = 0; t < teams.size(); t++) {
            List<UUID> team = teams.get(t);
            for (int i = 0; i < team.size(); i++) {
                UUID u = team.get(i);
                Player p = Bukkit.getPlayer(u);
                PlayerSession s = act.session(p);
                if (p == null || s == null) {
                    m.forfeited.add(u);
                    continue;
                }
                inMatch.put(u, m);
                m.names.put(u, p.getName());
                m.ratingAtStart.put(u, rating(s, mode));
                ActivityData.Back back = new ActivityData.Back();
                Location at = p.getLocation();
                back.world = at.getWorld().getName();
                back.x = at.getX();
                back.y = at.getY();
                back.z = at.getZ();
                back.yaw = at.getYaw();
                back.pitch = at.getPitch();
                act.data(s).arena.back = back;
                if (p.isInsideVehicle()) p.leaveVehicle();
                p.teleport(arena.spawn(pad, t, i, team.size()));
                if (combat != null) combat.effects().clear(p);
                s.setHealth(s.maxHealth());
                s.setMana(s.maxMana());
                p.showBossBar(m.bar);
                Messages.send(p, "activity.arena.found", Text.ph("mode", Messages.get("activity.arena.mode." + mode.id)),
                        Text.ph("vs", opponentsLine(m, t)));
            }
        }
        updateBar(m, now);
    }

    private Component opponentsLine(Match m, int myTeam) {
        List<String> names = new ArrayList<>();
        for (UUID u : m.teams.get(1 - myTeam)) names.add(m.names.getOrDefault(u, "?"));
        return Component.text(String.join(", ", names));
    }

    private void step(Match m, long now) {
        // keep everyone on the pad
        for (UUID u : m.all()) {
            Player p = Bukkit.getPlayer(u);
            if (p == null || m.out(u) || m.state == State.RESULT) continue;
            if (!arena.inside(m.pad, p.getLocation())) {
                int t = m.team(u);
                p.teleport(arena.spawn(m.pad, t, Math.max(0, m.teams.get(t).indexOf(u)), m.teams.get(t).size()));
            }
        }
        switch (m.state) {
            case PREP -> {
                long left = m.stateEnd - now;
                if (left <= 3000 && left > 0) {
                    for (UUID u : m.all()) {
                        Player p = Bukkit.getPlayer(u);
                        if (p != null) p.playSound(Sound.sound(org.bukkit.Sound.BLOCK_NOTE_BLOCK_HAT, Sound.Source.PLAYER, 1f, 1f));
                    }
                }
                if (left <= 0) {
                    m.state = State.FIGHT;
                    m.fightStart = now;
                    m.stateEnd = now + act.config.matchSeconds() * 1000L;
                    arena.divider(m.pad, false);
                    for (UUID u : m.all()) {
                        Player p = Bukkit.getPlayer(u);
                        if (p == null) continue;
                        p.showTitle(Title.title(Messages.get("activity.arena.fight"), Component.empty(),
                                Title.Times.times(Duration.ZERO, Duration.ofMillis(800), Duration.ofMillis(300))));
                        p.playSound(Sound.sound(org.bukkit.Sound.EVENT_RAID_HORN, Sound.Source.PLAYER, 0.6f, 1.2f));
                    }
                }
            }
            case FIGHT -> {
                int alive = decided(m);
                if (alive >= 0 || now >= m.stateEnd) finish(m, now, alive);
            }
            case RESULT -> {
                if (now >= m.stateEnd) close(m);
            }
        }
        if (pads[m.pad] == m) updateBar(m, now);
    }

    /** The winning team when the other is all down or gone; -1 while both stand. */
    private int decided(Match m) {
        boolean[] standing = new boolean[2];
        for (int t = 0; t < 2; t++) {
            for (UUID u : m.teams.get(t)) {
                Player p = Bukkit.getPlayer(u);
                if (p != null && !m.out(u)) standing[t] = true;
            }
        }
        if (standing[0] && !standing[1]) return 0;
        if (standing[1] && !standing[0]) return 1;
        if (!standing[0] && !standing[1]) return 2;
        return -1;
    }

    private void updateBar(Match m, long now) {
        long left = Math.max(0, m.stateEnd - now);
        String key = switch (m.state) {
            case PREP -> "activity.arena.bar_prep";
            case FIGHT -> "activity.arena.bar_fight";
            case RESULT -> "activity.arena.bar_result";
        };
        Component line = Messages.get(key, Text.ph("mode", Messages.get("activity.arena.mode." + m.mode.id)),
                Text.ph("time", gg.resona.core.util.Formats.duration(left / 1000)));
        m.bar.name(line);
        // the same line as a notification: the glyph HUD fills the boss-bar area, so the bar is cut off at common GUI scales
        if (left / 1000 != m.liveSec || m.state != m.liveState) {
            m.liveSec = left / 1000;
            m.liveState = m.state;
            for (UUID u : m.all()) {
                Player p = Bukkit.getPlayer(u);
                if (p != null) act.toast(p, Toast.Kind.INFO, line, LIVE, 1600);
            }
        }
        long span = switch (m.state) {
            case PREP -> act.config.prepSeconds() * 1000L;
            case FIGHT -> act.config.matchSeconds() * 1000L;
            case RESULT -> act.config.resultSeconds() * 1000L;
        };
        m.bar.progress((float) Math.clamp(left / (double) Math.max(1, span), 0, 1));
    }

    /** Time-out: the team with the larger share of health left wins. */
    private int byHealth(Match m) {
        double[] share = new double[2];
        for (int t = 0; t < 2; t++) {
            for (UUID u : m.teams.get(t)) {
                if (m.out(u)) continue;
                PlayerSession s = act.session(Bukkit.getPlayer(u));
                if (s != null) share[t] += s.health() / Math.max(1, s.maxHealth());
            }
        }
        if (Math.abs(share[0] - share[1]) < 0.01) return 2;
        return share[0] > share[1] ? 0 : 1;
    }

    private void finish(Match m, long now, int decided) {
        int winner = decided >= 0 ? decided : byHealth(m);
        m.state = State.RESULT;
        m.stateEnd = now + act.config.resultSeconds() * 1000L;
        double[] avg = new double[2];
        double[] maxHp = new double[2];
        for (int t = 0; t < 2; t++) {
            double sum = 0;
            for (UUID u : m.teams.get(t)) {
                sum += m.ratingAtStart.getOrDefault(u, ArenaMath.START_RATING);
                PlayerSession s = act.session(Bukkit.getPlayer(u));
                maxHp[t] += s == null ? 0 : s.maxHealth();
            }
            avg[t] = sum / Math.max(1, m.teams.get(t).size());
        }
        for (int t = 0; t < 2; t++) {
            for (UUID u : m.teams.get(t)) {
                Player p = Bukkit.getPlayer(u);
                PlayerSession s = act.session(p);
                if (p == null || s == null) continue;
                double score = winner == 2 ? 0.5 : (winner == t ? 1 : 0);
                if (m.forfeited.contains(u)) score = 0;
                settle(m, p, s, t, score, avg, maxHp[1 - t]);
            }
        }
        for (UUID u : m.all()) {
            Player p = Bukkit.getPlayer(u);
            if (p == null) continue;
            if (p.getGameMode() == GameMode.SPECTATOR) {
                p.setGameMode(GameMode.ADVENTURE);
                int t = m.team(u);
                p.teleport(arena.spawn(m.pad, t, Math.max(0, m.teams.get(t).indexOf(u)), m.teams.get(t).size()));
            }
        }
    }

    private void settle(Match m, Player p, PlayerSession s, int team, double score, double[] avg, double opponentsMaxHp) {
        ActivityData.Arena a = data(s);
        long now = act.now();
        List<String> opp = new ArrayList<>();
        for (UUID u : m.teams.get(1 - team)) opp.add(u.toString());
        opp.sort(null);
        String key = m.mode.id + ":" + String.join(",", opp);
        List<Long> times = a.recent.computeIfAbsent(key, k -> new ArrayList<>());
        times.removeIf(t -> now - t > 86_400_000L);
        a.recent.entrySet().removeIf(e -> {
            e.getValue().removeIf(t -> now - t > 86_400_000L);
            return e.getValue().isEmpty() && !e.getKey().equals(key);
        });
        double damp = ArenaMath.damping(times.size());
        times.add(now);
        int before = a.rating.getOrDefault(m.mode.id, ArenaMath.START_RATING);
        int delta = ArenaMath.delta(avg[team], avg[1 - team], score, damp);
        int after = Math.max(0, before + delta);
        a.rating.put(m.mode.id, after);
        if (score >= 1) a.wins.merge(m.mode.id, 1, Integer::sum);
        else if (score <= 0) a.losses.merge(m.mode.id, 1, Integer::sum);
        double dealt = m.dealt.getOrDefault(p.getUniqueId(), 0.0);
        boolean earned = dealt >= act.config.minDamageShare() * opponentsMaxHp && damp > 0;
        List<Component> got = new ArrayList<>();
        if (earned) {
            double xp = score >= 1 ? act.config.winXp() : score <= 0 ? act.config.lossXp() : (act.config.winXp() + act.config.lossXp()) / 2;
            double share = damp * (a.today < act.config.fullMatches() ? 1 : act.config.tailFactor());
            got.addAll(act.pay(s, new ActReward(xp * share, 0, 0, 0, Map.of(), List.of(), Map.of()), s.level(), "arena:" + m.mode.id, "arena"));
            a.today++;
        }
        int rank = ArenaMath.rank(after);
        if (rank > a.bestRank) {
            a.bestRank = rank;
            TitleService titles = act.find(TitleService.class).orElse(null);
            String title = "act_arena_rank_" + rank;
            if (titles != null && titles.def(title) != null && !titles.owns(s, title) && titles.grant(s, title)) {
                got.add(Messages.get("activity.reward.title", Text.ph("title", titles.name(titles.def(title)))));
            }
            act.toast(p, Toast.Kind.ACHIEVE, Messages.get("activity.arena.rank_up", Text.ph("rank", Messages.get("activity.arena.rank." + rank))),
                    "activity.arena", 5000);
        }
        String result = score >= 1 ? "win" : score <= 0 ? "loss" : "draw";
        p.showTitle(Title.title(Messages.get("activity.arena.result." + result), Messages.get("activity.arena.rating_change",
                        Text.ph("before", before), Text.ph("after", after), Text.ph("delta", (delta >= 0 ? "+" : "") + delta)),
                Title.Times.times(Duration.ofMillis(100), Duration.ofMillis(3000), Duration.ofMillis(500))));
        Messages.send(p, "activity.arena.summary", Text.ph("result", Messages.get("activity.arena.result." + result)),
                Text.ph("rating", after), Text.ph("delta", (delta >= 0 ? "+" : "") + delta),
                Text.ph("dealt", gg.resona.core.util.Formats.integer(Math.round(dealt))),
                Text.ph("rewards", got.isEmpty() ? Messages.get(damp <= 0 ? "activity.arena.no_reward_repeat"
                        : earned ? "activity.arena.no_reward" : "activity.arena.no_reward_damage") : Act.join(got)));
        if (damp < 1 && damp > 0) Messages.send(p, "activity.arena.damped", Text.ph("n", times.size()));
        act.boards.submit("arena:" + a.season + ":" + m.mode.id, s.account().uuid().toString(), p.getName(), after, false, true, r -> {
        });
        RpgActivityEvent.fire(p, Activity.INTERACT, "arena:" + m.mode.id, 1, Map.of("result", result, "rating", Integer.toString(after)));
    }

    /** Sends everyone home and frees the pad. */
    private void close(Match m) {
        for (UUID u : m.all()) {
            inMatch.remove(u);
            Player p = Bukkit.getPlayer(u);
            if (p != null) restore(p);
        }
        if (pads[m.pad] == m) pads[m.pad] = null;
    }

    /** Back to where the player queued from (also used at join after a crash or a disconnect mid-match). */
    public void restore(Player p) {
        PlayerSession s = act.session(p);
        if (s == null) return;
        Match m = inMatch.get(p.getUniqueId());
        if (m != null) p.hideBossBar(m.bar);
        ActivityData.Back back = act.peek(s).arena.back;
        if (p.getGameMode() == GameMode.SPECTATOR) p.setGameMode(GameMode.ADVENTURE);
        CombatService combat = act.find(CombatService.class).orElse(null);
        if (combat != null) combat.effects().clear(p);
        s.setHealth(s.maxHealth());
        s.setMana(s.maxMana());
        if (back == null) return;
        World w = Bukkit.getWorld(back.world);
        Location to = w == null ? act.plugin.mainWorld().getSpawnLocation() : new Location(w, back.x, back.y, back.z, back.yaw, back.pitch);
        act.data(s).arena.back = null;
        returning.add(p.getUniqueId());
        try {
            p.teleport(to);
        } finally {
            returning.remove(p.getUniqueId());
        }
    }

    // ------------------------------------------------------------------ hooks

    /** Normalise player damage, cancel damage outside the fight, and turn lethal hits into "downed". */
    public void onDamage(RpgDamageEvent e) {
        Combatant t = e.request().target();
        if (t == null || !t.isPlayer()) return;
        Match m = inMatch.get(t.uuid());
        if (m == null) return;
        if (m.state != State.FIGHT || m.out(t.uuid())) {
            e.setCancelled(true);
            return;
        }
        Player victim = Bukkit.getPlayer(t.uuid());
        PlayerSession vs = act.session(victim);
        if (vs == null) return;
        Combatant a = e.request().attacker();
        if (a != null && a.isPlayer() && !a.uuid().equals(t.uuid())) {
            PlayerSession as = act.session(Bukkit.getPlayer(a.uuid()));
            if (as == null || inMatch.get(a.uuid()) != m || m.team(a.uuid()) == m.team(t.uuid())) {
                e.setCancelled(true);
                return;
            }
            if (act.config.normalized()) {
                double coef;
                if (e.request().hasFlatBase()) {
                    double weapon = (as.stat(Stat.WEAPON_DAMAGE_MIN) + as.stat(Stat.WEAPON_DAMAGE_MAX)) / 2;
                    coef = e.amount() / Math.max(1, weapon);
                } else {
                    coef = e.request().coefficient() * (e.crit() ? 1.5 : 1.0);
                }
                e.amount(ArenaMath.normalized(coef, 1, vs.maxHealth(), act.config.normalizedShare()));
            } else {
                e.amount(e.amount() * act.config.bracketDamage());
            }
        }
        if (e.amount() >= vs.health() - 0.5) {
            e.amount(Math.max(0, vs.health() - 1));
            m.pendingDown.add(t.uuid());
        }
    }

    public void onPostDamage(DamageResult r) {
        Combatant t = r.request().target();
        if (t == null || !t.isPlayer()) return;
        Match m = inMatch.get(t.uuid());
        if (m == null) return;
        Combatant a = r.request().attacker();
        if (a != null && a.isPlayer() && inMatch.get(a.uuid()) == m) m.dealt.merge(a.uuid(), r.amount() + r.absorbed(), Double::sum);
        if (m.pendingDown.remove(t.uuid())) down(m, Bukkit.getPlayer(t.uuid()), false);
    }

    private void down(Match m, @Nullable Player p, boolean forfeit) {
        if (p == null) return;
        UUID u = p.getUniqueId();
        if (m.out(u)) return;
        (forfeit ? m.forfeited : m.downed).add(u);
        if (p.isOnline()) {
            p.setGameMode(GameMode.SPECTATOR);
            p.showTitle(Title.title(Messages.get(forfeit ? "activity.arena.gave_up" : "activity.arena.downed"), Component.empty(),
                    Title.Times.times(Duration.ZERO, Duration.ofMillis(1500), Duration.ofMillis(400))));
        }
        for (UUID o : m.all()) {
            Player op = Bukkit.getPlayer(o);
            if (op != null && !o.equals(u)) Messages.send(op, "activity.arena.someone_down", Text.ph("player", p.getName()));
        }
    }

    /** {@code /활동 투기장 포기}. */
    public void forfeit(Player p) {
        Match m = inMatch.get(p.getUniqueId());
        if (m == null) {
            Messages.send(p, "activity.arena.not_in_match");
            return;
        }
        if (m.state == State.RESULT) return;
        if (m.state == State.PREP) m.stateEnd = act.now();
        down(m, p, true);
    }

    public void onQuit(Player p) {
        for (List<Entry> q : queues.values()) q.removeIf(e -> e.members.contains(p.getUniqueId()));
        Match m = inMatch.get(p.getUniqueId());
        if (m == null) return;
        if (m.state != State.RESULT) {
            m.forfeited.add(p.getUniqueId());
            for (UUID o : m.all()) {
                Player op = Bukkit.getPlayer(o);
                if (op != null && !o.equals(p.getUniqueId())) Messages.send(op, "activity.arena.someone_left", Text.ph("player", p.getName()));
            }
        }
        p.hideBossBar(m.bar);
        inMatch.remove(p.getUniqueId());
        // the saved spot stays in character data: restore() sends them back at the next join
    }

    /** At join (and character load): a saved return spot without a running match means we crashed or they left. */
    public void onJoin(Player p) {
        PlayerSession s = act.session(p);
        if (s == null || inMatch.containsKey(p.getUniqueId())) return;
        if (act.peek(s).arena.back != null || (arena.world() != null && p.getWorld() == arena.world())) {
            Bukkit.getScheduler().runTask(act.plugin, () -> {
                if (p.isOnline()) restore(p);
            });
        }
    }

    /** Teleports out of the arena world by other means (waystones, commands) count as giving up. */
    public void onTeleport(Player p, Location to) {
        if (returning.contains(p.getUniqueId())) return;
        Match m = inMatch.get(p.getUniqueId());
        if (m == null || to.getWorld() == arena.world()) return;
        if (m.state != State.RESULT) down(m, p, true);
        inMatch.remove(p.getUniqueId());
        p.hideBossBar(m.bar);
        PlayerSession s = act.session(p);
        if (s != null) act.data(s).arena.back = null;
        if (p.getGameMode() == GameMode.SPECTATOR) p.setGameMode(GameMode.ADVENTURE);
    }

    public void reshow(Player p) {
        Match m = inMatch.get(p.getUniqueId());
        if (m != null) p.showBossBar(m.bar);
    }

    /** Admin: ends a player's match now (decided by health). */
    public boolean end(Player p) {
        Match m = inMatch.get(p.getUniqueId());
        if (m == null) return false;
        if (m.state == State.RESULT) close(m);
        else finish(m, act.now(), -1);
        return true;
    }

    /** Admin: puts two players straight into a duel. */
    public boolean force(Player a, Player b) {
        if (inMatch(a) || inMatch(b) || a.equals(b) || arena.world() == null) return false;
        int pad = freePad();
        if (pad < 0) return false;
        for (List<Entry> q : queues.values()) q.removeIf(e -> e.members.contains(a.getUniqueId()) || e.members.contains(b.getUniqueId()));
        begin(pad, Mode.DUEL, List.of(List.of(a.getUniqueId()), List.of(b.getUniqueId())));
        return true;
    }

    public int matches() {
        int n = 0;
        for (Match m : pads) if (m != null) n++;
        return n;
    }

    /** Server stop: void every match (no rating change) and send everyone home. */
    public void stopAll() {
        for (Match m : pads) {
            if (m == null) continue;
            for (UUID u : m.all()) {
                Player p = Bukkit.getPlayer(u);
                if (p != null) Messages.send(p, "activity.arena.voided");
            }
            close(m);
        }
        for (List<Entry> q : queues.values()) q.clear();
    }
}
