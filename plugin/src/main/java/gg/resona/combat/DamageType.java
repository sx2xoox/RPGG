package gg.resona.combat;

/**
 * Damage categories. They decide which parts of the pipeline apply:
 * <ul>
 *   <li>MELEE, PROJECTILE, SKILL: full pipeline (dodge, crit if allowed, mitigation, life steal).</li>
 *   <li>DOT: no dodge, no crit by default, no life steal.</li>
 *   <li>THORNS: reflected damage; no dodge, never reflects again.</li>
 *   <li>ENVIRONMENT: flat amount reduced only by damage reduction; no dodge.</li>
 *   <li>TRUE: flat amount that ignores every reduction except shields.</li>
 * </ul>
 */
public enum DamageType {
    MELEE(true, true),
    PROJECTILE(true, true),
    SKILL(true, true),
    DOT(false, false),
    ENVIRONMENT(false, false),
    THORNS(false, false),
    TRUE(false, false);

    private final boolean dodgeable;
    private final boolean lifeStealable;

    DamageType(boolean dodgeable, boolean lifeStealable) {
        this.dodgeable = dodgeable;
        this.lifeStealable = lifeStealable;
    }

    public boolean dodgeable() {
        return dodgeable;
    }

    public boolean lifeStealable() {
        return lifeStealable;
    }

    /** Types that go through attacker stats, mitigation and level scaling. */
    public boolean scaled() {
        return this != ENVIRONMENT && this != TRUE;
    }
}
