package gg.resona.zone.terrain;

import org.bukkit.Material;

import static gg.resona.zone.terrain.Geo.hash01;

/**
 * Surface rules (docs/WORLD.md §6.1): per column, which block sits at each depth below the ground top, chosen by
 * biome, slope, exposed rock, water, roads and low-frequency noise. Ramps are picked by condition (height, slope,
 * noise patches 4–8 blocks wide), never by per-block 50:50 coin flips. Pure; returns {@link Material} so it is testable
 * without a server.
 */
public final class Surface {

    /** Per-column inputs, filled by the generator. */
    public static final class Ctx {
        public int x, z, top;
        public int water = TerrainModel.NONE;
        public int slope;
        public double rock;
        public BiomeKey biome;
        public boolean sea, frozenLake;
        public int roadClass;
        public double roadD, roadHalf;
        public boolean roadSpan;
        /** Inside a lake outline (islets and bars included). */
        public boolean inLake;
        public int region;
        public double coast;
        public double craterR;
        /** Large-patch noise in [-1, 1] (wavelength ~10). */
        public double patch, patch2;
        /** Glass flats tile id (-1 = none) and seam flag. */
        public int tile = -1;
        public boolean seam;
        /** Distance from the glass lake centre / its ragged edge radius (0 centre .. 1 rim). */
        public double tileR;
        /** Fresh-water shore: within a block or two above a lake or river level. */
        public boolean shore;
        /** River sill: the dry lip where a river steps down one block (set by the generator's seal pass). */
        public boolean sill;

        boolean coastNearSea() {
            return coast > 0 && coast < 60;
        }

        boolean coastLakeShore() {
            return shore;
        }
    }

    private final TerrainModel m;
    private final Noise n;
    private final Noise nb;

    private final WorldLayout.Lake oasis;

    public Surface(TerrainModel m) {
        this.m = m;
        this.n = m.detailNoise();
        this.nb = m.varNoise();
        WorldLayout.Lake o = null;
        for (WorldLayout.Lake l : m.layout.lakes) if (l.id().equals("dry_oasis")) o = l;
        this.oasis = o;
    }

    public void prepare(Ctx c) {
        c.patch = n.noise(c.x / 9.0 + 400, c.z / 9.0 - 200) / 0.7;
        c.patch2 = nb.noise(c.x / 6.0 - 900, c.z / 6.0 + 300) / 0.7;
    }

    /** Soil depth (blocks of soil above rock) for the column. */
    public int soilDepth(Ctx c) {
        if (c.rock > 0.75 || c.slope >= 4) return 0;
        if (c.slope >= 3 || c.rock > 0.5) return 1;
        if (c.biome.sand()) return 4;
        return c.slope >= 2 ? 2 : 3 + (c.patch > 0.3 ? 1 : 0);
    }

    /** Block at {@code y} (top >= y). {@code depth} = top - y. */
    public Material block(Ctx c, int y, int depth, int soil) {
        boolean wet = c.water != TerrainModel.NONE;
        if (depth == 0) {
            Material r = road(c);
            if (r != null) return r;
            if (c.tile >= 0) return glassTile(c);
        }
        if (depth > soil) return rock(c, y);
        // the sill where a river steps down one block is the top of a riffle: stones in the stream (or ice on a
        // frozen one), not a pale sand or snow bar drawn across the water
        if (c.sill && depth == 0) return riffle(c);
        if (wet) return underwater(c, depth);
        return depth == 0 ? top(c, y) : soil(c, y, depth);
    }

    // ------------------------------------------------------------------ roads

