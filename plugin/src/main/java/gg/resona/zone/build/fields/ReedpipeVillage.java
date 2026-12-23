package gg.resona.zone.build.fields;

import gg.resona.zone.worldgen.CityFill;
import gg.resona.zone.build.kit.Infill;
import gg.resona.zone.build.Ground;
import gg.resona.zone.build.Mat;
import gg.resona.zone.build.Rand;
import gg.resona.zone.build.SiteContext;
import gg.resona.zone.build.SitePlanner;
import gg.resona.zone.build.kit.Cover;
import gg.resona.zone.build.kit.House;
import gg.resona.zone.build.kit.Paths;
import gg.resona.zone.build.kit.Props;
import gg.resona.zone.build.kit.Roofs;
import gg.resona.zone.build.kit.Trees;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;
import gg.resona.zone.worldgen.Dir;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 갈대피리 마을 (Reedpipe Village), the Whispering Fields starter town (docs/WORLD.md §3.2).
 *
 * <p>The pilgrim road runs through the village from the south gate to the north gate. East of it lies the green with
 * the well, the great oak and the bell post, the waystone clearing at its south edge and the chief's jettied
 * two-storey hall to its north. West of the road the general store and bakery shows a striped awning and stalls; the
 * mill trail branches north-west past it toward the Songwater. The pilgrim shelter and its training ring with
 * scarecrow dummies and targets sit east of the green, the tower windmill stands among wheat west of the south gate,
 * and eight houses (no two alike) with gardens, laundry fences and woodpiles fill the lanes. Lamp posts keep the road
 * and green at block light 8+ at night.
 *
 * <p>Coordinates are absolute and fitted to the generated plateau (Y 72 within ~48 blocks of the centre) and to the
 * road geometry of layout v1; the planner checks footprints against the road and the waystone clearing.
 */
public final class ReedpipeVillage implements SitePlanner {

    public static final String SITE = "reedpipe_village";

    @Override
    public String site() {
        return SITE;
    }

    @Override
    public int version() {
        return 5;
    }

    @Override
    public int priority() {
        return 10;
    }

    /** Road centre line (pilgrim_north through the village) sampled from the terrain model, z → x. */
    private static final double[][] STREET = {{-260, 35}, {-280, 42}, {-290, 45}, {-300, 49}, {-310, 52.5}, {-320, 56},
            {-330, 61}, {-340, 64}, {-350, 68.5}, {-360, 73}, {-370, 78}, {-380, 83}, {-390, 88.5}, {-400, 93.5}};

    static double streetX(double z) {
        for (int i = 0; i + 1 < STREET.length; i++) {
            double za = STREET[i][0], zb = STREET[i + 1][0];
            if (z <= za && z >= zb) return STREET[i][1] + (STREET[i + 1][1] - STREET[i][1]) * (z - za) / (zb - za);
        }
        return z > STREET[0][0] ? STREET[0][1] : STREET[STREET.length - 1][1];
    }

    private record Lot(String id, int x0, int z0, int w, int d, int stories, Dir door, String roof, String plaster,
                       boolean jetty, int chimney, House.Fit fit) {
    }

    private static final Lot[] LOTS = {
            new Lot("chief", 79, -366, 14, 11, 2, Dir.SOUTH, "thatch", "CALCITE", true, 1, House.Fit.CHIEF),
            new Lot("store", 41, -331, 10, 11, 2, Dir.EAST, "spruce", "WHITE_TERRACOTTA", false, 0, House.Fit.SHOP),
            new Lot("shelter", 98, -344, 13, 8, 1, Dir.WEST, "thatch", "CALCITE", false, 1, House.Fit.SHELTER),
            new Lot("h1", 50, -363, 9, 7, 2, Dir.EAST, "thatch", "CALCITE", true, 0, House.Fit.HOME),
            new Lot("h2", 54, -385, 8, 7, 1, Dir.EAST, "dark_oak", "DIORITE", false, 1, House.Fit.HOME),
            new Lot("h3", 98, -375, 9, 7, 2, Dir.WEST, "spruce", "CALCITE", false, 1, House.Fit.HOME),
            new Lot("h4", 26, -334, 8, 9, 1, Dir.EAST, "thatch", "WHITE_TERRACOTTA", false, 0, House.Fit.HOME),
            new Lot("h5", 60, -300, 9, 7, 2, Dir.WEST, "thatch", "CALCITE", true, 1, House.Fit.HOME),
            new Lot("h6", 72, -287, 8, 8, 1, Dir.NORTH, "spruce", "BIRCH_PLANKS", false, 0, House.Fit.HOME),
            new Lot("h7", 23, -283, 9, 7, 1, Dir.EAST, "thatch", "CALCITE", false, 1, House.Fit.HOME),
            new Lot("h8", 96, -298, 8, 7, 2, Dir.NORTH, "dark_oak", "WHITE_TERRACOTTA", false, 0, House.Fit.HOME),
    };

    // waystone clearing (docs/WORLD.md §5: r 10 kept free for the shrine)
    private int[] way;

