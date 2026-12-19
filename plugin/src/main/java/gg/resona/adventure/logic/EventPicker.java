package gg.resona.adventure.logic;

import gg.resona.adventure.model.WorldEventDef;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.random.RandomGenerator;

/** Scheduler decisions of the event director (docs/modules/diversity_world.md §2.3). Pure. */
public final class EventPicker {

    /** Global/zone caps and gaps. */
    public record Limits(int globalCap, int zoneCap, long zoneGapMillis) {
    }

    private EventPicker() {
    }

    /** Concurrent events a zone may hold: the busy cap once {@code busyPlayers} or more are in it. */
    public static int zoneCap(int zoneCap, int busyZoneCap, int busyPlayers, int playersInZone) {
        return busyPlayers > 0 && playersInZone >= busyPlayers ? Math.max(zoneCap, busyZoneCap) : zoneCap;
    }

    /** Whether a zone may get a new event now ({@code lastZoneEnd}: when its last event ended, or started while running). */
    public static boolean zoneOpen(Limits l, int globalActive, int zoneActive, long lastZoneEnd, long now) {
        if (globalActive >= l.globalCap() || zoneActive >= l.zoneCap()) return false;
        return lastZoneEnd <= 0 || now - lastZoneEnd >= l.zoneGapMillis();
    }

    /**
     * Weighted pick among the events of a zone that are off cooldown and have enough players.
     *
     * @param lastStart event id → last start in this zone (ms), absent = never
     */
    public static WorldEventDef pick(List<WorldEventDef> candidates, String zone, int players,
                                     Map<String, Long> lastStart, long now, RandomGenerator rng) {
        List<WorldEventDef> ok = new ArrayList<>();
        double total = 0;
        for (WorldEventDef d : candidates) {
            if (!d.zones().contains(zone) || d.weight() <= 0 || players < d.minPlayers()) continue;
            Long last = lastStart.get(d.id());
            if (last != null && now - last < d.cooldown() * 1000L) continue;
            ok.add(d);
            total += d.weight();
        }
        if (ok.isEmpty()) return null;
        double r = rng.nextDouble() * total;
        for (WorldEventDef d : ok) {
            r -= d.weight();
            if (r <= 0) return d;
        }
        return ok.getLast();
    }
}