    private Material road(Ctx c) {
        // no road paint on lake islets (a road that runs into a lake ends at a ferry; its line showed as gravel scraps)
        if (c.roadClass == 0 || c.roadSpan || c.inLake || c.water != TerrainModel.NONE) return null;
        double d = c.roadD, hw = c.roadHalf;
        if (d > hw + 0.5) return null;
        // only materials outside #minecraft:dirt, so vanilla trees and grass patches never root on the road
        double h = hash01(c.x, c.z, 71);
        boolean edge = d > hw - 1.0;
        BiomeKey b = c.biome;
        if (c.roadClass == 1) {
            // trails: worn, discontinuous
            if (d > hw - 0.2 && h < 0.5) return null;
            if (c.patch2 > 0.55) return null;
            return tundraLike(b) ? Material.GRAVEL : b.sand() ? Material.SAND : h < 0.85 ? Material.DIRT_PATH : Material.GRAVEL;
        }
        switch (group(b)) {
            case SAND -> {
                // caravan track: worn sandstone, no red-sand dashes along the verge
                if (edge) return h < 0.55 ? Material.SANDSTONE : Material.SAND;
                return c.patch > 0.35 ? Material.CUT_SANDSTONE : h < 0.12 ? Material.SANDSTONE : Material.SMOOTH_SANDSTONE;
            }
            case SNOW -> {
                if (edge) return h < 0.6 ? Material.GRAVEL : Material.ANDESITE;
                return c.patch > 0.4 ? Material.ANDESITE : h < 0.15 ? Material.TUFF : Material.GRAVEL;
            }
            case MIRE -> {
                if (edge) return h < 0.5 ? Material.PACKED_MUD : Material.GRAVEL;
                return c.patch > 0.2 ? Material.MUD_BRICKS : h < 0.25 ? Material.GRAVEL : Material.PACKED_MUD;
            }
            case RUST -> {
                if (edge) return h < 0.5 ? Material.DIRT_PATH : Material.GRAVEL;
                return c.patch > 0.45 ? Material.GRANITE : h < 0.3 ? Material.GRAVEL : Material.PACKED_MUD;
            }
            case DEEP -> {
                return h < 0.6 ? Material.COBBLED_DEEPSLATE : Material.DEEPSLATE_TILES;
            }
            default -> {
                if (c.roadClass == 3) {
                    if (edge) return h < 0.3 ? Material.GRAVEL : h < 0.8 ? Material.DIRT_PATH : null;
                    if (c.patch > 0.5) return h < 0.6 ? Material.COBBLESTONE : Material.MOSSY_COBBLESTONE;
                    return h < 0.1 ? Material.GRAVEL : Material.DIRT_PATH;
                }
                if (edge) return h < 0.6 ? Material.DIRT_PATH : null;
                return c.patch > 0.55 ? Material.GRAVEL : Material.DIRT_PATH;
            }
        }
    }

    // ------------------------------------------------------------------ groups

    enum Group { FIELD, RUST, SAND, SNOW, MIRE, DEEP, ISLE }

    static Group group(BiomeKey b) {
        return switch (b) {
            case RUSTWOOD, COG_HOLLOW, IRON_CRAGS, RUSTWATER_GORGE, COPPERBIRCH_VERGE -> Group.RUST;
            case GLASS_DUNES, MIRROR_FLATS, PRISM_MESA, OASIS, GLASS_STRAND, DRY_DOWNS -> Group.SAND;
            case HUSHED_TUNDRA, FROZEN_PEAKS, RIME_TAIGA, SOUNDLESS_LAKE, RIME_RUST, FROSTSAND_STEPPE, HUSHED_FJORD -> Group.SNOW;
            case ASHEN_MIRE, EMBER_BOG, ASH_GORGE, CHARRED_WOOD, THAW_PEATLAND -> Group.MIRE;
            case HOLLOW_WALL, ABYSS_FLOOR, ABYSS_POOL -> Group.DEEP;
            case FALLEN_BELFRY, BELFRY_ISLE -> Group.ISLE;
            default -> Group.FIELD;
        };
    }

    private static boolean tundraLike(BiomeKey b) {
        return group(b) == Group.SNOW;
    }

    // ------------------------------------------------------------------ top / soil

