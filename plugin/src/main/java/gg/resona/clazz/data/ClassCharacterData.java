package gg.resona.clazz.data;

/** {@code clazz.character} (character): creation choices and one-time grants. */
public final class ClassCharacterData {
    /** Weapon family chosen at creation (WeaponType id). */
    public String weapon;
    /** Starting kit and starting skills already granted. */
    public boolean kitGranted;
    /** Specialization id (chosen at level 30 by the specialization system), null = none. */
    public String spec;
    /** Wall clock time the specialization was chosen (ms), 0 = never. */
    public long specChosenAt;
}
