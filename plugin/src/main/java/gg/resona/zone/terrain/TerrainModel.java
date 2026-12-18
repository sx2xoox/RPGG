package gg.resona.zone.terrain;

import gg.resona.zone.terrain.Geo.Hit;
import gg.resona.zone.terrain.Geo.Polyline;
import gg.resona.zone.terrain.WorldLayout.Lake;
import gg.resona.zone.terrain.WorldLayout.Region;
import gg.resona.zone.terrain.WorldLayout.River;
import gg.resona.zone.terrain.WorldLayout.Road;
import gg.resona.zone.terrain.WorldLayout.Seed;
import gg.resona.zone.terrain.WorldLayout.Site;
import gg.resona.zone.terrain.WorldLayout.SkyIsland;
import gg.resona.zone.terrain.WorldLayout.Spine;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static gg.resona.zone.terrain.Geo.clamp;
import static gg.resona.zone.terrain.Geo.lerp;
import static gg.resona.zone.terrain.Geo.smoothstep;

/**
 * The continent as a pure function of {@link WorldLayout} (docs/WORLD.md §6): region power diagram with domain warp,
 * blended region height shaping, the crater, the Ash Gorge, coast, lakes, rivers, site plateaus and road grading.
 * <p>
 * Thread-safe and immutable after construction: every query writes into a caller-owned {@link Column}. Structure
 * planners use the same function (no chunk access needed), so plans match the generated ground exactly.
 */
public final class TerrainModel {

    /** Bump when generated terrain changes for the same layout (existing worlds then need migrate or a new world). */
    public static final int VERSION = 4;

    public static final int NONE = Integer.MIN_VALUE;
    public static final int HUB_Y = 66;
    public static final double HUB_RADIUS = 62.5;

    public final WorldLayout layout;
    public final int sea;
    final Noise nWarp, nWarp2, nTerrain, nDetail, nRock, nVar, nCoastX, nCoastZ;

    public final int rHub, rFields, rRust, rMire, rDunes, rTundra, rDeep, rBelfry;
    private final int nRegions;
    private final Region[] regions;
    private final double[] tau;
    private final boolean[] blends;
    private final Polyline[][] spineLines;
    private final double[] coastPts;

    private final RiverData[] rivers;
    private final RoadData[] roads;
    private final SiteData[] sites;
    private final SkyData[] sky;
    private final double skyMinX, skyMaxX, skyMinZ, skyMaxZ;

    // ------------------------------------------------------------------ column

    /** Everything the generator, biome rules and planners need about one (x, z) column. Reusable scratch. */
    public static final class Column {
        public double x, z;
        public int region, region2;
        /** Distance from the region border (second-nearest minus nearest power distance), 0 on the border. */
        public double border;
        public double coast;
        public double craterR, craterAng;
        /** Height before rivers, sites and roads. */
        public double natural;
        /** Final ground height (top solid block = floor(h)). */
        public double h;
        /** Water level: water fills {@code floor(h)+1 .. water-1}; {@link #NONE} if dry. */
        public int water = NONE;
        public boolean frozenLake;
        public boolean sea;
        public int lake = -1, river = -1;
        public double riverD = Double.MAX_VALUE, riverHalf;
        public int road = -1;
        public double roadD = Double.MAX_VALUE, roadHalf;
        /** 3 highway, 2 road, 1 trail, 0 none. */
        public int roadClass;
        public boolean roadSpan;
        public int site = -1;
        public double siteD = Double.MAX_VALUE;
        /** 0..1: exposed rock outcrop strength (tors, knolls, crags, cliffs). */
        public double rock;
        /** Sky island: top/bottom (exclusive bottom), NaN when none. */
        public double skyTop = Double.NaN, skyBottom = Double.NaN;
        public int skyIsland = -1;
        public int coastIsland = -1;
        /** Inside a spine claim corridor (the Ash Gorge). */
        public boolean gorge;
        public double hubD;
        final double[] pd = new double[16];
        final double[] bd = new double[16];
        final Hit hit = new Hit();

        public int top() {
            return (int) Math.floor(h);
        }

        void reset(double x, double z) {
            this.x = x;
            this.z = z;
            water = NONE;
            frozenLake = false;
            sea = false;
            lake = -1;
            river = -1;
            riverD = Double.MAX_VALUE;
            riverHalf = 0;
            road = -1;
            roadD = Double.MAX_VALUE;
            roadHalf = 0;
            roadClass = 0;
            roadSpan = false;
            site = -1;
            siteD = Double.MAX_VALUE;
            rock = 0;
            skyTop = Double.NaN;
            skyBottom = Double.NaN;
            skyIsland = -1;
            coastIsland = -1;
            gorge = false;
        }
    }

    private static final class RiverData {
        River def;
        Polyline line;
        double reachBank;
        int[] level; // quantised water level per 2 blocks of arc length
        boolean[] gorgeSeg;
        double total;
    }

    private static final class RoadData {
        Road def;
        Polyline line;
        double half;
        int cls;
        double[] profile; // per 4 blocks of arc length
        boolean[] span;   // bridge or tunnel sample: terrain left natural, structures take over
    }

    private static final class SiteData {
        Site def;
        String mode;
        double y;
        double outer;
        double base;
    }

    private static final class SkyData {
        String id;
        double x, z, r, top, depth;
        boolean debris;
    }

    // ------------------------------------------------------------------ construction