    private Material top(Ctx c, int y) {
        BiomeKey b = c.biome;
        boolean beach = c.coast > 0 && c.coast < 60 && y <= m.sea + 2 && c.coastNearSea();
        double h = hash01(c.x, c.z, 13);
        switch (group(b)) {
            case FIELD -> {
                if (beach) return Material.SAND;
                // grass holds on 3–4 block steps; bare stone only on real outcrops and cliffs (scattered grey
                // specks on every steeper contour read as noise from the air)
                if (c.rock > 0.55 || c.slope >= 5) return rockTop(c, y);
                if (c.slope >= 3 && c.patch > 0.45) return Material.COARSE_DIRT;
                if (b == BiomeKey.TOLL_RIDGE && c.patch2 > 0.6) return Material.COARSE_DIRT;
                return Material.GRASS_BLOCK;
            }
            case RUST -> {
                if (c.rock > 0.6 || c.slope >= 3) return rockTop(c, y);
                if (b == BiomeKey.COPPERBIRCH_VERGE) return c.patch > 0.45 ? Material.COARSE_DIRT : Material.GRASS_BLOCK;
                if (c.patch > 0.5) return Material.PODZOL;
                if (c.patch < -0.55) return Material.COARSE_DIRT;
                if (c.patch2 > 0.78) return Material.ROOTED_DIRT;
                return Material.GRASS_BLOCK;
            }
            case SAND -> {
                if (b == BiomeKey.OASIS) {
                    if (c.coastLakeShore()) return Material.SAND;
                    // green ring round the water that thins out into the sand with a ragged edge
                    double e = 0;
                    if (oasis != null) {
                        double ex = (c.x - oasis.x()) / oasis.rx(), ez = (c.z - oasis.z()) / oasis.rz();
                        e = Math.sqrt(ex * ex + ez * ez);
                    }
                    double g = e + 0.3 * c.patch + 0.18 * c.patch2;
                    return g < 1.45 ? Material.GRASS_BLOCK : g < 1.6 && c.patch2 > 0 ? Material.COARSE_DIRT : Material.SAND;
                }
                if (b == BiomeKey.DRY_DOWNS) {
                    if (c.slope >= 3) return Material.SANDSTONE;
                    return c.patch > 0.25 ? Material.SAND : c.patch < -0.45 ? Material.COARSE_DIRT : Material.GRASS_BLOCK;
                }
                if (b == BiomeKey.PRISM_MESA && (c.slope >= 2 || c.rock > 0.4)) return mesaBand(y, c);
                if (c.slope >= 3) return lee(c, y);
                if (b == BiomeKey.PRISM_MESA) return c.patch > 0.3 ? Material.RED_SAND : Material.SAND;
                return Material.SAND;
            }
            case SNOW -> {
                if (b == BiomeKey.FROSTSAND_STEPPE) {
                    if (c.slope >= 3) return rockTop(c, y);
                    return c.patch > 0.35 ? Material.SNOW_BLOCK : c.patch < -0.3 ? Material.GRAVEL : c.patch2 > 0.2 ? Material.SAND : Material.COARSE_DIRT;
                }
                if (b == BiomeKey.RIME_RUST) {
                    if (c.slope >= 3) return rockTop(c, y);
                    return c.patch > 0.4 ? Material.PODZOL : Material.GRASS_BLOCK;
                }
                if (beach) return Material.GRAVEL;
                if (c.rock > 0.62 || c.slope >= 4) return rockTop(c, y);
                if (b == BiomeKey.FROZEN_PEAKS || y > 170) return Material.SNOW_BLOCK;
                // snow lies on the flats; frost-grey grass only shows where the wind scours it (low patch values)
                // (the frost-tinted grass and podzol blots read as teal and orange stains on the snow from the air: keep
                // them small and rare, needles only)
                if (b == BiomeKey.RIME_TAIGA) return c.patch > 0.78 && c.patch2 > 0 ? Material.PODZOL : Material.SNOW_BLOCK;
                // wind-scoured spots: bare grey gravel and stone (the teal frost grass read as dark stains on the snow)
                if (c.patch < -0.5 && c.slope <= 1) return c.patch2 > 0.1 ? Material.GRAVEL : Material.STONE;
                return Material.SNOW_BLOCK;
            }
            case MIRE -> {
                if (b == BiomeKey.ASH_GORGE) {
                    if (c.rock > 0.6 || c.slope >= 3) return gorgeRock(y, c);
                    // ash lies in long drifts down the gorge (it runs NE–SW), not in round blobs: stretched noise
                    // along the gorge axis, a tuff rim where a drift thins out, soot-dark soul soil in the hollows
                    double u = (c.x * 0.77 - c.z * 0.64) / 34.0, v = (c.x * 0.64 + c.z * 0.77) / 7.0;
                    // mostly grey ash (gravel), with scorched-earth streaks; brown coarse dirt as the base made the
                    // gorge read as a dirt wash, not ash, from the air
                    double ash = n.noise(u + 120, v - 40) / 0.7 + 0.25 * c.patch2;
                    if (ash > 0.38) return Material.TUFF;
                    if (ash > -0.28) return Material.GRAVEL;
                    if (ash > -0.6) return Material.COARSE_DIRT;
                    return Material.SOUL_SOIL;
                }
                if (b == BiomeKey.THAW_PEATLAND) {
                    if (c.slope >= 3) return rockTop(c, y);
                    return c.patch > 0.4 ? Material.PODZOL : c.patch < -0.4 ? Material.MUD : c.patch2 > 0.5 ? Material.COARSE_DIRT : Material.GRASS_BLOCK;
                }
                if (b == BiomeKey.CHARRED_WOOD) {
                    return c.patch > 0.35 ? Material.COARSE_DIRT : c.patch < -0.5 ? Material.SOUL_SOIL : c.patch2 > 0.55 ? Material.GRAVEL : Material.PODZOL;
                }
                if (y <= m.sea) return c.patch > 0.0 ? Material.MUD : Material.GRASS_BLOCK;
                if (c.slope >= 3) return Material.PACKED_MUD;
                if (c.patch > 0.55) return Material.MUD;
                if (c.patch < -0.6) return Material.GRAVEL;
                if (c.patch2 > 0.6) return Material.COARSE_DIRT;
                return Material.GRASS_BLOCK;
            }
            case DEEP -> {
                if (c.biome == BiomeKey.ABYSS_FLOOR) {
                    if (c.slope >= 3 || c.rock > 0.9) return deepBand(y, c);
                    // dark floor (WORLD 3.7: never a bright grey basin by day): deepslate, basalt and sculk, little cobble
                    if (c.patch > 0.35) return Material.SCULK;
                    if (c.patch < -0.55) return Material.MOSS_BLOCK;
                    if (c.patch2 > 0.25) return h < 0.8 ? Material.SMOOTH_BASALT : Material.DEEPSLATE;
                    if (c.patch2 < -0.7) return Material.TUFF;
                    if (c.patch2 < -0.3) return h < 0.75 ? Material.BLACKSTONE : Material.DEEPSLATE;
                    return h < 0.85 ? Material.DEEPSLATE : Material.COBBLED_DEEPSLATE;
                }
                if (c.slope <= 1 && c.rock < 0.95) {
                    // ledges and the inner rim: scree in fine grain, not big camouflage blots
                    if (c.patch2 > 0.45) return Material.TUFF;
                    if (c.patch2 < -0.5) return Material.COBBLED_DEEPSLATE;
                    if (c.patch > 0.65) return Material.COARSE_DIRT;
                    return h < 0.6 ? Material.GRAVEL : Material.TUFF;
                }
                return deepBand(y, c);
            }
            case ISLE -> {
                if (c.rock > 0.6 || c.slope >= 3) return rockTop(c, y);
                if (beach) return Material.GRAVEL;
                return c.patch > 0.5 ? Material.MOSS_BLOCK : Material.GRASS_BLOCK;
            }
        }
        return Material.GRASS_BLOCK;
    }

