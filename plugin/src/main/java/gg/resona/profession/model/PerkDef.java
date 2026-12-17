package gg.resona.profession.model;

import java.util.List;

/** One mastery choice. {@code milestone} is 25, 50, 75 or 100. */
public record PerkDef(String id, Profession profession, int milestone, String name, List<String> description,
                      PerkEffect effect, double value) {

    public PerkDef {
        description = List.copyOf(description);
    }
}
