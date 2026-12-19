package gg.resona.zone.build.kit;

import gg.resona.zone.build.Mat;
import gg.resona.zone.build.Rand;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;
import gg.resona.zone.worldgen.Dir;

/**
 * Timber-frame houses (docs/WORLD.md §2.4–2.5): a stone plinth course, dark log posts and beams framing plaster
 * panels, windows with shutters and flower boxes, an optional jettied upper storey on corbels, a gable roof (thatch,
 * shingle or tile) with overhanging eaves, an outside chimney stack, and a furnished interior lit by a hanging lantern.
 * Each house is a pure function of its {@link Spec}; the salt varies bays, shutters, boxes and furniture so a street
 * of houses built from one generator never repeats.
 */
public final class House {
    private House() {
    }

    /** Interior fit-out. */
    public enum Fit { HOME, CHIEF, SHOP, SHELTER, BAKERY }

    /**
     * Footprint x0..x0+w-1, z0..z0+d-1 (outer wall faces) standing on ground top {@code ground}; the door is in the
     * middle of the {@code door} side. {@code stories} 1 or 2; {@code jetty} pushes the upper storey out one block on
     * the door and back sides. {@code chimney}: -1 none, 0 left gable, 1 right gable.
     */
    public record Spec(int x0, int z0, int w, int d, int ground, int stories, Dir door, Roofs.Cover roof, Mat plaster,
                       String post, String beam, String floor, boolean jetty, int chimney, Fit fit, long salt, Trim trim) {
        /** Whispering Fields defaults (spruce joinery, cobble plinth). */
        public Spec(int x0, int z0, int w, int d, int ground, int stories, Dir door, Roofs.Cover roof, Mat plaster,
                    String post, String beam, String floor, boolean jetty, int chimney, Fit fit, long salt) {
            this(x0, z0, w, d, ground, stories, door, roof, plaster, post, beam, floor, jetty, chimney, fit, salt, Trim.FIELDS);
        }
    }

    /**
     * Regional joinery: {@code wood} family for doors, shutters, corbels and furniture, {@code plinth} stones dark → light
     * picked by a weathering patch, {@code footing} below the floor, {@code lantern} hanging indoors and by the door,
     * {@code chimney} stack palette (foot, stack, crown) and {@code boxes} potted flowers in the window boxes.
     */
    public record Trim(String wood, String[] plinth, String footing, String lantern, String[] chimney, String[] boxes) {
        public static final Trim FIELDS = new Trim("SPRUCE",
                new String[]{"MOSSY_COBBLESTONE", "COBBLESTONE", "COBBLESTONE", "ANDESITE", "STONE_BRICKS"}, "COBBLESTONE", "LANTERN",
                null, new String[]{"POTTED_RED_TULIP", "POTTED_CORNFLOWER", "POTTED_AZURE_BLUET", "POTTED_DANDELION", "POTTED_ALLIUM"});
    }

    /** Where things ended up. */
    public record Built(int doorX, int doorZ, int frontX, int frontZ, int floorY, int plateY, int ridgeY, int[] inner) {
    }

    /** Plinth stone by a soft weathering patch (clusters of moss and repair, never a per-block checker). */
    private static String plinth(String[] pal, long salt, int x, int y, int z) {
        double p = 0.5 + 0.5 * Rand.patch(salt, x, y, z, 2.4);
        return pal[Math.max(0, Math.min(pal.length - 1, (int) (p * pal.length)))];
    }