    public TerrainModel(WorldLayout layout) {
        this.layout = layout;
        this.sea = layout.seaLevel;
        long s = layout.seed;
        nWarp = new Noise(s);
        nWarp2 = new Noise(s + 1);
        nTerrain = new Noise(s + 7);
        nDetail = new Noise(s + 13);
        nRock = new Noise(s + 21);
        nVar = new Noise(s + 29);
        nCoastX = new Noise(s + 37);
        nCoastZ = new Noise(s + 41);
        nRegions = layout.regions.size();
        regions = layout.regions.toArray(new Region[0]);
        tau = new double[nRegions];
        blends = new boolean[nRegions];
        spineLines = new Polyline[nRegions][];
        for (Region r : regions) {
            tau[r.index()] = r.belt() / 3.0;
            blends[r.index()] = !r.seeds().isEmpty();
            spineLines[r.index()] = new Polyline[r.spines().size()];
            for (int i = 0; i < r.spines().size(); i++) {
                Spine sp = r.spines().get(i);
                double reach = Math.max(sp.claim(), sp.carve() != null ? sp.carve().halfWidth() * 1.3 + sp.carve().wall() + 4 : 0);
                spineLines[r.index()][i] = new Polyline(sp.points(), Math.max(reach, 1));
            }
        }
        rHub = idx("lumen_harbor");
        rFields = idx("whispering_fields");
        rRust = idx("rustwood");
        rMire = idx("ashen_mire");
        rDunes = idx("glass_dunes");
        rTundra = idx("hushed_tundra");
        rDeep = idx("hollow_deep");
        rBelfry = idx("fallen_belfry");
        coastPts = layout.coast.points();

        // sky islands + debris islets on long links
        List<SkyData> sk = new ArrayList<>();
        for (SkyIsland i : layout.skyIslands) {
            SkyData d = new SkyData();
            d.id = i.id();
            d.x = i.x();
            d.z = i.z();
            d.r = i.radius();
            d.top = i.topY();
            d.depth = i.depth();
            sk.add(d);
        }
        for (WorldLayout.Link l : layout.links) {
            SkyIsland a = layout.island(l.a()), b = layout.island(l.b());
            double dx = b.x() - a.x(), dz = b.z() - a.z(), dist = Math.hypot(dx, dz);
            double gap = dist - a.radius() - b.radius();
            if (gap <= 48 || "steps".equals(l.type())) continue;
            int n = (int) Math.ceil(gap / 48.0) - 1;
            for (int k = 1; k <= n; k++) {
                double t = (a.radius() + gap * k / (n + 1.0)) / dist;
                SkyData d = new SkyData();
                d.id = "debris_" + l.a() + "_" + k;
                double jitter = (Geo.hash01(k, (int) a.x(), 17) - 0.5) * 18;
                d.x = a.x() + dx * t - dz / dist * jitter;
                d.z = a.z() + dz * t + dx / dist * jitter;
                d.r = 4 + Geo.hash01(k, (int) b.z(), 5) * 4;
                d.top = lerp(a.topY(), b.topY(), t) - 2;
                d.depth = 6 + d.r;
                d.debris = true;
                sk.add(d);
            }
        }
        sky = sk.toArray(new SkyData[0]);
        double x0 = Double.MAX_VALUE, x1 = -Double.MAX_VALUE, z0 = Double.MAX_VALUE, z1 = -Double.MAX_VALUE;
        for (SkyData d : sky) {
            x0 = Math.min(x0, d.x - d.r * 1.3);
            x1 = Math.max(x1, d.x + d.r * 1.3);
            z0 = Math.min(z0, d.z - d.r * 1.3);
            z1 = Math.max(z1, d.z + d.r * 1.3);
        }
        skyMinX = x0;
        skyMaxX = x1;
        skyMinZ = z0;
        skyMaxZ = z1;

        rivers = new RiverData[layout.rivers.size()];
        for (int i = 0; i < rivers.length; i++) rivers[i] = buildRiver(layout.rivers.get(i));
        sites = new SiteData[layout.sites.size()];
        for (int i = 0; i < sites.length; i++) sites[i] = buildSite(layout.sites.get(i));
        roads = new RoadData[layout.roads.size()];
        for (int i = 0; i < roads.length; i++) roads[i] = buildRoad(layout.roads.get(i));
    }

    private int idx(String id) {
        Region r = layout.region(id);
        if (r == null) throw new IllegalArgumentException("layout has no region " + id);
        return r.index();
    }

    public int regionCount() {
        return nRegions;
    }

    public String regionId(int i) {
        return i >= 0 && i < nRegions ? regions[i].id() : "uncharted";
    }

    // ------------------------------------------------------------------ public queries

    /** Full column sample (all stages). */
    public void sample(double x, double z, Column c) {
        c.reset(x, z);
        stageNatural(x, z, c);
        stageRivers(x, z, c);
        stageSites(x, z, c);
        stageRoads(x, z, c);
        stageWater(c);
        stageSky(x, z, c);
    }

    /** Final ground height at (x, z). Allocates a column; prefer {@link #sample} in loops. */
    public double height(double x, double z) {
        Column c = new Column();
        sample(x, z, c);
        return c.h;
    }

    /** Whether (x, z) is inside the generated bounds (+ margin): outside is the fast uncharted sea path. */
    public boolean inBounds(double x, double z, double margin) {
        return x >= layout.minX - margin && x <= layout.maxX + margin && z >= layout.minZ - margin && z <= layout.maxZ + margin;
    }

    /** Sea floor used outside the bounds (flat, cheap). */
    public int openSeaFloor() {
        return sea - 37;
    }

    // ------------------------------------------------------------------ stage 1: natural terrain

