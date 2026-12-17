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
import java.util.HashMap;
import java.util.HashSet;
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
            }
            if (s.spawning) continue;
            if (s.next == null || s.next.isBefore(now.minusMinutes(5))) {
                s.next = WorldBossMath.next(now, e.times(), e.interval(), s.last);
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
        slots.keySet().retainAll(live);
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

    private boolean spawn(MobConfig.WorldBossEntry e, MobDef def, Slot s, Consumer<ActiveMob> done) {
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
            Location at = new Location(world, Math.floor(x) + 0.5, yy, Math.floor(z) + 0.5);
            int level = e.level() > 0 ? e.level() : def.level().max();
            ActiveMob m = engine.spawn(def, at, level, SpawnOptions.builder().zone(e.zone()).build());
            if (m == null) {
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
