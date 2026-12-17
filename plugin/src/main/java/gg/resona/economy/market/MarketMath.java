package gg.resona.economy.market;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Market money rules (pure). */
public final class MarketMath {

    private MarketMath() {
    }

    /** Non-refundable listing fee: {@code floor(price × rate)}, at least 1 when the rate is above zero. */
    public static long listingFee(long price, double rate) {
        if (price <= 0 || rate <= 0) return 0;
        long fee = BigDecimal.valueOf(price).multiply(BigDecimal.valueOf(rate)).setScale(0, RoundingMode.FLOOR).longValueExact();
        return Math.max(1, fee);
    }

    /** What the seller receives: {@code floor(price × (1 − tax))}, never negative. */
    public static long payout(long price, double tax) {
        if (price <= 0) return 0;
        BigDecimal keep = BigDecimal.ONE.subtract(BigDecimal.valueOf(Math.clamp(tax, 0.0, 1.0)));
        return BigDecimal.valueOf(price).multiply(keep).setScale(0, RoundingMode.FLOOR).longValueExact();
    }

    /** The market's cut of a sale. */
    public static long tax(long price, double tax) {
        return price - payout(price, tax);
    }

    /** Price per item of a stack, rounded down (at least 1 for a positive price). */
    public static long unitPrice(long price, int amount) {
        if (amount <= 1) return price;
        return Math.max(1, price / amount);
    }

    /** Price validation; null when fine, else {@code "low"} or {@code "high"}. */
    public static String checkPrice(long price, long min, long max) {
        if (price < Math.max(1, min)) return "low";
        if (price > max) return "high";
        return null;
    }
}
