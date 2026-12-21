package gg.resona.profile;

import gg.resona.core.balance.Balance;

/**
 * One-time conversion of a character's in-level XP when the level curve changes. Characters store their level and
 * the XP inside that level, so a smaller curve would otherwise leave a bar over-full (one kill then cascades through
 * several levels). The level is kept and the filled fraction of the bar is carried over to the new requirement.
 *
 * <p>Curve 1: {@code 50·L^2.3 + 225·L}. Curve 2 (current): {@link Balance#xpToNext}. Resonance XP did not change.
 */
public final class XpCurveMigration {

    public static final int CURRENT = 2;

    /** Persisted marker: which curve this character's XP is expressed in. Missing = curve 1. */
    public static final class State {
        public int curve = 1;
    }

    public static final DataKey<State> KEY = DataKey.character("core.xp_curve", State.class, State::new);

    private XpCurveMigration() {}

    static long curve1(int level) {
        int l = Math.clamp(level, 1, Balance.MAX_LEVEL - 1);
        return (long) Math.floor(50 * Math.pow(l, 2.3) + 225 * l);
    }

    /** XP inside {@code level} on the current curve, keeping the filled fraction of the curve-1 bar. */
    static long convert(int level, long xp) {
        if (level >= Balance.MAX_LEVEL || xp <= 0) return Math.max(0, xp);
        long next = Balance.xpToNext(level);
        double f = Math.min(1.0, (double) xp / curve1(level));
        return Math.min(next - 1, Math.round(f * next));
    }

    /** Converts {@code c} if it is still on an old curve. Returns true if anything changed. */
    public static boolean apply(CharacterRecord c) {
        State s = c.peek(KEY);
        if (s.curve >= CURRENT) return false;
        c.xp(convert(c.level(), c.xp()));
        c.get(KEY).curve = CURRENT;
        return true;
    }

    /** Stamps a brand-new character as already on the current curve. */
    public static void stamp(CharacterRecord c) {
        c.get(KEY).curve = CURRENT;
    }
}
