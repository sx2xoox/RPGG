package gg.resona.cosmetic.model;

import gg.resona.cosmetic.Kind;
import gg.resona.item.model.Rarity;

import java.util.List;

/**
 * A mount ({@code content/mounts/*.yml}): looks only. Every mount runs and jumps the same ({@code mounts.speed},
 * {@code mounts.jump} in the module config), so the choice is about the animal, not about the fastest one.
 */
public record MountDef(String id, String name, List<String> description, Rarity rarity, String region, String item,
                       List<Source> sources, boolean hidden, int order,
                       String model, List<String> stride, double scale, double seat)
        implements CosmeticDef {

    public MountDef {
        description = List.copyOf(description);
        sources = List.copyOf(sources);
        stride = List.copyOf(stride);
    }

    @Override
    public Kind kind() {
        return Kind.MOUNT;
    }

    /** Blocks per second of a horse movement-speed attribute value (vanilla: about 42.16 × value). */
    public static double blocksPerSecond(double attribute) {
        return attribute * 42.16;
    }
}
