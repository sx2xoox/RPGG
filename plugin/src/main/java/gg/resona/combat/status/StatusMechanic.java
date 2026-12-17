package gg.resona.combat.status;

/**
 * Built-in behaviors a status effect definition can use. Several content definitions may share a
 * mechanic with different numbers (e.g. {@code weaken} and the death debuff {@code disrupted_echo}).
 * {@code magnitude} meaning per mechanic:
 * <ul>
 *   <li>BURN, BLEED: weapon-damage coefficient per second per stack (BLEED only while moving).</li>
 *   <li>CHILL: movement slow per stack.</li>
 *   <li>SHOCK: damage taken increase per stack.</li>
 *   <li>WEAKEN / EMPOWER: damage dealt decrease / increase per stack.</li>
 *   <li>HASTE: movement and attack speed increase per stack.</li>
 *   <li>FORTIFY: armor and resistance increase per stack.</li>
 *   <li>REGEN: fraction of max health healed per second per stack (when no potency is given).</li>
 *   <li>SHIELD: absorb amount as a fraction of the target's max health per stack, used when no explicit potency is given.</li>
 *   <li>STUN, FREEZE, SILENCE, ROOT: unused.</li>
 * </ul>
 */
public enum StatusMechanic {
    BURN(true, true),
    CHILL(true, false),
    FREEZE(true, false),
    SHOCK(true, false),
    BLEED(true, true),
    STUN(true, false),
    WEAKEN(true, false),
    SILENCE(true, false),
    HASTE(false, false),
    SHIELD(false, false),
    REGEN(false, false),
    EMPOWER(false, false),
    FORTIFY(false, false),
    /** Cannot move or jump; may still attack and cast. Shares diminishing returns with stun/freeze. */
    ROOT(true, false);

    private final boolean harmful;
    private final boolean damageOverTime;

    StatusMechanic(boolean harmful, boolean damageOverTime) {
        this.harmful = harmful;
        this.damageOverTime = damageOverTime;
    }

    public boolean harmfulByDefault() {
        return harmful;
    }

    public boolean damageOverTime() {
        return damageOverTime;
    }

    /** Prevents movement, attacks and casting; subject to diminishing returns. */
    public boolean control() {
        return this == STUN || this == FREEZE;
    }

    /** Subject to diminishing returns and control resistance (control effects and root). */
    public boolean diminished() {
        return control() || this == ROOT;
    }

    /** Changes vanilla movement/jump/attack-speed attributes. */
    public boolean affectsAttributes() {
        return this == CHILL || this == STUN || this == FREEZE || this == HASTE || this == ROOT;
    }
}