    private void stageNatural(double x, double z, Column c) {
        // --- regions (power diagram with domain warp)
        double wx = x + 70 * nWarp.fbm(x + 900, z - 400, 420, 3) + 30 * nWarp.fbm(x - 1500, z + 220, 150, 2) + 18 * nWarp.noise(x / 90, z / 90) / 0.7;
        double wz = z + 70 * nWarp2.fbm(x - 300, z + 700, 420, 3) + 30 * nWarp2.fbm(x + 640, z - 980, 150, 2) + 18 * nWarp2.noise(x / 90, z / 90) / 0.7;
        int best = -1, second = -1;
        double d1 = Double.MAX_VALUE, d2 = Double.MAX_VALUE, bmin = Double.MAX_VALUE;
        for (int i = 0; i < nRegions; i++) {
            Region r = regions[i];
            double d = 1e9, b;
            if (!r.seeds().isEmpty()) {
                for (Seed sd : r.seeds()) d = Math.min(d, Math.hypot(wx - sd.x(), wz - sd.z()) - sd.w());
                b = d;
                Polyline[] sl = spineLines[i];
                for (int k = 0; k < sl.length; k++) {
                    Spine sp = r.spines().get(k);
                    double pd = polyDist(sp.points(), wx, wz);
                    d = Math.min(d, pd - sp.weight());
                }
                if (r.maxRadius() > 0) {
                    double dn = Double.MAX_VALUE;
                    for (Seed sd : r.seeds()) dn = Math.min(dn, Math.hypot(x - sd.x(), z - sd.z()));
                    if (dn > r.maxRadius()) {
                        d = 1e9;
                        b = 1e9;
                    } else {
                        // fade the blend weight to zero at the clip radius (no visible step in the ground)
                        b += 12 * tau[i] * (1 - smoothstep(r.maxRadius(), r.maxRadius() * 0.5, dn));
                    }
                }
            } else {
                b = 1e9;
            }
            c.pd[i] = d;
            c.bd[i] = b;
            if (b < bmin) bmin = b;
            if (d < d1) {
                d2 = d1;
                second = best;
                d1 = d;
                best = i;
            } else if (d < d2) {
                d2 = d;
                second = i;
            }
        }
        c.region = best;
        c.region2 = second;
        c.border = d2 - d1;
        for (int i = 0; i < nRegions; i++) {
            for (int k = 0; k < spineLines[i].length; k++) {
                Spine sp = regions[i].spines().get(k);
                if (sp.claim() <= 0) continue;
                spineLines[i][k].nearest(x, z, c.hit);
                if (c.hit.dist < sp.claim()) {
                    c.gorge = true;
                    if (c.region != i) {
                        c.region2 = c.region;
                        c.region = i;
                    }
                    c.border = Math.min(c.border, sp.claim() - c.hit.dist);
                }
            }
        }

        // --- blended region heights
        double hsum = 0, wsum = 0, rock = 0;
        for (int i = 0; i < nRegions; i++) {
            if (!blends[i]) continue;
            double w = Math.exp(-(c.bd[i] - bmin) / tau[i]);
            if (w < 1e-4) continue;
            hsum += w * regionHeight(i, x, z);
            rock += w * regionRock(i, x, z);
            wsum += w;
        }
        double H = wsum > 0 ? hsum / wsum : sea - 20;
        rock = wsum > 0 ? rock / wsum : 0;

        // --- crater
        WorldLayout.Crater cr = layout.crater;
        double cdx = x - cr.cx() + cr.warpAmp() * nWarp.fbm(x, z, cr.warpScale(), 2);
        double cdz = z - cr.cz() + cr.warpAmp() * nWarp2.fbm(x, z, cr.warpScale(), 2);
        double rr = Math.hypot(cdx, cdz);
        double ang = (Math.toDegrees(Math.atan2(z - cr.cz(), x - cr.cx())) + 360) % 360;
        c.craterR = rr;
        c.craterAng = ang;
        if (rr <= cr.claimR()) {
            if (c.region != rDeep) c.region2 = c.region;
            c.region = rDeep;
            c.border = cr.claimR() - rr;
        }
        if (rr < cr.outerR()) {
            double da = Math.abs(((ang - cr.lowAngle()) % 360 + 540) % 360 - 180);
            double notch = smoothstep(cr.lowWidth(), 0, da);
            double crest = lerp(cr.crestY() + 12 * nTerrain.fbm(x, z, 120, 3), cr.lowCrestY(), notch);
            if (rr < cr.crestR()) {
                H = craterInner(x, z, rr, ang, crest, notch);
                if (rr > cr.floorR() && rr < cr.wallR()) rock = Math.max(rock, 0.85);
            } else {
                double ot = smoothstep(cr.crestR(), cr.outerR(), rr);
                // spurs and gullies on the outer flank (a clean radial ramp drew evenly spaced concentric steps)
                double flank = 4 * Geo.clamp(1 - Math.abs(2 * ot - 1), 0, 1) * (1.2 * nTerrain.fbm(x - 222, z + 515, 55, 3)
                        + 0.6 * nTerrain.ridged(x + 90, z, 120, 2));
                double outer = lerp(crest, H, ot) + flank;
                H = Math.max(H, outer) * 0.5 + outer * 0.5;
                rock = Math.max(rock, 0.35 * (1 - smoothstep(cr.crestR(), cr.crestR() + 60, rr)));
            }
        }

        // --- spine canyons (Ash Gorge)
        for (int i = 0; i < nRegions; i++) {
            for (int k = 0; k < spineLines[i].length; k++) {
                Spine sp = regions[i].spines().get(k);
                if (sp.carve() == null) continue;
                Polyline pl = spineLines[i][k];
                pl.nearest(x, z, c.hit);
                if (c.hit.segment < 0) continue;
                double pd = c.hit.dist;
                double hw = sp.carve().halfWidth() * (1 + 0.25 * nDetail.fbm(x, z, 80, 2));
                if (pd >= hw + sp.carve().wall()) continue;
                double fl = lerp(sp.carve().floor0(), sp.carve().floor1(), c.hit.pos / pl.length) + 1.5 * nDetail.fbm(x, z, 30, 2);
                double t = smoothstep(hw, hw + sp.carve().wall(), pd);
                double wall = fl + (Math.max(H, fl) - fl) * t * t;
                if (wall < H) {
                    if (t > 0.05 && t < 0.98) rock = Math.max(rock, 0.9);
                    H = wall;
                }
            }
        }

        // --- coast
        double hubD = Math.hypot(x, z - 10);
        c.hubD = hubD;
        double warpK = 0.3 + 0.7 * smoothstep(90, 420, hubD);
        WorldLayout.Coast co = layout.coast;
        double cwx = x + warpK * (co.warpAmp() * nCoastX.fbm(x, z, co.warpScale(), 3) + co.detailAmp() * nCoastX.noise(x / co.detailScale(), z / co.detailScale()) / 0.7);
        double cwz = z + warpK * (co.warpAmp() * nCoastZ.fbm(x, z, co.warpScale(), 3) + co.detailAmp() * nCoastZ.noise(x / co.detailScale(), z / co.detailScale()) / 0.7);
        double sdf = Geo.polygonSdf(cwx, cwz, coastPts);
        c.coast = sdf;
        double blendW = 70;
        if (c.region == rTundra) blendW = 16;
        else if (c.region == rDunes) blendW = 110;
        else if (c.region == rMire) blendW = 45;
        double beach = sea + 1.5 + (c.region == rMire ? -1.2 : 0);
        double seabed = sea - 3 - Math.min(34, -sdf * 0.11) + 2 * nDetail.fbm(x, z, 60, 2);
        // gentle shore: the beach runs down to the waterline and the first few blocks offshore are a wading shelf
        // (without this the sand ends in a 4-block wall). The tundra keeps its abrupt ice-cliff coast.
        boolean cliffCoast = c.region == rTundra;
        if (sdf > 0) {
            double t = smoothstep(2, blendW, sdf);
            double b = cliffCoast ? beach : lerp(sea - 0.7, beach, smoothstep(0, 9, sdf));
            H = lerp(b, H, t);
        } else {
            double bed = cliffCoast ? seabed : lerp(sea - 1.6, seabed, smoothstep(0, 16, -sdf));
            H = Math.min(bed, sea - 1.01);
        }
        // islands (sea stacks, rocky islets, the Belfry Isle)
        for (int i = 0; i < co.islands().size(); i++) {
            WorldLayout.Island is = co.islands().get(i);
            double ex = (x - is.x()) / is.rx(), ez = (z - is.z()) / is.rz();
            double e0 = Math.sqrt(ex * ex + ez * ez);
            if (e0 > 1.6) continue;
            double k = 1 + 0.18 * nDetail.fbm(x, z, Math.max(is.rx(), is.rz()) * 0.8, 2);
            double e = e0 / k;
            double ih;
            switch (is.style()) {
                case "sea_stack" -> {
                    // a weathered stack, not a cylinder: ragged outline (small-scale noise on the radius), the upper
                    // rim breaking down in uneven steps, and a tidal shelf of half-drowned rock around the foot
                    double es = e0 / (k + 0.22 * nRock.noise(x / 5.0, z / 5.0) / 0.7);
                    if (es < 1) {
                        double step = smoothstep(0.62, 1.0, es) * (4 + 4 * (0.5 + 0.5 * nRock.fbm(x + 300, z, 9, 2)));
                        ih = is.baseY() + 1.5 * (1 - es * es) + 1.2 * nRock.fbm(x, z, 6, 2) - Math.floor(step / 2) * 2;
                        rock = 1;
                    } else if (es < 1.4) {
                        double shelf = nRock.fbm(x - 500, z, 4, 2);
                        ih = shelf > -0.1 ? sea - 0.4 + 1.6 * shelf * smoothstep(1.4, 1.0, es) : Double.NEGATIVE_INFINITY;
                        rock = 1;
                    } else ih = Double.NEGATIVE_INFINITY;
                }
                default -> {
                    double hill = is.baseY() + 18 * nTerrain.fbm(x + 4000, z, 120, 4) * smoothstep(1.0, 0.3, e)
                            + 10 * nTerrain.ridged(x, z, 90, 3) * smoothstep(1.0, 0.4, e);
                    ih = lerp(sea - 4, hill, smoothstep(1.05, 0.82, e));
                    rock = Math.max(rock, smoothstep(0.7, 1.0, e) * 0.9);
                }
            }
            if (ih > H) {
                H = ih;
                c.coastIsland = i;
                c.coast = Math.max(c.coast, (1 - e) * Math.min(is.rx(), is.rz()));
            }
        }

        // --- lakes
        for (int i = 0; i < layout.lakes.size(); i++) {
            Lake lk = layout.lakes.get(i);
            double ex = (x - lk.x()) / lk.rx(), ez = (z - lk.z()) / lk.rz();
            double e0 = ex * ex + ez * ez;
            if (e0 > 3.4) continue;
            // a natural shoreline, not an ellipse: bays and points at the lake's own scale (warp ~ a quarter of
            // its radius) plus small coves
            double rm = Math.max(lk.rx(), lk.rz());
            double lwx = 0.26 * nWarp.fbm(x + i * 311, z, rm * 0.85, 2) + 0.07 * nDetail.fbm(x, z + i * 97, 22, 2);
            double lwz = 0.26 * nWarp2.fbm(x, z - i * 211, rm * 0.85, 2) + 0.07 * nDetail.fbm(x - i * 53, z, 22, 2);
            double wex = ex + lwx, wez = ez + lwz;
            double e = Math.sqrt(wex * wex + wez * wez) * (1 + 0.08 * nDetail.fbm(x, z, 50, 2));
            if (e >= 1.35) continue;
            double bed = lk.waterY() - 2 - 5 * (1 - clamp(e, 0, 1));
            if (rm >= 90 && !lk.frozen() && e < 0.9) {
                // a wide open lake is one flat plane from any height: reed islets and mud bars break it up
                double isl = nTerrain.fbm(x + i * 431, z - 77, 26, 3) + 0.3 * nDetail.fbm(x, z, 9, 2);
                double k = smoothstep(0.32, 0.5, isl) * smoothstep(0.9, 0.6, e);
                bed = lerp(bed, lk.waterY() + 0.6 + 1.5 * smoothstep(0.5, 0.75, isl), k);
            }
            double shore = lerp(bed, Math.max(H, lk.waterY() + 1), smoothstep(0.85, 1.35, e));
            if (shore < H) H = shore;
            if (e < 1.0) c.lake = i;
        }
        c.natural = H;
        c.h = H;
        c.rock = rock;
    }

