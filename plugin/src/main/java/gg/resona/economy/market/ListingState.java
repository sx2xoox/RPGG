package gg.resona.economy.market;

/**
 * Listing life cycle: {@code ACTIVE → SOLD | CANCELLED | EXPIRED}. Every other change is refused; the terminal
 * states never change again. The database enforces the same rule with conditional updates
 * ({@code WHERE state = 'ACTIVE'}), which makes buying, cancelling and expiring mutually exclusive.
 */
public enum ListingState {
    ACTIVE, SOLD, CANCELLED, EXPIRED;

    public boolean terminal() {
        return this != ACTIVE;
    }

    public boolean canBecome(ListingState next) {
        return this == ACTIVE && next != null && next != ACTIVE;
    }

    /** The state after {@code next}; throws when the change is not allowed. */
    public ListingState to(ListingState next) {
        if (!canBecome(next)) throw new IllegalStateException("listing cannot go from " + this + " to " + next);
        return next;
    }

    public static ListingState parse(String s) {
        try {
            return valueOf(s);
        } catch (IllegalArgumentException | NullPointerException e) {
            return null;
        }
    }
}
