package gg.resona.combat;

import java.util.Objects;

/**
 * One damage instance. Build with {@link #builder(Combatant, Combatant)}.
 *
 * <p>Base amount: by default a roll between the attacker's {@code WEAPON_DAMAGE_MIN/MAX} multiplied by
 * {@link #coefficient()} (skills pass their skill coefficient, melee passes the attack-charge factor).
 * With {@link Builder#flat(double)} the base is that flat amount times the coefficient and the
 * attacker's main stat and damage% buckets are skipped (used for snapshotted DoT potency, thorns,
 * environment and true damage).
 */
public final class DamageRequest {

    private final Combatant attacker;
    private final Combatant target;
    private final DamageType type;
    private final Element element;
    private final double coefficient;
    private final double flatBase;
    private final boolean canCrit;
    private final boolean ignoreArmor;
    private final boolean noLifeSteal;
    private final boolean aoe;
    private final boolean noThorns;
    private final boolean silent;
    private final boolean fromVanilla;
    private final String sourceSkill;
    private final String environmentCause;
    private final double critBonus;

    private DamageRequest(Builder b) {
        this.attacker = b.attacker;
        this.target = b.target;
        this.type = b.type;
        this.element = b.element;
        this.coefficient = b.coefficient;
        this.flatBase = b.flatBase;
        this.canCrit = b.canCrit == null ? (b.type == DamageType.MELEE || b.type == DamageType.PROJECTILE || b.type == DamageType.SKILL) : b.canCrit;
        this.ignoreArmor = b.ignoreArmor;
        this.noLifeSteal = b.noLifeSteal;
        this.aoe = b.aoe;
        this.noThorns = b.noThorns;
        this.silent = b.silent;
        this.fromVanilla = b.fromVanilla;
        this.sourceSkill = b.sourceSkill;
        this.environmentCause = b.environmentCause;
        this.critBonus = b.critBonus;
    }

    /** Extra crit chance (0..1, added to the attacker's stat) for this hit only, e.g. a whip tip strike. */
    public double critBonus() {
        return critBonus;
    }

    public static Builder builder(Combatant attacker, Combatant target) {
        return new Builder(attacker, target);
    }

    /** Null for environmental damage or when the source is unknown. */
    public Combatant attacker() {
        return attacker;
    }

    public Combatant target() {
        return target;
    }

    public DamageType type() {
        return type;
    }

    public Element element() {
        return element;
    }

    public double coefficient() {
        return coefficient;
    }

    /** Flat base amount, or NaN to roll weapon damage. */
    public double flatBase() {
        return flatBase;
    }

    public boolean hasFlatBase() {
        return !Double.isNaN(flatBase);
    }

    public boolean canCrit() {
        return canCrit;
    }

    public boolean ignoreArmor() {
        return ignoreArmor;
    }

    public boolean noLifeSteal() {
        return noLifeSteal;
    }

    public boolean isAoE() {
        return aoe;
    }

    public boolean noThorns() {
        return noThorns;
    }

    /** No floating damage number. */
    public boolean silent() {
        return silent;
    }

    /** Originates from a vanilla damage event (hurt animation and knockback already played). */
    public boolean fromVanilla() {
        return fromVanilla;
    }

    /** Skill id that produced this damage (SKILL and skill-applied DOT), else null. */
    public String sourceSkill() {
        return sourceSkill;
    }

    /** For ENVIRONMENT damage: lower-case vanilla cause name (fall, lava, ...) used for death messages. */
    public String environmentCause() {
        return environmentCause;
    }

    public Builder toBuilder() {
        Builder b = new Builder(attacker, target).type(type).element(element).coefficient(coefficient)
                .ignoreArmor(ignoreArmor).noLifeSteal(noLifeSteal).aoe(aoe).noThorns(noThorns).silent(silent)
                .skill(sourceSkill).environmentCause(environmentCause);
        b.flatBase = flatBase;
        b.canCrit = canCrit;
        b.fromVanilla = fromVanilla;
        b.critBonus = critBonus;
        return b;
    }

    public static final class Builder {
        private final Combatant attacker;
        private final Combatant target;
        private DamageType type = DamageType.MELEE;
        private Element element = Element.PHYSICAL;
        private double coefficient = 1.0;
        private double flatBase = Double.NaN;
        private Boolean canCrit;
        private boolean ignoreArmor;
        private boolean noLifeSteal;
        private boolean aoe;
        private boolean noThorns;
        private boolean silent;
        private boolean fromVanilla;
        private String sourceSkill;
        private String environmentCause;
        private double critBonus;

        private Builder(Combatant attacker, Combatant target) {
            this.attacker = attacker;
            this.target = Objects.requireNonNull(target, "target");
        }

        public Builder type(DamageType t) {
            this.type = Objects.requireNonNull(t);
            return this;
        }

        public Builder element(Element e) {
            this.element = Objects.requireNonNull(e);
            return this;
        }

        public Builder coefficient(double c) {
            this.coefficient = Double.isFinite(c) ? Math.max(0, c) : 0;
            return this;
        }

        /** Uses a flat base amount instead of a weapon roll (see class docs). */
        public Builder flat(double amount) {
            this.flatBase = Double.isFinite(amount) ? Math.max(0, amount) : 0;
            return this;
        }

        /** Overrides the default crit eligibility (MELEE/PROJECTILE/SKILL can crit). */
        public Builder critBonus(double bonus) {
            this.critBonus = Math.max(0, bonus);
            return this;
        }

        public Builder canCrit(boolean c) {
            this.canCrit = c;
            return this;
        }

        public Builder ignoreArmor(boolean v) {
            this.ignoreArmor = v;
            return this;
        }

        public Builder noLifeSteal(boolean v) {
            this.noLifeSteal = v;
            return this;
        }

        public Builder aoe(boolean v) {
            this.aoe = v;
            return this;
        }

        public Builder noThorns(boolean v) {
            this.noThorns = v;
            return this;
        }

        public Builder silent(boolean v) {
            this.silent = v;
            return this;
        }

        public Builder skill(String skillId) {
            this.sourceSkill = skillId;
            return this;
        }

        public Builder environmentCause(String cause) {
            this.environmentCause = cause;
            return this;
        }

        /** Internal: marks requests created from vanilla damage events. */
        public Builder fromVanilla(boolean v) {
            this.fromVanilla = v;
            return this;
        }

        public DamageRequest build() {
            return new DamageRequest(this);
        }
    }
}
