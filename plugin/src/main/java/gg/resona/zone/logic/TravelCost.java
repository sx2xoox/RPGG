package gg.resona.zone.logic;

/**
 * Gold cost of waystone travel: {@code base + perBlock × horizontal distance}, clamped to {@code [min, max]}.
 * Travel to another world costs {@code crossWorld}. Remote travel (menu opened away from a waystone) is multiplied by
 * {@code remoteMultiplier} after clamping.
 */
public record TravelCost(double base, double perBlock, long min, long max, long crossWorld, double remoteMultiplier) {

    public TravelCost {
        if (min < 0 || max < min) throw new IllegalArgumentException("travel cost needs 0 <= min <= max");
        if (base < 0 || perBlock < 0 || crossWorld < 0 || remoteMultiplier < 1) {
            throw new IllegalArgumentException("travel cost values must be non-negative (remote multiplier >= 1)");
        }
    }

    public long cost(double distance, boolean sameWorld, boolean remote) {
        long c = sameWorld ? Math.clamp(Math.round(base + perBlock * Math.max(0, distance)), min, max) : crossWorld;
        return remote ? (long) Math.ceil(c * remoteMultiplier) : c;
    }

    public long cost(double fromX, double fromZ, double toX, double toZ, boolean sameWorld, boolean remote) {
        return cost(Math.hypot(toX - fromX, toZ - fromZ), sameWorld, remote);
    }
}
