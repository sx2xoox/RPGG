package gg.resona.zone.worldgen;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * A block to place: Bukkit material name plus block-state properties ({@code facing=north,half=bottom}). Kept as
 * plain strings so plans are pure data (unit-testable, previewable); converted to {@code BlockData} once per distinct
 * spec at placement time.
 */
public record BlockSpec(String material, String state) {

    public static final BlockSpec AIR = new BlockSpec("AIR", "");

    public BlockSpec {
        material = material.toUpperCase(Locale.ROOT);
        state = state == null ? "" : state;
    }

    public static BlockSpec of(String material) {
        return new BlockSpec(material, "");
    }

    public static BlockSpec of(String material, String state) {
        return new BlockSpec(material, state);
    }

    public boolean isAir() {
        return material.equals("AIR");
    }

    /** {@code [state]} suffix for {@code Bukkit.createBlockData(material, data)}; empty when stateless. */
    public String dataString() {
        return state.isEmpty() ? "" : "[" + state + "]";
    }

    public Map<String, String> props() {
        Map<String, String> m = new LinkedHashMap<>();
        if (state.isEmpty()) return m;
        for (String kv : state.split(",")) {
            int i = kv.indexOf('=');
            if (i > 0) m.put(kv.substring(0, i).trim(), kv.substring(i + 1).trim());
        }
        return m;
    }

    public String prop(String key) {
        return props().get(key);
    }

    public BlockSpec withProps(Map<String, String> props) {
        StringBuilder sb = new StringBuilder();
        props.forEach((k, v) -> {
            if (!sb.isEmpty()) sb.append(',');
            sb.append(k).append('=').append(v);
        });
        return new BlockSpec(material, sb.toString());
    }

    public BlockSpec with(String key, String value) {
        Map<String, String> p = props();
        p.put(key, value);
        return withProps(p);
    }

    // ------------------------------------------------------------------ shape families (name based)

    public boolean isFence() {
        return material.endsWith("_FENCE");
    }

    public boolean isFenceGate() {
        return material.endsWith("_FENCE_GATE");
    }

    public boolean isWall() {
        return material.endsWith("_WALL") && !material.endsWith("_SIGN") && !material.contains("TORCH")
                && !material.contains("BANNER") && !material.contains("FAN") && !material.contains("HEAD")
                && !material.contains("SKULL");
    }

    public boolean isPane() {
        return material.endsWith("_PANE") || material.equals("GLASS_PANE") || material.endsWith("_BARS") || material.equals("IRON_BARS");
    }

    private static final String[] NON_FULL = {"SLAB", "STAIRS", "_WALL", "FENCE", "PANE", "BARS", "CHAIN", "TORCH", "CARPET",
            "BUTTON", "PRESSURE_PLATE", "SIGN", "BANNER", "DOOR", "ROD", "CANDLE", "AIR", "WATER", "LAVA", "CLUSTER", "_BUD",
            "BELL", "ANVIL", "CAMPFIRE", "LECTERN", "GRINDSTONE", "BREWING_STAND", "LADDER", "VINE", "POT", "SAPLING",
            "SHORT_GRASS", "TALL_GRASS", "FERN", "BUSH", "POPPY", "DANDELION", "TULIP", "ORCHID", "ALLIUM", "BLUET", "DAISY",
            "CORNFLOWER", "LILY", "HEAD", "SKULL", "CAKE", "_BED", "CHEST", "CAULDRON", "DIRT_PATH", "FARMLAND", "ENCHANTING",
            "SCAFFOLDING", "HOPPER", "STONECUTTER", "SNOW", "CONDUIT", "PICKLE", "KELP", "SEAGRASS", "SHELF"};

    /** Full, sturdy cube (fences, walls and panes attach to its faces). */
    public boolean isFullSolid() {
        if (material.equals("SEA_LANTERN") || material.equals("JACK_O_LANTERN") || material.equals("SNOW_BLOCK")
                || material.equals("MUD_BRICKS")) {
            return true;
        }
        if (material.endsWith("LANTERN")) return false;
        for (String n : NON_FULL) {
            if (material.contains(n)) return false;
        }
        return true;
    }
}
