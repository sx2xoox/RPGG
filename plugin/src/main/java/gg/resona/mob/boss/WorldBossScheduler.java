package gg.resona.mob.boss;

import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.hud.HudService;
import gg.resona.hud.MarkerKind;
import gg.resona.mob.MobConfig;
import gg.resona.mob.SpawnOptions;
import gg.resona.mob.hook.ZoneArea;
import gg.resona.mob.hook.ZoneLookup;
import gg.resona.mob.logic.WorldBossMath;
import gg.resona.mob.model.MobDef;
import gg.resona.mob.runtime.ActiveMob;
import gg.resona.mob.runtime.MobEngine;
import gg.resona.mob.runtime.MobRuntime;
import gg.resona.mob.spawn.SpawnDirector;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;

import java.time.Duration;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Scheduled world bosses ({@code world-boss.bosses} in {@code modules/mob.yml}): the place is chosen before the first
 * announcement, so players can travel there and wait; every announcement names it, and a compass marker (which the
 * world map also draws) stands on it, then on the boss until it dies or leaves. One live instance per entry. Times use
 * the configured time zone; schedules survive reloads but restart from "now" after a server restart.
 */
public final class WorldBossScheduler {

    private final MobEngine engine;
    private final MobRuntime rt;
    private final Map<String, Slot> slots = new HashMap<>();

    private static final class Slot {
        ZonedDateTime next;
        ZonedDateTime last;
        final Set<Integer> announced = new HashSet<>();
        UUID alive;
        /** Where the next boss appears; null until it was chosen. */
        Location site;
        /** A place is being chosen or its chunk is loading. */
        boolean busy;
        /** An admin asked for the boss now: it appears as soon as its place is known. */
        boolean summon;
        /** Chunks force-loaded around the arena while the boss lives (world bosses may spawn far from players). */
        World ticketWorld;
        final List<int[]> tickets = new ArrayList<>();
    }

    /** Compass marker ids: this prefix and the mob id. */
    public static final String MARKER = "worldboss:";
    /** Marker ids shown at the last tick. */
    private Set<String> marked = Set.of();

    /** Upper bound of the chunk radius kept loaded around a live world boss (13×13 chunks). */
    private static final int MAX_TICKET_RADIUS = 6;

    /** Chunk radius covering the whole leash area (arena + 4 blocks) so the boss never walks into an unloaded chunk. */
    static int ticketRadius(MobDef def) {
        double arena = def.boss() != null ? def.boss().arenaRadius() : 32;
        return Math.clamp((int) Math.ceil((arena + 4) / 16.0), 1, MAX_TICKET_RADIUS);
    }

    public WorldBossScheduler(MobEngine engine) {
        this.engine = engine;
        this.rt = engine.rt;
    }

    /** Called once a second. */
    public void tick() {
        MobConfig.WorldBossSettings wb = rt.config.worldBoss();
        ZonedDateTime now = ZonedDateTime.now(wb.timezone());
        Set<String> live = new HashSet<>();
        for (MobConfig.WorldBossEntry e : wb.bosses()) {
            live.add(e.mob());
            MobDef def = rt.mobs.find(e.mob()).orElse(null);
            if (def != null) tick(e, def, slots.computeIfAbsent(e.mob(), k -> new Slot()), wb, now);
        }
        slots.entrySet().removeIf(en -> {
            if (live.contains(en.getKey())) return false;
            release(en.getValue()); // entry removed by a reload: the live boss keeps its lifetime but not its chunks
            return true;
        });
        mark();
    }

    private void tick(MobConfig.WorldBossEntry e, MobDef def, Slot s, MobConfig.WorldBossSettings wb, ZonedDateTime now) {
        if (s.alive != null) {
            ActiveMob m = rt.registry.get(s.alive);
            if (m != null && !m.removed) return;
            s.alive = null;
            release(s);
        }
        if (s.busy) return;
        if (s.next == null || s.next.isBefore(now.minusMinutes(5))) {
            s.next = WorldBossMath.next(now, e.times(), e.days(), e.interval(), s.last);
            s.announced.clear();
            if (!s.summon) s.site = null;
        }
        long left = s.next == null ? Long.MAX_VALUE : Duration.between(now, s.next).getSeconds();
        boolean due = s.next != null && !now.isBefore(s.next);
        if (s.site == null) {
            int lead = wb.announce().stream().mapToInt(Integer::intValue).max().orElse(0) + CHOOSE_AHEAD;
            if (s.summon || left <= lead) choose(e, def, s);
            return; // announced or spawned on the next tick, once the place is known
        }
        if (due || s.summon) {
            if (due) {
                s.last = s.next;
                s.next = null;
            }
            s.summon = false;
            spawn(e, def, s);
            return;
        }
        int mark = WorldBossMath.dueMark(left, wb.announce(), s.announced);
        if (mark > 0) {
            for (int m : wb.announce()) if (m >= mark) s.announced.add(m);
            broadcast("mob.worldboss.soon", def, s.site, Text.ph("time", time(left)), Text.ph("where", where(e, s.site)));
        }
    }

