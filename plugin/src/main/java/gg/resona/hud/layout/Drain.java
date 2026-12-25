package gg.resona.hud.layout;

/**
 * How a boss bar loses its fluid (pure): the lost part ebbs towards the current value, fast at first and gently at the
 * end; a hit makes the surface swing ({@link #heat()}) and throws a few drops ({@link #sprayFrame()}). Unlike
 * {@link Trail} it never stops to wait, so steady blows read as one flow. A heal is followed at once.
 */
public final class Drain {

    /** Time in which the lost part shrinks to about a third, ms. */
    static final double EBB_MS = 500;
    /** Time in which the surface comes to rest after a hit, ms. */
    static final double REST_MS = 900;
    /** One picture of the drops, and the shortest time between two throws, ms. */
    static final long SPRAY_MS = 100, SPRAY_GAP_MS = 500;

    private double last = Double.NaN;
    private double value;
    private double heat;
    private long at;
    private long sprayAt = Long.MIN_VALUE;
    private int spray = Integer.MAX_VALUE;

    /** A bar at rest at this value. */
    public static Drain still(double value) {
        Drain d = new Drain();
        d.value = d.last = value;
        return d;
    }

    /** Feeds the current value; returns this. */
    public Drain update(double current, long now) {
        if (Double.isNaN(last)) {
            last = value = current;
            at = now;
            return this;
        }
        long dt = Math.max(0, now - at);
        at = now;
        if (current < last - 1e-9) {
            heat = 1;
            if (sprayAt == Long.MIN_VALUE || now - sprayAt >= SPRAY_GAP_MS) sprayAt = now;
        } else {
            heat = Math.max(0, heat - dt / REST_MS);
        }
        last = current;
        value = Math.max(current, current + (value - current) * Math.exp(-dt / EBB_MS) - dt * 2e-5);
        spray = sprayAt == Long.MIN_VALUE ? Integer.MAX_VALUE : (int) Math.min(Integer.MAX_VALUE, (now - sprayAt) / SPRAY_MS);
        return this;
    }

    /** Where the lost part still reaches, never below the current value. */
    public double value() {
        return value;
    }

    /** 1 right after a hit, 0 at rest. */
    public double heat() {
        return heat;
    }

    /** Picture of the drops since the last throw; past the last picture there is nothing to draw. */
    public int sprayFrame() {
        return spray;
    }
}