    private Material soil(Ctx c, int y, int depth) {
        BiomeKey b = c.biome;
        switch (group(b)) {
            case SAND -> {
                if (b == BiomeKey.OASIS || b == BiomeKey.DRY_DOWNS) return depth < 3 ? Material.DIRT : Material.SANDSTONE;
                return depth < 3 ? (b == BiomeKey.PRISM_MESA && c.patch > 0.3 ? Material.RED_SAND : Material.SAND) : Material.SANDSTONE;
            }
            case MIRE -> {
                if (b == BiomeKey.ASH_GORGE) return Material.GRAVEL;
                return y <= m.sea ? Material.MUD : depth == 1 ? Material.DIRT : Material.PACKED_MUD;
            }
            case DEEP -> {
                return depth == 1 ? Material.TUFF : Material.DEEPSLATE;
            }
            case RUST -> {
                return depth == 1 && c.patch2 > 0.4 ? Material.ROOTED_DIRT : Material.DIRT;
            }
            case SNOW -> {
                // packed snow under a snow top, so step faces read white instead of snow-dirt-snow stripes
                Material t = top(c, c.top);
                if (t == Material.SNOW_BLOCK) return depth <= 2 ? Material.SNOW_BLOCK : Material.STONE;
                // rock faces stay rock all the way down (no dirt showing between stone steps)
                if (t != Material.GRASS_BLOCK && t != Material.PODZOL && t != Material.COARSE_DIRT && t != Material.SAND) return Material.STONE;
                return Material.DIRT;
            }
            default -> {
                boolean beach = c.coast > 0 && c.coast < 60 && c.top <= m.sea + 2 && c.coastNearSea();
                if (beach) return depth < 3 ? Material.SAND : Material.SANDSTONE;
                return Material.DIRT;
            }
        }
    }

