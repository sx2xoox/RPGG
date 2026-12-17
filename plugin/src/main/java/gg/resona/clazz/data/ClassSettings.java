package gg.resona.clazz.data;

/** {@code clazz.settings} (account): casting preferences shared by all characters. */
public final class ClassSettings {
    /** Right-click with a class weapon casts skill slot 1 (families without their own right-click use). */
    public boolean quickCast;
    /** Leave Resonance Stance automatically after a few seconds without casting. */
    public boolean autoExitStance = true;
}