    /** Crater interior: abyss floor, terraced wall (ledges, steep fluted risers), inner rim to the crest. */
    private double craterInner(double x, double z, double rr, double ang, double crest, double notch) {
        WorldLayout.Crater cr = layout.crater;
        double floor = cr.floorY() + 6 * nTerrain.fbm(x, z, 90, 3) + 1.2 * nDetail.fbm(x, z, 16, 2);
        double fr = cr.floorR(), wr = cr.wallR(), kr = cr.crestR();
        if (rr < fr) {
            // the floor dishes slightly up toward the wall (talus)
            return floor + 4 * smoothstep(fr - 40, fr, rr);
        }
        double top = crest - 10;
        if (rr >= wr) return lerp(top, crest, smoothstep(wr, kr, rr));
        // levels from the floor up: floor, ledges below the top, top
        int[] led = cr.ledges();
        double[] lv = new double[led.length + 2];
        int n = 0;
        lv[n++] = floor + 4;
        for (int l : led) if (l > lv[n - 1] + 12 && l < top - 12) lv[n++] = l;
        lv[n++] = top;
        int ledges = n - 2;
        double span = wr - fr;
        // ledge widths vary around the crater; vertical flutes on the risers
        double a = Math.toRadians(ang);
        double ledgeW = 10 + 4 * nVar.noise(Math.cos(a) * 3, Math.sin(a) * 3) / 0.7;
        double flute = 2.2 * nRock.noise(Math.cos(a) * 55 + 11, Math.sin(a) * 55 - 7) / 0.7
                + 1.0 * nRock.noise(Math.cos(a) * 140, Math.sin(a) * 140) / 0.7;
        double rise = span - ledges * ledgeW;
        double totalDh = lv[n - 1] - lv[0];
        // flutes alone depend only on the angle (straight vertical grooves on a perfect cylinder): add buttresses,
        // bays and rockfall scallops in world space so the wall line wanders
        double u = rr - fr + flute + 7 * nTerrain.fbm(x + 313, z - 171, 70, 3) + 2.5 * nDetail.fbm(x, z + 59, 14, 2);
        if (u < 0) return lv[0];
        double pos = 0;
        for (int i = 0; i < n - 1; i++) {
            double dh = lv[i + 1] - lv[i];
            double w = rise * dh / totalDh;
            if (u < pos + w) {
                double t = (u - pos) / w;
                // cliff profile: a short talus foot, a steep face, a rounded lip
                double s = t < 0.15 ? 0.25 * smoothstep(0, 0.15, t) * 0.4 : 0.1 + 0.9 * smoothstep(0.15, 1.0, t);
                return lv[i] + dh * s;
            }
            pos += w;
            if (i < n - 2) {
                if (u < pos + ledgeW) {
                    double t = (u - pos) / ledgeW;
                    return lv[i + 1] + 0.6 * t + 0.4 * nDetail.fbm(x, z, 12, 1); // ledge: almost flat, lip outward
                }
                pos += ledgeW;
            }
        }
        return lv[n - 1];
    }

    private double polyDist(double[] pts, double px, double pz) {
        double best = Double.MAX_VALUE;
        for (int i = 0; i + 3 < pts.length; i += 2) {
            double ax = pts[i], az = pts[i + 1], bx = pts[i + 2], bz = pts[i + 3];
            double dx = bx - ax, dz = bz - az, l2 = dx * dx + dz * dz;
            double t = l2 == 0 ? 0 : clamp(((px - ax) * dx + (pz - az) * dz) / l2, 0, 1);
            double qx = ax + t * dx - px, qz = az + t * dz - pz;
            best = Math.min(best, qx * qx + qz * qz);
        }
        return Math.sqrt(best);
    }

