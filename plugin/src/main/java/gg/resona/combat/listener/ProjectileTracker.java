package gg.resona.combat.listener;

import gg.resona.combat.Combatant;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Attacker snapshots of player projectiles in flight, keyed by projectile UUID. Entries are removed
 * when the projectile leaves the world and swept after {@link #MAX_AGE_TICKS} as a safety net.
 */
public final class ProjectileTracker {

    public static final int MAX_AGE_TICKS = 20 * 120;

    public record Shot(Combatant attacker, double charge, int createdTick) {
    }

    private final Map<UUID, Shot> shots = new HashMap<>();

    public void put(UUID projectile, Shot shot) {
        shots.put(projectile, shot);
    }

    public boolean has(UUID projectile) {
        return shots.containsKey(projectile);
    }

    public Shot get(UUID projectile) {
        return shots.get(projectile);
    }

    public void remove(UUID projectile) {
        shots.remove(projectile);
    }

    public int sweep(int now) {
        int before = shots.size();
        shots.values().removeIf(s -> now - s.createdTick() > MAX_AGE_TICKS);
        return before - shots.size();
    }

    public int size() {
        return shots.size();
    }

    public void clear() {
        shots.clear();
    }
}
