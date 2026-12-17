package gg.resona.item.model;

import java.util.Locale;
import java.util.Set;

/** Armor weight classes and the classes allowed to wear them. */
public enum ArmorType {
    HEAVY(Set.of("vanguard", "cantor")),
    LIGHT(Set.of("seeker")),
    ROBE(Set.of("arcanist"));

    private final Set<String> classes;
    private final String id = name().toLowerCase(Locale.ROOT);

    ArmorType(Set<String> classes) {
        this.classes = classes;
    }

    public Set<String> classes() {
        return classes;
    }

    public String id() {
        return id;
    }

    public String langKey() {
        return "item.armor_type." + id;
    }
}
