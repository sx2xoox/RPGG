package gg.resona.adventure.treasure;

import gg.resona.adventure.Adv;
import gg.resona.adventure.event.ActiveEvent;
import gg.resona.adventure.model.TreasureMapDef;
import gg.resona.zone.model.PoiDef;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Random dig spots that were looked at before a map points at them. Once a second, while a zone with random-site maps
 * has fewer than {@link #WANT} spots ready, one candidate chunk is loaded asynchronously and the spot is checked on
 * the main thread: dry natural ground, no water or lava within two blocks, at most two blocks of rise over three
 * blocks in each direction, inside the zone and outside safe areas. Maps never point at an unchecked y=64 guess; with no
 * spot ready a map falls back to one of its authored sites.
 */
public final class Spots {

    static final int WANT = 6;
    private static final Set<String> NATURAL = Set.of("GRASS_BLOCK", "DIRT", "COARSE_DIRT", "ROOTED_DIRT", "PODZOL", "MYCELIUM",
            "SAND", "RED_SAND", "SANDSTONE", "RED_SANDSTONE", "GRAVEL", "SNOW_BLOCK", "SNOW", "STONE", "DEEPSLATE", "TUFF", "MUD",
            "MUDDY_MANGROVE_ROOTS", "MOSS_BLOCK", "CLAY", "CALCITE", "ANDESITE", "DIORITE", "GRANITE", "BASALT", "BLACKSTONE",
            "TERRACOTTA", "PACKED_MUD", "PACKED_ICE", "DRIPSTONE_BLOCK", "COBBLED_DEEPSLATE", "SMOOTH_BASALT", "PALE_MOSS_BLOCK");

    private final Adv adv;
    private final Map<String, Deque<Location>> ready = new HashMap<>();
    private final List<String> turn = new ArrayList<>();
    private boolean inFlight;
    private int checked, accepted;

    Spots(Adv adv) {
        this.adv = adv;
    }

    /** A checked spot of the zone (re-checked when its chunk is loaded), or null when none is ready. */
    public @Nullable Location take(String zone) {
        Deque<Location> q = ready.get(zone);
        while (q != null && !q.isEmpty()) {
            Location l = q.poll();
            if (!l.getWorld().isChunkLoaded(l.getBlockX() >> 4, l.getBlockZ() >> 4)) return l;
            Location again = dry(l.getWorld(), l.getX(), l.getZ());
            if (again != null) return again;
        }
        return null;
    }

    public int ready(String zone) {
        Deque<Location> q = ready.get(zone);
        return q == null ? 0 : q.size();
    }

    /** Admin: candidates looked at and accepted since enable. */
    public String stats() {
        return checked + " checked, " + accepted + " accepted";
    }

    /** Once a second: one async chunk load toward a zone that is short of spots. */
    public void tick() {
        if (inFlight) return;
        String zone = needy();
        if (zone == null) return;
        Location cand = candidate(zone);
        if (cand == null) return;
        World w = cand.getWorld();
        inFlight = true;
        w.getChunkAtAsync(cand.getBlockX() >> 4, cand.getBlockZ() >> 4, false).whenComplete((chunk, err) -> {
            Runnable check = () -> {
                inFlight = false;
                if (err != null || chunk == null) return;
                checked++;
                Location ok = dry(w, cand.getX(), cand.getZ());
                if (ok == null || !zone.equals(adv.zoneId(ok)) || adv.zones().isSafe(ok)) return;
                accepted++;
                ready.computeIfAbsent(zone, k -> new ArrayDeque<>()).add(ok);
            };
            if (Bukkit.isPrimaryThread()) check.run();
            else Bukkit.getScheduler().runTask(adv.plugin, check);
        });
    }

    private @Nullable String needy() {
        Set<String> zones = new LinkedHashSet<>();
        for (TreasureMapDef d : adv.maps.all()) if (d.randomSites() > 0) zones.add(d.zone());
        turn.removeIf(z -> !zones.contains(z));
        for (String z : zones) if (!turn.contains(z)) turn.add(z);
        for (int i = 0; i < turn.size(); i++) {
            String z = turn.removeFirst();
            turn.add(z);
            if (ready(z) < WANT) return z;
        }
        return null;
    }

    /** A point 40..150 blocks from one of the zone's POIs, kept inside its chunk so the slope check stays in one chunk. */
    private @Nullable Location candidate(String zone) {
        List<PoiDef> pois = new ArrayList<>();
        for (PoiDef p : adv.zones().pois()) if (zone.equals(adv.zones().canonical(p.zone())) && !p.hidden()) pois.add(p);
        if (pois.isEmpty()) return null;
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        for (int i = 0; i < 12; i++) {
            PoiDef p = pois.get(rng.nextInt(pois.size()));
            World w = adv.zones().world(p);
            if (w == null) continue;
            double a = rng.nextDouble(Math.PI * 2), r = 40 + rng.nextDouble(110);
            int x = (int) Math.floor(p.x() + Math.cos(a) * r), z = (int) Math.floor(p.z() + Math.sin(a) * r);
            x = (x & ~15) + 4 + rng.nextInt(8);
            z = (z & ~15) + 4 + rng.nextInt(8);
            Location l = new Location(w, x + 0.5, w.getMinHeight(), z + 0.5);
            if (!zone.equals(adv.zoneId(l)) || adv.zones().isSafe(l)) continue;
            return l;
        }
        return null;
    }

    // ------------------------------------------------------------------ checks (main thread, loaded chunks only)

    /** Standable ground in the column near {@code nearY}: a solid, non-hazard block with two passable, dry blocks above. */
    public static @Nullable Location standNear(World w, double x, double z, double nearY, int up, int down) {
        int bx = (int) Math.floor(x), bz = (int) Math.floor(z);
        if (!w.isChunkLoaded(bx >> 4, bz >> 4) || Double.isNaN(nearY)) return null;
        int from = Math.min(w.getMaxHeight() - 3, (int) Math.floor(nearY) + up);
        int to = Math.max(w.getMinHeight(), (int) Math.floor(nearY) - down);
        for (int y = from; y >= to; y--) {
            Block b = w.getBlockAt(bx, y, bz);
            if (!b.getType().isSolid() || b.isLiquid() || hazard(b.getType())) continue;
            Block feet = b.getRelative(0, 1, 0), head = b.getRelative(0, 2, 0);
            if (feet.isLiquid() || head.isLiquid() || feet.getType().isSolid() || head.getType().isSolid()) continue;
            return new Location(w, bx + 0.5, y + 1, bz + 0.5);
        }
        return null;
    }

    /** Flat, dry, natural ground at the column's top, or null. */
    public static @Nullable Location dry(World w, double x, double z) {
        Location g = ActiveEvent.ground(w, x, z);
        if (g == null) return null;
        Block top = g.getBlock().getRelative(0, -1, 0);
        if (!NATURAL.contains(top.getType().name())) return null;
        int y = top.getY();
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                for (int dy = 0; dy <= 1; dy++) {
                    if (w.getBlockAt(top.getX() + dx, y + dy, top.getZ() + dz).isLiquid()) return null;
                }
            }
        }
        int[][] around = {{3, 0}, {-3, 0}, {0, 3}, {0, -3}};
        for (int[] o : around) {
            int nx = top.getX() + o[0], nz = top.getZ() + o[1];
            if (!w.isChunkLoaded(nx >> 4, nz >> 4)) return null;
            int ny = w.getHighestBlockYAt(nx, nz, org.bukkit.HeightMap.MOTION_BLOCKING_NO_LEAVES);
            if (Math.abs(ny - y) > 2) return null;
        }
        return g;
    }

    /** Spiral search for {@link #dry} ground within {@code radius} of {@code at} (its chunk area must be loaded). */
    public static @Nullable Location nudge(Location at, int radius) {
        World w = at.getWorld();
        Location here = dry(w, at.getX(), at.getZ());
        if (here != null) return here;
        for (int r = 1; r <= radius; r++) {
            for (int i = -r; i <= r; i++) {
                int[][] ring = {{i, -r}, {i, r}, {-r, i}, {r, i}};
                for (int[] o : ring) {
                    Location l = dry(w, at.getX() + o[0], at.getZ() + o[1]);
                    if (l != null) return l;
                }
            }
        }
        return null;
    }

    private static boolean hazard(Material m) {
        String n = m.name();
        return n.contains("MAGMA") || n.contains("CACTUS") || n.contains("CAMPFIRE") || n.endsWith("_LEAVES") || n.contains("POWDER_SNOW");
    }
}
