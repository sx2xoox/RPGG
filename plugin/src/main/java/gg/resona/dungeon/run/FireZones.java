package gg.resona.dungeon.run;

import gg.resona.combat.Element;
import gg.resona.dungeon.content.ModifierEffect;
import gg.resona.mob.ability.Omens;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * "화염 지대": while a room fights, the ground under each living member starts to glow and then burns. A ring of small
 * flames marks the spot first; stepping out of it before it lights avoids all damage. Main thread.
 */
final class FireZones {

    private record Zone(int room, Location center, long litAt, long endsAt, double radius, double damage) {
    }

    private final List<ModifierEffect.FireZones> defs;
    /** (def index, room index) → next eruption time. */
    private final Map<Long, Long> next = new HashMap<>();
    private final List<Zone> zones = new ArrayList<>();
    private final Map<Zone, Long> lastBurn = new HashMap<>();
    /** Drawn mark of each zone: the warning first, the burning ground after. */
    private final Map<Zone, Omens.Mark> marks = new HashMap<>();

    FireZones(List<ModifierEffect.FireZones> defs) {
        this.defs = List.copyOf(defs);
    }

    private static long key(int def, int room) {
        return ((long) def << 32) | room;
    }

    void roomStarted(RoomRuntime r, long now) {
        for (int i = 0; i < defs.size(); i++) {
            // first eruption after half an interval so the opening seconds are about the waves
            next.put(key(i, r.room.index()), now + defs.get(i).intervalTicks() * 25L);
        }
    }

    void roomEnded(RoomRuntime r) {
        for (int i = 0; i < defs.size(); i++) next.remove(key(i, r.room.index()));
        zones.removeIf(z -> {
            if (z.room() != r.room.index()) return false;
            unmark(z);
            return true;
        });
    }

    void stop() {
        next.clear();
        for (Zone z : zones) unmark(z);
        zones.clear();
        lastBurn.clear();
    }

    void tick(RiftRun run, long now) {
        for (Map.Entry<Long, Long> e : next.entrySet()) {
            if (now < e.getValue()) continue;
            int def = (int) (e.getKey() >> 32);
            int room = (int) (long) e.getKey();
            ModifierEffect.FireZones fx = defs.get(def);
            e.setValue(now + fx.intervalTicks() * 50L);
            RoomRuntime r = run.rooms[room];
            for (Player p : run.online()) {
                if (p.isDead() || p.getWorld() != run.world) continue;
                Location l = p.getLocation();
                if (!r.room.containsInterior(l.getX() - run.ox, l.getZ() - run.oz)) continue;
                Location c = new Location(run.world, l.getBlockX() + 0.5, run.oy + 1, l.getBlockZ() + 0.5);
                long lit = now + fx.telegraphTicks() * 50L;
                Zone z = new Zone(room, c, lit, lit + fx.durationTicks() * 50L, fx.radius(), fx.damage());
                zones.add(z);
                marks.put(z, Omens.area(c, fx.radius(), 0, false, Element.FIRE, fx.telegraphTicks()));
                run.world.playSound(c, Sound.ITEM_FIRECHARGE_USE, 0.6f, 0.6f);
            }
        }
        Iterator<Zone> it = zones.iterator();
        while (it.hasNext()) {
            Zone z = it.next();
            if (now >= z.endsAt()) {
                it.remove();
                unmark(z);
                lastBurn.remove(z);
                continue;
            }
            World w = z.center().getWorld();
            if (now < z.litAt()) {
                if (marks.get(z) == null) ring(w, z.center(), z.radius());
                continue;
            }
            if (marks.get(z) instanceof Omens.Area warning) {
                warning.remove();
                marks.put(z, Omens.churn(z.center(), z.radius(), Element.FIRE, (int) ((z.endsAt() - now) / 50)));
            }
            burnEffect(w, z.center(), z.radius());
            Long last = lastBurn.get(z);
            if (last != null && now - last < 500) continue;
            lastBurn.put(z, now);
            double r2 = z.radius() * z.radius();
            for (Player p : run.online()) {
                if (p.isDead() || p.getWorld() != w) continue;
                Location l = p.getLocation();
                double dx = l.getX() - z.center().getX(), dz = l.getZ() - z.center().getZ();
                if (dx * dx + dz * dz > r2 || Math.abs(l.getY() - z.center().getY()) > 2.5) continue;
                run.mgr.burn(p, z.damage() * 0.5);
            }
        }
    }

    private void unmark(Zone z) {
        Omens.Mark m = marks.remove(z);
        if (m != null) m.remove();
    }

    private static void ring(World w, Location c, double radius) {
        int points = (int) Math.max(12, radius * 8);
        for (int i = 0; i < points; i++) {
            double a = i * Math.PI * 2 / points;
            w.spawnParticle(Particle.SMALL_FLAME, c.getX() + Math.cos(a) * radius, c.getY() + 0.1,
                    c.getZ() + Math.sin(a) * radius, 1, 0, 0, 0, 0);
        }
        w.spawnParticle(Particle.SMOKE, c.getX(), c.getY() + 0.1, c.getZ(), 3, radius * 0.4, 0.05, radius * 0.4, 0.005);
    }

    private static void burnEffect(World w, Location c, double radius) {
        w.spawnParticle(Particle.FLAME, c.getX(), c.getY() + 0.2, c.getZ(), (int) (radius * 6), radius * 0.55, 0.15,
                radius * 0.55, 0.01);
        w.spawnParticle(Particle.LAVA, c.getX(), c.getY() + 0.2, c.getZ(), 1, radius * 0.4, 0.05, radius * 0.4, 0);
        w.playSound(c, Sound.BLOCK_FIRE_AMBIENT, 0.5f, 1f);
    }
}
