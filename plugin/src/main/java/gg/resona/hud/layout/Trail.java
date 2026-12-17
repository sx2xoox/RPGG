package gg.resona.hud.layout;

/**
 * "Recently lost" trail behind a bar fill (pure). When the value drops, the trail holds at the old value for
 * {@code holdMs}, then shrinks linearly to the current value over {@code decayMs} (ART.md §13.2: 0.5–0.8 s).
 * Further losses while it is shrinking restart the hold from the trail's current position. Gains pull the trail
 * along instantly (a heal never shows a trail).
 */
public final class Trail {

    private final long holdMs;
    private final long decayMs;
    private double last = Double.NaN;
    private double from;
    private long holdUntil;
    private double value;

    public Trail(long holdMs, long decayMs) {
        this.holdMs = Math.max(0, holdMs);
        this.decayMs = Math.max(1, decayMs);
    }

    /** Feeds the current value; returns the trail value (always ≥ current). */
    public double update(double current, long now) {
        if (Double.isNaN(last)) {
            last = current;
            value = current;
            from = current;
            return value;
        }
        if (current < last - 1e-9) {
            from = Math.max(value, last);
            holdUntil = now + holdMs;
        }
        last = current;
        if (current >= from) {
            from = current;
            value = current;
            return value;
        }
        if (now < holdUntil) {
            value = from;
        } else {
            double t = (double) (now - holdUntil) / decayMs;
            value = t >= 1 ? current : from + (current - from) * t;
            if (t >= 1) from = current;
        }
        if (value < current) value = current;
        return value;
    }

    /** True while the trail is above the value (the HUD keeps redrawing until it settles). */
    public boolean active() {
        return value > last + 1e-9;
    }

    public void reset() {
        last = Double.NaN;
    }
}
