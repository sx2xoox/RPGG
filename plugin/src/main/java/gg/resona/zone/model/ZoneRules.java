package gg.resona.zone.model;

/**
 * Gameplay rules of a zone.
 *
 * @param pvp          players may harm each other (both attacker and victim must stand in PvP zones)
 * @param mobSpawning  vanilla/natural spawns allowed (plugin spawns such as custom mobs are governed by spawn groups)
 * @param build        players may break/place blocks (survival mode instead of adventure)
 * @param fallDamage   multiplier on RPG fall damage (0 = none)
 * @param flight       creative-style flight allowed for survival/adventure players
 * @param enterable    false = soft border: players are pushed back
 * @param weather      per-player weather lock
 * @param time         per-player fixed time of day (0..23999), or -1 for none
 * @param ambient      sound or music cue played on entry (null = none)
 */
public record ZoneRules(boolean pvp, boolean mobSpawning, boolean build, double fallDamage, boolean flight,
                        boolean enterable, Weather weather, long time, SoundCue ambient) {

    public enum Weather { NONE, CLEAR, RAIN }

    /** Rules outside every zone and for {@link ZoneType#FIELD}. */
    public static final ZoneRules DEFAULT = new ZoneRules(false, true, false, 1, false, true, Weather.NONE, -1, null);

    public boolean locksTime() {
        return time >= 0;
    }
}
