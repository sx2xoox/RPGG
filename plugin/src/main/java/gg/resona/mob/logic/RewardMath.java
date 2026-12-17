package gg.resona.mob.logic;

import gg.resona.combat.Contributions;
import gg.resona.core.balance.Balance;
import gg.resona.core.balance.Balance.MobRank;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Kill reward formulas (pure). */
public final class RewardMath {
    private RewardMath() {
    }

    /**
     * XP one credited player receives before their XP_BONUS stat.
     *
     * @param override  definition override (≥ 0) replacing {@link Balance#mobXp}
     * @param factor    extra factor (minions 0.25, 1 otherwise)
     */
    public static long xp(int mobLevel, MobRank rank, int playerLevel, long override, double factor) {
        double base = override >= 0 ? override : Balance.mobXp(mobLevel, rank);
        double v = base * Balance.levelDiffXpFactor(mobLevel, playerLevel) * factor;
        return v <= 0 ? 0 : Math.round(v);
    }

    /**
     * Players credited for a kill: the killing blow (if any) plus everyone at or above {@code minShare},
     * highest contribution first. Duplicates removed, killer first.
     */
    public static List<UUID> credited(Contributions c, UUID killer, double minShare) {
        Set<UUID> out = new LinkedHashSet<>();
        if (killer != null) out.add(killer);
        out.addAll(c.eligible(minShare));
        return new ArrayList<>(out);
    }

    /** Gold after the GOLD_BONUS stat. */
    public static long gold(long rolled, double goldBonus) {
        if (rolled <= 0) return 0;
        return Math.max(0, Math.round(rolled * (1 + Math.max(-0.9, goldBonus))));
    }

    /** A leaderboard entry. */
    public record Rank(int place, UUID player, double damage, double share) {
    }

    /** Top {@code n} contributors with their share of the total. */
    public static List<Rank> leaderboard(Contributions c, int n) {
        List<Map.Entry<UUID, Double>> list = new ArrayList<>(c.damage().entrySet());
        list.sort(Map.Entry.<UUID, Double>comparingByValue().reversed());
        List<Rank> out = new ArrayList<>();
        for (int i = 0; i < list.size() && i < n; i++) {
            Map.Entry<UUID, Double> e = list.get(i);
            out.add(new Rank(i + 1, e.getKey(), e.getValue(), c.total() <= 0 ? 0 : e.getValue() / c.total()));
        }
        return out;
    }
}
