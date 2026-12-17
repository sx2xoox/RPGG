package gg.resona.hud.layout;

/** Time-of-day phase for the HUD icon, from the world's day time in ticks (pure). */
public enum DayPhase {
    DAWN, DAY, DUSK, NIGHT;

    public String id() {
        return name().toLowerCase(java.util.Locale.ROOT);
    }

    /**
     * Phases follow the vanilla sky: dawn 23000–999, day 1000–11999, dusk 12000–13799, night 13800–22999.
     *
     * @param dayTime world time; any value (taken modulo 24000)
     */
    public static DayPhase of(long dayTime) {
        long t = Math.floorMod(dayTime, 24_000L);
        if (t >= 23_000 || t < 1_000) return DAWN;
        if (t < 12_000) return DAY;
        if (t < 13_800) return DUSK;
        return NIGHT;
    }
}
