package gg.resona.item.forge;

import gg.resona.core.balance.Balance;
import gg.resona.item.model.Rarity;
import gg.resona.item.roll.ItemBalance;

import java.util.random.RandomGenerator;

/**
 * Enhancement (강화) rules. Pure; unit-tested.
 * <ul>
 *   <li>Success chance from {@link Balance#enhanceSuccess(int)}: targets +1..+6 always succeed, +7 90% … +15 10%.</li>
 *   <li>A blessing scroll adds {@link ForgeConfig.Enhance#blessingBonus()} (capped at 100%); it is only consumed when
 *       the attempt can fail.</li>
 *   <li>Failure below {@link ForgeConfig.Enhance#dropFrom()} keeps the level; from it (targets +10..+15 by default)
 *       a failure drops one level unless a protection scroll is used. The scroll is consumed on every attempt it
 *       applies to, success or not.</li>
 * </ul>
 */
public final class EnhanceRules {
    private EnhanceRules() {
    }

    public static final int MAX = ItemBalance.MAX_ENHANCE;

    public enum Result { SUCCESS, FAIL_KEEP, FAIL_DROP, FAIL_PROTECTED }

    /**
     * Everything needed to show and perform one attempt.
     *
     * @param blessingApplies   a blessing scroll was requested and will be consumed
     * @param protectionApplies a protection scroll was requested and will be consumed
     */
    public record Quote(int current, int target, double baseChance, double chance, long gold, long shards,
                        boolean dropsOnFail, boolean blessingApplies, boolean protectionApplies) {

        public boolean canFail() {
            return chance < 1;
        }

        /** Level after a failure with this quote. */
        public int failLevel() {
            return dropsOnFail && !protectionApplies ? Math.max(0, current - 1) : current;
        }
    }

    public record Outcome(Result result, int level) {
        public boolean success() {
            return result == Result.SUCCESS;
        }
    }

    public static boolean canEnhance(int current) {
        return current >= 0 && current < MAX;
    }

    /** Base success chance of going from {@code current} to {@code current + 1}. */
    public static double baseChance(int current) {
        return Balance.enhanceSuccess(current);
    }

    /** Whether a blessing scroll changes anything for this attempt. */
    public static boolean blessingUseful(int current) {
        return canEnhance(current) && baseChance(current) < 1;
    }

    /** Whether a failed attempt at {@code target} drops a level without protection. */
    public static boolean dropsOnFail(ForgeConfig.Enhance c, int target) {
        return target >= c.dropFrom() && baseChance(target - 1) < 1;
    }

    public static long gold(ForgeConfig.Enhance c, int itemLevel, Rarity rarity, int target) {
        double v = c.goldBase() * (1 + c.goldPerIlvl() * itemLevel) * Math.pow(c.goldGrowth(), Math.max(0, target - 1))
                * (1 + c.rarityStep() * rarity.ordinal());
        return Math.max(1, Math.round(v));
    }

    public static long shards(ForgeConfig.Enhance c, int itemLevel, int target) {
        if (target < c.shardStart()) return 0;
        double v = (1 + c.shardPerIlvl() * itemLevel) * Math.pow(target - c.shardStart() + 1, c.shardExponent());
        return (long) Math.ceil(v - 1e-9);
    }

    /** Nominal shards spent to reach {@code level} from +0 without failures (salvage refund basis). */
    public static long shardsInvested(ForgeConfig.Enhance c, int itemLevel, int level) {
        long sum = 0;
        for (int t = 1; t <= Math.min(level, MAX); t++) sum += shards(c, itemLevel, t);
        return sum;
    }

    /** Quote for one attempt. Returns null when the item is already at the maximum level. */
    public static Quote quote(ForgeConfig.Enhance c, int itemLevel, Rarity rarity, int current,
                              boolean blessing, boolean protection) {
        if (!canEnhance(current)) return null;
        int target = current + 1;
        double base = baseChance(current);
        boolean bless = blessing && base < 1;
        boolean drops = dropsOnFail(c, target);
        double chance = Math.min(1, base + (bless ? c.blessingBonus() : 0));
        boolean protect = protection && drops && chance < 1; // never consume a scroll on an attempt that cannot fail
        return new Quote(current, target, base, chance, gold(c, itemLevel, rarity, target), shards(c, itemLevel, target),
                drops, bless, protect);
    }

    /** Resolves an attempt with a uniform roll in [0, 1). */
    public static Outcome resolve(Quote q, double roll) {
        if (roll < q.chance()) return new Outcome(Result.SUCCESS, q.target());
        if (!q.dropsOnFail()) return new Outcome(Result.FAIL_KEEP, q.current());
        if (q.protectionApplies()) return new Outcome(Result.FAIL_PROTECTED, q.current());
        return new Outcome(Result.FAIL_DROP, q.failLevel());
    }

    /** Average resources spent to go from {@code from} to {@code to} (Monte Carlo). */
    public record Simulation(double attempts, double gold, double shards, double protections, double blessings) {
    }

    /**
     * Monte Carlo of enhancing from {@code from} to {@code to} (admin balancing). Protection/blessing scrolls are
     * used on every attempt where they apply when the flags are set.
     */
    public static Simulation simulate(ForgeConfig.Enhance c, int itemLevel, Rarity rarity, int from, int to,
                                      boolean protect, boolean bless, int runs, RandomGenerator rng) {
        int target = Math.clamp(to, 0, MAX);
        long attempts = 0, prot = 0, blessings = 0;
        double gold = 0, shards = 0;
        int n = Math.max(1, runs);
        for (int run = 0; run < n; run++) {
            int level = Math.clamp(from, 0, MAX);
            int guard = 0;
            while (level < target && guard++ < 100_000) {
                Quote q = quote(c, itemLevel, rarity, level, bless, protect);
                attempts++;
                gold += q.gold();
                shards += q.shards();
                if (q.protectionApplies()) prot++;
                if (q.blessingApplies()) blessings++;
                level = resolve(q, rng.nextDouble()).level();
            }
        }
        return new Simulation(attempts / (double) n, gold / n, shards / n, prot / (double) n, blessings / (double) n);
    }
}
