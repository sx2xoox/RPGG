package gg.resona.profession.progress;

/**
 * Profession levels 1–100 (docs/BALANCE.md "전문 기술").
 * <ul>
 *   <li>XP to the next level: {@code req(L) = floor(30·L^1.6 + 60·L)}</li>
 *   <li>Content XP falls off when the profession is far above the node or recipe level:
 *       {@code clamp(1 − (d − 10) / 20, 0.1, 1)} for {@code d = level − contentLevel > 10}</li>
 * </ul>
 */
public final class XpCurve {

    public static final int MAX_LEVEL = 100;

    private XpCurve() {
    }

    /** XP needed to go from {@code level} to {@code level + 1}; 0 at the cap. */
    public static long toNext(int level) {
        if (level >= MAX_LEVEL) return 0;
        int l = Math.max(1, level);
        return (long) Math.floor(30 * Math.pow(l, 1.6) + 60 * l);
    }

    /** Total XP from level 1 to {@code level}. */
    public static long total(int level) {
        long sum = 0;
        for (int l = 1; l < Math.min(level, MAX_LEVEL); l++) sum += toNext(l);
        return sum;
    }

    /** Multiplier for content {@code contentLevel} worked at profession {@code level}. */
    public static double grayFactor(int level, int contentLevel) {
        int d = level - contentLevel;
        if (d <= 10) return 1;
        return Math.max(0.1, Math.min(1, 1 - (d - 10) / 20.0));
    }

    /** Result of adding XP: new level and leftover XP (0 at the cap). */
    public record Result(int level, long xp, int gained) {
    }

    /** Adds {@code amount} XP to a profession at {@code level}/{@code xp}. */
    public static Result add(int level, long xp, long amount) {
        int l = Math.max(1, Math.min(MAX_LEVEL, level));
        if (l >= MAX_LEVEL) return new Result(MAX_LEVEL, 0, 0);
        long x = Math.max(0, xp) + Math.max(0, amount);
        int start = l;
        while (l < MAX_LEVEL && x >= toNext(l)) {
            x -= toNext(l);
            l++;
        }
        if (l >= MAX_LEVEL) x = 0;
        return new Result(l, x, l - start);
    }

    /** Fraction 0..1 of the way to the next level. */
    public static double progress(int level, long xp) {
        if (level >= MAX_LEVEL) return 1;
        return Math.min(1, xp / (double) toNext(level));
    }
}