    @Override
    public BlockPlan plan(SiteContext ctx) {
        BlockPlan plan = new BlockPlan();
        Ground g = ctx.ground;
        long salt = ctx.seed;
        way = ctx.waystone("fields_wayside");
        if (way == null) way = new int[]{84, -312};
        List<int[]> keepBare = new ArrayList<>();   // x0, z0, x1, z1 boxes cover must avoid

        // ---------------------------------------------------------------- houses
        for (Lot l : LOTS) {
            long ls = Rand.seed(l.id()) ^ salt;
            int G = median(g, l.x0(), l.z0(), l.x0() + l.w() - 1, l.z0() + l.d() - 1);
            Mat plaster = Mat.of(l.plaster());
            Roofs.Cover roof = switch (l.roof()) {
                case "thatch" -> Roofs.thatch(plaster);
                case "dark_oak" -> Roofs.shingle("DARK_OAK", plaster);
                default -> Roofs.shingle("SPRUCE", plaster);
            };
            String floor = l.fit() == House.Fit.CHIEF ? "DARK_OAK_PLANKS" : "SPRUCE_PLANKS";
            String post = l.roof().equals("dark_oak") ? "DARK_OAK_LOG" : "SPRUCE_LOG";
            House.Built b = House.build(plan, new House.Spec(l.x0(), l.z0(), l.w(), l.d(), G, l.stories(), l.door(), roof, plaster,
                    post, "STRIPPED_SPRUCE_LOG", floor, l.jetty(), l.chimney(), l.fit(), ls));
            keepBare.add(new int[]{l.x0() - 2, l.z0() - 2, l.x0() + l.w() + 1, l.z0() + l.d() + 1});
            // a lane from the door to the street (or the green)
            double[] target = laneTarget(l, b);
            Paths.lay(plan, g, new double[]{b.frontX() + 0.5, b.frontZ() + 0.5, target[0], target[1]}, 2.2, Paths.LANE, ls + 1);
            yard(plan, g, l, b, G, ls);
            if (l.fit() == House.Fit.HOME || l.fit() == House.Fit.SHELTER) frontGarden(plan, g, l, b, G, ls + 11);
            if (l.fit() == House.Fit.HOME) {
                leanTo(plan, g, l, G, ls + 12);
                fruitTree(plan, g, l, G, ls + 13);
            }
            switch (l.id()) {
                case "chief" -> chiefExtras(plan, g, l, b, G, ls);
                case "store" -> storeFront(plan, g, l, b, G, ls);
                case "shelter" -> plan.anchor(new BlockPlan.Anchor("trainer", 105.5, G + 1, -326.5, 0, 0));
                default -> {
                }
            }
            reedPipes(plan, l, b, ls + 7);
            plan.anchor(new BlockPlan.Anchor("door." + l.id(), b.frontX() + 0.5, G + 1, b.frontZ() + 0.5,
                    l.door().opposite().yaw(), 0));
        }

        // ---------------------------------------------------------------- the green
        green(plan, g, salt, keepBare);
        stalls(plan, g, salt + 60, keepBare);
        trainingRing(plan, g, salt, keepBare);
        sheepPen(plan, g, salt, keepBare);

        // windmill among the wheat west of the south gate
        int mx = 22, mz = -301;
        int mG = g.top(mx, mz);
        int[] mdoor = Windmill.build(plan, mx, mz, mG, Dir.EAST, salt + 300);
        keepBare.add(new int[]{mx - 7, mz - 7, mx + 7, mz + 7});
        Paths.lay(plan, g, new double[]{mdoor[0] + 0.5, mdoor[1] + 0.5, mdoor[0] + 0.5, mdoor[1] + 6.5, streetX(-295) - 2, -295.5},
                2.2, Paths.LANE, salt + 301);
        Props.hayPile(plan, mx - 7, g.top(mx - 7, mz + 4) + 1, mz + 4, 2, salt + 302);
        Props.cart(plan, mx + 6, g.top(mx + 6, mz - 4) + 1, mz - 4, Dir.NORTH, true);
        plan.anchor(new BlockPlan.Anchor("miller", mdoor[0] + 0.5, mG + 1, mdoor[1] + 1.5, 0, 0));
        fields(plan, g, salt, keepBare);
        outfields(plan, g, salt, keepBare);

        // ---------------------------------------------------------------- street furniture
        streetLamps(plan, g, salt);
        gate(plan, g, -282, Dir.SOUTH, salt + 400);
        gate(plan, g, -381, Dir.NORTH, salt + 401);
        plan.anchor(new BlockPlan.Anchor("gate_south", streetX(-279) + 0.5, g.top((int) streetX(-279), -279) + 1, -278.5, 180, 0));
        plan.anchor(new BlockPlan.Anchor("gate_north", streetX(-384) + 0.5, g.top((int) streetX(-384), -384) + 1, -384.5, 0, 0));

        infill(plan, g, salt + 600, keepBare);

        // ---------------------------------------------------------------- trees and cover
        trees(plan, g, salt, keepBare);
        Cover.paint(plan, g, ctx.layout, ctx.site.x(), ctx.site.z(), 92, Cover.FIELDS, salt + 500, (x, z) -> {
            for (int[] k : keepBare) if (x >= k[0] && x <= k[2] && z >= k[1] && z <= k[3]) return false;
            return true;
        });

        // the shrine owns its clearing: drop anything planned within r 10.5 of the waystone
        List<Long> drop = new ArrayList<>();
        for (long k : plan.cells().keySet()) {
            double dx = BlockPlan.keyX(k) + 0.5 - (way[0] + 0.5), dz = BlockPlan.keyZ(k) + 0.5 - (way[1] + 0.5);
            if (dx * dx + dz * dz <= 10.5 * 10.5) drop.add(k);
        }
        for (long k : drop) plan.remove(BlockPlan.keyX(k), BlockPlan.keyY(k), BlockPlan.keyZ(k));
        // crown noise can leave a lone leaf hanging in the air: drop leaves that touch nothing
        drop.clear();
        int[][] nb = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};
        for (Map.Entry<Long, BlockSpec> e : plan.cells().entrySet()) {
            if (!e.getValue().material().endsWith("_LEAVES")) continue;
            int x = BlockPlan.keyX(e.getKey()), y = BlockPlan.keyY(e.getKey()), z = BlockPlan.keyZ(e.getKey());
            if (g.top(x, z) >= y - 1) continue;                                      // resting on the ground
            boolean touches = false;
            for (int[] d : nb) {
                BlockSpec n = plan.get(x + d[0], y + d[1], z + d[2]);
                if (n != null && !n.isAir()) touches = true;
            }
            if (!touches) drop.add(e.getKey());
        }
        for (long k : drop) plan.remove(BlockPlan.keyX(k), BlockPlan.keyY(k), BlockPlan.keyZ(k));
        return plan;
    }

    // ------------------------------------------------------------------ helpers

    static int median(Ground g, int x0, int z0, int x1, int z1) {
        List<Integer> h = new ArrayList<>();
        for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) h.add(g.top(x, z));
        h.sort(Integer::compare);
        return h.get(h.size() / 2);
    }

    private double[] laneTarget(Lot l, House.Built b) {
        if (l.id().equals("chief")) return new double[]{b.frontX() + 0.5, -344.5};
        if (l.id().equals("shelter")) return new double[]{93.5, b.frontZ() + 0.5};
        if (l.door() == Dir.NORTH || l.door() == Dir.SOUTH) {
            double z = b.frontZ() + l.door().dz * 3 + 0.5;
            return new double[]{streetX(z), z};
        }
        double z = b.frontZ() + 0.5;
        return new double[]{streetX(z) + (l.door() == Dir.EAST ? -1.5 : 1.5), z};
    }

    /** Garden beds, laundry fence and woodpile round a house (behind it and to one side). */
    private void yard(BlockPlan plan, Ground g, Lot l, House.Built b, int G, long s) {
        if (l.fit() != House.Fit.HOME) return;
        Dir back = l.door().opposite();
        Dir along = l.door().cw(1);
        int x1 = l.x0() + l.w() - 1, z1 = l.z0() + l.d() - 1;
        // back garden: two crop rows and a fence behind
        int bx0, bz0;
        int depth = 4;
        int span = (back == Dir.NORTH || back == Dir.SOUTH) ? l.w() : l.d();
        for (int i = 0; i < span; i++) {
            for (int dd = 2; dd <= depth + 2; dd++) {
                int x, z;
                switch (back) {
                    case NORTH -> { x = l.x0() + i; z = l.z0() - dd; }
                    case SOUTH -> { x = l.x0() + i; z = z1 + dd; }
                    case WEST -> { x = l.x0() - dd; z = l.z0() + i; }
                    default -> { x = x1 + dd; z = l.z0() + i; }
                }
                if (nearWay(x, z, 12)) continue;
                int y = g.top(x, z);
                if (Math.abs(y - G) > 1) continue;
                if (dd == depth + 2) {
                    plan.set(x, y + 1, z, BlockSpec.of("SPRUCE_FENCE"));
                    if (i > 0 && i < span - 1 && Rand.u(s + 1, x, z) < 0.45) {
                        String[] cl = {"WHITE", "LIGHT_BLUE", "YELLOW", "PINK", "LIGHT_GRAY"};
                        plan.set(x, y + 2, z, BlockSpec.of(cl[(int) (Rand.u(s + 2, x, z) * cl.length)] + "_CARPET"));
                    }
                } else if (i > 0 && i < span - 1 && (dd == 3 || dd == 4)) {
                    String[] crops = {"CARROTS", "POTATOES", "BEETROOTS", "WHEAT"};
                    Props.crop(plan, x, y, z, crops[(int) (Rand.u(s + 3, l.x0(), dd) * crops.length)]);
                } else if (dd == 2 && i % 4 == 1) {
                    plan.set(x, y + 1, z, BlockSpec.of(Rand.u(s + 4, x, z) < 0.5 ? "ROSE_BUSH" : "PEONY", "half=lower"));
                    plan.set(x, y + 2, z, BlockSpec.of(Rand.u(s + 4, x, z) < 0.5 ? "ROSE_BUSH" : "PEONY", "half=upper"));
                }
            }
        }
        // woodpile against a side wall
        int sx = along.dx > 0 ? x1 + 1 : (along.dx < 0 ? l.x0() - 1 : l.x0() + 1);
        int sz = along.dz > 0 ? z1 + 1 : (along.dz < 0 ? l.z0() - 1 : l.z0() + 1);
        if (!nearWay(sx, sz, 12)) Props.firewood(plan, sx, G + 1, sz, back.dx != 0 || back.dz != 0 ? (along.dx != 0 ? Dir.SOUTH : Dir.EAST) : Dir.EAST, 3, s + 5);
        // barrels by the door
        int fx = b.frontX() + along.dx, fz = b.frontZ() + along.dz;
        if (!nearWay(fx, fz, 12) && Rand.u(s + 6, 1) < 0.7) Props.barrel(plan, fx + along.dx, G + 1, fz + along.dz, true, along);
    }

    // ------------------------------------------------------------------ lot dressing (critique v4: the lawns between
    // the houses read empty from the air and at street level; every home gets a fenced front garden, a lean-to and
    // a blossom tree, and market stalls frame the green)

    /** Column at facade index {@code i} (0 = the lot's first column along the facade) and {@code dd} blocks out. */
    private static int[] front(Lot l, int i, int dd) {
        int x1 = l.x0() + l.w() - 1, z1 = l.z0() + l.d() - 1;
        return switch (l.door()) {
            case NORTH -> new int[]{l.x0() + i, l.z0() - dd};
            case SOUTH -> new int[]{l.x0() + i, z1 + dd};
            case WEST -> new int[]{l.x0() - dd, l.z0() + i};
            default -> new int[]{x1 + dd, l.z0() + i};
        };
    }

    /** Column beside side wall {@code side} (-1 = low end, +1 = high end), {@code j} back from the facade, {@code k} out. */
    private static int[] side(Lot l, int side, int j, int k) {
        int x1 = l.x0() + l.w() - 1, z1 = l.z0() + l.d() - 1;
        return switch (l.door()) {
            case NORTH -> new int[]{side < 0 ? l.x0() - k : x1 + k, l.z0() + j};
            case SOUTH -> new int[]{side < 0 ? l.x0() - k : x1 + k, z1 - j};
            case WEST -> new int[]{l.x0() + j, side < 0 ? l.z0() - k : z1 + k};
            default -> new int[]{x1 - j, side < 0 ? l.z0() - k : z1 + k};
        };
    }

    private boolean openGround(BlockPlan plan, Ground g, int x, int z, int G, int clear) {
        if (nearWay(x, z, 11.5)) return false;
        Ground.Col c = g.col(x, z);
        if (c.wet() || c.onRoad() || Math.abs(c.top() - G) > 1) return false;
        BlockSpec at = plan.get(x, c.top(), z);
        if (at != null && !at.material().equals("GRASS_BLOCK")) return false;   // lanes, paths, beds
        for (int h = 1; h <= clear; h++) {
            BlockSpec b = plan.get(x, c.top() + h, z);
            if (b != null && !b.isAir() && !b.material().equals("SHORT_GRASS")) return false;
        }
        return true;
    }

    /** Picket fence and hedge ends three blocks in front of the facade, a flower bed against the wall, gap at the door. */
    private void frontGarden(BlockPlan plan, Ground g, Lot l, House.Built b, int G, long s) {
        int len = (l.door() == Dir.NORTH || l.door() == Dir.SOUTH) ? l.w() : l.d();
        int di = (l.door() == Dir.NORTH || l.door() == Dir.SOUTH) ? b.doorX() - l.x0() : b.doorZ() - l.z0();
        String[] bed = {"ROSE_BUSH", "PEONY", "LILAC", "ALLIUM", "RED_TULIP", "OXEYE_DAISY", "CORNFLOWER", "AZURE_BLUET"};
        String pick = bed[(int) (Rand.u(s, 1) * bed.length)], pick2 = bed[(int) (Rand.u(s, 2) * bed.length)];
        for (int i = -1; i <= len; i++) {
            if (Math.abs(i - di) <= 1) continue;                                       // the doorstep and lane
            boolean end = i == -1 || i == len;
            // the fence line and its returns back to the corners
            for (int dd = end ? 1 : 3; dd <= 3; dd++) {
                int[] c = front(l, i, dd);
                if (!openGround(plan, g, c[0], c[1], G, 2)) continue;
                int y = g.top(c[0], c[1]);
                boolean hedge = end || Math.abs(i - di) >= len / 2 + 1 && Rand.patch(s + 3, c[0], c[1], 3) > 0.15;
                if (hedge) {
                    plan.set(c[0], y + 1, c[1], BlockSpec.of(Rand.u(s + 4, c[0], c[1]) < 0.3 ? "FLOWERING_AZALEA_LEAVES" : "AZALEA_LEAVES",
                            "persistent=true"));
                } else {
                    plan.set(c[0], y + 1, c[1], BlockSpec.of("SPRUCE_FENCE"));
                }
            }
            if (end) continue;
            // a bed against the wall: two species in drifts
            int[] c = front(l, i, 1);
            if (!openGround(plan, g, c[0], c[1], G, 2) || Rand.u(s + 5, c[0], c[1]) < 0.25) continue;
            int y = g.top(c[0], c[1]);
            String f = Rand.patch(s + 6, c[0], c[1], 2.5) > 0 ? pick : pick2;
            plan.set(c[0], y, c[1], BlockSpec.of("GRASS_BLOCK"));
            if (f.equals("ROSE_BUSH") || f.equals("PEONY") || f.equals("LILAC")) {
                plan.set(c[0], y + 1, c[1], BlockSpec.of(f, "half=lower"));
                plan.set(c[0], y + 2, c[1], BlockSpec.of(f, "half=upper"));
            } else {
                plan.set(c[0], y + 1, c[1], BlockSpec.of(f));
            }
        }
        // lantern posts flank the garden gap (the lane out of the door is lit at night)
        for (int sd = -1; sd <= 1; sd += 2) {
            int[] c = front(l, di + 2 * sd, 3);
            BlockSpec at = plan.get(c[0], g.top(c[0], c[1]) + 1, c[1]);
            if (at != null && at.material().equals("SPRUCE_FENCE") && plan.get(c[0], g.top(c[0], c[1]) + 2, c[1]) == null
                    && Rand.u(s + 7, sd) < 0.6) {
                plan.set(c[0], g.top(c[0], c[1]) + 2, c[1], BlockSpec.of("LANTERN", "hanging=false"));
            }
        }
    }

    /** A timber lean-to against the side wall away from the woodpile: posts, a sloping plank roof, hay and tools. */
    private void leanTo(BlockPlan plan, Ground g, Lot l, int G, long s) {
        Dir along = l.door().cw(1);
        int woodSide = (l.door() == Dir.NORTH || l.door() == Dir.SOUTH) ? Integer.signum(along.dx) : Integer.signum(along.dz);
        int sd = woodSide == 0 ? 1 : -woodSide;
        int depth = (l.door() == Dir.NORTH || l.door() == Dir.SOUTH) ? l.d() : l.w();
        int j0 = 1, j1 = Math.min(depth - 2, 4);
        if (j1 - j0 < 2) return;
        for (int j = j0; j <= j1; j++) {
            for (int k = 1; k <= 2; k++) {
                int[] c = side(l, sd, j, k);
                if (g.top(c[0], c[1]) != G || !openGround(plan, g, c[0], c[1], G, 4)) return;   // all or nothing, level
            }
        }
        Dir out = switch (l.door()) {
            case NORTH, SOUTH -> sd < 0 ? Dir.WEST : Dir.EAST;
            default -> sd < 0 ? Dir.NORTH : Dir.SOUTH;
        };
        String[] goods = {"HAY_BLOCK", "BARREL", "HAY_BLOCK", "COMPOSTER", "CAULDRON"};
        for (int j = j0; j <= j1; j++) {
            for (int k = 1; k <= 2; k++) {
                int[] c = side(l, sd, j, k);
                int y = G;
                plan.set(c[0], y, c[1], BlockSpec.of(k == 1 ? "COARSE_DIRT" : "PACKED_MUD"));
                boolean post = k == 2 && (j == j0 || j == j1);
                if (post) {
                    plan.set(c[0], y + 1, c[1], BlockSpec.of("STRIPPED_SPRUCE_LOG", "axis=y"));
                    plan.set(c[0], y + 2, c[1], BlockSpec.of("SPRUCE_FENCE"));
                } else if (k == 1 && Rand.u(s, j) < 0.75) {
                    String gd = goods[(int) (Rand.u(s + 1, j) * goods.length)];
                    plan.set(c[0], y + 1, c[1], switch (gd) {
                        case "HAY_BLOCK" -> BlockSpec.of(gd, "axis=y");
                        case "BARREL" -> BlockSpec.of(gd, "facing=up,open=false");
                        case "COMPOSTER" -> BlockSpec.of(gd, "level=5");
                        default -> BlockSpec.of(gd);
                    });
                    if (gd.equals("HAY_BLOCK") && Rand.u(s + 2, j) < 0.5) plan.set(c[0], y + 2, c[1], BlockSpec.of("HAY_BLOCK", "axis=y"));
                }
                // roof: high against the wall, low at the posts
                plan.set(c[0], y + (k == 1 ? 4 : 3), c[1], BlockSpec.of("SPRUCE_STAIRS", "facing=" + out.opposite().id() + ",half=bottom,shape=straight"));
                if (k == 1) plan.set(c[0], y + 3, c[1], BlockSpec.of("SPRUCE_PLANKS"));
            }
        }
        // a lantern hangs under the roof (the yards behind the houses are otherwise pitch dark at night)
        int[] lc = side(l, sd, (j0 + j1) / 2, 1);
        plan.set(lc[0], G + 2, lc[1], BlockSpec.of("LANTERN", "hanging=true"));
        // roof edge trim one past the posts (a drip edge)
        for (int j = j0; j <= j1; j++) {
            int[] c = side(l, sd, j, 3);
            BlockSpec at = plan.get(c[0], G + 3, c[1]);
            if (at == null && openGround(plan, g, c[0], c[1], G, 3)) plan.set(c[0], G + 3, c[1], BlockSpec.of("SPRUCE_SLAB", "type=top"));
        }
    }

    /** One blossoming fruit tree in the back corner of a home lot (pink-white crown on a short crooked trunk). */
    private void fruitTree(BlockPlan plan, Ground g, Lot l, int G, long s) {
        Dir along = l.door().cw(1);
        int woodSide = (l.door() == Dir.NORTH || l.door() == Dir.SOUTH) ? Integer.signum(along.dx) : Integer.signum(along.dz);
        int sd = woodSide == 0 ? -1 : woodSide;
        int depth = (l.door() == Dir.NORTH || l.door() == Dir.SOUTH) ? l.d() : l.w();
        for (int k = 4; k <= 6; k++) {
            int[] c = side(l, sd, depth - 1, k);
            boolean ok = true;
            for (int dx = -1; dx <= 1 && ok; dx++) for (int dz = -1; dz <= 1 && ok; dz++) ok = openGround(plan, g, c[0] + dx, c[1] + dz, G, 6);
            if (!ok) continue;
            int y = g.top(c[0], c[1]);
            int h = 3 + (int) (Rand.u(s, 1) * 2);
            for (int i = 1; i <= h; i++) plan.set(c[0], y + i, c[1], BlockSpec.of("OAK_LOG", "axis=y"));
            String crown = Rand.u(s, 2) < 0.5 ? "CHERRY_LEAVES" : "FLOWERING_AZALEA_LEAVES";
            Trees.blob(plan, c[0] + 0.5, y + h + 1.2, c[1] + 0.5, 2.4, 1.7, crown, s + 3, 0.35);
            // fallen petals round the foot
            String[] fd = {"north", "east", "south", "west"};
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    if ((dx == 0 && dz == 0) || Rand.u(s + 4, dx, dz) > 0.45) continue;
                    int px = c[0] + dx, pz = c[1] + dz, py = g.top(px, pz);
                    if (!openGround(plan, g, px, pz, G, 1)) continue;
                    plan.set(px, py + 1, pz, BlockSpec.of("PINK_PETALS", "facing=" + fd[(int) (Rand.u(s + 5, dx, dz) * 4)]
                            + ",flower_amount=" + (1 + (int) (Rand.u(s + 6, dx, dz) * 4))));
                }
            }
            return;
        }
    }

    /** Market stalls round the west side of the green: striped awnings, counters with produce and pots. */
    private void stalls(BlockPlan plan, Ground g, long salt, List<int[]> keepBare) {
        double gx = 81.5, gz = -333.5;
        String[][] stripes = {{"WHITE_WOOL", "YELLOW_WOOL"}, {"WHITE_WOOL", "LIGHT_BLUE_WOOL"}, {"WHITE_WOOL", "LIME_WOOL"}};
        String[] goods = {"PUMPKIN", "MELON", "POTTED_RED_TULIP", "POTTED_DANDELION", "DECORATED_POT", "CAKE", "HAY_BLOCK"};
        int placed = 0;
        for (int i = 0; i < 24 && placed < 3; i++) {
            double a = Math.toRadians(150 + i * 5.5);
            int x = (int) Math.floor(gx + Math.cos(a) * 18.5), z = (int) Math.floor(gz + Math.sin(a) * 16.5);
            int G = g.top(x, z);
            Dir face = Dir.of(gx - x, gz - z);                                        // the counter faces the green
            Dir u = face.cw(1);                                                       // along the counter
            // local (cu along the counter -1..2, cv depth 0 = counter .. 2 = back) -> world
            boolean ok = true;
            for (int cu = -1; cu <= 2 && ok; cu++) {
                for (int cv = 0; cv <= 2 && ok; cv++) {
                    int px = x + u.dx * cu - face.dx * cv, pz = z + u.dz * cu - face.dz * cv;
                    ok = openGround(plan, g, px, pz, G, 4);
                }
            }
            if (!ok) continue;
            String[] st = stripes[placed % stripes.length];
            for (int cu = -1; cu <= 2; cu++) {
                for (int cv = 0; cv <= 2; cv++) {
                    int px = x + u.dx * cu - face.dx * cv, pz = z + u.dz * cu - face.dz * cv;
                    boolean corner = (cu == -1 || cu == 2) && (cv == 0 || cv == 2);
                    if (corner) {
                        plan.set(px, G + 1, pz, BlockSpec.of("SPRUCE_FENCE"));
                        plan.set(px, G + 2, pz, BlockSpec.of("SPRUCE_FENCE"));
                    } else if (cv == 0) {
                        plan.set(px, G + 1, pz, BlockSpec.of("SPRUCE_SLAB", "type=top"));
                        String gd = goods[(int) (Rand.u(salt + 1, placed, cu) * goods.length)];
                        plan.set(px, G + 2, pz, switch (gd) {
                            case "DECORATED_POT" -> BlockSpec.of(gd, "facing=" + face.id());
                            case "HAY_BLOCK" -> BlockSpec.of(gd, "axis=y");
                            default -> BlockSpec.of(gd);
                        });
                    } else if (cv == 2 && (cu == 0 || cu == 1)) {
                        plan.set(px, G + 1, pz, cu == 0 ? BlockSpec.of("BARREL", "facing=up,open=false") : BlockSpec.of("COMPOSTER", "level=6"));
                    }
                    // awning: stripes across the counter, the front edge dropped a half step
                    plan.set(px, G + 3, pz, BlockSpec.of(st[(cu + 1) % 2]));
                }
                int fx = x + u.dx * cu + face.dx, fz = z + u.dz * cu + face.dz;         // the awning overhangs the counter
                if (plan.get(fx, G + 3, fz) == null) plan.set(fx, G + 3, fz, BlockSpec.of(st[(cu + 1) % 2]));
            }
            int k0x = Math.min(x - 2 * face.dx, x + face.dx) - 2, k1x = Math.max(x - 2 * face.dx, x + face.dx) + 2;
            int k0z = Math.min(z - 2 * face.dz, z + face.dz) - 2, k1z = Math.max(z - 2 * face.dz, z + face.dz) + 2;
            keepBare.add(new int[]{k0x, k0z, k1x, k1z});
            placed++;
            i += 4;
        }
    }

    private boolean nearWay(int x, int z, double r) {
        double dx = x + 0.5 - (way[0] + 0.5), dz = z + 0.5 - (way[1] + 0.5);
        return dx * dx + dz * dz <= r * r;
    }

    /** Porch, dormers, bell post and the weathervane of the chief's hall. */
    private void chiefExtras(BlockPlan plan, Ground g, Lot l, House.Built b, int G, long s) {
        int z1 = l.z0() + l.d() - 1;
        int px0 = l.x0() + 2, px1 = l.x0() + l.w() - 3;
        // porch deck under the jetty and two posts beyond it, roofed with a thatch lean-to
        for (int x = px0; x <= px1; x++) {
            for (int z = z1 + 1; z <= z1 + 4; z++) {
                plan.set(x, G, z, BlockSpec.of("SPRUCE_PLANKS"));
                for (int y = G + 1; y <= G + 3; y++) plan.setIfAbsent(x, y, z, BlockSpec.AIR);
            }
            Dir down = Dir.SOUTH;
            plan.set(x, G + 4, z1 + 2, BlockSpec.of("BAMBOO_MOSAIC_STAIRS", "facing=north,half=bottom,shape=straight"));
            plan.set(x, G + 4, z1 + 3, BlockSpec.of("BAMBOO_MOSAIC_STAIRS", "facing=north,half=bottom,shape=straight"));
            plan.set(x, G + 3, z1 + 4, BlockSpec.of("BAMBOO_MOSAIC_STAIRS", "facing=north,half=bottom,shape=straight"));
            plan.set(x, G + 3, z1 + 5, BlockSpec.of("HAY_BLOCK", "axis=x"));
            if (x == px0 || x == px1 || x == (px0 + px1) / 2 - 2 || x == (px0 + px1) / 2 + 3) {
                for (int y = G + 1; y <= G + 2; y++) plan.set(x, y, z1 + 4, BlockSpec.of("STRIPPED_SPRUCE_LOG", "axis=y"));
            } else if (x != b.doorX() && x != b.doorX() + 1 && x != b.doorX() - 1) {
                plan.set(x, G + 1, z1 + 4, BlockSpec.of("SPRUCE_FENCE"));
            }
            if (x == b.doorX()) {
                plan.set(x, G, z1 + 5, BlockSpec.of("SPRUCE_STAIRS", "facing=north,half=bottom,shape=straight"));
            }
        }
        for (int x = px0; x <= px1; x++) plan.set(x, G + 3, z1 + 1, BlockSpec.of("STRIPPED_SPRUCE_LOG", "axis=x"));
        plan.set(px0 + 1, G + 1, z1 + 2, BlockSpec.of("SPRUCE_STAIRS", "facing=west,half=bottom,shape=straight"));
        plan.set(px0 + 1, G + 1, z1 + 3, BlockSpec.of("SPRUCE_STAIRS", "facing=west,half=bottom,shape=straight"));
        plan.set(px1 - 1, G + 1, z1 + 2, BlockSpec.of("BARREL", "facing=up,open=false"));
        plan.set(px1 - 1, G + 2, z1 + 2, BlockSpec.of("POTTED_CORNFLOWER"));
        plan.set((px0 + px1) / 2 + 2, G + 3, z1 + 3, BlockSpec.of("LANTERN", "hanging=true"));
        plan.set((px0 + px1) / 2 - 2, G + 3, z1 + 3, BlockSpec.of("LANTERN", "hanging=true"));
        // dormers on the south slope (roof over the jettied upper storey: walls z0-1 .. z1+1)
        Roofs.Cover th = Roofs.thatch(Mat.of("CALCITE"));
        int eaveZ = z1 + 1;
        int plateY = b.plateY();
        for (int dx : new int[]{l.x0() + 3, l.x0() + l.w() - 4}) {
            Roofs.dormer(plan, dx, plateY + 2, eaveZ - 1, Dir.SOUTH, th, Mat.of("CALCITE"), "SPRUCE_LOG");
        }
        // weathervane on the ridge
        int rx = l.x0() + l.w() / 2 - 2, rz = (l.z0() + z1) / 2;
        plan.set(rx, b.ridgeY() + 1, rz, BlockSpec.of("SPRUCE_FENCE"));
        plan.set(rx, b.ridgeY() + 2, rz, BlockSpec.of("SPRUCE_FENCE"));
        plan.set(rx, b.ridgeY() + 3, rz, BlockSpec.of("LIGHTNING_ROD", "facing=up"));
        plan.set(rx + 1, b.ridgeY() + 2, rz, BlockSpec.of("WAXED_COPPER_TRAPDOOR", "facing=east,half=bottom,open=true"));
        plan.anchor(new BlockPlan.Anchor("chief", b.doorX() + 0.5, G + 1, z1 + 2.5, 0, 0));
    }

    /** Striped awning, stalls and the bread oven of the general store. */
    private void storeFront(BlockPlan plan, Ground g, Lot l, House.Built b, int G, long s) {
        int fx = l.x0() + l.w();   // first column east of the front wall
        for (int z = l.z0() + 1; z <= l.z0() + l.d() - 2; z++) {
            boolean white = ((z - l.z0()) & 1) == 0;
            String a = white ? "SMOOTH_QUARTZ_STAIRS" : "BAMBOO_STAIRS";
            String sl = white ? "SMOOTH_QUARTZ_SLAB" : "BAMBOO_SLAB";
            plan.set(fx, G + 4, z, BlockSpec.of(a, "facing=west,half=bottom,shape=straight"));
            plan.set(fx + 1, G + 3, z, BlockSpec.of(a, "facing=west,half=bottom,shape=straight"));
            plan.set(fx + 2, G + 3, z, BlockSpec.of(sl, "type=bottom"));
        }
        for (int z : new int[]{l.z0() + 1, l.z0() + l.d() - 2}) {
            plan.set(fx + 2, G + 1, z, BlockSpec.of("SPRUCE_FENCE"));
            plan.set(fx + 2, G + 2, z, BlockSpec.of("SPRUCE_FENCE"));
        }
        // stalls: produce crates either side of the door
        String[] goods = {"PUMPKIN", "MELON", "HAY_BLOCK", "BARREL", "COMPOSTER"};
        for (int z = l.z0() + 2; z <= l.z0() + l.d() - 3; z++) {
            if (Math.abs(z - b.doorZ()) <= 1) continue;
            plan.set(fx + 1, G + 1, z, BlockSpec.of("SPRUCE_SLAB", "type=top"));
            String gd = goods[(int) (Rand.u(s, z) * goods.length)];
            BlockSpec on = switch (gd) {
                case "BARREL" -> BlockSpec.of("BARREL", "facing=up,open=false");
                case "HAY_BLOCK" -> BlockSpec.of("HAY_BLOCK", "axis=x");
                case "COMPOSTER" -> BlockSpec.of("COMPOSTER", "level=7");
                default -> BlockSpec.of(gd);
            };
            plan.set(fx + 1, G + 2, z, Rand.u(s + 1, z) < 0.5 ? on : BlockSpec.of("FLOWER_POT"));
            plan.set(fx, G + 1, z, BlockSpec.of(Rand.u(s + 2, z) < 0.5 ? "POTTED_RED_TULIP" : "POTTED_DANDELION"));
        }
        // bread oven by the south wall: a brick hump with a smoker mouth and a chimney
        int ox = l.x0() + 3, oz = l.z0() + l.d() + 1;
        for (int dx = 0; dx < 3; dx++) {
            for (int dz = 0; dz < 3; dz++) {
                plan.set(ox + dx, G + 1, oz + dz, BlockSpec.of("BRICKS"));
                plan.set(ox + dx, G + 2, oz + dz, dx == 1 && dz == 1 ? BlockSpec.of("BRICKS") : BlockSpec.of("BRICK_SLAB", "type=bottom"));
            }
        }
        plan.set(ox + 1, G + 1, oz + 2, BlockSpec.of("SMOKER", "facing=south,lit=true"));
        plan.set(ox + 1, G + 3, oz + 1, BlockSpec.of("BRICK_WALL"));
        plan.set(ox + 1, G + 4, oz + 1, BlockSpec.of("CAMPFIRE", "lit=true,signal_fire=false,facing=north"));
        Props.firewood(plan, ox + 4, G + 1, oz, Dir.SOUTH, 3, s + 3);
        plan.anchor(new BlockPlan.Anchor("merchant", l.x0() + l.w() - 2.5, G + 1, b.doorZ() + 1.5, 90, 0));
        plan.anchor(new BlockPlan.Anchor("baker", ox + 1.5, G + 1, oz + 3.5, 180, 0));
    }

    /** The village green: lawn, ring lane, well, great oak, bell post, benches and lamps. */
    private void green(BlockPlan plan, Ground g, long salt, List<int[]> keepBare) {
        double gx = 81.5, gz = -333.5, rx = 12.5, rz = 10.5;
        int G = g.top(81, -333);
        // ring lane round the green
        int n = 48;
        double[] ring = new double[(n + 1) * 2];
        for (int i = 0; i <= n; i++) {
            double a = i * Math.PI * 2 / n;
            ring[i * 2] = gx + Math.cos(a) * (rx + 1.5);
            ring[i * 2 + 1] = gz + Math.sin(a) * (rz + 1.5);
        }
        Paths.lay(plan, g, ring, 3.0, Paths.LANE, salt + 10);
        // lawn: short grass and daisies, no tall grass
        for (int x = (int) (gx - rx); x <= gx + rx; x++) {
            for (int z = (int) (gz - rz); z <= gz + rz; z++) {
                double u = (x + 0.5 - gx) / rx, v = (z + 0.5 - gz) / rz;
                if (u * u + v * v > 1) continue;
                int y = g.top(x, z);
                double r = Rand.u(salt + 11, x, z);
                if (r < 0.28) plan.set(x, y + 1, z, BlockSpec.of("SHORT_GRASS"));
                else if (r < 0.33) plan.set(x, y + 1, z, BlockSpec.of(Rand.u(salt + 12, x, z) < 0.5 ? "OXEYE_DAISY" : "DANDELION"));
            }
        }
        keepBare.add(new int[]{(int) (gx - rx - 3), (int) (gz - rz - 3), (int) (gx + rx + 3), (int) (gz + rz + 3)});
        // well in the middle
        int wx = 79, wz = -335;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                boolean mid = dx == 0 && dz == 0;
                plan.set(wx + dx, G, wz + dz, mid ? BlockSpec.of("WATER") : BlockSpec.of(dx == 0 || dz == 0 ? "COBBLESTONE" : "MOSSY_COBBLESTONE"));
                plan.set(wx + dx, G - 1, wz + dz, mid ? BlockSpec.of("WATER") : BlockSpec.of("COBBLESTONE"));
                plan.set(wx + dx, G - 2, wz + dz, BlockSpec.of(mid ? "WATER" : "COBBLESTONE"));
                plan.set(wx + dx, G - 3, wz + dz, BlockSpec.of("COBBLESTONE"));
                if (!mid) plan.set(wx + dx, G + 1, wz + dz, BlockSpec.of(dx == 0 || dz == 0 ? "COBBLESTONE_WALL" : "MOSSY_COBBLESTONE_WALL"));
            }
        }
        for (int[] c : new int[][]{{-1, -1}, {1, 1}}) {
            plan.set(wx + c[0], G + 2, wz + c[1], BlockSpec.of("SPRUCE_FENCE"));
            plan.set(wx + c[0], G + 3, wz + c[1], BlockSpec.of("SPRUCE_FENCE"));
        }
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                int e = Math.max(Math.abs(dx), Math.abs(dz));
                if (e == 2 && Math.abs(dx) == Math.abs(dz)) continue;
                if (e == 2) plan.set(wx + dx, G + 4, wz + dz, BlockSpec.of("SPRUCE_SLAB", "type=bottom"));
                else if (e == 1) plan.set(wx + dx, G + 4, wz + dz, BlockSpec.of("SPRUCE_PLANKS"));
                else plan.set(wx, G + 5, wz, BlockSpec.of("SPRUCE_SLAB", "type=bottom"));
            }
        }
        plan.set(wx, G + 4, wz, BlockSpec.of("SPRUCE_PLANKS"));
        plan.set(wx, G + 3, wz, BlockSpec.of("IRON_CHAIN", "axis=y"));
        plan.set(wx, G + 2, wz, BlockSpec.of("LANTERN", "hanging=true"));
        plan.anchor(new BlockPlan.Anchor("well", wx + 0.5, G + 1, wz + 2.5, 180, 0));
        // the great oak at the east end of the green
        Trees.oak(plan, 89, G, -331, 9, salt + 20);
        // bell post at the north edge, facing the chief's hall
        int bx = 84, bz = -344;
        for (int y = G + 1; y <= G + 4; y++) {
            plan.set(bx - 1, y, bz, BlockSpec.of("STRIPPED_SPRUCE_LOG", "axis=y"));
            plan.set(bx + 1, y, bz, BlockSpec.of("STRIPPED_SPRUCE_LOG", "axis=y"));
        }
        plan.set(bx, G + 4, bz, BlockSpec.of("SPRUCE_LOG", "axis=x"));
        plan.set(bx - 1, G + 5, bz, BlockSpec.of("SPRUCE_SLAB", "type=bottom"));
        plan.set(bx, G + 5, bz, BlockSpec.of("SPRUCE_SLAB", "type=bottom"));
        plan.set(bx + 1, G + 5, bz, BlockSpec.of("SPRUCE_SLAB", "type=bottom"));
        plan.set(bx, G + 3, bz, BlockSpec.of("BELL", "attachment=ceiling,facing=south"));
        // benches facing the well
        Props.bench(plan, 74, G + 1, -340, Dir.SOUTH, Dir.EAST, 3, "SPRUCE");
        Props.bench(plan, 74, G + 1, -328, Dir.NORTH, Dir.EAST, 3, "SPRUCE");
        // lamps round the ring
        for (int i = 0; i < 6; i++) {
            double a = Math.PI / 6 + i * Math.PI / 3;
            int lx = (int) Math.floor(gx + Math.cos(a) * (rx + 3.8)), lz = (int) Math.floor(gz + Math.sin(a) * (rz + 3.8));
            if (nearWay(lx, lz, 11.5)) continue;
            Dir arm = Dir.of(gx - lx, gz - lz);
            // alternate tall lamp posts with low stone lanterns: six posts read as a thicket of gallows (client v1)
            if (i % 2 == 0) Props.lampPost(plan, lx, g.top(lx, lz) + 1, lz, arm, "SPRUCE");
            else Props.stoneLantern(plan, lx, g.top(lx, lz) + 1, lz, salt + 40 + i);
        }
        // flower beds at the lawn edge
        for (int i = 0; i < 10; i++) {
            double a = i * Math.PI * 2 / 10 + 0.2;
            int fx = (int) Math.floor(gx + Math.cos(a) * (rx - 1)), fz = (int) Math.floor(gz + Math.sin(a) * (rz - 1));
            if (nearWay(fx, fz, 11)) continue;
            Trees.shrub(plan, fx, g.top(fx, fz), fz, 1.2, i % 2 == 0 ? "FLOWERING_AZALEA_LEAVES" : "AZALEA_LEAVES", salt + 30 + i);
        }
        plan.anchor(new BlockPlan.Anchor("green", gx, G + 1, gz, 0, 0));
    }

    /** The training ring: fenced sand circle, scarecrow dummies, targets on hay, banners at the gate. */
    private void trainingRing(BlockPlan plan, Ground g, long salt, List<int[]> keepBare) {
        double cx = 106.5, cz = -321.5, r = 7.5;
        int G = g.top(106, -321);
        for (int x = (int) (cx - r - 1); x <= cx + r + 1; x++) {
            for (int z = (int) (cz - r - 1); z <= cz + r + 1; z++) {
                double d = Math.hypot(x + 0.5 - cx, z + 0.5 - cz);
                int y = g.top(x, z);
                if (d < r - 0.5) {
                    double n = Rand.patch(salt + 40, x, z, 2.5);
                    plan.set(x, y, z, BlockSpec.of(n > 0.2 ? "COARSE_DIRT" : n > -0.3 ? "DIRT_PATH" : "PACKED_MUD"));
                    plan.set(x, y + 1, z, BlockSpec.AIR);
                } else if (d < r + 0.5) {
                    boolean gate = Math.abs(z + 0.5 - cz) < 1.6 && x < cx;   // gate toward the green (west)
                    if (gate) {
                        plan.set(x, y, z, BlockSpec.of("DIRT_PATH"));
                        plan.set(x, y + 1, z, BlockSpec.AIR);
                    } else {
                        plan.set(x, y + 1, z, BlockSpec.of("SPRUCE_FENCE"));
                    }
                }
            }
        }
        keepBare.add(new int[]{(int) (cx - r - 2), (int) (cz - r - 2), (int) (cx + r + 2), (int) (cz + r + 2)});
        // scarecrow dummies facing the gate
        int[][] dummies = {{103, -325}, {103, -318}, {110, -326}, {110, -317}};
        for (int i = 0; i < dummies.length; i++) {
            int x = dummies[i][0], z = dummies[i][1];
            Props.scarecrow(plan, x, g.top(x, z) + 1, z, Dir.WEST, Dir.NORTH, salt + 41 + i);
        }
        // targets on hay bales by the east fence
        for (int i = 0; i < 3; i++) {
            int x = 112, z = -324 + i * 3;
            int y = g.top(x, z) + 1;
            plan.set(x, y, z, BlockSpec.of("HAY_BLOCK", "axis=z"));
            plan.set(x, y + 1, z, BlockSpec.of("TARGET"));
        }
        // weapon rack: fences with an anvil-grey slab top and a grindstone
        plan.set(108, G + 1, -315, BlockSpec.of("GRINDSTONE", "face=floor,facing=north"));
        plan.set(105, G + 1, -315, BlockSpec.of("SPRUCE_FENCE"));
        plan.set(104, G + 1, -315, BlockSpec.of("SPRUCE_FENCE"));
        plan.set(105, G + 2, -315, BlockSpec.of("SPRUCE_SLAB", "type=bottom"));
        plan.set(104, G + 2, -315, BlockSpec.of("SPRUCE_SLAB", "type=bottom"));
        // banners at the gate and a lamp
        int rot = Props.bannerRotation(-1, 0);
        for (int z : new int[]{-324, -319}) {
            int x = 99;
            int y = g.top(x, z) + 1;
            plan.set(x, y, z, BlockSpec.of("STRIPPED_SPRUCE_LOG", "axis=y"));
            plan.set(x, y + 1, z, BlockSpec.of("SPRUCE_FENCE"));
            plan.set(x, y + 2, z, BlockSpec.of(z == -324 ? "RED_BANNER" : "YELLOW_BANNER", "rotation=" + rot));
        }
        Props.lampPost(plan, 98, g.top(98, -327) + 1, -327, Dir.EAST, "SPRUCE");
        Props.lampPost(plan, 114, g.top(114, -314) + 1, -314, Dir.WEST, "SPRUCE");
    }

    /** Sheep pen south-east: fence, gate, trough, hay. */
    private void sheepPen(BlockPlan plan, Ground g, long salt, List<int[]> keepBare) {
        int x0 = 86, z0 = -281, x1 = 98, z1 = -271;
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                boolean edge = x == x0 || x == x1 || z == z0 || z == z1;
                int y = g.top(x, z);
                if (edge) {
                    boolean gate = z == z0 && (x == 91 || x == 92);
                    plan.set(x, y + 1, z, gate ? BlockSpec.of("SPRUCE_FENCE_GATE", "facing=north,open=false,in_wall=false")
                            : BlockSpec.of("SPRUCE_FENCE"));
                } else if (Rand.u(salt + 50, x, z) < 0.25) {
                    plan.set(x, y + 1, z, BlockSpec.of("SHORT_GRASS"));
                }
            }
        }
        int ty = g.top(96, -279);
        plan.set(96, ty + 1, -279, BlockSpec.of("WATER_CAULDRON", "level=3"));
        plan.set(96, ty + 1, -278, BlockSpec.of("WATER_CAULDRON", "level=3"));
        Props.hayPile(plan, 89, g.top(89, -274) + 1, -274, 1, salt + 51);
        // little lean-to shed
        for (int x = 95; x <= 97; x++) {
            plan.set(x, g.top(x, -273) + 3, -273, BlockSpec.of("BAMBOO_MOSAIC_STAIRS", "facing=south,half=bottom,shape=straight"));
            plan.set(x, g.top(x, -272) + 3, -272, BlockSpec.of("BAMBOO_MOSAIC_STAIRS", "facing=south,half=bottom,shape=straight"));
        }
        for (int[] p : new int[][]{{95, -273}, {97, -273}}) {
            int y = g.top(p[0], p[1]);
            plan.set(p[0], y + 1, p[1], BlockSpec.of("SPRUCE_FENCE"));
            plan.set(p[0], y + 2, p[1], BlockSpec.of("SPRUCE_FENCE"));
        }
        keepBare.add(new int[]{x0 - 1, z0 - 1, x1 + 1, z1 + 1});
        plan.anchor(new BlockPlan.Anchor("sheep_pen", 92, ty + 1, -276, 0, 0));
    }

    /** Wheat and vegetable strips west of the windmill and east of the training ring, hedged with grass verges. */
    private void fields(BlockPlan plan, Ground g, long salt, List<int[]> keepBare) {
        int[][] boxes = {{2, -314, 13, -288}, {0, -286, 14, -268}, {118, -312, 132, -296}};
        String[][] crops = {{"WHEAT", "WHEAT", "WHEAT", "CARROTS"}, {"WHEAT", "POTATOES", "WHEAT", "BEETROOTS"}, {"WHEAT", "WHEAT", "CARROTS", "WHEAT"}};
        for (int b = 0; b < boxes.length; b++) {
            int[] bx = boxes[b];
            int stripW = 5;
            for (int x = bx[0]; x <= bx[2]; x++) {
                int strip = (x - bx[0]) / stripW;
                int inStrip = (x - bx[0]) % stripW;
                for (int z = bx[1]; z <= bx[3]; z++) {
                    int y = g.top(x, z);
                    if (g.col(x, z).onRoad()) continue;
                    if (inStrip == 2) {
                        // irrigation channel down the middle of each strip
                        if (z == bx[1] || z == bx[3]) plan.set(x, y, z, BlockSpec.of("COARSE_DIRT"));
                        else plan.set(x, y, z, BlockSpec.of("WATER"));
                        plan.set(x, y - 1, z, BlockSpec.of("DIRT"));
                        continue;
                    }
                    if (z == bx[1] || z == bx[3]) {
                        plan.set(x, y, z, BlockSpec.of("DIRT_PATH"));
                        continue;
                    }
                    String c = crops[b][strip % crops[b].length];
                    Props.crop(plan, x, y, z, c);
                }
            }
            // scarecrow in the middle of each field
            int sx = (bx[0] + bx[2]) / 2 + 1, sz = (bx[1] + bx[3]) / 2;
            int y = g.top(sx, sz);
            plan.set(sx, y, sz, BlockSpec.of("COARSE_DIRT"));
            Props.scarecrow(plan, sx, y + 1, sz, Dir.EAST, Dir.NORTH, salt + 60 + b);
            keepBare.add(new int[]{bx[0] - 1, bx[1] - 1, bx[2] + 1, bx[3] + 1});
        }
    }

    /**
     * The open-field belt round the village (docs/WORLD.md §3.2 "밀밭 띠"): a ring 50–72 blocks out cut into radial strips
     * of uneven width, mostly ripe wheat with potato, carrot and beet strips and a few fallow meadows, each strip edged by a
     * low hedge and the whole belt closed by an outer hedge. Roads, lanes, slopes, water and lots stay clear, so the belt
     * reads from the air as a golden wheel broken by the pilgrim road.
     */
    private void outfields(BlockPlan plan, Ground g, long salt, List<int[]> keepBare) {
        double cx = 60.5, cz = -330.5;
        // strip boundaries (degrees) of uneven width
        List<Double> edges = new ArrayList<>();
        double a = Rand.u(salt + 80, 0) * 10;
        int n = 0;
        while (a < 360) {
            edges.add(a);
            a += 8 + Rand.u(salt + 81, n++) * 9;
        }
        String[] kinds = {"WHEAT", "WHEAT", "WHEAT", "WHEAT", "WHEAT", "POTATOES", "CARROTS", "WHEAT", "BEETROOTS", "FALLOW", "WHEAT", "FALLOW"};
        int scare = 0;
        for (int x = (int) cx - 74; x <= (int) cx + 74; x++) {
            for (int z = (int) cz - 74; z <= (int) cz + 74; z++) {
                double dx = x + 0.5 - cx, dz = z + 0.5 - cz;
                double r = Math.hypot(dx, dz);
                double ang = (Math.toDegrees(Math.atan2(dz, dx)) + 360) % 360;
                double ca = Math.cos(Math.toRadians(ang)) * 3, sa = Math.sin(Math.toRadians(ang)) * 3;
                double r0 = 50 + 3.5 * Rand.patch(salt + 82, ca, 0, sa, 1.4);
                double r1 = 69 + 5 * Rand.patch(salt + 83, ca, 0, sa, 1.1);
                if (r < r0 || r > r1 + 0.8) continue;
                if (bare(keepBare, x, z)) continue;
                Ground.Col c = g.col(x, z);
                if (c.wet() || c.river() || c.lake()) continue;
                if (c.roadClass() > 0 && c.roadD() < c.roadHalf() + 1.5) continue;
                int y = c.top();
                if (Math.abs(g.top(x + 1, z) - y) > 1 || Math.abs(g.top(x, z + 1) - y) > 1
                        || Math.abs(g.top(x - 1, z) - y) > 1 || Math.abs(g.top(x, z - 1) - y) > 1) continue;
                if (plan.get(x, y, z) != null || plan.get(x, y + 1, z) != null) continue;
                int k = 0;
                while (k + 1 < edges.size() && edges.get(k + 1) <= ang) k++;
                double lo = edges.get(k), hi = k + 1 < edges.size() ? edges.get(k + 1) : 360 + edges.get(0);
                double arcLo = Math.toRadians(ang - lo) * r, arcHi = Math.toRadians(hi - ang) * r;
                boolean hedge = r > r1 - 0.2 || arcLo < 0.75;
                if (hedge) {
                    // a low hedge: leaves on a dirt bank, a gap now and then
                    if (Rand.patch(salt + 84, x, z, 3) > 0.62) continue;
                    plan.set(x, y + 1, z, BlockSpec.of(Rand.patch(salt + 85, x, z, 4) > 0.2 ? "AZALEA_LEAVES" : "OAK_LEAVES", "persistent=true"));
                    if (Rand.patch(salt + 86, x, z, 2.5) > 0.45) plan.set(x, y + 2, z, BlockSpec.of("OAK_LEAVES", "persistent=true"));
                    continue;
                }
                String kind = kinds[(int) (Rand.u(salt + 87, k) * kinds.length)];
                if (kind.equals("FALLOW")) {
                    double f = Rand.u(salt + 88, x, z);
                    if (f < 0.16) plan.set(x, y + 1, z, BlockSpec.of(f < 0.05 ? "CORNFLOWER" : f < 0.1 ? "POPPY" : "OXEYE_DAISY"));
                    continue;
                }
                if (arcHi < 1.2 || r < r0 + 0.9) {
                    plan.set(x, y, z, BlockSpec.of("COARSE_DIRT"));      // headland where the plough turns
                    continue;
                }
                Props.crop(plan, x, y, z, kind);
                // a scarecrow keeps every third wheat strip, near its middle
                if (kind.equals("WHEAT") && k % 3 == 0 && Math.abs(r - (r0 + r1) / 2) < 0.5
                        && Math.abs(ang - (lo + hi) / 2) < Math.toDegrees(0.5 / r)) {
                    plan.set(x, y, z, BlockSpec.of("COARSE_DIRT"));
                    plan.remove(x, y + 1, z);
                    Props.scarecrow(plan, x, y + 1, z, Dir.of(-dx, -dz), Dir.of(-dx, -dz).cw(1), salt + 89 + scare++);
                }
            }
        }
    }

    private static boolean bare(List<int[]> keepBare, int x, int z) {
        for (int[] k : keepBare) if (x >= k[0] && x <= k[2] && z >= k[1] && z <= k[3]) return true;
        return false;
    }

    /**
     * The reed pipes the village is named for: under the eaves beside each door hang two short chimes of waxed copper
     * rods on chains (one rod verdigris, one bright), found by dropping from the roof to the first free block.
     */
    private static void reedPipes(BlockPlan plan, Lot l, House.Built b, long s) {
        Dir along = l.door().cw(1);
        int n = 0;
        for (int side = -1; side <= 1; side += 2) {
            for (int off = 2; off <= 3; off++) {
                int x = b.frontX() + along.dx * side * off, z = b.frontZ() + along.dz * side * off;
                int y = b.ridgeY();
                while (y > b.floorY() + 3 && (plan.get(x, y, z) == null || plan.get(x, y, z).isAir())) y--;
                if (y <= b.floorY() + 3) continue;
                // y is the first roof block from above; hang below it if two blocks are free
                if (plan.get(x, y - 1, z) != null && !plan.get(x, y - 1, z).isAir()) continue;
                if (plan.get(x, y - 2, z) != null && !plan.get(x, y - 2, z).isAir()) continue;
                if (y - 2 <= b.floorY() + 1) continue;
                boolean chain = Rand.u(s, side, off) < 0.5;
                if (chain) plan.set(x, y - 1, z, BlockSpec.of("WAXED_COPPER_CHAIN", "axis=y"));
                String rod = (n % 2 == 0) ? "WAXED_OXIDIZED_LIGHTNING_ROD" : "WAXED_LIGHTNING_ROD";
                plan.set(x, chain ? y - 2 : y - 1, z, BlockSpec.of(rod, "facing=down"));
                n++;
                break;
            }
        }
    }

    /** Lamp posts along the pilgrim road through the village, alternating sides every 11 blocks. */
    private void streetLamps(BlockPlan plan, Ground g, long salt) {
        int k = 0;
        for (int z = -287; z >= -376; z -= 11) {
            double sx = streetX(z);
            int side = (k++ % 2 == 0) ? 1 : -1;
            int x = (int) Math.floor(sx + side * 4.6);
            if (nearWay(x, z, 11.5)) continue;
            int y = g.top(x, z) + 1;
            BlockSpec at = plan.get(x, y, z);
            if (at != null && !at.isAir()) continue;
            Props.lampPost(plan, x, y, z, side > 0 ? Dir.WEST : Dir.EAST, "SPRUCE");
        }
    }

    /** A timber gate arch over the road: two posts, a tie beam with lanterns, ribbon banners, flower barrels. */
    private void gate(BlockPlan plan, Ground g, int z, Dir out, long salt) {
        double sx = streetX(z);
        int xl = (int) Math.floor(sx - 4.5), xr = (int) Math.floor(sx + 4.5);
        int y = Math.max(g.top(xl, z), g.top(xr, z)) + 1;
        for (int x : new int[]{xl, xr}) {
            for (int h = g.top(x, z) + 1; h <= y + 5; h++) plan.set(x, h, z, BlockSpec.of("SPRUCE_LOG", "axis=y"));
            plan.set(x, g.top(x, z) + 1, z, BlockSpec.of("MOSSY_COBBLESTONE"));
            plan.set(x, y + 6, z, BlockSpec.of("SPRUCE_SLAB", "type=bottom"));
        }
        for (int x = xl - 1; x <= xr + 1; x++) {
            if (x != xl && x != xr) plan.set(x, y + 5, z, BlockSpec.of("STRIPPED_SPRUCE_LOG", "axis=x"));
            plan.set(x, y + 6, z, BlockSpec.of("BAMBOO_MOSAIC_SLAB", "type=bottom"));
        }
        plan.set(xl - 1, y + 5, z, BlockSpec.of("SPRUCE_STAIRS", "facing=east,half=top,shape=straight"));
        plan.set(xr + 1, y + 5, z, BlockSpec.of("SPRUCE_STAIRS", "facing=west,half=top,shape=straight"));
        // braces
        plan.set(xl + 1, y + 4, z, BlockSpec.of("SPRUCE_STAIRS", "facing=west,half=top,shape=straight"));
        plan.set(xr - 1, y + 4, z, BlockSpec.of("SPRUCE_STAIRS", "facing=east,half=top,shape=straight"));
        int mid = (xl + xr) / 2;
        plan.set(mid - 2, y + 4, z, BlockSpec.of("IRON_CHAIN", "axis=y"));
        plan.set(mid - 2, y + 3, z, BlockSpec.of("LANTERN", "hanging=true"));
        plan.set(mid + 2, y + 4, z, BlockSpec.of("IRON_CHAIN", "axis=y"));
        plan.set(mid + 2, y + 3, z, BlockSpec.of("LANTERN", "hanging=true"));
        plan.set(mid, y + 4, z, BlockSpec.of("YELLOW_WALL_BANNER", "facing=" + out.id()));
        plan.set(mid, y + 4, z - out.dz, BlockSpec.of("LIGHT_BLUE_WALL_BANNER", "facing=" + out.opposite().id()));
        // flower barrels at the post feet
        for (int x : new int[]{xl - 1, xr + 1}) {
            int gy = g.top(x, z + out.dz) + 1;
            plan.set(x, gy, z + out.dz, BlockSpec.of("BARREL", "facing=up,open=false"));
            plan.set(x, gy + 1, z + out.dz, BlockSpec.of("POTTED_RED_TULIP"));
        }
    }

    /** Oaks and birches in loose groups on the outskirts and in gardens, never on roads, lots or fields. */
    /** More homes along the lanes and gardens on the lawns between them, so the village reads as one place. */
    private void infill(BlockPlan plan, Ground g, long salt, List<int[]> keepBare) {
        Infill f = new Infill(plan, g, 62, -330, 74, way, salt, (x, z) -> z > -392 && z < -272 && Math.abs(x + 0.5 - streetX(z)) < 64);
        String[] roofs = {"thatch", "spruce", "thatch", "dark_oak", "thatch"}, walls = {"CALCITE", "WHITE_TERRACOTTA", "DIORITE", "CALCITE", "BIRCH_PLANKS"};
        f.houses(12, new int[][]{{9, 7}, {8, 8}, {10, 7}, {7, 7}}, 2, 3, 2, "COBBLESTONE",
                (pts, s) -> Paths.lay(plan, g, pts, 2.2, Paths.LANE, s), (x0, z0, w, d, G, door, i, s) -> {
                    int v = (int) (Rand.u(s, 1) * 5);
                    Lot l = new Lot("in" + i, x0, z0, w, d, i % 3 == 1 ? 1 : 2, door, roofs[v], walls[(v + i) % 5], i % 2 == 0, i % 2, House.Fit.HOME);
                    Mat plaster = Mat.of(l.plaster());
                    Roofs.Cover roof = l.roof().equals("thatch") ? Roofs.thatch(plaster)
                            : Roofs.shingle(l.roof().equals("spruce") ? "SPRUCE" : "DARK_OAK", plaster);
                    House.Built b = House.build(plan, new House.Spec(x0, z0, w, d, G, l.stories(), door, roof, plaster,
                            l.roof().equals("dark_oak") ? "DARK_OAK_LOG" : "SPRUCE_LOG", "STRIPPED_SPRUCE_LOG", "SPRUCE_PLANKS",
                            l.jetty(), l.chimney(), l.fit(), s));
                    keepBare.add(new int[]{x0 - 2, z0 - 2, x0 + w + 1, z0 + d + 1});
                    frontGarden(plan, g, l, b, G, s + 11);
                    return new int[]{b.frontX(), b.frontZ()};
                });
        f.scatter(12, 3, 9, 14, 0, (x, y, z, i, s) -> CityFill.piece(plan, x, y, z, 3, i));
        f.scatter(6, 3, 12, 20, 1, (x, y, z, i, s) -> Trees.oak(plan, x, y, z, 5 + i % 3, s));
        f.scatter(22, 2, 6, 12, 0, (x, y, z, i, s) -> CityFill.piece(plan, x, y, z, 2, i));
        f.scatter(36, 1, 5, 9, 0, (x, y, z, i, s) -> CityFill.piece(plan, x, y, z, 1, i));
    }

    private void trees(BlockPlan plan, Ground g, long salt, List<int[]> keepBare) {
        double cx = 60, cz = -330;
        int placed = 0;
        for (int i = 0; i < 400 && placed < 34; i++) {
            double a = Rand.u(salt + 70, i) * Math.PI * 2;
            double r = 30 + Rand.u(salt + 71, i) * 58;
            int x = (int) Math.floor(cx + Math.cos(a) * r), z = (int) Math.floor(cz + Math.sin(a) * r);
            // groups: keep only where a coarse noise says "copse"
            if (Rand.patch(salt + 72, x, z, 22) < -0.05) continue;
            if (blocked(plan, g, keepBare, x, z, 4)) continue;
            int y = g.top(x, z);
            if (Rand.u(salt + 73, i) < 0.35) Trees.birch(plan, x, y, z, 6 + (int) (Rand.u(salt + 74, i) * 3), salt + 75 + i);
            else Trees.oak(plan, x, y, z, 5 + (int) (Rand.u(salt + 76, i) * 3), salt + 77 + i);
            keepBare.add(new int[]{x - 1, z - 1, x + 1, z + 1});
            placed++;
        }
    }

    private boolean blocked(BlockPlan plan, Ground g, List<int[]> keepBare, int x, int z, int r) {
        if (nearWay(x, z, 14)) return true;
        for (int[] k : keepBare) if (x >= k[0] - r && x <= k[2] + r && z >= k[1] - r && z <= k[3] + r) return true;
        for (int dx = -r; dx <= r; dx += 2) {
            for (int dz = -r; dz <= r; dz += 2) {
                Ground.Col c = g.col(x + dx, z + dz);
                if (c.roadClass() > 0 && c.roadD() < c.roadHalf() + 2 || c.wet()) return true;
                int y = c.top();
                BlockSpec b = plan.get(x + dx, y, z + dz);
                if (b != null) return true;
                BlockSpec up = plan.get(x + dx, y + 1, z + dz);
                if (up != null && !up.isAir()) return true;
            }
        }
        return false;
    }
}
