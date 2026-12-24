package gg.resona.mob.ability;

import gg.resona.mob.runtime.MobRuntime;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Persistent ground hazards (ground zones, fire trails). Each damages players standing inside on its interval and
 * disappears with its owner. Capped globally and per owner; the oldest hazard of an owner is dropped first.
 */
public final class Hazards {

    public static final int MAX_TOTAL = 160;
    public static final int MAX_PER_OWNER = 12;

    private final MobRuntime rt;
    private final List<Hazard> hazards = new ArrayList<>();
    private final Map<UUID, Integer> perOwner = new HashMap<>();

    /**
     * @param flavor  extra vanilla particle (data-less) drawn with the zone, or null
     * @param height  vertical extent above the center that counts as inside
     */
    public record Spec(double radius, double height, int durationTicks, int intervalTicks, Particle flavor) {
    }

    private static final class Hazard {
        final Strike strike;
        final Location center;
        final Spec spec;
        final long until;
        long nextHit;
        long nextDraw;
        final Omens.Churn churn;

        Hazard(Strike strike, Location center, Spec spec, long now) {
            this.strike = strike;
            this.center = center;
            this.spec = spec;
            this.until = now + spec.durationTicks();
            this.nextHit = now + Math.max(1, spec.intervalTicks() / 2);
            this.churn = Omens.churn(center, spec.radius(), strike.element(), spec.durationTicks());
        }
    }

    public Hazards(MobRuntime rt) {
        this.rt = rt;
    }

    public void place(Strike strike, Location center, Spec spec, long now) {
        if (center.getWorld() == null || spec.durationTicks() <= 0) return;
        UUID owner = strike.source().uuid;
        int count = perOwner.getOrDefault(owner, 0);
        if (count >= MAX_PER_OWNER) dropOldest(owner);
        if (hazards.size() >= MAX_TOTAL) drop(hazards.removeFirst());
        hazards.add(new Hazard(strike, center.clone(), spec, now));
        perOwner.merge(owner, 1, Integer::sum);
    }

    private void dropOldest(UUID owner) {
        for (Iterator<Hazard> it = hazards.iterator(); it.hasNext(); ) {
            Hazard h = it.next();
            if (h.strike.source().uuid.equals(owner)) {
                it.remove();
                drop(h);
                return;
            }
        }
    }

    private void drop(Hazard h) {
        if (h.churn != null) h.churn.remove();
        perOwner.computeIfPresent(h.strike.source().uuid, (k, v) -> v <= 1 ? null : v - 1);
    }

    public void tick(long now) {
        if (hazards.isEmpty()) return;
        var rng = ThreadLocalRandom.current();
        for (Iterator<Hazard> it = hazards.iterator(); it.hasNext(); ) {
            Hazard h = it.next();
            World w = h.center.getWorld();
            if (now >= h.until || h.strike.source().removed || w == null
                    || !w.isChunkLoaded(h.center.getBlockX() >> 4, h.center.getBlockZ() >> 4)) {
                it.remove();
                drop(h);
                continue;
            }
            if (now >= h.nextDraw) {
                h.nextDraw = now + 5;
                if (h.churn == null) Telegraphs.zone(h.center, h.spec.radius(), h.strike.element(), rng);
                if (h.spec.flavor() != null) {
                    Telegraphs.puff(h.spec.flavor(), h.center.clone().add(0, 0.2, 0),
                            Math.max(1, (int) (h.spec.radius() * 1.5)), h.spec.radius() * 0.45, 0.01);
                }
            }
            if (now < h.nextHit) continue;
            h.nextHit = now + h.spec.intervalTicks();
            double r = h.spec.radius();
            for (Player p : w.getNearbyPlayers(h.center, r + 1, h.spec.height() + 1)) {
                Location l = p.getLocation();
                double dx = l.getX() - h.center.getX(), dz = l.getZ() - h.center.getZ();
                double dy = l.getY() - h.center.getY();
                if (dx * dx + dz * dz > r * r || dy < -1 || dy > h.spec.height()) continue;
                h.strike.apply(rt, p, null);
            }
        }
    }

    /** Removes every hazard of an owner (death, reset). */
    public void clearOwner(UUID owner) {
        if (perOwner.remove(owner) == null) return;
        hazards.removeIf(h -> {
            if (!h.strike.source().uuid.equals(owner)) return false;
            if (h.churn != null) h.churn.remove();
            return true;
        });
    }

    public void clear() {
        hazards.clear();
        perOwner.clear();
    }

    public int size() {
        return hazards.size();
    }
}
