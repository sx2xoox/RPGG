package gg.resona.cosmetic.model;

import gg.resona.cosmetic.Kind;
import gg.resona.item.model.Rarity;

import java.util.List;

/** A companion pet ({@code content/pets/*.yml}). No stats, no hitbox, follows its owner. */
public record PetDef(String id, String name, List<String> description, Rarity rarity, String region, String item,
                     List<Source> sources, boolean hidden, int order,
                     String model, List<String> frames, int frameTicks, Movement movement, double scale, double height,
                     double side, double back, double speed, String sound) implements CosmeticDef {

    public enum Movement { WALK, HOP, HOVER }

    public PetDef {
        description = List.copyOf(description);
        sources = List.copyOf(sources);
        frames = List.copyOf(frames);
    }

    @Override
    public Kind kind() {
        return Kind.PET;
    }
}