    private void hold(Slot s, World world, int cx, int cz, int radius) {
        release(s);
        s.ticketWorld = world;
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                if (world.addPluginChunkTicket(cx + dx, cz + dz, rt.plugin)) s.tickets.add(new int[]{cx + dx, cz + dz});
            }
        }
    }

    private void release(Slot s) {
        if (s.ticketWorld != null) {
            for (int[] c : s.tickets) s.ticketWorld.removePluginChunkTicket(c[0], c[1], rt.plugin);
        }
        s.tickets.clear();
        s.ticketWorld = null;
    }

    /** Module shutdown: drops every chunk ticket (the bosses themselves are despawned by the engine). */
    public void clear() {
        for (Slot s : slots.values()) release(s);
        slots.clear();
        mark();
    }

    /**
     * Brings a configured world boss now (admin), at the announced place if there is one. False if the id is not
     * scheduled, its boss is alive or its zone is unknown.
     */
    public boolean start(String mobId) {
        for (MobConfig.WorldBossEntry e : rt.config.worldBoss().bosses()) {
            if (!e.mob().equals(mobId)) continue;
            if (rt.mobs.find(mobId).isEmpty() || e.location() == null && rt.area(e.zone(), world(e)) == null) return false;
            Slot s = slots.computeIfAbsent(mobId, k -> new Slot());
            if (s.summon || s.alive != null && rt.registry.get(s.alive) != null) return false;
            s.summon = true;
            return true;
        }
        return false;
    }

    // ------------------------------------------------------------------ place

    /** Seconds before the first announcement at which the place is chosen. */
    private static final int CHOOSE_AHEAD = 20;
    /** Random zone points compared by their terrain, and how many of the best are then checked block by block. */
    private static final int SAMPLES = 96, CHECKED = 12;
    /** Radius that must lie inside the zone: towns, lairs and dungeon gates are zones of their own. */
    private static final double INSIDE = 48;
    /** Radius of the ground whose slope is compared. */
    private static final double FIELD = 24;

    private World world(MobConfig.WorldBossEntry e) {
        return e.world() != null ? Bukkit.getWorld(e.world()) : rt.plugin.mainWorld();
    }

    /** Chooses where the next boss appears: the configured point, or open and fairly flat ground of its zone. */
    private void choose(MobConfig.WorldBossEntry e, MobDef def, Slot s) {
        World w = world(e);
        if (w == null) {
            giveUp(e, s, "world " + e.world() + " is not loaded");
            return;
        }
        if (e.location() != null) {
            s.site = new Location(w, e.location()[0], e.location()[1], e.location()[2]);
            return;
        }
        ZoneArea area = rt.area(e.zone(), w);
        if (area == null) {
            giveUp(e, s, "zone " + e.zone() + " is unknown");
            return;
        }
        List<WorldBossMath.Spot> spots = new ArrayList<>();
        for (int i = 0; i < SAMPLES; i++) {
            double[] at = area.sample(ThreadLocalRandom.current());
            if (inside(area, at[0], at[1])) spots.add(new WorldBossMath.Spot(at[0], at[1], area.relief(at[0], at[1], FIELD)));
        }
        s.busy = true;
        check(area, def, s, WorldBossMath.rank(spots, CHECKED, ThreadLocalRandom.current()), 0);
    }

    private static boolean inside(ZoneArea area, double x, double z) {
        if (!area.contains(x, z)) return false;
        for (int k = 0; k < 8; k++) {
            double a = Math.PI / 4 * k;
            if (!area.contains(x + Math.cos(a) * INSIDE, z + Math.sin(a) * INSIDE)) return false;
        }
        return true;
    }

    /** Loads the chunk of each spot in turn until one has a safe natural floor and headroom; none: tried again next second. */
    private void check(ZoneArea area, MobDef def, Slot s, List<WorldBossMath.Spot> spots, int i) {
        if (i >= spots.size()) {
            s.busy = false;
            return;
        }
        World w = area.world();
        int x = (int) Math.floor(spots.get(i).x()), z = (int) Math.floor(spots.get(i).z());
        w.getChunkAtAsync(x >> 4, z >> 4, true).thenAccept(chunk -> {
            Integer y = SpawnDirector.surface(w, x, z);
            if (y != null && area.onGround(x, y - 1, z) && SpawnDirector.clear(w, x, y, z, def.clearance())) {
                s.site = new Location(w, x + 0.5, y, z + 0.5);
                s.busy = false;
            } else {
                check(area, def, s, spots, i + 1);
            }
        }).exceptionally(ex -> failed(s, ex));
    }

    private Void failed(Slot s, Throwable ex) {
        s.busy = false;
        rt.plugin.getLogger().log(java.util.logging.Level.SEVERE, "World boss chunk load failed", ex);
        return null;
    }

    /** A place that can never be found: this appearance is skipped instead of failing every second. */
    private void giveUp(MobConfig.WorldBossEntry e, Slot s, String why) {
        rt.plugin.getLogger().warning("World boss '" + e.mob() + "': " + why);
        s.summon = false;
        s.last = s.next;
        s.next = s.next == null ? null : WorldBossMath.next(s.next, e.times(), e.days(), e.interval(), s.last);
    }

    private void spawn(MobConfig.WorldBossEntry e, MobDef def, Slot s) {
        Location at = s.site;
        World world = at.getWorld();
        s.busy = true;
        world.getChunkAtAsync(at.getBlockX() >> 4, at.getBlockZ() >> 4, true).thenAccept(chunk -> {
            s.busy = false;
            s.site = null;
            int level = level(e, def);
            hold(s, world, chunk.getX(), chunk.getZ(), ticketRadius(def));
            ActiveMob m = engine.spawn(def, at, level, SpawnOptions.builder().zone(e.zone()).build());
            if (m == null) {
                release(s);
                rt.plugin.getLogger().warning("World boss '" + e.mob() + "' failed to spawn at " + at.toVector());
                return;
            }
            s.alive = m.uuid;
            broadcast("mob.worldboss.spawned", def, at, Text.ph("where", where(e, at)));
            mark();
        }).exceptionally(ex -> failed(s, ex));
    }

    private static int level(MobConfig.WorldBossEntry e, MobDef def) {
        return e.level() > 0 ? e.level() : def.level().max();
    }

    // ------------------------------------------------------------------ where to go

    /**
     * A world boss that players can travel to.
     *
     * @param entity the living boss, or null while only its place is known
     * @param until  epoch milliseconds of its appearance ({@code entity} null) or of its retreat
     */
    public record Sighting(String mob, Component name, int level, Location at, Entity entity, long until) {
    }

    /** Living bosses, and those whose place was already announced. */
    public List<Sighting> sightings() {
        List<Sighting> out = new ArrayList<>();
        for (MobConfig.WorldBossEntry e : rt.config.worldBoss().bosses()) {
            Slot s = slots.get(e.mob());
            MobDef def = rt.mobs.find(e.mob()).orElse(null);
            if (s == null || def == null) continue;
            ActiveMob m = s.alive == null ? null : rt.registry.get(s.alive);
            if (m != null && !m.removed) {
                out.add(new Sighting(e.mob(), name(def), m.level, m.entity.getLocation(), m.entity, m.boss.expiresAtMillis));
            } else if (s.site != null && s.next != null && !s.announced.isEmpty()) {
                out.add(new Sighting(e.mob(), name(def), level(e, def), s.site.clone(), null, s.next.toInstant().toEpochMilli()));
            }
        }
        return out;
    }

    /** Keeps the compass markers of every player on the current sightings (also for those who just joined). */
    private void mark() {
        HudService hud = rt.plugin.services().find(HudService.class).orElse(null);
        if (hud == null) return;
        Set<String> now = new HashSet<>();
        for (Sighting b : sightings()) {
            String id = MARKER + b.mob();
            now.add(id);
            for (Player p : Bukkit.getOnlinePlayers()) {
                if (b.entity() != null) hud.trackEntity(p, id, MarkerKind.WORLD_BOSS, b.entity());
                else hud.setMarker(p, id, MarkerKind.WORLD_BOSS, b.at());
            }
        }
        for (String id : marked) {
            if (!now.contains(id)) for (Player p : Bukkit.getOnlinePlayers()) hud.removeMarker(p, id);
        }
        marked = now;
    }

    private Component where(MobConfig.WorldBossEntry e, Location at) {
        if (e.zone() != null && Messages.has("mob.zone." + e.zone())) return Messages.get("mob.zone." + e.zone());
        return coords(at);
    }

    private static Component coords(Location at) {
        return Messages.get("mob.worldboss.coords", Text.ph("x", at.getBlockX()), Text.ph("z", at.getBlockZ()));
    }

    private static Component name(MobDef def) {
        String color = def.color() != null ? def.color() : ActiveMob.rankColor(def.rank());
        return Text.mm("<c:" + color + ">" + Text.escape(def.name()) + "</c:" + color + ">");
    }

    /** The message, and below it the way there: seen from the nearest shrine, and as coordinates. */
    private void broadcast(String key, MobDef def, Location at, TagResolver... extra) {
        TagResolver[] resolvers = Arrays.copyOf(extra, extra.length + 1);
        resolvers[extra.length] = Text.ph("name", name(def));
        ZoneLookup zones = rt.zoneLookup();
        Component shrine = zones == null ? null : zones.fromShrine(at);
        for (Player p : Bukkit.getOnlinePlayers()) {
            Messages.send(p, key, resolvers);
            if (shrine != null) Messages.send(p, "mob.worldboss.place", Text.ph("shrine", shrine), Text.ph("coords", coords(at)));
        }
    }

    /** "5분" / "40초" style countdown text. */
    public static Component time(long seconds) {
        if (seconds >= 60) return Messages.get("mob.time.minutes", Text.ph("n", Math.round(seconds / 60.0)));
        return Messages.get("mob.time.seconds", Text.ph("n", Math.max(1, seconds)));
    }

    /** Next scheduled time per boss id (admin info). */
    public Map<String, ZonedDateTime> schedule() {
        Map<String, ZonedDateTime> out = new HashMap<>();
        slots.forEach((k, v) -> {
            if (v.next != null) out.put(k, v.next);
        });
        return out;
    }
}
