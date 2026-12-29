package gg.resona.ui.character;

import gg.resona.core.balance.Balance;
import gg.resona.stat.Stat;

/**
 * Derived numbers shown on the character sheet. Every function restates the engine formula it explains
 * ({@link Balance}, {@code StatService.finish}, the combat damage formula) so the tooltip can never disagree with the
 * game; unit tests pin them against {@link Balance}. Pure.
 */
public final class StatFormulas {

    private StatFormulas() {
    }

    /** Caps applied by {@code StatService.finish} / {@link Balance}. */
    public static final double CRIT_CAP = Balance.CRIT_CHANCE_CAP;
    public static final double COOLDOWN_CAP = 0.40;
    public static final double DODGE_CAP = 0.50;
    public static final double DAMAGE_REDUCTION_CAP = 0.60;
    public static final double MITIGATION_CAP = 0.75;
    public static final double MOVE_SPEED_MIN = -0.80;
    public static final double MOVE_SPEED_MAX = 1.00;
    /** Health regeneration multiplier while in combat ({@code ResourceTicker}). */
    public static final double COMBAT_REGEN_FACTOR = 0.2;
    /** Level gap used for the "stronger enemy" line of armor and resistances. */
    public static final int HARDER_ENEMY_GAP = 5;

    /** Baseline primary stat from level alone ({@code AttributeService}: 5 + level). */
    public static int basePrimary(int level) {
        return 5 + Math.max(1, level);
    }

    /** Physical damage reduction of {@code armor} against an attacker of {@code attackerLevel}. */
    public static double armorReduction(double armor, int attackerLevel) {
        return Balance.armorReduction(armor, Math.max(1, attackerLevel));
    }

    /** Elemental damage reduction of {@code resist} against an attacker of {@code attackerLevel}. */
    public static double resistReduction(double resist, int attackerLevel) {
        return Balance.resistReduction(resist, Math.max(1, attackerLevel));
    }

    /** Armor needed to reach the mitigation cap against a same-level attacker. */
    public static double armorForCap(int level) {
        // r = A / (A + k) = cap  ->  A = cap * k / (1 - cap)
        double k = 50.0 * Math.max(1, level) + 400.0;
        return MITIGATION_CAP * k / (1 - MITIGATION_CAP);
    }

    /**
     * Health a same-level physical attacker has to remove: max health divided by what armor and flat damage reduction
     * let through (dodge is excluded: it is random, not reliable mitigation).
     */
    public static double effectiveHealth(double maxHealth, double armor, double damageReduction, int level) {
        double through = (1 - armorReduction(armor, level)) * (1 - Math.clamp(damageReduction, 0, DAMAGE_REDUCTION_CAP));
        return through <= 0 ? maxHealth : maxHealth / through;
    }

    /** Expected multiplier of a hit from crits: {@code 1 + chance × (critDamage − 1)}. */
    public static double critExpectation(double critChance, double critDamage) {
        return 1 + Math.clamp(critChance, 0, 1) * Math.max(0, critDamage - 1);
    }

    /**
     * Average weapon-hit multiplier against an unarmored, same-level normal enemy: main stat × additive damage%
     * (general + physical or magic) × crit expectation. Mirrors the damage engine's weapon-roll path.
     */
    public static double expectedDamageFactor(double mainStat, double amplifier, double critChance, double critDamage) {
        return Balance.mainStatMultiplier(Math.max(0, mainStat)) * Math.max(0.1, 1 + amplifier)
                * critExpectation(critChance, critDamage);
    }

    /** Average weapon damage of one basic hit with {@link #expectedDamageFactor}. */
    public static double expectedHit(double weaponMin, double weaponMax, double factor) {
        return (weaponMin + Math.max(weaponMin, weaponMax)) / 2.0 * factor;
    }

    /** Flat bonus damage% granted by the main stat ({@link Balance#mainStatMultiplier} − 1). */
    public static double mainStatBonus(double mainStat) {
        return Balance.mainStatMultiplier(Math.max(0, mainStat)) - 1;
    }

    /**
     * Splits max health into its parts: {@code (200 + 18·L + 12·VIT + flat) × (1 + HP%)}. Returns
     * {base, vitality part, flat from gear and other sources, percent}. The flat part is derived from the final value.
     */
    public static double[] healthParts(double maxHealth, int level, double vitality, double healthPercent) {
        double base = 200 + 18.0 * Math.max(1, level);
        double vit = 12.0 * vitality;
        double pct = healthPercent;
        double before = pct <= -1 ? 0 : maxHealth / (1 + pct);
        double flat = before - base - vit;
        if (Math.abs(flat) < 0.5) flat = 0;
        return new double[]{base, vit, flat, pct};
    }

    /** Health regenerated per second while in combat. */
    public static double combatRegen(double regen) {
        return regen * COMBAT_REGEN_FACTOR;
    }

    /** True when a capped stat sits at (or, from an admin grant, above) its cap. */
    public static boolean atCap(double value, double cap) {
        return value >= cap - 1e-9;
    }

    /** Cap of a stat as clamped by the stat sheet, or NaN when the stat has none. */
    public static double cap(Stat stat) {
        return switch (stat) {
            case CRIT_CHANCE -> CRIT_CAP;
            case COOLDOWN_REDUCTION -> COOLDOWN_CAP;
            case DODGE_CHANCE -> DODGE_CAP;
            case DAMAGE_REDUCTION -> DAMAGE_REDUCTION_CAP;
            case MOVE_SPEED_PERCENT -> MOVE_SPEED_MAX;
            default -> Double.NaN;
        };
    }

    // ------------------------------------------------------------------ primary stat effects

    /** Crit chance granted by dexterity (0.05% per point). */
    public static double dexCrit(double dex) {
        return 0.0005 * dex;
    }

    /** Attack speed granted by dexterity (0.1% per point). */
    public static double dexAttackSpeed(double dex) {
        return 0.001 * dex;
    }

    /** Max mana granted by intelligence (2 per point). */
    public static double intMana(double intel) {
        return 2 * intel;
    }

    /** Max health granted by vitality before health% (12 per point). */
    public static double vitHealth(double vit) {
        return 12 * vit;
    }

    /** Armor granted by vitality (0.5 per point). */
    public static double vitArmor(double vit) {
        return 0.5 * vit;
    }

    /** Max mana granted by spirit (1 per point). */
    public static double spiMana(double spi) {
        return spi;
    }

    /** Mana regeneration per second granted by spirit (0.05 per point). */
    public static double spiManaRegen(double spi) {
        return 0.05 * spi;
    }

    /** Healing bonus granted by spirit (0.3% per point). */
    public static double spiHealing(double spi) {
        return Balance.HEALING_PER_SPIRIT * spi;
    }

    /** Cooldown reduction granted by spirit before the 40% cap (0.03% per point). */
    public static double spiCooldown(double spi) {
        return 0.0003 * spi;
    }
}
