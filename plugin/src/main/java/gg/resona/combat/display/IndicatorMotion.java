package gg.resona.combat.display;

import java.util.List;

/**
 * How a combat number moves: key poses the client blends between. The first is the spawn pose, the last the exit
 * (shrinking and fading over {@link #EXIT} ticks at the end of the number's life). Pure data.
 */
enum IndicatorMotion {

    /** Jumps out of the target to one side, overshoots and settles. */
    HIT(0, 0,
            new Key(0, 0, 0, 0.45f), new Key(1, 0.28f, 0.34f, 1.3f), new Key(3, 0.42f, 0.42f, 1f),
            new Key(6, 0.5f, 0.56f, 0.96f), new Key(-1, 0.55f, 0.72f, 0.45f)),
    /** Comes at the viewer, lands hard, recoils once and stays a little longer. */
    SLAM(8, 7,
            new Key(0, 0, 0.55f, 2.3f), new Key(1, 0, 0.42f, 0.9f), new Key(3, 0, 0.42f, 1.16f),
            new Key(5, 0, 0.44f, 1.04f), new Key(8, 0, 0.56f, 1f), new Key(-1, 0, 0.8f, 0.4f)),
    /** Own wounds: a jolt, then the number sinks. */
    SINK(2, 5,
            new Key(0, 0, 0.1f, 1.6f), new Key(1, 0.12f, 0.1f, 0.95f), new Key(3, 0.12f, 0.06f, 1.05f),
            new Key(6, 0.16f, -0.12f, 1f), new Key(-1, 0.2f, -0.36f, 0.5f)),
    /** Heals: rises gently, swaying once. */
    FLOAT(6, 0,
            new Key(0, 0, -0.1f, 0.5f), new Key(1, -0.12f, 0.12f, 1.06f), new Key(4, 0.12f, 0.45f, 1f),
            new Key(11, -0.08f, 0.85f, 1f), new Key(-1, 0, 1.05f, 0.5f)),
    /** Damage over time and short words: small and unobtrusive. */
    TICK(-2, 0,
            new Key(0, 0.2f, 0, 0.6f), new Key(1, 0.3f, 0.16f, 1f), new Key(4, 0.4f, 0.5f, 0.95f),
            new Key(-1, 0.42f, 0.64f, 0.5f));

    /**
     * @param tick when the blend towards this pose starts; -1 = the exit
     * @param x    to the side, in number heights; {@code y} up, in blocks; {@code size} of the resting size
     */
    record Key(int tick, float x, float y, float size) {
    }

    static final int EXIT = 5;

    private final int longer;
    private final double tilt;
    private final List<Key> keys;

    IndicatorMotion(int longer, double tilt, Key... keys) {
        this.longer = longer;
        this.tilt = tilt;
        this.keys = List.of(keys);
    }

    List<Key> keys() {
        return keys;
    }

    /** Largest roll in degrees. */
    double tilt() {
        return tilt;
    }

    int lifetime(int base) {
        return Math.max(keys.get(keys.size() - 2).tick() + EXIT + 1, base + longer);
    }

    /** Pose to start blending towards at {@code age}, or null. */
    Key at(int age, int lifetime) {
        if (age == lifetime - EXIT) return keys.getLast();
        for (int i = 1; i < keys.size() - 1; i++) if (keys.get(i).tick() == age) return keys.get(i);
        return null;
    }

    /** Ticks until the pose after {@code age} begins. */
    int duration(int age, int lifetime) {
        int next = lifetime - EXIT;
        if (age >= next) return EXIT;
        for (Key k : keys) if (k.tick() > age) next = Math.min(next, k.tick());
        return next - age;
    }
}