    public static Built build(BlockPlan plan, Spec s) {
        int x1 = s.x0() + s.w() - 1, z1 = s.z0() + s.d() - 1;
        int G = s.ground();
        long salt = s.salt();
        boolean doorOnZ = s.door() == Dir.NORTH || s.door() == Dir.SOUTH;   // door on a wall facing north/south
        // foundation: floor slab of stone under the walls, planks inside; clear the volume
        for (int x = s.x0(); x <= x1; x++) {
            for (int z = s.z0(); z <= z1; z++) {
                boolean edge = x == s.x0() || x == x1 || z == s.z0() || z == z1;
                plan.set(x, G, z, edge ? BlockSpec.of(plinth(s.trim().plinth(), salt, x, G, z)) : BlockSpec.of(s.floor()));
                plan.set(x, G - 1, z, BlockSpec.of(s.trim().footing()));
                plan.set(x, G - 2, z, BlockSpec.of(s.trim().footing()));
                for (int y = G + 1; y <= G + 4 * s.stories() + 1; y++) plan.setIfAbsent(x, y, z, BlockSpec.AIR);
            }
        }
        int plate = G;
        int[] box = {s.x0(), s.z0(), x1, z1};
        for (int st = 0; st < s.stories(); st++) {
            int base = G + 1 + st * 4;     // first wall row of this storey
            int[] b = box.clone();
            if (st == 1 && s.jetty()) {
                if (doorOnZ) {
                    b[1]--;
                    b[3]++;
                } else {
                    b[0]--;
                    b[2]++;
                }
                jettyFloor(plan, s, box, b, base - 1, doorOnZ);
            }
            storey(plan, s, b, base, st, doorOnZ);
            plate = base + 3;
            box = b;
        }
        // roof: ridge along the long axis of the top storey
        int bw = box[2] - box[0] + 1, bd = box[3] - box[1] + 1;
        boolean alongX = bw >= bd;
        Roofs.Result r = Roofs.gable(plan, box[0], box[1], box[2], box[3], plate, alongX, 1, s.roof(), salt + 3);
        // gable windows
        int midA = alongX ? (box[1] + box[3]) / 2 : (box[0] + box[2]) / 2;
        for (int end = 0; end < 2; end++) {
            int ax = alongX ? (end == 0 ? box[0] : box[2]) : midA;
            int az = alongX ? midA : (end == 0 ? box[1] : box[3]);
            if (r.ridgeY() - plate >= 3) {
                plan.set(ax, plate + 2, az, BlockSpec.of("GLASS_PANE"));
                plan.set(ax, plate + 1, az, BlockSpec.of(s.beam(), "axis=" + (alongX ? "z" : "x")));
            }
        }
        // chimney stack outside one gable end
        if (s.chimney() >= 0) {
            int off = alongX ? (s.chimney() == 0 ? box[0] - 1 : box[2] + 1) : (s.chimney() == 0 ? box[1] - 1 : box[3] + 1);
            int cx = alongX ? off : midA + 1, cz = alongX ? midA + 1 : off;
            if (s.trim().chimney() == null) Roofs.chimney(plan, cx, cz, G, r.ridgeY() + 1, salt + 5);
            else Roofs.chimney(plan, cx, cz, G, r.ridgeY() + 1, salt + 5, s.trim().chimney());
        }
        // door, step, lantern and hood
        int dx = doorOnZ ? (s.x0() + x1) / 2 : (s.door() == Dir.WEST ? s.x0() : x1);
        int dz = doorOnZ ? (s.door() == Dir.NORTH ? s.z0() : z1) : (s.z0() + z1) / 2;
        door(plan, s, dx, G + 1, dz);
        // the ground-floor window pass also ran over the door bay: drop its sill box (a closed top trapdoor at foot
        // height) and flower from the doorstep, or the door is blocked (walk check, fields critique)
        for (int h = 0; h <= 1; h++) {
            int ox = dx + s.door().dx, oy = G + 1 + h, oz = dz + s.door().dz;
            BlockSpec at = plan.get(ox, oy, oz);
            if (at != null && (at.material().endsWith("_TRAPDOOR") || at.material().startsWith("POTTED_")
                    || at.material().equals("FLOWERING_AZALEA") || at.material().equals("AZALEA"))) plan.remove(ox, oy, oz);
        }
        Dir along = s.door().cw(1);
        Props.wallLantern(plan, dx + along.dx, G + 3, dz + along.dz, s.door(), s.trim().wood(), s.trim().lantern());
        int fx = dx + s.door().dx, fz = dz + s.door().dz;
        plan.set(fx, G + 4, fz, Mat.of(s.beam().replace("STRIPPED_", "").replace("_LOG", "_PLANKS")).slab(true));
        interior(plan, s, G, s.stories() == 2 ? G + 4 : -1, doorOnZ, dx, dz);
        return new Built(dx, dz, fx, fz, G + 1, plate, r.ridgeY(), new int[]{s.x0() + 1, s.z0() + 1, x1 - 1, z1 - 1});
    }

