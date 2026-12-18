package gg.resona.social.guild;

/**
 * Guild level curve: {@code toNext(L) = floor(base · L^exponent + linear · L)} for L = 1..max−1. Contribution XP past
 * the cap is discarded. Pure; unit-tested. Defaults (900, 1.5, 600) give 1→2 = 1,500, 10→11 = 34,460, 29→30 = 157,952,
 * about 1.96 M in total.
 */
public record GuildLevels(double base, double exponent, double linear, int maxLevel) {

    public GuildLevels {
        maxLevel = Math.max(1, maxLevel);
        base = Math.max(1, base);
        exponent = Math.max(0.1, exponent);
        linear = Math.max(0, linear);
    }

    public long toNext(int level) {
        if (level >= maxLevel) return Long.MAX_VALUE;
        int l = Math.max(1, level);
        return (long) Math.floor(base * Math.pow(l, exponent) + linear * l);
    }

    /** Total XP from level 1 to {@code level}. */
    public long total(int level) {
        long t = 0;
        for (int l = 1; l < Math.min(level, maxLevel); l++) t += toNext(l);
        return t;
    }

    /** Result of adding XP. */
    public record Progress(int level, long xp, int gained) {
    }

    public Progress add(int level, long xp, long amount) {
        int lv = Math.clamp(level, 1, maxLevel);
        if (lv >= maxLevel) return new Progress(maxLevel, 0, 0);
        long x = Math.max(0, xp) + Math.max(0, amount);
        int start = lv;
        while (lv < maxLevel && x >= toNext(lv)) {
            x -= toNext(lv);
            lv++;
        }
        if (lv >= maxLevel) x = 0;
        return new Progress(lv, x, lv - start);
    }

    /** 0..1 progress toward the next level (1 at the cap). */
    public double fraction(int level, long xp) {
        if (level >= maxLevel) return 1;
        return Math.clamp((double) xp / toNext(level), 0, 1);
    }
}