    /** Region height shaping (docs/WORLD.md §3, terrain rows). */
    double regionHeight(int r, double x, double z) {
        if (r == rHub) return HUB_Y + 1.5 * nDetail.fbm(x, z, 40, 2);
        if (r == rFields) {
            double swell = 9 * nTerrain.fbm(x, z, 300, 4)
                    + 4 * Math.sin((x * 0.62 + z * 0.78) / 70 + 2.2 * nTerrain.fbm(x, z, 260, 2));
            // the climb toward the Bell Ridge: warped so the contour lines wander instead of running in parallel E-W stripes
            double north = smoothstep(-300, -760, z + 70 * nWarp.fbm(x - 640, z + 210, 240, 2)) * 26;
            // tors: rock knuckles that stand out of the grass (a 5-block dome only read as a grey stain from the air)
            // (blob noise, not ridged: ridged lines drew winding grey ribbons that read as paths)
            double rg = torNoise(x, z);
            double tor = 10 * Math.pow(smoothstep(0.36, 0.74, rg), 1.6)
                    + smoothstep(0.5, 0.62, rg) * Math.max(0, 3.0 * nRock.fbm(x, z, 6, 2));
            return 71 + swell + north + tor + 1.2 * nDetail.fbm(x, z, 24, 2);
        }
        if (r == rRust) {
            double hills = 15 * nTerrain.fbm(x + 500, z, 220, 5) + 20 * nTerrain.ridged(x, z - 300, 380, 4);
            return 74 + hills + 1.5 * nDetail.fbm(x, z, 18, 2);
        }
        if (r == rDunes) {
            // two dune systems: the main WSW wind (crests NNW-SSE) and a weaker cross set; crest spacing and height vary
            double th = Math.toRadians(28 + 14 * nVar.fbm(x, z, 900, 2));
            double lam = 64 * (1 + 0.25 * nVar.fbm(x + 300, z - 700, 600, 2));
            double u = (x * Math.cos(th) + z * Math.sin(th)) / lam + 1.6 * nTerrain.fbm(x, z, 380, 3) + 0.35 * nTerrain.fbm(x, z, 90, 2);
            double ph = u - Math.floor(u);
            double profile = ph < 0.72 ? ph / 0.72 : (1 - ph) / 0.28;
            // the sand sea reads as dunes almost everywhere (the old mask left wide flats that looked like a beach);
            // amplitude still swells and fades so crest lines do not repeat
            double amp = 15 * (0.75 + 0.5 * (nVar.fbm(x - 900, z + 400, 260, 3) + 1) / 2);
            double dunes = amp * Math.pow(profile, 1.6) * (0.25 + 0.75 * smoothstep(-0.45, 0.2, nTerrain.fbm(x - 2000, z, 500, 2)));
            double th2 = Math.toRadians(-52);
            double u2 = (x * Math.cos(th2) + z * Math.sin(th2)) / 37 + 1.2 * nTerrain.fbm(x + 77, z, 200, 2);
            double ph2 = u2 - Math.floor(u2);
            dunes += 3.5 * Math.pow(ph2 < 0.7 ? ph2 / 0.7 : (1 - ph2) / 0.3, 1.5) * smoothstep(0.0, 0.5, nVar.fbm(x + 1500, z, 320, 2));
            // small ripples on the windward slopes
            dunes += 0.9 * Math.sin((x * Math.cos(th) + z * Math.sin(th)) / 5.5 + 3 * nDetail.fbm(x, z, 40, 2)) * (ph < 0.72 ? 1 : 0.2);
            double mesa = smoothstep(0.25, 0.45, nTerrain.fbm(x + 3000, z - 1000, 420, 3)) * smoothstep(-700, -1100, z);
            double terr = Math.floor((26 + 30 * nTerrain.fbm(x, z, 160, 3)) / 9) * 9;
            double h = 72 + dunes + 5 * nTerrain.fbm(x, z, 260, 3);
            return Math.max(h, lerp(h, 78 + terr, mesa));
        }
        if (r == rTundra) {
            double m = nTerrain.ridged(x - 1000, z + 800, 520, 5);
            double peaks = 130 * smoothstep(0.35, 0.95, m) * smoothstep(-1700, -2150, z);
            return 96 + 14 * nTerrain.fbm(x, z, 260, 4) + peaks + 1.2 * nDetail.fbm(x, z, 20, 2);
        }
        if (r == rMire) {
            return sea - 0.1 + 3.8 * nTerrain.fbm(x, z, 110, 4) + 1.4 * nDetail.fbm(x, z, 20, 2);
        }
        return 70;
    }

    private double torNoise(double x, double z) {
        return nRock.fbm(x + 777, z - 333, 85, 3) + 0.25 * nRock.fbm(x - 41, z + 18, 22, 2);
    }

    /** Rock exposure by region shape (tors in the fields, crags in the tundra peaks, mesa faces). */
    double regionRock(int r, double x, double z) {
        if (r == rFields) return smoothstep(0.5, 0.62, torNoise(x, z));
        if (r == rTundra) {
            double m = nTerrain.ridged(x - 1000, z + 800, 520, 5);
            return smoothstep(0.55, 0.9, m) * smoothstep(-1700, -2150, z);
        }
        if (r == rRust) return 0.4 * smoothstep(0.55, 0.85, nTerrain.ridged(x, z - 300, 380, 4));
        return 0;
    }

    // ------------------------------------------------------------------ stage 2: rivers

    /**
     * Natural meanders on a smoothed river line: a lateral offset of two noise octaves along the arc (bends of
     * ~150 and ~55 blocks), scaled with the river width, faded to zero at source and mouth and where the river enters a
     * lake, and reduced in gorge segments (a canyon winds less than a meadow river). The control points stay the
     * authored course; only the line between them wanders (WORLD.md §1.7).
     */
    private double[] meander(River def, double[] pts, double maxW) {
        int n = pts.length / 2;
        if (n < 3) return pts;
        double[] acc = new double[n];
        for (int i = 1; i < n; i++) acc[i] = acc[i - 1] + Math.hypot(pts[i * 2] - pts[i * 2 - 2], pts[i * 2 + 1] - pts[i * 2 - 1]);
        double total = acc[n - 1];
        double[] orig = def.points();
        java.util.Set<Integer> gorge = new java.util.HashSet<>();
        for (int g : def.gorge()) gorge.add(g);
        double amp = clamp(maxW * 2.4, 14, 32);
        double seedOff = (def.id().hashCode() & 0xffff) * 0.37;
        double[] off = new double[n];
        for (int i = 0; i < n; i++) {
            double s = acc[i];
            double taper = smoothstep(0, 90, s) * smoothstep(0, 90, total - s);
            double x = pts[i * 2], z = pts[i * 2 + 1];
            for (Lake lk : layout.lakes) {
                double ex = (x - lk.x()) / (lk.rx() + 40), ez = (z - lk.z()) / (lk.rz() + 40);
                taper *= smoothstep(0.9, 1.6, Math.sqrt(ex * ex + ez * ez));
            }
            // gorge segment: nearest authored segment index
            int seg = 0;
            double bd = Double.MAX_VALUE;
            for (int k = 0; k + 3 < orig.length; k += 2) {
                double ax = orig[k], az = orig[k + 1], dx = orig[k + 2] - ax, dz = orig[k + 3] - az, l2 = dx * dx + dz * dz;
                double t = l2 == 0 ? 0 : clamp(((x - ax) * dx + (z - az) * dz) / l2, 0, 1);
                double qx = ax + t * dx - x, qz = az + t * dz - z, dd = qx * qx + qz * qz;
                if (dd < bd) {
                    bd = dd;
                    seg = k / 2;
                }
            }
            double g = gorge.contains(seg) ? 0.75 : 1;
            off[i] = amp * g * taper * (0.8 * nVar.noise(s / 150.0, seedOff) / 0.7 + 0.3 * nVar.noise(s / 55.0, seedOff + 50) / 0.7);
        }
        double[] out = new double[n * 2];
        for (int i = 0; i < n; i++) {
            int a = Math.max(0, i - 1), b = Math.min(n - 1, i + 1);
            double tx = pts[b * 2] - pts[a * 2], tz = pts[b * 2 + 1] - pts[a * 2 + 1], tl = Math.max(1e-6, Math.hypot(tx, tz));
            out[i * 2] = pts[i * 2] - tz / tl * off[i];
            out[i * 2 + 1] = pts[i * 2 + 1] + tx / tl * off[i];
        }
        return out;
    }

