package gg.resona.activity.race;

import gg.resona.activity.Act;
import gg.resona.activity.data.ActivityData;
import gg.resona.activity.fx.Fx;
import gg.resona.activity.logic.Days;
import gg.resona.activity.logic.RaceCheck;
import gg.resona.activity.model.ActReward;
import gg.resona.activity.model.RaceDef;
import gg.resona.core.event.Activity;
import gg.resona.core.event.RpgActivityEvent;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.hud.Toast;
import gg.resona.profile.PlayerSession;
import gg.resona.progression.title.TitleService;
import gg.resona.zone.ZoneService;
import gg.resona.zone.model.PoiDef;
import gg.resona.zone.model.ZoneDef;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;
import org.bukkit.HeightMap;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Checkpoint races (docs/modules/diversity_activities.md §6). Start arches stand while someone is near; a run shows
 * the runner the next two rings only, times with a live notification (merge key {@link #LIVE}: the glyph HUD fills the
 * boss-bar area, so an extra bar is cut off at common GUI scales) and disqualifies teleports, flight and speeds over the cap.
 * Runs that used skills are kept apart as open-class times.
 */
public final class RaceService {

    /** Seals for reaching gold, silver and bronze (by medal index) for the first time (clean runs). */
    static final int[] MEDAL_SEALS = {5, 3, 2};
    public static final String ALL_GOLD_TITLE = "act_race_all_gold";
    private static final int COUNTDOWN_MS = 3000;
    /** Merge key of the live race notification (status, splits). */
    static final String LIVE = "act:race-live";

    static final class Arch {
        final List<Entity> parts = new ArrayList<>();

        boolean valid() {
            return !parts.isEmpty() && parts.stream().allMatch(Entity::isValid);
        }
    }

    final class Run {
        final Player p;
        final RaceDef def;
        final World world;
        final List<double[]> course;
        /** Next refresh of the live status notification (the HUD's top lines leave no room for an extra boss bar). */
        long liveAt;
        final long countdownEnd;
        long startAt;
        int next;
        boolean open;
        int lastCount = 4;
        Location sample;
        long sampleAt;
        long segmentAt;
        ItemDisplay ring1, ring2;
        int ring1For = -1, ring2For = -1;

        Run(Player p, RaceDef def, World world, List<double[]> course, long now) {
            this.p = p;
            this.def = def;
            this.world = world;
            this.course = course;
            this.countdownEnd = now + COUNTDOWN_MS;
            this.sample = p.getLocation();
            this.sampleAt = now;
        }

        boolean started() {
            return startAt > 0;
        }
    }

    private final Act act;
    private final Map<String, Arch> arches = new HashMap<>();
    private final Map<UUID, Run> runs = new HashMap<>();

    public RaceService(Act act) {
        this.act = act;
    }

    // ------------------------------------------------------------------ geometry

    public @Nullable World world(RaceDef d) {
        ZoneService z = act.zones();
        ZoneDef zone = z == null ? null : z.zone(d.zone()).orElse(null);
        String name = zone == null ? null : zone.world();
        return name == null ? act.plugin.mainWorld() : act.plugin.getServer().getWorld(name);
    }

    /** x, z, y (NaN = ground, resolved when the ring is placed). */
    public double[] resolve(RaceDef.Point pt) {
        double x = pt.x(), z = pt.z();
        if (pt.poi() != null) {
            ZoneService zs = act.zones();
            PoiDef poi = zs == null ? null : zs.poi(pt.poi()).orElse(null);
            if (poi != null) {
                x += poi.x();
                z += poi.z();
            }
        }
        return new double[]{x, z, pt.y()};
    }

    private List<double[]> course(RaceDef d) {
        List<double[]> out = new ArrayList<>();
        for (int lap = 0; lap < d.laps(); lap++) for (RaceDef.Point pt : d.checkpoints()) out.add(resolve(pt));
        return out;
    }

    /** Ground height of a column when its chunk is loaded, else NaN. */
    private static double ground(World w, double x, double z) {
        int bx = (int) Math.floor(x), bz = (int) Math.floor(z);
        if (!w.isChunkLoaded(bx >> 4, bz >> 4)) return Double.NaN;
        return w.getHighestBlockYAt(bx, bz, HeightMap.MOTION_BLOCKING_NO_LEAVES) + 1;
    }

    public @Nullable Location startLocation(RaceDef d) {
        World w = world(d);
        if (w == null) return null;
        double[] s = resolve(d.start());
        double y = Double.isNaN(s[2]) ? ground(w, s[0], s[1]) : s[2];
        if (Double.isNaN(y)) return null;
        Location at = new Location(w, s[0] + 0.5, y, s[1] + 0.5, d.startYaw(), 0);
        return roomy(at) ? at : nearestRoom(at);
    }

    /** Feet and head blocks are passable and the block below is not (no start inside a wall or over a drop). */
    private static boolean roomy(Location at) {
        var feet = at.getBlock();
        return feet.isPassable() && feet.getRelative(0, 1, 0).isPassable() && !feet.getRelative(0, -1, 0).isPassable();
    }

    /** The closest roomy spot within 4 blocks (rings outward, a few blocks up or down); the start itself if none. */
    private static Location nearestRoom(Location at) {
        for (int r = 0; r <= 4; r++) {
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
                    for (int dy : new int[]{0, 1, -1, 2, 3}) {
                        Location c = at.clone().add(dx, dy, dz);
                        if (roomy(c)) return c;
                    }
                }
            }
        }
        return at;
    }

    // ------------------------------------------------------------------ arches

    /** Every second: arches stand while a player is near; runner checks that need a full second. */
    public void tickSecond() {
        if (!act.config.racesEnabled()) {
            clearArches();
            return;
        }
        double r = act.config.raceActivation();
        for (RaceDef d : act.races.all()) {
            World w = world(d);
            if (w == null) continue;
            double[] s = resolve(d.start());
            boolean near = false;
            for (Player p : w.getPlayers()) {
                double dx = p.getX() - s[0], dz = p.getZ() - s[1];
                if (dx * dx + dz * dz <= r * r) {
                    near = true;
                    break;
                }
            }
            Arch a = arches.get(d.id());
            if (near && (a == null || !a.valid())) {
                if (a != null) a.parts.forEach(Fx::remove);
                Location at = startLocation(d);
                if (at != null) arches.put(d.id(), spawnArch(d, at));
            } else if (!near && a != null) {
                a.parts.forEach(Fx::remove);
                arches.remove(d.id());
            }
        }
        long now = act.now();
        for (Run run : List.copyOf(runs.values())) {
            if (!run.started()) continue;
            Location at = run.p.getLocation();
            double secs = (now - run.sampleAt) / 1000.0;
            if (at.getWorld() == run.sample.getWorld() && secs >= 0.9) {
                double dx = at.getX() - run.sample.getX(), dz = at.getZ() - run.sample.getZ();
                double dist = Math.sqrt(dx * dx + dz * dz);
                if (!RaceCheck.sampleOk(dist, secs, run.p.isInsideVehicle())) {
                    fail(run, "speed");
                    continue;
                }
                run.sample = at;
                run.sampleAt = now;
            }
            long limit = Math.min(15 * 60_000L, run.def.medals()[2] * 3);
            if (now - run.startAt > limit) fail(run, "time");
        }
    }

    private Arch spawnArch(RaceDef d, Location at) {
        Arch a = new Arch();
        String owner = "race:" + d.id();
        a.parts.add(Fx.item(act.plugin, at.clone().add(0, 2.0, 0), Fx.model("activity/race_arch", Material.OAK_FENCE_GATE), 4.0f,
                d.startYaw(), owner, null));
        a.parts.add(Fx.hitbox(at.clone(), 3.0f, 3.2f, owner));
        Component label = Messages.get("activity.race.arch", Text.ph("name", Text.mm(d.name())),
                Text.ph("mode", Messages.get("activity.race.mode." + d.mode().id())));
        a.parts.add(Fx.text(at.clone().add(0, 4.6, 0), label, 1.0f, owner));
        return a;
    }

    public void clearArches() {
        for (Arch a : arches.values()) a.parts.forEach(Fx::remove);
        arches.clear();
    }

    // ------------------------------------------------------------------ runs

    public boolean running(Player p) {
        return runs.containsKey(p.getUniqueId());
    }

    public @Nullable RaceDef runningDef(Player p) {
        Run r = runs.get(p.getUniqueId());
        return r == null ? null : r.def;
    }

    /** Right-click on an arch. */
    public void onArch(Player p, String raceId) {
        RaceDef d = act.races.find(raceId).orElse(null);
        if (d == null) return;
        if (runs.containsKey(p.getUniqueId())) {
            Messages.send(p, "activity.race.already");
            return;
        }
        start(p, d, false);
    }

    /** Starts a run; {@code teleport} puts the player on the start line first (admin / menu). */
    public boolean start(Player p, RaceDef d, boolean teleport) {
        PlayerSession s = act.session(p);
        if (s == null || !act.config.racesEnabled()) return false;
        World w = world(d);
        if (w == null || p.getWorld() != w) {
            Messages.send(p, "activity.race.wrong_world");
            return false;
        }
        boolean mounted = p.isInsideVehicle();
        if (d.mode() == RaceDef.Mode.FOOT && mounted) {
            Messages.send(p, "activity.race.need_foot");
            return false;
        }
        if (d.mode() == RaceDef.Mode.MOUNT && !mounted) {
            Messages.send(p, "activity.race.need_mount");
            return false;
        }
        if (p.isFlying() || p.isGliding()) {
            Messages.send(p, "activity.race.no_flight");
            return false;
        }
        Location at = startLocation(d);
        if (at == null) return false;
        if (teleport && !mounted) p.teleport(at);
        else if (p.getLocation().distanceSquared(at) > 8 * 8) {
            Messages.send(p, "activity.race.too_far");
            return false;
        }
        long now = act.now();
        Run run = new Run(p, d, w, course(d), now);
        runs.put(p.getUniqueId(), run);
        act.toast(p, Toast.Kind.INFO, Messages.get("activity.race.bar_ready", Text.ph("name", Text.mm(d.name()))), LIVE, 4000);
        return true;
    }

    /** Every 2 ticks: countdown, ring passes, live status. */
    public void tickFast() {
        long now = act.now();
        for (Run run : List.copyOf(runs.values())) {
            Player p = run.p;
            if (!p.isOnline() || p.isDead() || p.getWorld() != run.world) {
                fail(run, "left");
                continue;
            }
            if (p.isFlying() || p.isGliding()) {
                fail(run, "flight");
                continue;
            }
            boolean mounted = p.isInsideVehicle();
            if ((run.def.mode() == RaceDef.Mode.FOOT && mounted) || (run.def.mode() == RaceDef.Mode.MOUNT && !mounted)) {
                fail(run, "vehicle");
                continue;
            }
            if (!run.started()) {
                countdown(run, now);
                continue;
            }
            double[] c = run.course.get(run.next);
            double cy = Double.isNaN(c[2]) ? ground(run.world, c[0], c[1]) : c[2];
            double dy = Double.isNaN(cy) ? 0 : p.getY() - cy;
            if (RaceCheck.inRing(p.getX() - c[0] - 0.5, dy, p.getZ() - c[1] - 0.5, run.def.radius())) {
                double[] prev = run.next == 0 ? resolve(run.def.start()) : run.course.get(run.next - 1);
                double seg = Math.hypot(c[0] - prev[0], c[1] - prev[1]);
                if (now - run.segmentAt < RaceCheck.minSegmentMillis(seg, mounted)) {
                    fail(run, "speed");
                    continue;
                }
                run.segmentAt = now;
                run.next++;
                if (run.next >= run.course.size()) {
                    finish(run, now);
                    continue;
                }
                p.playSound(Sound.sound(org.bukkit.Sound.BLOCK_NOTE_BLOCK_BELL, Sound.Source.PLAYER, 0.8f,
                        1.0f + 0.6f * run.next / run.course.size()));
                act.toast(p, Toast.Kind.INFO, Messages.get("activity.race.split", Text.ph("n", run.next), Text.ph("total", run.course.size()),
                        Text.ph("time", RaceCheck.format(now - run.startAt))), LIVE, 1600);
                run.liveAt = now + 1200;
            }
            rings(run);
            if (now >= run.liveAt) {
                run.liveAt = now + 500;
                act.toast(p, Toast.Kind.INFO, Messages.get("activity.race.bar", Text.ph("name", Text.mm(run.def.name())),
                        Text.ph("time", RaceCheck.format(now - run.startAt)), Text.ph("n", run.next), Text.ph("total", run.course.size()),
                        Text.ph("open", run.open ? Messages.get("activity.race.open_tag") : Component.empty())), LIVE, 1600);
            }
        }
    }

    private void countdown(Run run, long now) {
        Location start = startLocation(run.def);
        if (start != null && run.p.getLocation().distanceSquared(start) > 6 * 6) {
            fail(run, "false_start");
            return;
        }
        long left = run.countdownEnd - now;
        int n = (int) Math.ceil(left / 1000.0);
        if (n != run.lastCount && n > 0) {
            run.lastCount = n;
            run.p.showTitle(Title.title(Component.text(n, net.kyori.adventure.text.format.NamedTextColor.GOLD), Component.empty(),
                    Title.Times.times(Duration.ZERO, Duration.ofMillis(900), Duration.ofMillis(100))));
            run.p.playSound(Sound.sound(org.bukkit.Sound.BLOCK_NOTE_BLOCK_HAT, Sound.Source.PLAYER, 1f, 1f));
        }
        if (left <= 0) {
            run.startAt = now;
            run.segmentAt = now;
            run.sample = run.p.getLocation();
            run.sampleAt = now;
            run.p.showTitle(Title.title(Messages.get("activity.race.go"), Component.empty(),
                    Title.Times.times(Duration.ZERO, Duration.ofMillis(700), Duration.ofMillis(300))));
            run.p.playSound(Sound.sound(org.bukkit.Sound.BLOCK_NOTE_BLOCK_PLING, Sound.Source.PLAYER, 1f, 1.6f));
            rings(run);
        }
    }

    /** The runner sees the next ring and a dimmer one after it. */
    private void rings(Run run) {
        if (run.ring1For != run.next || run.ring1 == null || !run.ring1.isValid()) {
            Fx.remove(run.ring1);
            run.ring1 = ring(run, run.next, 1.0f);
            run.ring1For = run.ring1 == null ? -1 : run.next;
        }
        int after = run.next + 1;
        if (after < run.course.size() && (run.ring2For != after || run.ring2 == null || !run.ring2.isValid())) {
            Fx.remove(run.ring2);
            run.ring2 = ring(run, after, 0.7f);
            run.ring2For = run.ring2 == null ? -1 : after;
        } else if (after >= run.course.size() && run.ring2 != null) {
            Fx.remove(run.ring2);
            run.ring2 = null;
        }
    }

    private @Nullable ItemDisplay ring(Run run, int index, float scale) {
        double[] c = run.course.get(index);
        double y = Double.isNaN(c[2]) ? ground(run.world, c[0], c[1]) : c[2];
        if (Double.isNaN(y)) return null;
        double[] prev = index == 0 ? resolve(run.def.start()) : run.course.get(index - 1);
        float yaw = (float) Math.toDegrees(Math.atan2(-(c[0] - prev[0]), c[1] - prev[1]));
        boolean last = index == run.course.size() - 1;
        float size = (float) (run.def.radius() * 0.75) * scale;
        Location at = new Location(run.world, c[0] + 0.5, y + size * 0.5 + 0.3, c[1] + 0.5);
        return Fx.item(act.plugin, at, Fx.model(last ? "activity/race_ring_final" : "activity/race_ring", Material.GOLD_BLOCK), size, yaw,
                "ring:" + run.p.getUniqueId(), run.p);
    }

    /** Skill cast while racing: the run becomes an open-class run. */
    public void onSkill(Player p) {
        Run run = runs.get(p.getUniqueId());
        if (run == null || run.open || !run.started()) return;
        run.open = true;
        Messages.send(p, "activity.race.went_open");
    }

    public void onTeleport(Player p) {
        Run run = runs.get(p.getUniqueId());
        if (run != null) fail(run, "teleport");
    }

    public void cancel(Player p, String reason) {
        Run run = runs.get(p.getUniqueId());
        if (run != null) fail(run, reason);
    }

    private void end(Run run) {
        runs.remove(run.p.getUniqueId());
        Fx.remove(run.ring1);
        Fx.remove(run.ring2);
    }

    private void fail(Run run, String reason) {
        end(run);
        if (run.p.isOnline()) {
            Messages.send(run.p, "activity.race.fail." + reason);
            run.p.playSound(Sound.sound(org.bukkit.Sound.BLOCK_NOTE_BLOCK_BASS, Sound.Source.PLAYER, 0.8f, 0.6f));
        }
    }

    private void finish(Run run, long now) {
        end(run);
        Player p = run.p;
        PlayerSession s = act.session(p);
        if (s == null) return;
        RaceDef d = run.def;
        long ms = now - run.startAt;
        ActivityData data = act.data(s);
        ActivityData.RaceRecord rec = data.races.computeIfAbsent(d.id(), k -> new ActivityData.RaceRecord());
        String today = Days.day(now, act.config.zone());
        if (!today.equals(data.raceDay)) {
            data.raceDay = today;
            data.raceRewardsToday = 0;
        }
        if (!today.equals(rec.day)) {
            rec.day = today;
            rec.today = 0;
        }
        rec.runs++;
        boolean pb;
        int medal = run.open ? 3 : d.medal(ms);
        if (run.open) {
            pb = rec.bestOpen == 0 || ms < rec.bestOpen;
            if (pb) rec.bestOpen = ms;
        } else {
            pb = rec.best == 0 || ms < rec.best;
            if (pb) rec.best = ms;
        }
        int seals = 0;
        if (medal < rec.medal) {
            for (int tier = rec.medal - 1; tier >= medal; tier--) seals += MEDAL_SEALS[tier];
            rec.medal = medal;
        }
        List<Component> got = new ArrayList<>();
        int level = Math.max(1, Math.min(d.level(), s.level() + 5));
        if (data.raceRewardsToday < act.config.raceDailyRewards()) {
            double share = rec.today == 0 ? 1.0 : act.config.raceRepeatShare();
            got.addAll(act.pay(s, d.rewards().scaled(share), level, "race:" + d.id(), "race"));
            data.raceRewardsToday++;
        } else {
            Messages.send(p, "activity.race.cap");
        }
        rec.today++;
        if (seals > 0) got.addAll(act.pay(s, new ActReward(0, 0, 0, seals, Map.of(), List.of(), Map.of()), level, "race_medal:" + d.id(), "race"));
        if (!run.open && medal == 0) grantAllGold(s, data);

        Component time = Component.text(RaceCheck.format(ms));
        String key = run.open ? "activity.race.finish_open" : "activity.race.finish_m" + medal;
        p.showTitle(Title.title(Messages.get("activity.race.finish_title"), Messages.get(key, Text.ph("time", time)),
                Title.Times.times(Duration.ofMillis(100), Duration.ofMillis(2500), Duration.ofMillis(600))));
        Messages.send(p, "activity.race.result", Text.ph("name", Text.mm(d.name())), Text.ph("time", time),
                Text.ph("medal", Messages.get("activity.race.medal." + medal)),
                Text.ph("pb", pb ? Messages.get("activity.race.pb") : Component.empty()),
                Text.ph("rewards", got.isEmpty() ? Messages.get("activity.race.no_reward") : Act.join(got)));
        p.playSound(Sound.sound(org.bukkit.Sound.UI_TOAST_CHALLENGE_COMPLETE, Sound.Source.PLAYER, 0.7f, 1.2f));
        String board = "race:" + d.id() + (run.open ? ":open" : "");
        act.boards.submit(board, s.account().uuid().toString(), p.getName(), ms, true, false, rank -> {
            if (rank > 0 && rank <= 3 && p.isOnline()) {
                act.toast(p, Toast.Kind.ACHIEVE, Messages.get("activity.race.board_rank", Text.ph("rank", rank)), "activity.race", 4000);
            }
        });
        RpgActivityEvent.fire(p, Activity.INTERACT, "race:" + d.id(), 1, Map.of("medal", String.valueOf(medal), "open",
                Boolean.toString(run.open), "time_ms", Long.toString(ms)));
    }

    private void grantAllGold(PlayerSession s, ActivityData data) {
        for (RaceDef r : act.races.all()) {
            ActivityData.RaceRecord rec = data.races.get(r.id());
            if (rec == null || rec.medal != 0) return;
        }
        TitleService t = act.find(TitleService.class).orElse(null);
        if (t != null && t.def(ALL_GOLD_TITLE) != null && !t.owns(s, ALL_GOLD_TITLE)) t.grant(s, ALL_GOLD_TITLE);
    }

    public void stopAll() {
        for (Run run : List.copyOf(runs.values())) fail(run, "server");
        clearArches();
    }

    public void reset(PlayerSession s) {
        ActivityData d = act.data(s);
        d.races.clear();
        d.raceRewardsToday = 0;
        d.raceDay = "";
    }
}
