package gg.resona.profession.buff;

import gg.resona.profession.model.BuffKind;

/**
 * Stacking rules: one food and one elixir at a time. Using the item that is already active refreshes it to full
 * duration; a different item of the same kind replaces the active one only after a second use within
 * {@link #CONFIRM_MILLIS}; the other kind is never touched.
 */
public final class BuffRules {

    public static final long CONFIRM_MILLIS = 3000;

    public enum Decision { APPLY, REFRESH, CONFIRM_REPLACE, REPLACE }

    private BuffRules() {
    }

    /**
     * @param activeItem   item id of the active buff of {@code kind}, or null
     * @param newItem      item being used
     * @param pendingItem  item of an unconfirmed replace for this kind, or null
     * @param pendingAt    time of that first use
     */
    public static Decision decide(BuffKind kind, String activeItem, String newItem, String pendingItem, long pendingAt, long now) {
        if (activeItem == null) return Decision.APPLY;
        if (activeItem.equals(newItem)) return Decision.REFRESH;
        if (newItem.equals(pendingItem) && now - pendingAt <= CONFIRM_MILLIS && now >= pendingAt) return Decision.REPLACE;
        return Decision.CONFIRM_REPLACE;
    }

    /** Remaining time after {@code elapsed} ms online; never negative. */
    public static long tick(long remaining, long elapsed) {
        return Math.max(0, remaining - Math.max(0, elapsed));
    }
}
