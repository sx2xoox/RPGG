package gg.resona.cosmetic.model;

import gg.resona.cosmetic.Kind;
import gg.resona.item.model.Rarity;

import java.util.List;
import java.util.Locale;

/** A dye ({@code content/dyes/*.yml}). {@code color} is the lit tone of a palette ramp (0xRRGGBB). */
public record DyeDef(String id, String name, List<String> description, Rarity rarity, String region, String item,
                     List<Source> sources, boolean hidden, int order,
                     Family family, int color, String ramp, int tone) implements CosmeticDef {

    public enum Family {
        RED, ORANGE, YELLOW, GREEN, BLUE, PURPLE, PINK, BROWN, NEUTRAL, METAL;

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public DyeDef {
        description = List.copyOf(description);
        sources = List.copyOf(sources);
    }

    @Override
    public Kind kind() {
        return Kind.DYE;
    }

    public String hex() {
        return String.format(Locale.ROOT, "#%06x", color & 0xFFFFFF);
    }
}
