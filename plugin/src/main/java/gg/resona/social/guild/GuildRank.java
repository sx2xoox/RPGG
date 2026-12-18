package gg.resona.social.guild;

import java.util.Locale;

/** Guild ranks, lowest first. Lang key {@code social.guild.rank.<id>}. */
public enum GuildRank {
    RECRUIT, MEMBER, OFFICER, MASTER;

    public static final GuildRank[] VALUES = values();

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public boolean above(GuildRank other) {
        return ordinal() > other.ordinal();
    }

    /** Next rank up, or null for master. */
    public GuildRank up() {
        return this == MASTER ? null : VALUES[ordinal() + 1];
    }

    /** Next rank down, or null for recruit. */
    public GuildRank down() {
        return this == RECRUIT ? null : VALUES[ordinal() - 1];
    }

    public static GuildRank parse(String raw) {
        if (raw == null) return null;
        try {
            return valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
