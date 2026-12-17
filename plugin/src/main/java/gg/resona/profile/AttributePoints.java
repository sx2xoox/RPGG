package gg.resona.profile;

/** {@code core.attributes}: player-allocated primary stat points. */
public final class AttributePoints {
    public int strength;
    public int dexterity;
    public int intelligence;
    public int vitality;
    public int spirit;
    /** Points granted but not yet allocated. */
    public int unspent;
    /** Number of free resets used (first reset is free, then gold cost scales). */
    public int resets;

    public int allocated() {
        return strength + dexterity + intelligence + vitality + spirit;
    }
}