    private RiverData buildRiver(River def) {
        RiverData d = new RiverData();
        d.def = def;
        double maxW = Math.max(def.width0(), def.width1());
        double[] pts = meander(def, Geo.catmull(def.points(), 6), maxW);
        d.reachBank = maxW * 0.6 + (14 + maxW) * 1.9 + 4; // >= hw (x1.15 noise) + bank (bankVar <= 1.85)
        d.line = new Polyline(pts, d.reachBank);
        d.total = d.line.length;
        // gorge segments (indices of the original polyline) → arc ranges
        double[] origAcc = new double[def.points().length / 2];
        for (int i = 1; i < origAcc.length; i++) {
            origAcc[i] = origAcc[i - 1] + Math.hypot(def.points()[i * 2] - def.points()[i * 2 - 2],
                    def.points()[i * 2 + 1] - def.points()[i * 2 - 1]);
        }
        double scale = d.total / Math.max(1, origAcc[origAcc.length - 1]);
        int n = (int) Math.ceil(d.total / 2) + 1;
        d.gorgeSeg = new boolean[n];
        for (int g : def.gorge()) {
            if (g < 0 || g >= origAcc.length - 1) continue;
            int a = (int) (origAcc[g] * scale / 2), b = (int) Math.ceil(origAcc[g + 1] * scale / 2);
            for (int k = Math.max(0, a); k <= Math.min(n - 1, b); k++) d.gorgeSeg[k] = true;
        }
        double[] p = new double[n];
        int[] lakeAt = new int[n];
        Arrays.fill(lakeAt, -1);
        Column c = new Column();
        for (int k = 0; k < n; k++) {
            double[] q = d.line.at(k * 2.0);
            c.reset(q[0], q[1]);
            stageNatural(q[0], q[1], c);
            double ground = c.natural;
            // sample across the channel too: the river runs at the lowest nearby ground
            double[] q2 = d.line.at(Math.min(d.total, k * 2.0 + 2));
            double tx = q2[0] - q[0], tz = q2[1] - q[1], tl = Math.max(1e-6, Math.hypot(tx, tz));
            for (int side = -1; side <= 1; side += 2) {
                double sx = q[0] - tz / tl * 6 * side, sz = q[1] + tx / tl * 6 * side;
                c.reset(sx, sz);
                stageNatural(sx, sz, c);
                ground = Math.min(ground, c.natural + 1);
            }
            p[k] = ground - (d.gorgeSeg[k] ? 4 : 2.5);
            for (int i = 0; i < layout.lakes.size(); i++) {
                Lake lk = layout.lakes.get(i);
                double ex = (q[0] - lk.x()) / lk.rx(), ez = (q[1] - lk.z()) / lk.rz();
                if (ex * ex + ez * ez < 0.8) lakeAt[k] = i;
            }
            if (c.coast < 0 || p[k] < sea) p[k] = Math.max(sea, Math.min(p[k], sea));
        }
        p[n - 1] = Math.min(p[n - 1], sea);
        for (int pass = 0; pass < 3; pass++) {
            for (int k = 1; k < n; k++) p[k] = Math.min(p[k], p[k - 1]);
            for (int k = 0; k < n; k++) if (lakeAt[k] >= 0) p[k] = layout.lakes.get(lakeAt[k]).waterY();
            for (int k = n - 2; k >= 0; k--) p[k] = Math.max(p[k], p[k + 1]);
            for (int k = 1; k < n; k++) p[k] = Math.min(p[k], p[k - 1]);
            if (pass < 2) {
                double[] sm = new double[n];
                int win = 12;
                for (int k = 0; k < n; k++) {
                    double s = 0;
                    int cnt = 0;
                    for (int j = Math.max(0, k - win); j <= Math.min(n - 1, k + win); j++) {
                        s += p[j];
                        cnt++;
                    }
                    sm[k] = s / cnt;
                }
                p = sm;
            }
        }
        // step pools: hold the surface and drop 2-3 blocks at once, so a steep reach reads as a few rock weirs with
        // pools between them (a 1-block drop every few blocks left a checkerboard of dry sills across the channel)
        d.level = new int[n];
        int cur = Integer.MAX_VALUE;
        for (int k = 0; k < n; k++) {
            int ideal = Math.max(sea, (int) Math.floor(p[k] + 0.5));
            boolean free = lakeAt[k] >= 0 || k == n - 1 || ideal <= sea || ideal >= cur;
            if (free || cur - ideal >= (d.gorgeSeg[k] ? 2 : 3)) cur = ideal;
            d.level[k] = cur;
        }
        return d;
    }

    private void stageRivers(double x, double z, Column c) {
        double H = c.h;
        for (int i = 0; i < rivers.length; i++) {
            RiverData d = rivers[i];
            d.line.nearest(x, z, c.hit);
            if (c.hit.segment < 0) continue;
            double t = c.hit.pos / d.total;
            double hw = lerp(d.def.width0(), d.def.width1(), t) / 2 * (1 + 0.15 * nDetail.fbm(x, z, 40, 2));
            int k = (int) Math.min(d.level.length - 1, Math.max(0, Math.round(c.hit.pos / 2)));
            boolean gorge = d.gorgeSeg[k];
            // the valley side varies: a tight cut bank in one reach, a wide gentle meadow slope in the next (a constant
            // width drew long parallel contour stripes beside the water)
            double bankVar = 0.45 + 1.4 * (0.5 + 0.5 * nVar.fbm(x + 1700, z - 900, 75, 2));
            double bank = (14 + hw * 2) * (gorge ? 0.45 : bankVar);
            double dist = c.hit.dist;
            if (dist > hw + bank) continue;
            int L = d.level[k];
            double bed = L - 1.2 - 2.4 * Math.max(0, 1 - (dist / hw) * (dist / hw));
            double s = smoothstep(hw * 0.85, hw + bank, dist);
            // spurs and gullies down the valley side so contours do not run parallel to the water
            double mid = 4 * s * (1 - s);
            double sj = gorge ? s : clamp(s + 0.5 * nTerrain.fbm(x - 411, z + 87, 34, 3) * mid, 0, 1);
            double carved = lerp(Math.min(bed, L - 1), Math.max(H, L + 1.2), gorge ? s * s : sj);
            // gullies: shallow side valleys cut into the slope (only above the water line)
            if (!gorge) carved -= 6 * mid * s * Math.max(0, nRock.ridged(x + 900, z - 1300, 40, 2) - 0.35) / 0.65;
            if (carved < H) {
                if (gorge && s > 0.15 && s < 0.95) c.rock = Math.max(c.rock, 0.95);
                H = carved;
            }
            if (dist < c.riverD) {
                c.riverD = dist;
                c.riverHalf = hw;
                c.river = i;
                if (H < L) c.water = Math.max(c.water, L);
            }
        }
        c.h = H;
    }

    // ------------------------------------------------------------------ stage 3: sites

    private SiteData buildSite(Site s) {
        SiteData d = new SiteData();
        d.def = s;
        d.mode = s.plateau();
        Column c = new Column();
        double[] hs = sampleDisc(s.x(), s.z(), s.radius(), c);
        Arrays.sort(hs);
        double median = hs.length == 0 ? sea + 4 : hs[hs.length / 2];
        d.base = median;
        switch (d.mode) {
            case "fixed", "ledge" -> d.y = s.y() != null ? s.y() : median;
            case "auto" -> d.y = Math.round(median);
            case "knoll" -> d.y = Math.round(median) + 10;
            case "spur" -> d.y = Math.round(hs.length == 0 ? median : hs[(int) (hs.length * 0.85)]) + 8;
            case "crag" -> d.y = Math.round(hs.length == 0 ? median : hs[(int) (hs.length * 0.9)]) + 12;
            case "spire" -> d.y = Math.round(median) + 16;
            default -> d.y = median;
        }
        d.outer = switch (d.mode) {
            case "auto", "fixed" -> s.radius() + 24;
            case "ledge" -> s.radius() + 8;
            case "knoll" -> s.radius() + 40;
            case "spur", "crag" -> s.radius() + 14;
            case "spire" -> 9;
            default -> 0;
        };
        return d;
    }