    // ------------------------------------------------------------------ walls

    private static void storey(BlockPlan plan, Spec s, int[] b, int base, int st, boolean doorOnZ) {
        int x0 = b[0], z0 = b[1], x1 = b[2], z1 = b[3];
        long salt = s.salt() + st * 101;
        for (int side = 0; side < 4; side++) {
            Dir out = Dir.values()[side];
            int len = (out == Dir.NORTH || out == Dir.SOUTH) ? x1 - x0 + 1 : z1 - z0 + 1;
            boolean[] post = posts(len);
            for (int i = 0; i < len; i++) {
                int x, z;
                switch (out) {
                    case NORTH -> { x = x0 + i; z = z0; }
                    case SOUTH -> { x = x0 + i; z = z1; }
                    case WEST -> { x = x0; z = z0 + i; }
                    default -> { x = x1; z = z0 + i; }
                }
                boolean corner = i == 0 || i == len - 1;
                String axisAlong = (out == Dir.NORTH || out == Dir.SOUTH) ? "x" : "z";
                for (int h = 0; h < 4; h++) {
                    int y = base + h;
                    BlockSpec spec;
                    if (corner || post[i]) {
                        spec = h == 3 ? BlockSpec.of(s.beam(), "axis=" + axisAlong) : BlockSpec.of(s.post(), "axis=y");
                        if (corner) spec = BlockSpec.of(s.post(), "axis=y");
                    } else if (h == 3) {
                        spec = BlockSpec.of(s.beam(), "axis=" + axisAlong);
                    } else if (h == 0 && st == 0) {
                        spec = BlockSpec.of(plinth(s.trim().plinth(), salt, x, y, z));
                    } else if (h == 1 && window(post, i, len)) {
                        spec = BlockSpec.of("GLASS_PANE");
                    } else {
                        spec = s.plaster().block();
                    }
                    plan.set(x, y, z, spec);
                }
                // shutters and boxes beside / under windows (outside)
                if (!corner && !post[i] && window(post, i, len)) {
                    int ox = x + out.dx, oz = z + out.dz;
                    boolean leftEdge = !window(post, i - 1, len), rightEdge = !window(post, i + 1, len);
                    Dir along = out.cw(1);
                    if (leftEdge && Rand.u(salt + 7, x, z) < 0.75) {
                        plan.setIfAbsent(ox - along.dx, base + 1, oz - along.dz,
                                BlockSpec.of(s.trim().wood() + "_TRAPDOOR", "facing=" + out.id() + ",half=bottom,open=true"));
                    }
                    if (rightEdge && Rand.u(salt + 8, x, z) < 0.75) {
                        plan.setIfAbsent(ox + along.dx, base + 1, oz + along.dz,
                                BlockSpec.of(s.trim().wood() + "_TRAPDOOR", "facing=" + out.id() + ",half=bottom,open=true"));
                    }
                    if (Rand.u(salt + 9, x / 3, z / 3) < 0.5) {
                        plan.setIfAbsent(ox, base, oz, BlockSpec.of(s.trim().wood() + "_TRAPDOOR", "facing=" + out.id() + ",half=top,open=false"));
                        String[] fl = s.trim().boxes();
                        plan.setIfAbsent(ox, base + 1, oz, BlockSpec.of(fl[(int) (Rand.u(salt + 10, x, z) * fl.length)]));
                    }
                }
            }
        }
        // floor beams of the upper storey (interior planks), ceiling of this storey
        if (st == 0 && s.stories() == 2) {
            for (int x = s.x0() + 1; x < s.x0() + s.w() - 1; x++) {
                for (int z = s.z0() + 1; z < s.z0() + s.d() - 1; z++) plan.set(x, base + 3, z, BlockSpec.of(s.floor()));
            }
        }
    }

