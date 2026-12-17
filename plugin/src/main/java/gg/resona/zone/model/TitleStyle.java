package gg.resona.zone.model;

/**
 * How entering a zone is announced.
 *
 * @param mode    FULL = title + subtitle, SUBTLE = action bar only, NONE = silent
 * @param fadeIn  ticks
 * @param stay    ticks
 * @param fadeOut ticks
 * @param sound   cue on entry (null = module default)
 */
public record TitleStyle(Mode mode, int fadeIn, int stay, int fadeOut, SoundCue sound) {

    public enum Mode { FULL, SUBTLE, NONE }

    public static final TitleStyle DEFAULT = new TitleStyle(Mode.FULL, 10, 50, 20, null);
}
