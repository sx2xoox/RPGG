package gg.resona.zone.build.kit;

import gg.resona.zone.build.Rand;
import gg.resona.zone.build.sculpt.Forms;
import gg.resona.zone.build.sculpt.Frame;
import gg.resona.zone.build.sculpt.Sculpture;
import gg.resona.zone.build.sculpt.Sdf;
import gg.resona.zone.build.sculpt.Sdfs;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;
import gg.resona.zone.worldgen.Dir;

/**
 * Small sculpted figures for landmarks (frozen choirs, mourners, pilgrims): a robed, hooded body authored at a local
 * height of about 6 units (u forward, v up, w right) and built at any size through the frame's scale. Shapes stay
 * big and simple so they still read at block resolution from 20+ blocks away: a robe flaring to the ground, sloped
 * shoulders, a hood round a small face, arms bent forward. Parts: {@code robe}, {@code hood}, {@code face},
 * {@code book} (held in front) and {@code song} (a crystal of breath rising from the mouth), so the skin can paint
 * them apart.
 */
public final class Figures {
    private Figures() {
    }

    public enum Pose {
        /** Book held open at the chest in both hands, head lifted. */
        SINGING,
        /** Right arm raised high (a conductor's beat), left hand at the waist. */
        CONDUCTING
    }

    /**
     * Adds one robed figure to {@code s}. {@code lift} tilts the head back (0 = level, 1 = face to the sky),
     * {@code sway} leans the whole body sideways a little (−1..1) so a row of figures is not a row of clones.
     */
    public static void robed(Sculpture s, Frame f, Pose pose, double lift, double sway, boolean song, long salt) {
        double sw = sway * 0.35;
        double bulk = 0.92 + Rand.u(salt, 1) * 0.16;
        // robe: a cone flaring to the ground, the hem slightly forward-heavy, folds pushed in by a soft displacement
        Sdf robe = Sdfs.smooth(0.8,
                Sdfs.cone(0, -0.6, 0, 0.1, 3.7, sw * 0.6, 1.55 * bulk, 0.95 * bulk),
                Forms.ellipsoid(new double[]{0.05, 3.75, sw * 0.7}, new double[]{0, 1, 0}, 0.8, new double[]{0, 0, 1}, 1.2 * bulk, 0.85));
        robe = Sdfs.displace(robe, salt + 2, 0.18, 1.3);
        s.add("robe", f.wrap(robe), f.bounds(-2.2, -0.8, -2.2, 2.2, 4.8, 2.2), 0);
        // head: tilted back by lift, a hood round it open at the front
        double hu = 0.15 - 0.15 * lift, hv = 5.0, hw = sw;
        double r = 0.62;
        s.add("face", f.wrap(Sdfs.sphere(hu, hv, hw, r)), f.bounds(hu - 1, hv - 1, hw - 1, hu + 1, hv + 1, hw + 1), 0.2);
        double fu = Math.cos(lift * 1.1), fv = Math.sin(lift * 1.1);     // face direction in the u-v plane
        Sdf cowl = Sdfs.ellipsoid(hu - 0.22 * fu, hv + 0.1, hw, 0.9, 0.95, 0.85);
        Sdf open = Sdfs.sphere(hu + fu * 0.85, hv + fv * 0.85, hw, 0.62);
        Sdf face = Sdfs.sphere(hu, hv, hw, r + 0.05);
        Sdf hood = (u, v, w) -> Math.max(Math.max(cowl.d(u, v, w), -open.d(u, v, w)), -face.d(u, v, w));
        s.add("hood", f.wrap(hood), f.bounds(hu - 1.5, hv - 1.3, hw - 1.3, hu + 1.3, hv + 1.3, hw + 1.3), 0.5);
        // arms
        double sv = 4.1;
        if (pose == Pose.SINGING) {
            for (int side : new int[]{-1, 1}) {
                double[] sh = {0.05, sv, side * 0.95 + sw};
                double[] el = {0.45, 3.2, side * 0.95 + sw};
                double[] ha = {1.1, 3.55, side * 0.42 + sw};
                s.add("robe", f.wrap(Sdfs.capsule(sh[0], sh[1], sh[2], el[0], el[1], el[2], 0.42)), f.bounds(-0.6, 2.6, -1.8, 1.8, 4.6, 1.8), 0.4);
                s.add("robe", f.wrap(Sdfs.capsule(el[0], el[1], el[2], ha[0], ha[1], ha[2], 0.36)), f.bounds(-0.6, 2.6, -1.8, 1.8, 4.6, 1.8), 0.3);
            }
            // the open hymn book, tilted up toward the face
            Sdf book = Sdfs.box(1.35, 3.75, sw, 0.12, 0.42, 0.62, 0.02);
            s.add("book", f.wrap(book), f.bounds(0.8, 3.0, -1.2 + sw, 1.9, 4.5, 1.2 + sw), 0);
        } else {
            double[] sh = {0.0, sv, 0.95 + sw}, el = {0.25, 5.1, 1.35 + sw}, ha = {0.55, 6.4, 1.15 + sw};
            s.add("robe", f.wrap(Sdfs.capsule(sh[0], sh[1], sh[2], el[0], el[1], el[2], 0.42)), f.bounds(-0.8, 3.4, 0, 1.4, 6.0, 2.2), 0.4);
            s.add("robe", f.wrap(Sdfs.capsule(el[0], el[1], el[2], ha[0], ha[1], ha[2], 0.34)), f.bounds(-0.6, 4.4, 0, 1.4, 7.2, 2.2), 0.3);
            s.add("book", f.wrap(Sdfs.capsule(ha[0], ha[1], ha[2], ha[0] + 0.5, ha[1] + 1.1, ha[2] - 0.2, 0.12)),
                    f.bounds(0, 6, 0, 1.6, 8.2, 2), 0);   // the baton
            double[] lsh = {0.0, sv, -0.95 + sw}, lel = {0.35, 3.1, -1.15 + sw}, lha = {0.75, 2.7, -0.55 + sw};
            s.add("robe", f.wrap(Sdfs.capsule(lsh[0], lsh[1], lsh[2], lel[0], lel[1], lel[2], 0.42)), f.bounds(-0.8, 2.2, -2.2, 1.4, 4.6, 0), 0.4);
            s.add("robe", f.wrap(Sdfs.capsule(lel[0], lel[1], lel[2], lha[0], lha[1], lha[2], 0.36)), f.bounds(-0.6, 2.2, -2.2, 1.4, 4.0, 0), 0.3);
        }
        if (song) {
            // the last note, frozen as it left the mouth: a slim crystal rising up and forward from the face
            double[] a = {hu + fu * 0.9, hv + fv * 0.6, hw};
            double[] b = {a[0] + fu * 0.9 + 0.2, a[1] + 1.7 + fv * 0.5, a[2] + (Rand.u(salt, 3) - 0.5) * 0.6};
            s.add("song", f.wrap(Forms.crystal(a, b, 0.38, 0.5, Rand.u(salt, 4) * 3)),
                    f.bounds(a[0] - 1, a[1] - 1, a[2] - 1, b[0] + 1, b[1] + 1, b[2] + 1), 0);
        }
    }

