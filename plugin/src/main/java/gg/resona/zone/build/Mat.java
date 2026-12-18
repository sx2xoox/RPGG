package gg.resona.zone.build;

import gg.resona.zone.worldgen.BlockSpec;
import gg.resona.zone.worldgen.Dir;
import org.bukkit.Material;

import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * A material family: the full block plus its stair, slab and wall shapes when they exist (null otherwise). Sculpting
 * and building helpers pick the shape they need and fall back to the full block. {@link #of} derives the family from
 * the full block's name and keeps only names the server knows.
 */
public record Mat(String full, String stairs, String slab, String wall) {

    private static final Map<String, Mat> CACHE = new ConcurrentHashMap<>();

    public static Mat of(String full) {
        return CACHE.computeIfAbsent(full.toUpperCase(Locale.ROOT), Mat::derive);
    }

    /** Explicit family (any member may be null). */
    public static Mat of(String full, String stairs, String slab, String wall) {
        return new Mat(full, stairs, slab, wall);
    }

    private static Mat derive(String f) {
        String root = f;
        if (f.equals("BRICKS")) root = "BRICK";
        else if (f.endsWith("_BRICKS")) root = f.substring(0, f.length() - 1);        // STONE_BRICKS -> STONE_BRICK
        else if (f.endsWith("_TILES")) root = f.substring(0, f.length() - 1);    // DEEPSLATE_TILES -> DEEPSLATE_TILE
        else if (f.endsWith("_PLANKS")) root = f.substring(0, f.length() - 7);   // OAK_PLANKS -> OAK
        else if (f.equals("QUARTZ_BLOCK")) root = "QUARTZ";
        else if (f.equals("PURPUR_BLOCK")) root = "PURPUR";
        else if (f.equals("BAMBOO_MOSAIC")) root = "BAMBOO_MOSAIC";
        else if (f.startsWith("WAXED_") && f.endsWith("COPPER") && !f.contains("CUT")) {
            // waxed copper blocks have no shapes of their own; borrow the cut variant's
            root = f.replace("COPPER", "CUT_COPPER");
        } else if (f.equals("COPPER_BLOCK")) root = "CUT_COPPER";
        else if (f.endsWith("_COPPER") && !f.contains("CUT")) root = f.replace("COPPER", "CUT_COPPER");
        String stairs = known(root + "_STAIRS");
        String slab = known(root + "_SLAB");
        String wall = known(root + "_WALL");
        if (f.endsWith("_PLANKS")) wall = null;
        return new Mat(f, stairs, slab, wall);
    }

    private static String known(String name) {
        Material m = Material.matchMaterial(name);
        return m != null ? name : null;   // isBlock() needs the server registry (unit tests); shape names are always blocks
    }

    public BlockSpec block() {
        return full.endsWith("_LEAVES") ? BlockSpec.of(full, "persistent=true") : BlockSpec.of(full);
    }

    /** Stairs, or the full block when the family has none. */
    public BlockSpec stairs(Dir facing, boolean top) {
        return stairs(facing, top, "straight");
    }

    public BlockSpec stairs(Dir facing, boolean top, String shape) {
        if (stairs == null) return block();
        return BlockSpec.of(stairs, "facing=" + facing.id() + ",half=" + (top ? "top" : "bottom") + ",shape=" + shape);
    }

    public BlockSpec slab(boolean top) {
        if (slab == null) return block();
        return BlockSpec.of(slab, "type=" + (top ? "top" : "bottom"));
    }

    /** Wall post, or null when the family has none (callers choose another shape). */
    public BlockSpec wallOrNull() {
        return wall == null ? null : BlockSpec.of(wall);
    }

    public boolean hasStairs() {
        return stairs != null;
    }

    public boolean hasSlab() {
        return slab != null;
    }
}
