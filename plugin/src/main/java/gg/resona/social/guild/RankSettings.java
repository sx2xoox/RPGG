package gg.resona.social.guild;

import java.util.EnumSet;
import java.util.Set;

/**
 * Permissions and daily limits of one rank. Immutable.
 *
 * @param bankItemsPerDay items a member of this rank may take from the guild bank per day (-1 = unlimited); a stack
 *                        larger than what is left is handed out only up to the remaining allowance
 * @param treasuryPerDay  gold a member of this rank may take from the treasury per day (-1 = unlimited)
 */
public record RankSettings(Set<GuildPermission> perms, int bankItemsPerDay, long treasuryPerDay) {

    public RankSettings {
        perms = perms.isEmpty() ? EnumSet.noneOf(GuildPermission.class) : EnumSet.copyOf(perms);
        bankItemsPerDay = Math.max(-1, bankItemsPerDay);
        treasuryPerDay = Math.max(-1, treasuryPerDay);
    }

    public static final RankSettings MASTER = new RankSettings(EnumSet.allOf(GuildPermission.class), -1, -1);

    public boolean has(GuildPermission p) {
        return perms.contains(p);
    }

    @Override
    public Set<GuildPermission> perms() {
        return EnumSet.copyOf(perms.isEmpty() ? EnumSet.noneOf(GuildPermission.class) : perms);
    }

    public RankSettings with(GuildPermission p, boolean on) {
        EnumSet<GuildPermission> s = perms.isEmpty() ? EnumSet.noneOf(GuildPermission.class) : EnumSet.copyOf(perms);
        if (on) s.add(p);
        else s.remove(p);
        return new RankSettings(s, bankItemsPerDay, treasuryPerDay);
    }

    public RankSettings withBankItems(int n) {
        return new RankSettings(perms, n, treasuryPerDay);
    }

    public RankSettings withTreasury(long n) {
        return new RankSettings(perms, bankItemsPerDay, n);
    }

    public long mask() {
        return GuildPermission.mask(perms);
    }
}
