package gg.resona.activity.model;

import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Locale;

/**
 * A checkpoint course ({@code content/races/*.yml}). Points are on the ground unless {@code y} is fixed.
 *
 * @param medals gold, silver and bronze times (ms)
 */
public record RaceDef(String id, String name, String zone, Mode mode, Point start, float startYaw,
                      List<Point> checkpoints, double radius, int laps, long[] medals, int level, ActReward rewards,
                      List<String> description) {

    public enum Mode {
        FOOT, MOUNT, ANY;

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /** {@code poi} + offset, or absolute x/z; {@code y} NaN = ground. */
    public record Point(@Nullable String poi, double x, double z, double y) {
    }

    public RaceDef {
        checkpoints = List.copyOf(checkpoints);
        description = List.copyOf(description);
        medals = medals.clone();
    }

    /** 0 gold, 1 silver, 2 bronze, 3 none. */
    public int medal(long ms) {
        for (int i = 0; i < 3; i++) if (ms <= medals[i]) return i;
        return 3;
    }
}