    private double[] sampleDisc(double cx, double cz, double r, Column c) {
        List<Double> out = new ArrayList<>();
        for (double dx = -r; dx <= r; dx += 4) {
            for (double dz = -r; dz <= r; dz += 4) {
                if (dx * dx + dz * dz > r * r) continue;
                c.reset(cx + dx, cz + dz);
                stageNatural(cx + dx, cz + dz, c);
                stageRivers(cx + dx, cz + dz, c);
                out.add(c.h);
            }
        }
        double[] a = new double[out.size()];
        for (int i = 0; i < a.length; i++) a[i] = out.get(i);
        return a;
    }

    private void stageSites(double x, double z, Column c) {
        double H = c.h;
        // the hub plateau (HubPlanner owns r <= 62 at Y 66): flat inside, blended outside, a short sea wall to the south
        double hd = Math.hypot(x, z);
        if (hd < HUB_RADIUS + 40) {
            if (hd <= HUB_RADIUS) {
                H = HUB_Y;
                c.rock = 0;
                c.site = -2;
                c.siteD = hd;
            } else {
                double wob = hd * (1 + 0.15 * nDetail.fbm(x, z, 24, 2));
                double t = smoothstep(HUB_RADIUS, HUB_RADIUS + (c.coast < 10 ? 6 : 26), wob);
                if (c.coast < 3) {
                    // sea wall: drop to the seabed quickly, rubble revetment
                    H = lerp(HUB_Y, H, smoothstep(HUB_RADIUS, HUB_RADIUS + 5, hd));
                    c.rock = 1;
                } else {
                    H = lerp(HUB_Y, H, t);
                    c.rock *= t;
                }
            }
        }
        for (int i = 0; i < sites.length; i++) {
            SiteData d = sites[i];
            if (d.outer <= 0) continue;
            double dx = x - d.def.x(), dz = z - d.def.z();
            double r0 = Math.abs(dx) + Math.abs(dz);
            if (r0 > (d.outer + 30) * 1.42) continue;
            double dist = Math.hypot(dx, dz);
            double R = d.def.radius();
            switch (d.mode) {
                case "auto", "fixed" -> {
                    double w = dist * (1 + 0.22 * nDetail.fbm(x + d.def.x(), z + d.def.z(), Math.max(18, R * 0.7), 2));
                    if (w < R + 24) {
                        double t = smoothstep(R * 0.8, R + 24, w);
                        H = lerp(d.y, H, t);
                        c.rock *= t;   // a levelled plateau is soil, not the tors it was cut from
                        if (w < R && dist < c.siteD) {
                            c.site = i;
                            c.siteD = dist;
                        }
                    }
                }
                case "ledge" -> {
                    // a shelf cut into the crater wall: above the ledge the wall is cut back (blending out over 8
                    // blocks); below it, on the open side, a rough buttress (3 down per block) holds the shelf up
                    // instead of a vertical cylinder dropping to the floor
                    double wd = dist * (1 + 0.14 * nRock.fbm(x + 40, z - 90, 11, 2));
                    if (wd < R + 40) {
                        double target = d.y;
                        if (H >= target) {
                            if (wd < R + 8) H = lerp(target, H, smoothstep(R, R + 8, wd));
                        } else {
                            double support = Math.min(target, target - Math.max(0, wd - R * 0.92) * 3.0
                                    + 2.5 * nRock.fbm(x, z, 6, 2) * smoothstep(R * 0.92, R + 4, wd));
                            if (support > H) {
                                H = support;
                                if (support < target - 0.5) c.rock = 1;
                            }
                        }
                        if (dist < R && dist < c.siteD) {
                            c.site = i;
                            c.siteD = dist;
                        }
                    }
                }
                case "knoll" -> {
                    if (dist < R + 40) {
                        double topH = d.y - 1.6 * (dist / R) * (dist / R) + 0.6 * nDetail.fbm(x, z, 10, 2);
                        double t = smoothstep(R * 0.9, R + 40, dist);
                        double k = lerp(topH, H, t * t * (3 - 2 * t));
                        // rocky shoulders: outcrops on the flanks
                        double out = nRock.ridged(x * 1.3, z * 1.3, 26, 2);
                        if (t > 0.1 && t < 0.8 && out > 0.7) {
                            k += 2.5 * (out - 0.7) / 0.3;
                            c.rock = Math.max(c.rock, 0.9);
                        }
                        if (k > H) H = k;
                        if (dist < R && dist < c.siteD) {
                            c.site = i;
                            c.siteD = dist;
                        }
                    }
                }
                case "spur", "crag" -> {
                    double outer = R + 14;
                    if (dist < outer) {
                        boolean crag = d.mode.equals("crag");
                        double topR = crag ? R * 0.55 : R * 0.7;
                        double wob = dist * (1 + 0.18 * nRock.fbm(x, z, 9, 2));
                        double topH = d.y - (crag ? 2.5 : 1.2) * smoothstep(0, topR, wob) + 0.5 * nDetail.fbm(x, z, 7, 2);
                        double t = smoothstep(topR, outer, wob);
                        double cliff = Math.pow(t, crag ? 0.55 : 0.7);
                        double k = lerp(topH, H, cliff);
                        if (k > H) {
                            H = k;
                            if (t > 0.02) c.rock = 1;
                        }
                        if (dist < R && dist < c.siteD) {
                            c.site = i;
                            c.siteD = dist;
                        }
                    }
                }
                case "spire" -> {
                    if (dist < 9) {
                        double rad = 5.5 + 1.2 * nRock.noise(x / 3, z / 3) / 0.7;
                        if (dist < rad) {
                            double k = d.y - 0.6 * dist;
                            if (k > H) {
                                H = k;
                                c.rock = 1;
                            }
                        }
                        if (dist < c.siteD) {
                            c.site = i;
                            c.siteD = dist;
                        }
                    }
                }
                default -> {
                }
            }
        }
        for (int i = 0; i < sites.length; i++) {
            SiteData d = sites[i];
            if (d.outer > 0) continue;
            double dist = Math.hypot(x - d.def.x(), z - d.def.z());
            if (dist < d.def.radius() && dist < c.siteD) {
                c.site = i;
                c.siteD = dist;
            }
        }
        c.h = H;
    }

    // ------------------------------------------------------------------ stage 4: roads

    private RoadData buildRoad(Road def) {
        RoadData d = new RoadData();
        d.def = def;
        d.half = def.width() / 2;
        d.cls = switch (def.cls()) {
            case "highway" -> 3;
            case "road" -> 2;
            default -> 1;
        };
        d.line = new Polyline(Geo.catmull(def.points(), 8), d.half + 8);
        int n = (int) Math.ceil(d.line.length / 4) + 1;
        double[] h = new double[n];
        boolean[] wet = new boolean[n];
        Column c = new Column();
        for (int k = 0; k < n; k++) {
            double[] q = d.line.at(k * 4.0);
            c.reset(q[0], q[1]);
            stageNatural(q[0], q[1], c);
            stageRivers(q[0], q[1], c);
            stageSites(q[0], q[1], c);
            stageWater(c);
            h[k] = c.h;
            wet[k] = c.water != NONE && c.water > Math.floor(c.h) + 1;
        }
        double[] p = new double[n];
        int win = 6;
        for (int k = 0; k < n; k++) {
            double s = 0;
            int cnt = 0;
            for (int j = Math.max(0, k - win); j <= Math.min(n - 1, k + win); j++) {
                if (wet[j]) continue;
                s += h[j];
                cnt++;
            }
            p[k] = cnt > 0 ? s / cnt : h[k];
        }
        // the ends stay on the ground they connect to
        p[0] = h[0];
        p[n - 1] = h[n - 1];
        double g = 4.0 / 6.0;
        for (int pass = 0; pass < 2; pass++) {
            for (int k = 1; k < n; k++) p[k] = clamp(p[k], p[k - 1] - g, p[k - 1] + g);
            for (int k = n - 2; k >= 0; k--) p[k] = clamp(p[k], p[k + 1] - g, p[k + 1] + g);
        }
        d.profile = p;
        d.span = new boolean[n];
        for (int k = 0; k < n; k++) {
            double dh = p[k] - h[k];
            d.span[k] = wet[k] || dh > 6 || dh < -18;
        }
        // short gaps between spans join (a bridge needs abutments, not a 4-block patch of road in between)
        for (int k = 1; k < n - 1; k++) if (!d.span[k] && d.span[k - 1] && d.span[k + 1]) d.span[k] = true;
        return d;
    }

