package gg.resona.mob.logic;

import gg.resona.mob.model.LevelRange;

import java.util.random.RandomGenerator;

/**
 * Levels of natural spawns in a zone with a level gradient (pure). A zone's suggested level rises from its
 * entrance to its far side ({@code ZoneDef.levelAt}); a spawn group without its own {@code level} follows it, so
 * the field next to the harbour holds level 2–4 bandits and the ridge holds level 11–12 ones instead of the whole
 * 1–12 range everywhere.
 */
public final class SpawnLevels {
    private SpawnLevels() {
    }

    /** A monster may appear where the local level is at most this far below its minimum level. */
    public static final int AHEAD = 2;
    /** ...and at most this far above its maximum level (weak monsters thin out deeper in). */
    public static final int BEHIND = 4;
    /** Spread of rolled levels around the local level (local − 1 … local + 1). */
    public static final int SPREAD = 1;

    /** Whether a monster with level range {@code r} belongs where the suggested level is {@code local} (0 = no gradient). */
    public static boolean fits(LevelRange r, int local) {
        if (local <= 0) return true;
        return r.min() <= local + AHEAD && r.max() >= local - BEHIND;
    }

    /** Level of a monster spawned where the suggested level is {@code local}: near it, inside the monster's range. */
    public static int level(LevelRange r, int local, RandomGenerator rng) {
        if (local <= 0) return r.roll(rng);
        int v = local - SPREAD + rng.nextInt(2 * SPREAD + 1);
        return r.clamp(v);
    }
}
