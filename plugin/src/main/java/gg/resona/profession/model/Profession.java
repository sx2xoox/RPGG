package gg.resona.profession.model;

import java.util.Locale;

/**
 * The eight professions. Gathering professions level from nodes and fishing, crafting professions from recipes at
 * their stations. Content ({@code content/professions}) supplies names, icons, stations and mastery perks per id.
 */
public enum Profession {
    MINING(Kind.GATHERING),
    WOODCUTTING(Kind.GATHERING),
    HERBALISM(Kind.GATHERING),
    FISHING(Kind.GATHERING),
    SMITHING(Kind.CRAFTING),
    ALCHEMY(Kind.CRAFTING),
    COOKING(Kind.CRAFTING),
    JEWELCRAFTING(Kind.CRAFTING);

    public enum Kind { GATHERING, CRAFTING }

    public static final Profession[] VALUES = values();

    private final Kind kind;
    private final String id = name().toLowerCase(Locale.ROOT);

    Profession(Kind kind) {
        this.kind = kind;
    }

    public Kind kind() {
        return kind;
    }

    public boolean gathering() {
        return kind == Kind.GATHERING;
    }

    public boolean crafting() {
        return kind == Kind.CRAFTING;
    }

    public String id() {
        return id;
    }

    /** Null for an unknown id. */
    public static Profession parse(String raw) {
        if (raw == null) return null;
        String k = raw.trim().toLowerCase(Locale.ROOT);
        for (Profession p : VALUES) if (p.id.equals(k)) return p;
        return null;
    }
}
