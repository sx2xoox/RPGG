package gg.resona.zone.worldgen;

/** Default block states for palette materials, chosen from the material name. */
public final class States {
    private States() {
    }

    /** A standing block: logs/pillars vertical, rods/clusters pointing up, bulbs lit. */
    public static BlockSpec upright(String material) {
        String m = material.toUpperCase(java.util.Locale.ROOT);
        if (m.endsWith("_SLAB")) return BlockSpec.of(m, "type=bottom");
        if (m.endsWith("LANTERN") && !m.equals("SEA_LANTERN") && !m.equals("JACK_O_LANTERN")) return BlockSpec.of(m, "hanging=false");
        if (axial(m)) return BlockSpec.of(m, "axis=y");
        if (m.endsWith("_CLUSTER") || m.endsWith("_BUD") || m.equals("END_ROD") || m.endsWith("LIGHTNING_ROD")) {
            return BlockSpec.of(m, "facing=up");
        }
        if (m.endsWith("COPPER_BULB") || m.equals("REDSTONE_LAMP")) return BlockSpec.of(m, "lit=true");
        if (m.endsWith("CAMPFIRE")) return BlockSpec.of(m, "lit=true");
        return BlockSpec.of(m);
    }

    public static BlockSpec hanging(String lantern) {
        return BlockSpec.of(lantern, "hanging=true");
    }

    public static BlockSpec slab(String material, String type) {
        return BlockSpec.of(material, "type=" + type);
    }

    public static BlockSpec stairs(String material, Dir facing, String half) {
        return BlockSpec.of(material, "facing=" + facing.id() + ",half=" + half + ",shape=straight");
    }

    public static BlockSpec stairs(String material, Dir facing) {
        return stairs(material, facing, "bottom");
    }

    public static BlockSpec axis(String material, char axis) {
        return BlockSpec.of(material, "axis=" + axis);
    }

    /** {@code material} oriented along {@code axis} when it has an axis property, else plain. */
    public static BlockSpec along(String material, char axis) {
        String m = material.toUpperCase(java.util.Locale.ROOT);
        return axial(m) ? BlockSpec.of(m, "axis=" + axis) : BlockSpec.of(m);
    }

    /** Whether the (upper-case) material has an {@code axis} block state. */
    public static boolean axial(String m) {
        return m.endsWith("_LOG") || m.endsWith("_WOOD") || m.endsWith("_HYPHAE") || m.endsWith("_PILLAR")
                || m.endsWith("FROGLIGHT") || m.endsWith("CHAIN")
                || (m.endsWith("_STEM") && (m.contains("CRIMSON") || m.contains("WARPED")))
                || m.equals("BASALT") || m.equals("POLISHED_BASALT") || m.equals("BONE_BLOCK") || m.equals("HAY_BLOCK")
                || m.equals("DEEPSLATE") || m.equals("INFESTED_DEEPSLATE") || m.equals("MUDDY_MANGROVE_ROOTS")
                || m.equals("BAMBOO_BLOCK") || m.equals("STRIPPED_BAMBOO_BLOCK") || m.equals("CREAKING_HEART");
    }

    public static BlockSpec facing(String material, Dir facing) {
        return BlockSpec.of(material, "facing=" + facing.id());
    }
}
