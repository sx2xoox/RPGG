package gg.resona.profession.content;

import org.bukkit.Material;

import java.util.function.Predicate;

/** Block material lookup for the parsers (a predicate so tests run without a server registry). */
public final class Blocks {

    private final Predicate<Material> isBlock;

    public Blocks(Predicate<Material> isBlock) {
        this.isBlock = isBlock;
    }

    /** The block material named {@code raw} ("minecraft:" optional), or null. */
    public Material block(String raw) {
        if (raw == null || raw.isBlank()) return null;
        Material m = Material.matchMaterial(raw.trim());
        if (m == null || m.isLegacy() || !isBlock.test(m)) return null;
        return m;
    }
}
