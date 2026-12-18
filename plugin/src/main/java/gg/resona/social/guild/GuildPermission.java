package gg.resona.social.guild;

import java.util.EnumSet;
import java.util.Locale;
import java.util.Set;

/**
 * Rank permissions. Stored as a bit mask ({@code 1 << ordinal}); constants may be appended, never reordered.
 * Master-only permissions belong to the master rank and cannot be granted. Lang {@code social.guild.perm.<id>}.
 */
public enum GuildPermission {
    INVITE(false),
    KICK(false),
    PROMOTE(false),
    DEMOTE(false),
    EDIT_MOTD(false),
    BANK_VIEW(false),
    BANK_DEPOSIT(false),
    BANK_WITHDRAW(false),
    TREASURY_DEPOSIT(false),
    TREASURY_WITHDRAW(false),
    VIEW_LOGS(false),
    GUILD_CHAT(false),
    MANAGE_RANKS(true),
    DISBAND(true),
    TRANSFER(true);

    public static final GuildPermission[] VALUES = values();

    private final boolean masterOnly;

    GuildPermission(boolean masterOnly) {
        this.masterOnly = masterOnly;
    }

    public boolean masterOnly() {
        return masterOnly;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public long bit() {
        return 1L << ordinal();
    }

    /** Permissions a master may grant or revoke for lower ranks. */
    public static Set<GuildPermission> grantable() {
        EnumSet<GuildPermission> s = EnumSet.noneOf(GuildPermission.class);
        for (GuildPermission p : VALUES) if (!p.masterOnly) s.add(p);
        return s;
    }

    public static long mask(Set<GuildPermission> perms) {
        long m = 0;
        for (GuildPermission p : perms) m |= p.bit();
        return m;
    }

    public static EnumSet<GuildPermission> fromMask(long mask) {
        EnumSet<GuildPermission> s = EnumSet.noneOf(GuildPermission.class);
        for (GuildPermission p : VALUES) if ((mask & p.bit()) != 0) s.add(p);
        return s;
    }

    public static GuildPermission parse(String raw) {
        if (raw == null) return null;
        try {
            return valueOf(raw.trim().toUpperCase(Locale.ROOT).replace('-', '_'));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
