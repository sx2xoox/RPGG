package gg.resona.combat.engine;

import java.util.HashMap;
import java.util.Map;

/**
 * Invulnerability frames replacing the vanilla ones the RPG bridge disables.
 *
 * <p>Vanilla stores the post-event damage as {@code lastHurt}. Because the bridge zeroes every vanilla
 * event, {@code lastHurt} is always 0 and vanilla lets every repeated hit through during the hurt
 * cooldown: lava, fire blocks, cactus, magma and cramming would hurt every tick, slimes would hit every
 * tick on contact and multishot crossbows would land three hits on one target. This tracker restores
 * the vanilla rule per key (victim, or victim+attacker pair): inside the window a new hit only counts
 * for the part that exceeds the strongest hit of the window. Pure; time is the server tick.
 *
 * @param <K> key type
 */
public final class HurtCooldown<K> {

    private static final class Entry {
        int tick;
        double amount;
    }

    private final Map<K, Entry> entries = new HashMap<>();

    /**
     * Returns the part of {@code vanillaDamage} that should be applied now (0 = blocked by i-frames)
     * and records the hit.
     *
     * @param windowTicks vanilla uses half of the maximum no-damage ticks (10)
     */
    public double admit(K key, double vanillaDamage, int now, int windowTicks) {
        if (!(vanillaDamage > 0) || !Double.isFinite(vanillaDamage)) return 0;
        Entry e = entries.get(key);
        if (e == null) {
            e = new Entry();
            entries.put(key, e);
        } else if (now - e.tick < windowTicks) {
            if (vanillaDamage <= e.amount) return 0;
            double extra = vanillaDamage - e.amount;
            e.amount = vanillaDamage;
            return extra;
        }
        e.tick = now;
        e.amount = vanillaDamage;
        return vanillaDamage;
    }

    /**
     * Interval gate without amounts: true (and recorded) when no hit was admitted for {@code key}
     * within {@code windowTicks}.
     */
    public boolean ready(K key, int now, int windowTicks) {
        Entry e = entries.get(key);
        if (e != null && now - e.tick < windowTicks) return false;
        if (e == null) {
            e = new Entry();
            entries.put(key, e);
        }
        e.tick = now;
        e.amount = 0;
        return true;
    }

    public void forget(K key) {
        entries.remove(key);
    }

    /** Drops entries older than {@code maxAgeTicks}. */
    public int sweep(int now, int maxAgeTicks) {
        int before = entries.size();
        entries.values().removeIf(e -> now - e.tick > maxAgeTicks);
        return before - entries.size();
    }

    public int size() {
        return entries.size();
    }
}
