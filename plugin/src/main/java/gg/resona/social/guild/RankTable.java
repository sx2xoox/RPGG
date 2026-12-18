package gg.resona.social.guild;

import java.util.EnumMap;
import java.util.Map;

/**
 * The permission matrix of a guild: what each rank may do and who may act on whom. The master rank always has every
 * permission and no daily limit; master-only permissions are never granted to lower ranks. Pure; unit-tested.
 */
public final class RankTable {

    private final EnumMap<GuildRank, RankSettings> ranks = new EnumMap<>(GuildRank.class);

    public RankTable(Map<GuildRank, RankSettings> settings) {
        for (GuildRank r : GuildRank.VALUES) {
            if (r == GuildRank.MASTER) continue;
            RankSettings s = settings.get(r);
            if (s == null) s = new RankSettings(java.util.EnumSet.noneOf(GuildPermission.class), 0, 0);
            ranks.put(r, sanitize(s));
        }
        ranks.put(GuildRank.MASTER, RankSettings.MASTER);
    }

    private static RankSettings sanitize(RankSettings s) {
        RankSettings out = s;
        for (GuildPermission p : GuildPermission.VALUES) if (p.masterOnly() && out.has(p)) out = out.with(p, false);
        return out;
    }

    public RankTable copy() {
        return new RankTable(ranks);
    }

    public RankSettings get(GuildRank r) {
        return ranks.get(r);
    }

    public Map<GuildRank, RankSettings> all() {
        return Map.copyOf(ranks);
    }

    public boolean has(GuildRank r, GuildPermission p) {
        return r == GuildRank.MASTER || ranks.get(r).has(p);
    }

    /** Changes one permission of a lower rank. False for the master rank and master-only permissions. */
    public boolean set(GuildRank r, GuildPermission p, boolean on) {
        if (r == GuildRank.MASTER || p.masterOnly()) return false;
        ranks.put(r, ranks.get(r).with(p, on));
        return true;
    }

    public boolean setBankItems(GuildRank r, int perDay) {
        if (r == GuildRank.MASTER) return false;
        ranks.put(r, ranks.get(r).withBankItems(perDay));
        return true;
    }

    public boolean setTreasury(GuildRank r, long perDay) {
        if (r == GuildRank.MASTER) return false;
        ranks.put(r, ranks.get(r).withTreasury(perDay));
        return true;
    }

    // ------------------------------------------------------------------ actor / target rules

    /** Kicking needs KICK and a target strictly below the actor. */
    public boolean canKick(GuildRank actor, GuildRank target) {
        return has(actor, GuildPermission.KICK) && actor.above(target);
    }

    /**
     * Promotion needs PROMOTE and the new rank must stay strictly below the actor; nobody is promoted to master (that
     * is a transfer).
     */
    public boolean canPromote(GuildRank actor, GuildRank target) {
        GuildRank next = target.up();
        return next != null && next != GuildRank.MASTER && has(actor, GuildPermission.PROMOTE) && actor.above(next);
    }

    /** Demotion needs DEMOTE, a target strictly below the actor and a rank to demote to. */
    public boolean canDemote(GuildRank actor, GuildRank target) {
        return target.down() != null && has(actor, GuildPermission.DEMOTE) && actor.above(target);
    }

    /** Only the master transfers mastership, to anyone else. */
    public boolean canTransfer(GuildRank actor) {
        return actor == GuildRank.MASTER;
    }

    /** Items a rank may still take from the bank today given how many it already took (Integer.MAX_VALUE = unlimited). */
    public int bankItemsLeft(GuildRank r, int takenToday) {
        if (!has(r, GuildPermission.BANK_WITHDRAW)) return 0;
        int lim = get(r).bankItemsPerDay();
        return lim < 0 ? Integer.MAX_VALUE : Math.max(0, lim - takenToday);
    }

    /** Remaining treasury gold today (Long.MAX_VALUE = unlimited). */
    public long treasuryLeft(GuildRank r, long takenToday) {
        if (!has(r, GuildPermission.TREASURY_WITHDRAW)) return 0;
        long lim = get(r).treasuryPerDay();
        return lim < 0 ? Long.MAX_VALUE : Math.max(0, lim - takenToday);
    }
}
