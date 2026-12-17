package gg.resona.zone.terrain;

import gg.resona.zone.terrain.WorldLayout.Lake;
import gg.resona.zone.terrain.WorldLayout.Site;

/**
 * Column → biome (docs/WORLD.md §5.3): region, variant (height, rivers, lakes, sites, noise masks) and the
 * transition belts between neighbouring regions. Pure; used to build the {@link TerrainRaster} biome layer.
 */
public final class BiomeRules {
    private final TerrainModel m;
    private final Lake oasis, soundless, lagoon, pool;
    private final Site glassLake;
    private final double beltFields, beltRust, beltDunes, beltTundra, beltMire;

    public BiomeRules(TerrainModel m) {
        this.m = m;
        WorldLayout L = m.layout;
        oasis = lake(L, "dry_oasis");
        soundless = lake(L, "soundless_lake");
        lagoon = lake(L, "ember_lagoon");
        pool = lake(L, "abyss_pool");
        glassLake = L.site("glass_lake");
        beltFields = L.regions.get(m.rFields).belt();
        beltRust = L.regions.get(m.rRust).belt();
        beltDunes = L.regions.get(m.rDunes).belt();
        beltTundra = L.regions.get(m.rTundra).belt();
        beltMire = L.regions.get(m.rMire).belt();
    }

    private static Lake lake(WorldLayout L, String id) {
        for (Lake l : L.lakes) if (l.id().equals(id)) return l;
        return null;
    }

    private static double e(Lake l, double x, double z) {
        if (l == null) return 99;
        double ex = (x - l.x()) / l.rx(), ez = (z - l.z()) / l.rz();
        return Math.sqrt(ex * ex + ez * ez);
    }

    public BiomeKey classify(TerrainModel.Column c) {
        double x = c.x, z = c.z;
        if (!m.inBounds(x, z, 0)) return BiomeKey.UNCHARTED_SEA;
        int r = c.region;
        if (c.coastIsland >= 0 && "belfry_isle".equals(m.layout.coast.islands().get(c.coastIsland).id())) return BiomeKey.BELFRY_ISLE;
        boolean seaCol = c.coast < 0 && c.coastIsland < 0;
        if (seaCol) {
            if (c.coast < -200) return BiomeKey.UNCHARTED_SEA;
            if (r == m.rTundra) return BiomeKey.HUSHED_FJORD;
            if (r == m.rMire) return BiomeKey.ASHEN_MIRE;
            return BiomeKey.LUMEN_SEA;
        }
        if (r == m.rDeep) {
            if (e(pool, x, z) < 1.25) return BiomeKey.ABYSS_POOL;
            return c.craterR < m.layout.crater.floorR() + 6 ? BiomeKey.ABYSS_FLOOR : BiomeKey.HOLLOW_WALL;
        }
        if (r == m.rHub) return c.coast < 12 && c.hubD > 70 ? BiomeKey.LUMEN_SEA : BiomeKey.LUMEN_COAST;
        if (r == m.rMire && c.gorge) return BiomeKey.ASH_GORGE;
        // transition belts
        int r2 = c.region2;
        double b = c.border;
        if (pair(r, r2, m.rFields, m.rRust) && b < 0.5 * Math.min(beltFields, beltRust)) return BiomeKey.COPPERBIRCH_VERGE;
        if (pair(r, r2, m.rRust, m.rTundra) && b < 0.5 * Math.min(beltRust, beltTundra)) return BiomeKey.RIME_RUST;
        if (pair(r, r2, m.rFields, m.rDunes) && b < 0.5 * Math.min(beltFields, beltDunes)) return BiomeKey.DRY_DOWNS;
        if (pair(r, r2, m.rDunes, m.rTundra) && b < 0.5 * Math.min(beltDunes, beltTundra)) return BiomeKey.FROSTSAND_STEPPE;
        if (pair(r, r2, m.rTundra, m.rMire) && b < 0.5 * Math.min(beltTundra, beltMire)) return BiomeKey.THAW_PEATLAND;

        double h = c.h;
        boolean river = c.river >= 0 && c.riverD < c.riverHalf + 16;
        if (r == m.rFields) {
            if (river) return BiomeKey.SONGWATER_BANKS;
            if (c.craterR < m.layout.crater.outerR() - 40) return BiomeKey.TOLL_RIDGE;
            if (z < -440 && h > 86) return BiomeKey.GOLDEN_DOWNS;
            return BiomeKey.WHISPERING_MEADOW;
        }
        if (r == m.rRust) {
            if (river) return BiomeKey.RUSTWATER_GORGE;
            if (c.craterR < m.layout.crater.outerR() + 30 || h > 118) return BiomeKey.IRON_CRAGS;
            if (m.varNoise().fbm(x + 1200, z - 800, 300, 2) > 0.22) return BiomeKey.COG_HOLLOW;
            return BiomeKey.RUSTWOOD;
        }
        if (r == m.rDunes) {
            if (glassLake != null && Math.hypot(x - glassLake.x(), z - glassLake.z()) < glassLake.radius() + 6) return BiomeKey.MIRROR_FLATS;
            if (e(oasis, x, z) < 1.9) return BiomeKey.OASIS;
            if (c.coast < 55) return BiomeKey.GLASS_STRAND;
            if (z < -700 && h > 90) return BiomeKey.PRISM_MESA;
            return BiomeKey.GLASS_DUNES;
        }
        if (r == m.rTundra) {
            if (e(soundless, x, z) < 1.12) return BiomeKey.SOUNDLESS_LAKE;
            if (h > 158) return BiomeKey.FROZEN_PEAKS;
            if (m.varNoise().fbm(x + 5000, z, 260, 2) > 0.12 && h < 140) return BiomeKey.RIME_TAIGA;
            return BiomeKey.HUSHED_TUNDRA;
        }
        if (r == m.rMire) {
            if (lagoon != null && e(lagoon, x, z) < 1.45 && x > lagoon.x() + 10) return BiomeKey.EMBER_BOG;
            if (z < -1250) return BiomeKey.CHARRED_WOOD;
            return BiomeKey.ASHEN_MIRE;
        }
        return BiomeKey.UNCHARTED_SEA;
    }

    private static boolean pair(int a, int b, int p, int q) {
        return (a == p && b == q) || (a == q && b == p);
    }
}
