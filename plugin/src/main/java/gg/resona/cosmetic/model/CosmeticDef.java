package gg.resona.cosmetic.model;

import gg.resona.cosmetic.Kind;
import gg.resona.item.model.Rarity;

import java.util.List;

/** Common fields of content-defined cosmetics (pets, mounts, dyes). */
public interface CosmeticDef {
    String id();

    String name();

    List<String> description();

    Rarity rarity();

    String region();

    /** Unlock item id ({@code content/items/cosmetics.yml}). */
    String item();

    List<Source> sources();

    boolean hidden();

    int order();

    Kind kind();

    /** Token cost of the {@code tokens} source, 0 when it cannot be exchanged. */
    default int tokenCost() {
        for (Source s : sources()) if (s.type() == Source.Type.TOKENS) return s.number();
        return 0;
    }
}