    /** Posts at the corners and every 3–4 blocks, symmetric. */
    private static boolean[] posts(int len) {
        boolean[] p = new boolean[len];
        p[0] = p[len - 1] = true;
        int inner = len - 2;
        int bays = Math.max(1, (int) Math.round(inner / 3.5));
        for (int k = 1; k < bays; k++) p[(int) Math.round(k * (len - 1) / (double) bays)] = true;
        return p;
    }

    /** Window cells: the middle one or two cells of each bay at least 2 wide. */
    private static boolean window(boolean[] post, int i, int len) {
        if (i <= 0 || i >= len - 1 || post[i]) return false;
        int a = i, b = i;
        while (a > 0 && !post[a - 1]) a--;
        while (b < len - 1 && !post[b + 1]) b++;
        int w = b - a + 1;
        if (w < 2) return false;
        int mid0 = a + (w - 1) / 2, mid1 = a + w / 2;
        return i == mid0 || i == mid1;
    }

    private static void jettyFloor(BlockPlan plan, Spec s, int[] in, int[] out, int y, boolean doorOnZ) {
        for (int x = out[0]; x <= out[2]; x++) {
            for (int z = out[1]; z <= out[3]; z++) {
                boolean inside = x >= in[0] && x <= in[2] && z >= in[1] && z <= in[3];
                if (inside) continue;
                plan.set(x, y, z, BlockSpec.of(s.beam(), "axis=" + (doorOnZ ? "x" : "z")));
                // corbels under the overhang at every other block
                Dir o = doorOnZ ? (z < in[1] ? Dir.NORTH : Dir.SOUTH) : (x < in[0] ? Dir.WEST : Dir.EAST);
                if (((doorOnZ ? x : z) & 1) == 0) {
                    plan.set(x, y - 1, z, BlockSpec.of(s.trim().wood() + "_STAIRS", "facing=" + o.opposite().id() + ",half=top,shape=straight"));
                }
            }
        }
    }

    private static void door(BlockPlan plan, Spec s, int x, int y, int z) {
        Dir face = s.door();
        String hinge = Rand.u(s.salt() + 11, x, z) < 0.5 ? "left" : "right";
        plan.set(x, y, z, BlockSpec.of(s.trim().wood() + "_DOOR", "facing=" + face.opposite().id() + ",half=lower,hinge=" + hinge + ",open=false"));
        plan.set(x, y + 1, z, BlockSpec.of(s.trim().wood() + "_DOOR", "facing=" + face.opposite().id() + ",half=upper,hinge=" + hinge + ",open=false"));
        plan.set(x, y + 2, z, BlockSpec.of(s.beam(), "axis=" + (face == Dir.NORTH || face == Dir.SOUTH ? "x" : "z")));
        // clear a step outside
        plan.setIfAbsent(x + face.dx, y, z + face.dz, BlockSpec.AIR);
        plan.setIfAbsent(x + face.dx, y + 1, z + face.dz, BlockSpec.AIR);
    }

    // ------------------------------------------------------------------ interior