    private Material riffle(Ctx c) {
        double h = hash01(c.x, c.z, 57);
        return switch (group(c.biome)) {
            case MIRE -> h < 0.6 ? Material.MUD : Material.PACKED_MUD;
            // frozen rivers: a frozen cascade (snow never settles on ice); thawed water (steppe, fjord): stones
            case SNOW -> c.biome.snowy() ? (h < 0.8 ? Material.ICE : Material.PACKED_ICE) : h < 0.6 ? Material.GRAVEL : Material.STONE;
            case SAND -> h < 0.6 ? Material.SANDSTONE : Material.SAND;
            case DEEP -> h < 0.6 ? Material.TUFF : Material.COBBLED_DEEPSLATE;
            case RUST -> h < 0.4 ? Material.GRAVEL : h < 0.7 ? Material.MOSSY_COBBLESTONE : Material.TUFF;
            default -> h < 0.45 ? Material.MOSSY_COBBLESTONE : h < 0.8 ? Material.GRAVEL : Material.COBBLESTONE;
        };
    }

    private Material underwater(Ctx c, int depth) {
        if (depth > 0) {
            Group g = group(c.biome);
            if (g == Group.MIRE) return Material.MUD;
            if (g == Group.DEEP) return Material.DEEPSLATE;
            return depth < 3 ? (c.patch > 0.4 ? Material.GRAVEL : Material.SAND) : Material.STONE;
        }
        int deep = c.water - c.top;
        Group g = group(c.biome);
        if (g == Group.MIRE) return c.patch > 0.68 ? Material.CLAY : c.patch < -0.62 ? Material.GRAVEL : Material.MUD;
        if (g == Group.DEEP) return c.patch > 0.2 ? Material.TUFF : Material.DEEPSLATE;
        if (g == Group.SNOW) return c.patch > 0.0 ? Material.GRAVEL : Material.STONE;
        if (c.biome == BiomeKey.RUSTWATER_GORGE) return c.patch > 0.3 ? Material.GRAVEL : c.patch < -0.4 ? Material.MOSSY_COBBLESTONE : Material.MUD;
        if (deep > 9) return c.patch > 0.3 ? Material.GRAVEL : Material.SAND;
        if (c.patch > 0.55) return Material.GRAVEL;
        if (c.patch < -0.6) return Material.CLAY;
        return Material.SAND;
    }

    // ------------------------------------------------------------------ rock

    /** Rock exposed at the top of a steep or rocky column. */
    private Material rockTop(Ctx c, int y) {
        Group g = group(c.biome);
        double h = c.patch2;
        switch (g) {
            case FIELD -> {
                if (c.slope <= 2) return h > 0.2 ? Material.MOSSY_COBBLESTONE : c.patch > 0 ? Material.MOSS_BLOCK : Material.STONE;
                return rock(c, y);
            }
            case SNOW -> {
                if (c.slope <= 2) return h > 0.1 ? Material.SNOW_BLOCK : Material.STONE;
                return rock(c, y);
            }
            case RUST -> {
                if (c.slope <= 2 && h > 0.35) return Material.MOSS_BLOCK;
                return rock(c, y);
            }
            case ISLE -> {
                if (c.slope <= 2 && h > 0.0) return Material.MOSS_BLOCK;
                return rock(c, y);
            }
            default -> {
                return rock(c, y);
            }
        }
    }

