package gg.resona.economy.shop;

import java.util.Locale;

/**
 * Per-character purchase limit of a shop entry: at most {@code amount} purchases (counted in entry units) per period.
 */
public record StockLimit(int amount, Period period) {

    public enum Period {
        DAILY, WEEKLY, LIFETIME;

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /**
     * Purchases still allowed. {@code recordedPeriod}/{@code recordedCount} are the stored counter; a counter from an
     * older period no longer counts.
     */
    public int remaining(long currentPeriod, long recordedPeriod, int recordedCount) {
        int used = recordedPeriod == currentPeriod ? Math.max(0, recordedCount) : 0;
        return Math.max(0, amount - used);
    }

    /** New counter value after buying {@code units} in {@code currentPeriod}. */
    public int after(long currentPeriod, long recordedPeriod, int recordedCount, int units) {
        int used = recordedPeriod == currentPeriod ? Math.max(0, recordedCount) : 0;
        return used + Math.max(0, units);
    }
}