    private static void interior(BlockPlan plan, Spec s, int G, int upper, boolean doorOnZ, int dx, int dz) {
        int ix0 = s.x0() + 1, iz0 = s.z0() + 1, ix1 = s.x0() + s.w() - 2, iz1 = s.z0() + s.d() - 2;
        long salt = s.salt() + 31;
        int y = G + 1;
        // keep the door's inner cell free
        int inX = dx - s.door().dx, inZ = dz - s.door().dz;
        java.util.function.BiPredicate<Integer, Integer> free = (x, z) -> !(Math.abs(x - inX) <= 1 && Math.abs(z - inZ) <= 1)
                && plan.get(x, y, z) != null && plan.get(x, y, z).isAir();
        // the back wall (opposite the door) and the two side walls
        Dir back = s.door().opposite();
        // rug
        int cx = (ix0 + ix1) / 2, cz = (iz0 + iz1) / 2;
        String[] rugs = {"RED_CARPET", "BROWN_CARPET", "GREEN_CARPET", "LIGHT_GRAY_CARPET", "YELLOW_CARPET"};
        String rug = rugs[(int) (Rand.u(salt, 1) * rugs.length)];
        for (int x = cx - 1; x <= cx + 1; x++) for (int z = cz - 1; z <= cz + 1; z++) if (free.test(x, z)) plan.set(x, y, z, BlockSpec.of(rug));
        // hanging lantern from the ceiling
        int ceil = upper > 0 ? upper - 1 : G + 3;
        plan.set(cx, ceil, cz, BlockSpec.of(s.trim().lantern(), "hanging=true"));
        if (upper < 0) {
            // tie beam carrying the lantern in a single-storey house
            for (int x = ix0; x <= ix1 && doorOnZ; x++) plan.set(x, G + 4, cz, BlockSpec.of(s.beam(), "axis=x"));
            for (int z = iz0; z <= iz1 && !doorOnZ; z++) plan.set(cx, G + 4, z, BlockSpec.of(s.beam(), "axis=z"));
            plan.set(cx, G + 3, cz, BlockSpec.of("IRON_CHAIN", "axis=y"));
            plan.set(cx, G + 2, cz, BlockSpec.of(s.trim().lantern(), "hanging=true"));
        }
        // furniture along the walls (cells next to walls, away from the door)
        java.util.List<int[]> wallCells = new java.util.ArrayList<>();
        for (int x = ix0; x <= ix1; x++) {
            wallCells.add(new int[]{x, iz0, 0});
            wallCells.add(new int[]{x, iz1, 2});
        }
        for (int z = iz0 + 1; z < iz1; z++) {
            wallCells.add(new int[]{ix0, z, 3});
            wallCells.add(new int[]{ix1, z, 1});
        }
        String[] kit = switch (s.fit()) {
            case SHOP -> new String[]{"BARREL", "BARREL", "SHELF", "CRAFTING_TABLE", "BARREL", "SHELF", "CHEST", "SHELF"};
            case BAKERY -> new String[]{"SMOKER", "FURNACE", "BARREL", "SHELF", "HAY_BLOCK", "BARREL", "SHELF", "COMPOSTER"};
            case SHELTER -> new String[]{"BED", "BED", "BARREL", "BED", "CRAFTING_TABLE", "BARREL", "BED", "LECTERN"};
            case CHIEF -> new String[]{"BOOKSHELF", "BOOKSHELF", "LECTERN", "CHEST", "BARREL", "BOOKSHELF", "POT", "CARTOGRAPHY_TABLE"};
            // homes cook over a hearth pot (a cauldron): furnaces are ticking block entities, kept for the bakery
            default -> new String[]{"BED", "CHEST", "CAULDRON", "BARREL", "CRAFTING_TABLE", "SHELF", "POT", "COMPOSTER"};
        };
        int k = (int) (Rand.u(salt, 3) * 5);
        boolean bed = false;
        for (int[] c : wallCells) {
            if (!free.test(c[0], c[1])) continue;
            if (Rand.u(salt + 4, c[0], c[1]) < 0.45) continue;
            Dir inward = Dir.values()[(c[2] + 2) % 4];   // 0 north wall -> faces south
            String item = kit[k++ % kit.length];
            switch (item) {
                case "BED" -> {
                    if (bed && s.fit() != Fit.SHELTER) break;
                    // bed foot toward the room
                    int hx = c[0], hz = c[1], fx = hx + inward.dx, fz = hz + inward.dz;
                    if (!free.test(fx, fz)) break;
                    String col = s.fit() == Fit.SHELTER ? "BROWN_BED" : (Rand.u(salt + 5, hx, hz) < 0.5 ? "RED_BED" : "LIGHT_BLUE_BED");
                    plan.set(hx, y, hz, BlockSpec.of(col, "facing=" + inward.opposite().id() + ",part=head,occupied=false"));
                    plan.set(fx, y, fz, BlockSpec.of(col, "facing=" + inward.opposite().id() + ",part=foot,occupied=false"));
                    bed = true;
                }
                case "SHELF" -> plan.set(c[0], y + 1, c[1], BlockSpec.of(s.trim().wood() + "_SHELF", "facing=" + inward.id()));
                case "POT" -> plan.set(c[0], y, c[1], BlockSpec.of("DECORATED_POT", "facing=" + inward.id()));
                case "BARREL" -> plan.set(c[0], y, c[1], BlockSpec.of("BARREL", "facing=up,open=false"));
                case "CHEST" -> plan.set(c[0], y, c[1], BlockSpec.of("CHEST", "facing=" + inward.id() + ",type=single"));
                case "FURNACE", "SMOKER" -> plan.set(c[0], y, c[1], BlockSpec.of(item, "facing=" + inward.id() + ",lit=false"));
                case "LECTERN" -> plan.set(c[0], y, c[1], BlockSpec.of("LECTERN", "facing=" + inward.id()));
                case "HAY_BLOCK" -> plan.set(c[0], y, c[1], BlockSpec.of("HAY_BLOCK", "axis=y"));
                case "COMPOSTER" -> plan.set(c[0], y, c[1], BlockSpec.of("COMPOSTER", "level=4"));
                default -> plan.set(c[0], y, c[1], BlockSpec.of(item));
            }
        }
        // table and two stools by the window side
        int tx = cx + (doorOnZ ? 2 : 0), tz = cz + (doorOnZ ? 0 : 2);
        if (tx <= ix1 - 1 && tz <= iz1 - 1 && free.test(tx, tz)) {
            plan.set(tx, y, tz, BlockSpec.of(s.trim().wood() + "_FENCE"));
            plan.set(tx, y + 1, tz, BlockSpec.of(s.trim().wood() + "_PRESSURE_PLATE"));
            Dir a = doorOnZ ? Dir.NORTH : Dir.WEST;
            if (free.test(tx + a.dx, tz + a.dz)) plan.set(tx + a.dx, y, tz + a.dz, BlockSpec.of(s.trim().wood() + "_STAIRS", "facing=" + a.id() + ",half=bottom,shape=straight"));
            if (free.test(tx - a.dx, tz - a.dz)) plan.set(tx - a.dx, y, tz - a.dz, BlockSpec.of(s.trim().wood() + "_STAIRS", "facing=" + a.opposite().id() + ",half=bottom,shape=straight"));
        }
        // upper storey: ladder in a corner, a bed and a lantern
        if (upper > 0) {
            int lx = ix0, lz = iz0;
            if (s.door() == Dir.NORTH && Math.abs(lx - inX) <= 1) lx = ix1;
            for (int yy = y; yy <= upper; yy++) {
                plan.set(lx, yy, lz, BlockSpec.of("LADDER", "facing=" + (doorOnZ ? "south" : "east")));
            }
            plan.set(lx, upper + 1, lz, BlockSpec.AIR);
            int ux = ix1 - (lx == ix1 ? 2 : 0), uz = iz1;
            plan.set(ux, upper + 1, uz, BlockSpec.of("WHITE_BED", "facing=" + (doorOnZ ? "south" : "east") + ",part=head,occupied=false"));
            plan.set(ux - (doorOnZ ? 0 : 1), upper + 1, uz - (doorOnZ ? 1 : 0),
                    BlockSpec.of("WHITE_BED", "facing=" + (doorOnZ ? "south" : "east") + ",part=foot,occupied=false"));
            plan.set(cx, upper + 1, cz, BlockSpec.of(rug));
            plan.set(ix0 + 1, upper + 1, iz1, BlockSpec.of("BARREL", "facing=up,open=false"));
        }
    }
}