    private void stageRoads(double x, double z, Column c) {
        double H = c.h;
        for (int i = 0; i < roads.length; i++) {
            RoadData d = roads[i];
            d.line.nearest(x, z, c.hit);
            if (c.hit.segment < 0) continue;
            double dist = c.hit.dist;
            double reach = d.half + 6;
            if (dist > reach) continue;
            int k = (int) Math.min(d.profile.length - 1, Math.max(0, Math.round(c.hit.pos / 4)));
            if (d.span[k]) {
                if (dist < c.roadD) {
                    c.roadD = dist;
                    c.road = i;
                    c.roadHalf = d.half;
                    c.roadClass = d.cls;
                    c.roadSpan = true;
                }
                continue;
            }
            double fpos = c.hit.pos / 4;
            int k0 = (int) Math.floor(fpos), k1 = Math.min(d.profile.length - 1, k0 + 1);
            k0 = Math.max(0, Math.min(d.profile.length - 1, k0));
            double target = lerp(d.profile[k0], d.profile[k1], fpos - Math.floor(fpos));
            double w = dist <= d.half + 0.8 ? 1 : 1 - smoothstep(d.half + 0.8, reach, dist);
            if (d.cls == 1) w *= 0.85; // trails follow the ground more loosely
            H = lerp(H, target, w);
            if (dist < c.roadD) {
                c.roadD = dist;
                c.road = i;
                c.roadHalf = d.half;
                c.roadClass = d.cls;
                c.roadSpan = false;
            }
        }
        c.h = H;
    }

    // ------------------------------------------------------------------ stage 5: water

    private void stageWater(Column c) {
        int top = (int) Math.floor(c.h);
        WorldLayout.Crater cr = layout.crater;
        boolean inCrater = c.craterR < cr.crestR();
        if (!inCrater && top < sea) {
            c.water = Math.max(c.water, sea);
            c.sea = c.coast < 0 || c.water == sea;
        }
        if (c.lake >= 0) {
            Lake lk = layout.lakes.get(c.lake);
            if (top < lk.waterY()) {
                c.water = Math.max(c.water == NONE ? lk.waterY() : c.water, lk.waterY());
                c.frozenLake = lk.frozen();
            }
        }
        if (c.water != NONE && c.water <= top + 1) c.water = NONE;
    }

    // ------------------------------------------------------------------ stage 6: sky islands

    private void stageSky(double x, double z, Column c) {
        if (x < skyMinX || x > skyMaxX || z < skyMinZ || z > skyMaxZ) return;
        for (int i = 0; i < sky.length; i++) {
            SkyData d = sky[i];
            double dx = x - d.x, dz = z - d.z;
            if (Math.abs(dx) > d.r * 1.3 || Math.abs(dz) > d.r * 1.3) continue;
            double dist = Math.hypot(dx, dz);
            double rr = d.r * (1 + 0.2 * nVar.fbm(x + i * 97, z - i * 61, Math.max(12, d.r * 0.6), 3));
            double rn = dist / rr;
            if (rn >= 1) continue;
            double top = d.top + (d.debris ? 0.8 : 2.2) * nDetail.fbm(x, z, d.debris ? 8 : 34, 2) - 3.5 * Math.pow(rn, 5);
            double hang = d.depth * (1 - Math.pow(rn, 1.25)) * (0.75 + 0.35 * (nRock.fbm(x, z, 14, 3) + 1) / 2);
            double drip = 5 * Math.max(0, nRock.ridged(x, z, 9, 2) - 0.55) / 0.45 * (1 - rn);
            double bottom = top - 2.5 - hang - drip;
            if (Double.isNaN(c.skyTop) || top > c.skyTop) {
                c.skyTop = top;
                c.skyBottom = Math.min(Double.isNaN(c.skyBottom) ? bottom : c.skyBottom, bottom);
                c.skyIsland = i;
            }
        }
    }

    /** Island id at index (layout island or generated debris islet). */
    public String skyIslandId(int i) {
        return i >= 0 && i < sky.length ? sky[i].id : null;
    }

    public boolean skyIslandIsDebris(int i) {
        return i >= 0 && i < sky.length && sky[i].debris;
    }

    /** Number of sky islands including the generated debris islets. */
    public int skyIslandCount() {
        return sky.length;
    }

    /** Geometry of sky island / debris islet {@code i}: {x, z, radius, top, depth} (planners route bridges with it). */
    public double[] skyIslandShape(int i) {
        SkyData d = sky[i];
        return new double[]{d.x, d.z, d.r, d.top, d.depth};
    }

    // ------------------------------------------------------------------ introspection for planners and tests

    public double siteY(String id) {
        for (SiteData d : sites) if (d.def.id().equals(id)) return d.y;
        return Double.NaN;
    }

    public Site siteDef(int i) {
        return i >= 0 && i < sites.length ? sites[i].def : null;
    }

    public int riverLevelAt(int river, double pos) {
        RiverData d = rivers[river];
        return d.level[(int) Math.min(d.level.length - 1, Math.max(0, Math.round(pos / 2)))];
    }

    public int riverCount() {
        return rivers.length;
    }

    public double riverLength(int i) {
        return rivers[i].total;
    }

    public String roadId(int i) {
        return i >= 0 && i < roads.length ? roads[i].def.id() : null;
    }

    /** Bridge/tunnel spans of a road as arc-length ranges [from, to] (blocks): structures build these. */
    public List<double[]> roadSpans(int i) {
        RoadData d = roads[i];
        List<double[]> out = new ArrayList<>();
        int start = -1;
        for (int k = 0; k <= d.span.length; k++) {
            boolean s = k < d.span.length && d.span[k];
            if (s && start < 0) start = k;
            if (!s && start >= 0) {
                out.add(new double[]{start * 4.0, (k - 1) * 4.0});
                start = -1;
            }
        }
        return out;
    }

    public int roadCount() {
        return roads.length;
    }

    public double[] roadPoint(int i, double pos) {
        return roads[i].line.at(pos);
    }

    public double roadProfile(int i, double pos) {
        RoadData d = roads[i];
        return d.profile[(int) Math.min(d.profile.length - 1, Math.max(0, Math.round(pos / 4)))];
    }

    public double roadLength(int i) {
        return roads[i].line.length;
    }

    public Noise detailNoise() {
        return nDetail;
    }

    public Noise rockNoise() {
        return nRock;
    }

    public Noise varNoise() {
        return nVar;
    }
}
