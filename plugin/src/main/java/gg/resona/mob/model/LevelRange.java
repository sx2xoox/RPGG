package gg.resona.mob.model;

import java.util.random.RandomGenerator;

/** Inclusive integer range (levels, gold amounts). */
public record LevelRange(int min, int max) {

    public LevelRange {
        if (max < min) {
            int t = min;
            min = max;
            max = t;
        }
    }

    public static LevelRange of(int v) {
        return new LevelRange(v, v);
    }

    public int roll(RandomGenerator rng) {
        return min == max ? min : min + rng.nextInt(max - min + 1);
    }

    public int clamp(int v) {
        return Math.clamp(v, min, max);
    }

    public boolean contains(int v) {
        return v >= min && v <= max;
    }

    @Override
    public String toString() {
        return min == max ? String.valueOf(min) : min + "-" + max;
    }
}
