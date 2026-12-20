package gg.resona.mob.boss;

import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.mob.MobConfig;
import gg.resona.mob.SpawnOptions;
import gg.resona.mob.hook.ZoneArea;
import gg.resona.mob.logic.WorldBossMath;
import gg.resona.mob.model.MobDef;
import gg.resona.mob.runtime.ActiveMob;
import gg.resona.mob.runtime.MobEngine;
import gg.resona.mob.runtime.MobRuntime;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.HeightMap;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;

import java.time.Duration;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;

/**
 * Scheduled world bosses ({@code world-boss.bosses} in {@code modules/mob.yml}): server-wide announcements before
 * the spawn (configured seconds, default 5 and 1 minute), a spawn broadcast, one live instance per entry. Times
 * use the configured time zone; schedules survive reloads but restart from "now" after a server restart.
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
        boolean spawning;
        /** Chunks force-loaded around the arena while the boss lives (world bosses may spawn far from players). */
        World ticketWorld;
        final List<int[]> tickets = new ArrayList<>();
    }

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
        if (wb.bosses().isEmpty()) return;
        ZonedDateTime now = ZonedDateTime.now(wb.timezone());
        Set<String> live = new HashSet<>();
        for (MobConfig.WorldBossEntry e : wb.bosses()) {
            live.add(e.mob());
            Slot s = slots.computeIfAbsent(e.mob(), k -> new Slot());
            if (s.alive != null) {
                ActiveMob m = rt.registry.get(s.alive);
                if (m != null && !m.removed) continue;
                s.alive = null;
                release(s);
            }
            if (s.spawning) continue;
            if (s.next == null || s.next.isBefore(now.minusMinutes(5))) {
                s.next = WorldBossMath.next(now, e.times(), e.days(), e.interval(), s.last);
                s.announced.clear();
                if (s.next == null) continue;
            }
            long left = Duration.between(now, s.next).getSeconds();
            MobDef def = rt.mobs.find(e.mob()).orElse(null);
            if (def == null) continue;
            for (int mark : wb.announce()) {
                if (left <= mark && left > 0 && s.announced.add(mark)) {
                    broadcast("mob.worldboss.soon", def, Text.ph("time", time(left)),
                            Text.ph("where", where(e)));
                }
            }
            if (!now.isBefore(s.next)) {
                s.last = s.next;
                s.next = null;
                spawn(e, def, s, null);
            }
        }
        slots.entrySet().removeIf(en -> {
            if (live.contains(en.getKey())) return false;
            release(en.getValue()); // entry removed by a reload: the live boss keeps its lifetime but not its chunks
            return true;
        });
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
    }

    /** Spawns a configured world boss now (admin). False if the id is not scheduled or its location is invalid. */
    public boolean start(String mobId, Consumer<ActiveMob> done) {
        for (MobConfig.WorldBossEntry e : rt.config.worldBoss().bosses()) {
            if (!e.mob().equals(mobId)) continue;
            MobDef def = rt.mobs.find(mobId).orElse(null);
            if (def == null) return false;
            Slot s = slots.computeIfAbsent(mobId, k -> new Slot());
            if (s.alive != null && rt.registry.get(s.alive) != null) return false;
            return spawn(e, def, s, done);
        }
        return false;
    }

    /** Random zone points tried until one stands on dry ground (water/lava columns are skipped). */
    private static final int ZONE_TRIES = 8;

    private boolean spawn(MobConfig.WorldBossEntry e, MobDef def, Slot s, Consumer<ActiveMob> done) {
        return spawn(e, def, s, done, ZONE_TRIES);
    }

    private boolean spawn(MobConfig.WorldBossEntry e, MobDef def, Slot s, Consumer<ActiveMob> done, int tries) {
        World w = e.world() != null ? Bukkit.getWorld(e.world()) : rt.plugin.mainWorld();
        if (w == null) {
            rt.plugin.getLogger().warning("World boss '" + e.mob() + "': world " + e.world() + " is not loaded");
            return false;
        }
        double x, z;
        double y = Double.NaN;
        if (e.location() != null) {
            x = e.location()[0];
            y = e.location()[1];
            z = e.location()[2];
        } else {
            ZoneArea area = rt.area(e.zone(), w);
            if (area == null) {
                rt.plugin.getLogger().warning("World boss '" + e.mob() + "': zone " + e.zone() + " is unknown");
                return false;
            }
            double[] xz = area.sample(ThreadLocalRandom.current());
            w = area.world();
            x = xz[0];
            z = xz[1];
        }
        World world = w;
        double fy = y;
        s.spawning = true;
        world.getChunkAtAsync((int) Math.floor(x) >> 4, (int) Math.floor(z) >> 4, true).thenAccept(chunk -> {
            s.spawning = false;
            double yy = Double.isNaN(fy) ? world.getHighestBlockYAt((int) Math.floor(x), (int) Math.floor(z),
                    HeightMap.MOTION_BLOCKING_NO_LEAVES) + 1 : fy;
            if (Double.isNaN(fy) && tries > 1
                    && world.getBlockAt((int) Math.floor(x), (int) yy - 1, (int) Math.floor(z)).isLiquid()) {
                spawn(e, def, s, done, tries - 1); // sea or lava lake: pick another point of the zone
                return;
            }
            Location at = new Location(world, Math.floor(x) + 0.5, yy, Math.floor(z) + 0.5);
            int level = e.level() > 0 ? e.level() : def.level().max();
            hold(s, world, chunk.getX(), chunk.getZ(), ticketRadius(def));
            ActiveMob m = engine.spawn(def, at, level, SpawnOptions.builder().zone(e.zone()).build());
            if (m == null) {
                release(s);
                rt.plugin.getLogger().warning("World boss '" + e.mob() + "' failed to spawn at " + at.toVector());
                return;
            }
            s.alive = m.uuid;
            broadcast("mob.worldboss.spawned", def, Text.ph("where", where(e)));
            if (done != null) done.accept(m);
        }).exceptionally(ex -> {
            s.spawning = false;
            rt.plugin.getLogger().log(java.util.logging.Level.SEVERE, "World boss chunk load failed", ex);
            return null;
        });
        return true;
    }

    private Component where(MobConfig.WorldBossEntry e) {
        if (e.zone() != null && Messages.has("mob.zone." + e.zone())) return Messages.get("mob.zone." + e.zone());
        if (e.location() != null) {
            return Messages.get("mob.worldboss.coords", Text.ph("x", (long) e.location()[0]), Text.ph("z", (long) e.location()[2]));
        }
        return Component.text(e.zone() == null ? "?" : e.zone());
    }

    private void broadcast(String key, MobDef def, net.kyori.adventure.text.minimessage.tag.resolver.TagResolver... extra) {
        String color = def.color() != null ? def.color() : ActiveMob.rankColor(def.rank());
        Component name = Text.mm("<c:" + color + ">" + Text.escape(def.name()) + "</c:" + color + ">");
        var resolvers = new net.kyori.adventure.text.minimessage.tag.resolver.TagResolver[extra.length + 1];
        resolvers[0] = Text.ph("name", name);
        System.arraycopy(extra, 0, resolvers, 1, extra.length);
        for (Player p : Bukkit.getOnlinePlayers()) Messages.send(p, key, resolvers);
    }

    /** "5분" / "40초" style countdown text. */
    static Component time(long seconds) {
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
