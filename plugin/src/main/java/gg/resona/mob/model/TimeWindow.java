package gg.resona.mob.model;

/** When a spawn group is active (world time). */
public enum TimeWindow {
    ANY, DAY, NIGHT;

    /** Day = world time 0..12999 (vanilla night monsters start at 13000). */
    public boolean matches(long worldTime) {
        long t = Math.floorMod(worldTime, 24000L);
        return switch (this) {
            case ANY -> true;
            case DAY -> t < 13000;
            case NIGHT -> t >= 13000;
        };
    }
}