    // ------------------------------------------------------------------ carved (hand-voxel) figures

    /** Poses of the hand-carved figure. */
    public enum Carve {
        /** Open book held at the chest, sleeves forward. */
        BOOK,
        /** Hands folded at the chest, the last note frozen at the lips. */
        CLASPED,
        /** A child singer, four blocks tall, hands folded. */
        CHILD,
        /** The choirmaster: taller, right arm raised with the baton, left hand forward. */
        CONDUCTOR
    }

    /**
     * A robed, hooded figure carved block by block, facing {@code F}, standing on the floor cell below {@code y}.
     * Built by hand rather than voxelised from an SDF because at 4–7 blocks an SDF figure dissolves into a lump; here
     * every block has a job: a flared hem (stairs), a straight robe, sleeves (upside-down stairs) holding a book
     * (trapdoor plate), snow-white sloped shoulders (stairs), a pale face in a dark blue-ice hood with a pointed cowl.
     * Value runs dark at the hem (blue ice, frozen to the floor) to light at the shoulders and face (snow, calcite),
     * so the figure reads as a person from 60 blocks and as a frozen one from 5. {@code tall} adds one robe row;
     * {@code coat} paints the robe rime-white instead of packed ice; {@code song} grows an ice crystal at the lips.
     */
    public static void carved(BlockPlan plan, int x, int y, int z, Dir F, Carve pose, boolean tall, boolean coat, boolean song, long salt) {
        Dir B = F.opposite(), R = F.cw(1), L = F.cw(3);
        String body = coat ? "SNOW_BLOCK" : "PACKED_ICE";
        BlockSpec hem = BlockSpec.of("BLUE_ICE");
        BlockSpec flare = BlockSpec.of("PACKED_ICE_BRICK_STAIRS", "facing=" + B.id() + ",half=bottom");
        BlockSpec hood = BlockSpec.of("BLUE_ICE");
        BlockSpec face = BlockSpec.of(Rand.u(salt, 7) < 0.5 ? "CALCITE" : "POLISHED_DIORITE");
        if (pose == Carve.CHILD) {
            put(plan, x, y, z, F, R, 0, 0, 0, hem);
            put(plan, x, y, z, F, R, 1, 0, 0, flare);
            put(plan, x, y, z, F, R, -1, 0, 0, BlockSpec.of("PACKED_ICE_BRICK_STAIRS", "facing=" + F.id() + ",half=bottom"));
            put(plan, x, y, z, F, R, 0, 1, 0, BlockSpec.of("PACKED_ICE_BRICK_STAIRS", "facing=" + L.id() + ",half=bottom"));
            put(plan, x, y, z, F, R, 0, -1, 0, BlockSpec.of("PACKED_ICE_BRICK_STAIRS", "facing=" + R.id() + ",half=bottom"));
            put(plan, x, y, z, F, R, 0, 0, 1, BlockSpec.of(body));
            put(plan, x, y, z, F, R, 1, 0, 1, BlockSpec.of("PACKED_ICE_BRICK_WALL", "up=true"));
            put(plan, x, y, z, F, R, 0, 1, 1, BlockSpec.of("SNOW_BRICK_STAIRS", "facing=" + L.id() + ",half=bottom"));
            put(plan, x, y, z, F, R, 0, -1, 1, BlockSpec.of("SNOW_BRICK_STAIRS", "facing=" + R.id() + ",half=bottom"));
            put(plan, x, y, z, F, R, 0, 0, 2, face);
            put(plan, x, y, z, F, R, -1, 0, 2, hood);
            put(plan, x, y, z, F, R, 0, 0, 3, BlockSpec.of("PACKED_ICE_BRICK_STAIRS", "facing=" + B.id() + ",half=bottom"));
            put(plan, x, y, z, F, R, -1, 0, 3, BlockSpec.of("PACKED_ICE_BRICK_SLAB", "type=bottom"));
            if (song) put(plan, x, y, z, F, R, 1, 0, 2, BlockSpec.of("ICE_CRYSTAL", "facing=" + F.id() + ",waterlogged=false"));
            return;
        }
        int rows = pose == Carve.CONDUCTOR ? 2 : tall ? 2 : 1;
        // hem: dark blue ice frozen to the floor, the front flared out in stairs
        for (int r = -1; r <= 1; r++) {
            put(plan, x, y, z, F, R, -1, r, 0, hem);
            put(plan, x, y, z, F, R, 0, r, 0, hem);
            put(plan, x, y, z, F, R, 1, r, 0, flare);
        }
        // the robe falling straight, the back corners a step narrower above the hem
        for (int k = 1; k <= rows; k++) {
            for (int r = -1; r <= 1; r++) {
                for (int f = -1; f <= 0; f++) {
                    boolean corner = f == -1 && r != 0 && k == rows && Rand.u(salt, k, r) < 0.5;
                    put(plan, x, y, z, F, R, f, r, k, corner ? BlockSpec.of("PACKED_ICE_BRICK_STAIRS",
                            "facing=" + (r > 0 ? L : R).id() + ",half=bottom") : BlockSpec.of(k == 1 && !coat ? "PACKED_ICE" : body));
                }
            }
        }
        int a = rows + 1;     // arms row (chest)
        for (int r = -1; r <= 1; r++) for (int f = -1; f <= 0; f++) put(plan, x, y, z, F, R, f, r, a, BlockSpec.of(body));
        BlockSpec sleeve = BlockSpec.of("PACKED_ICE_BRICK_STAIRS", "facing=" + B.id() + ",half=top");
        switch (pose) {
            case BOOK -> {
                put(plan, x, y, z, F, R, 1, -1, a, sleeve);
                put(plan, x, y, z, F, R, 1, 1, a, sleeve);
                put(plan, x, y, z, F, R, 1, 0, a, BlockSpec.of("SPRUCE_TRAPDOOR", "facing=" + B.id() + ",half=top,open=false"));
                // icicles under the sleeves, never a pair of the same length
                int len = 1 + (int) (Rand.u(salt, 3) * 2);
                Frost.icicle(plan, wx(x, F, R, 1, -1), y + a - 1, wz(z, F, R, 1, -1), len);
                if (Rand.u(salt, 4) < 0.6) Frost.icicle(plan, wx(x, F, R, 1, 1), y + a - 1, wz(z, F, R, 1, 1), 3 - len);
            }
            case CLASPED -> put(plan, x, y, z, F, R, 1, 0, a, sleeve);
            case CONDUCTOR -> {
                put(plan, x, y, z, F, R, 1, -1, a, sleeve);
                Frost.icicle(plan, wx(x, F, R, 1, -1), y + a - 1, wz(z, F, R, 1, -1), 2);
            }
            default -> {
            }
        }
        // shoulders: sloped, snow lying on them
        int s = a + 1;
        put(plan, x, y, z, F, R, 0, 0, s, BlockSpec.of(body));
        put(plan, x, y, z, F, R, -1, 0, s, BlockSpec.of(body));
        for (int f = -1; f <= 0; f++) {
            put(plan, x, y, z, F, R, f, 1, s, BlockSpec.of("SNOW_BRICK_STAIRS", "facing=" + L.id() + ",half=bottom"));
            put(plan, x, y, z, F, R, f, -1, s, BlockSpec.of("SNOW_BRICK_STAIRS", "facing=" + R.id() + ",half=bottom"));
        }
        if (pose == Carve.CONDUCTOR) {
            // the right arm raised beside the head for the next beat, baton in the fist
            put(plan, x, y, z, F, R, 0, 1, s, BlockSpec.of(body));
            put(plan, x, y, z, F, R, 0, 1, s + 1, BlockSpec.of("PACKED_ICE_BRICK_WALL", "up=true"));
            put(plan, x, y, z, F, R, 0, 1, s + 2, BlockSpec.of("PACKED_ICE_BRICK_WALL", "up=true"));
            put(plan, x, y, z, F, R, 0, 1, s + 3, BlockSpec.of("CALCITE_WALL", "up=true"));
            put(plan, x, y, z, F, R, 0, 1, s + 4, BlockSpec.of("IRON_CHAIN", "axis=y"));
        }
        // head: pale face framed by the hood, which falls behind it a block wide each side
        int h = s + 1;
        put(plan, x, y, z, F, R, 0, 0, h, face);
        for (int r = -1; r <= 1; r++) put(plan, x, y, z, F, R, -1, r, h, hood);
        if (song) put(plan, x, y, z, F, R, 1, 0, h, BlockSpec.of("ICE_CRYSTAL", "facing=" + F.id() + ",waterlogged=false"));
        // cowl: a brow over the face, the peak behind, sloping to the sides
        put(plan, x, y, z, F, R, 0, 0, h + 1, BlockSpec.of("PACKED_ICE_BRICK_SLAB", "type=bottom"));
        put(plan, x, y, z, F, R, -1, 0, h + 1, hood);
        put(plan, x, y, z, F, R, -1, 1, h + 1, BlockSpec.of("PACKED_ICE_BRICK_STAIRS", "facing=" + L.id() + ",half=bottom"));
        put(plan, x, y, z, F, R, -1, -1, h + 1, BlockSpec.of("PACKED_ICE_BRICK_STAIRS", "facing=" + R.id() + ",half=bottom"));
        if (Rand.u(salt, 5) < 0.5) put(plan, x, y, z, F, R, -1, 0, h + 2, BlockSpec.of("PACKED_ICE_BRICK_SLAB", "type=bottom"));
    }

    /** Footprint half-extents of a carved figure (for spacing checks): forward, back, side. */
    public static final int CARVED_REACH = 2;

    private static int wx(int x, Dir F, Dir R, int f, int r) {
        return x + F.dx * f + R.dx * r;
    }

    private static int wz(int z, Dir F, Dir R, int f, int r) {
        return z + F.dz * f + R.dz * r;
    }

    private static void put(BlockPlan plan, int x, int y, int z, Dir F, Dir R, int f, int r, int v, BlockSpec b) {
        plan.set(wx(x, F, R, f, r), y + v, wz(z, F, R, f, r), b);
    }
}