    /** Stratified rock: horizontal bands whose thickness and boundaries wander with noise. */
    public Material rock(Ctx c, int y) {
        BiomeKey b = c.biome;
        double wob = 3.0 * n.noise(c.x / 37.0, c.z / 37.0) / 0.7 + 1.5 * n.noise(c.x / 11.0 + 50, c.z / 11.0) / 0.7;
        double yy = y + wob;
        switch (group(b)) {
            case FIELD -> {
                int band = band(yy, 7);
                return switch (band % 6) {
                    case 0, 3 -> Material.STONE;
                    case 1 -> Material.ANDESITE;
                    case 2 -> c.patch > 0.4 ? Material.MOSSY_COBBLESTONE : Material.STONE;
                    case 4 -> Material.TUFF;
                    default -> Material.ANDESITE;
                };
            }
            case RUST -> {
                if (b == BiomeKey.RUSTWATER_GORGE) {
                    int band = band(yy, 5);
                    if (c.patch > 0.45) return Material.MOSSY_COBBLESTONE;
                    return switch (band % 5) {
                        case 0 -> Material.TUFF;
                        case 1, 3 -> Material.STONE;
                        case 2 -> Material.GRANITE;
                        default -> Material.ANDESITE;
                    };
                }
                // iron-stained grey rock with a single warm granite band: granite in most bands read as pink skin
                // on every slope from the air
                int band = band(yy, 6);
                return switch (band % 7) {
                    case 0, 4 -> Material.STONE;
                    case 1 -> Material.ANDESITE;
                    case 2 -> Material.GRANITE;
                    case 3 -> c.patch2 > 0.3 ? Material.CINNABAR : Material.TUFF;
                    case 5 -> c.patch > 0.6 ? Material.RAW_COPPER_BLOCK : Material.ANDESITE;
                    default -> Material.TUFF;
                };
            }
            case SAND -> {
                if (b == BiomeKey.PRISM_MESA) return mesaBand(y, c);
                int band = band(yy, 4);
                return switch (band % 4) {
                    case 0, 2 -> Material.SANDSTONE;
                    case 1 -> Material.SMOOTH_SANDSTONE;
                    default -> c.patch > 0.3 ? Material.RED_SANDSTONE : Material.SANDSTONE;
                };
            }
            case SNOW -> {
                // grey rock with one thin pale band: white diorite/calcite in every other band striped whole mountain
                // faces like a layer cake from a distance
                int band = band(yy + 4 * n.noise(c.x / 90.0, c.z / 90.0) / 0.7, 7);
                return switch (band % 8) {
                    case 0, 3, 6 -> Material.STONE;
                    case 1, 5 -> Material.ANDESITE;
                    case 2 -> Material.TUFF;
                    case 4 -> y > 120 && c.patch > 0.2 ? Material.PACKED_ICE : Material.STONE;
                    default -> c.patch2 > 0.2 ? Material.DIORITE : Material.ANDESITE;
                };
            }
            case MIRE -> {
                if (b == BiomeKey.ASH_GORGE) return gorgeRock(y, c);
                int band = band(yy, 4);
                return switch (band % 4) {
                    case 0 -> Material.PACKED_MUD;
                    case 1 -> Material.TUFF;
                    case 2 -> Material.STONE;
                    default -> Material.BASALT;
                };
            }
            case DEEP -> {
                return deepBand(y, c);
            }
            case ISLE -> {
                int band = band(yy, 5);
                return switch (band % 5) {
                    case 0, 3 -> Material.STONE;
                    case 1 -> Material.TUFF;
                    case 2 -> Material.ANDESITE;
                    default -> Material.CALCITE;
                };
            }
        }
        return Material.STONE;
    }

    private static int band(double yy, int thick) {
        return Math.floorMod((int) Math.floor(yy / thick), 1 << 20);
    }

    private Material mesaBand(int y, Ctx c) {
        double yy = y + 1.5 * n.noise(c.x / 60.0, c.z / 60.0) / 0.7;
        int k = Math.floorMod((int) Math.floor(yy / 2), 13);
        return switch (k) {
            case 0, 7 -> Material.ORANGE_TERRACOTTA;
            case 1 -> Material.TERRACOTTA;
            case 2, 9 -> Material.SMOOTH_SANDSTONE;
            case 3 -> Material.YELLOW_TERRACOTTA;
            case 4 -> Material.RED_SANDSTONE;
            case 5, 11 -> Material.WHITE_TERRACOTTA;
            case 6 -> Material.SANDSTONE;
            case 8 -> Material.BROWN_TERRACOTTA;
            case 10 -> Material.ORANGE_TERRACOTTA;
            default -> Material.CUT_RED_SANDSTONE;
        };
    }

    /** Steep lee faces: thin red-sand strata that follow the height (wind-cut layers), not speckles. */
    private Material lee(Ctx c, int y) {
        double yy = y + 1.5 * n.noise(c.x / 30.0, c.z / 30.0) / 0.7;
        return Math.floorMod((int) Math.floor(yy), 5) == 0 ? Material.RED_SAND : Material.SAND;
    }

    private Material gorgeRock(int y, Ctx c) {
        double yy = y + 2 * n.noise(c.x / 25.0, c.z / 25.0) / 0.7;
        int k = Math.floorMod((int) Math.floor(yy / 3), 7);
        return switch (k) {
            case 0, 4 -> Material.BASALT;
            case 1 -> Material.SMOOTH_BASALT;
            case 2 -> Material.TUFF;
            case 3 -> c.patch > 0.3 ? Material.BLACKSTONE : Material.BASALT;
            case 5 -> Material.POLISHED_BASALT;
            default -> Material.DEEPSLATE;
        };
    }

    private Material deepBand(int y, Ctx c) {
        // strata tilt and warp across the wall so bands do not run as level rings
        double yy = y + 3 * n.noise(c.x / 30.0, c.z / 30.0) / 0.7 + 6 * n.noise(c.x / 200.0 + 51, c.z / 200.0 - 17) / 0.7;
        int k = Math.floorMod((int) Math.floor(yy / 4), 9);
        if (y > 60) {
            return switch (k) {
                case 0, 5 -> Material.TUFF;
                case 1, 3, 7 -> Material.STONE;
                case 2 -> Material.ANDESITE;
                case 4 -> Material.DEEPSLATE;
                case 6 -> Material.CALCITE;
                default -> Material.COBBLED_DEEPSLATE;
            };
        }
        return switch (k) {
            case 0, 4 -> Material.DEEPSLATE;
            case 1, 6 -> Material.TUFF;
            case 2 -> Material.COBBLED_DEEPSLATE;
            case 3 -> c.patch > 0.4 ? Material.DRIPSTONE_BLOCK : Material.DEEPSLATE;
            case 5 -> Material.POLISHED_DEEPSLATE;
            case 7 -> Material.SMOOTH_BASALT;
            default -> Material.DEEPSLATE;
        };
    }

    // ------------------------------------------------------------------ mirror flats

    /**
     * Salt-glass tile material: one pale family graded from the centre (mostly glass, a few sky puddles) to the rim
     * (salt crust, then sandstone) — not a patchwork of unrelated blocks.
     */
    private Material glassTile(Ctx c) {
        if (c.seam) return Material.SMOOTH_SANDSTONE_SLAB;
        double u = hash01(c.tile, 0, 41), v = hash01(c.tile, 0, 42);
        double glass = 0.78 - 0.62 * c.tileR;
        if (u < glass) return v < 0.45 ? Material.WHITE_STAINED_GLASS : v < 0.8 ? Material.GLASS : Material.LIGHT_BLUE_STAINED_GLASS;
        if (u < glass + 0.035 && c.tileR < 0.6) return Material.WATER;
        return v < 1.1 - c.tileR ? Material.CALCITE : Material.SMOOTH_SANDSTONE;
    }

    /** What lies below a glass tile (a white bed so the glass reads as salt glass, not a hole). */
    public Material glassBed(Ctx c) {
        double u = hash01(c.tile, 0, 41);
        double glass = 0.78 - 0.62 * c.tileR;
        if (u < glass) return Material.CALCITE;
        return Material.SAND;
    }
}
