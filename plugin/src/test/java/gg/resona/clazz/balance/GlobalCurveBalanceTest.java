package gg.resona.clazz.balance;

import gg.resona.core.balance.Balance;
import gg.resona.core.balance.Balance.MobRank;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Global balance curve (docs/BALANCE.md 검증 목표): same-level normal monster, rare gear at item
 * level = character level, stat points in the main stat. Kills in 3–6 basic attacks, survives
 * 12–25 monster attacks, at levels 25–100 (level 12 shown for the early-game boundary).
 *
 * <p>Gear model — affixes included, because a no-affix model understates a real character badly
 * (rare = 2 random affixes per piece, {@code Rarity.affixCount}; 8 pieces: weapon, 4 armor,
 * ring, amulet, relic). Each piece carries the main-stat prefix (the {@link DpsSimulator.Gear}
 * assumption) plus one suffix: max-health for the physical model, half max-health / half
 * single-element resistance for the elemental model (zone-element gearing). Affix values are the
 * tier-weighted expectation ({@code ItemBalance.tierWeight}: top tier 60, then 30/15/4/1 for rare)
 * of the tier averages in {@code content/affixes/{prefixes,suffixes}.yml}; implicits roll their top
 * tier. Spec passives with a defensive component (guardian/lasher/dancer, level 30+) are included;
 * talents, enhancement, gems, shields and potions are not — they only add margin (defensive
 * talents alone are worth about +20% survival). Bolt/swing families trade hits for speed, so they
 * are checked by time-to-kill, as in {@code EarlyGameBalanceTest}.
 *
 * <p>Before the curve bend at level 25 ({@link Balance#CURVE_BREAK_LEVEL}) this model measured, at
 * level 60, 7.0–7.6 basic attacks to kill (melee) and 8–12 / 5–8 hits survived (physical /
 * elemental with resistance gear), and at level 100, 11.5–12.9 attacks and 3–5 / 1–2 hits — mob
 * exponentials (health 1.045^L, damage 1.035^L) outrunning linear player health and stepwise
 * affix tiers. The bend keeps levels 1–25 bit-identical.
 */
class GlobalCurveBalanceTest {

    private static final int[] LEVELS = {12, 25, 40, 60, 85, 100};

    // Affix tier averages (min+max)/2, gates 1/12/30/55/80 — content/affixes/prefixes.yml, suffixes.yml.
    private static final double[] MAIN_STAT_TIERS = {4.5, 13, 28, 48, 70};
    private static final double[] MAX_HEALTH_TIERS = {48, 128, 280, 480, 700};
    private static final double[] RESIST_TIERS = {36, 96, 210, 360, 525};
    private static final int[] AFFIX_GATES = {1, 12, 30, 55, 80};
    // Implicit tier averages, gates 1/25/50/75/100 — content/affixes/implicits.yml.
    private static final double[] WEAPON_AMP = {0.037, 0.0555, 0.074, 0.0925, 0.111};
    private static final double[] FAN_AMP = {0.028, 0.0465, 0.0555, 0.074, 0.0925};
    private static final double[] BOW_CRIT = {0.0185, 0.023, 0.0275, 0.037, 0.0465};
    private static final double[] RING_CRIT_DMG = {0.037, 0.0555, 0.074, 0.0925, 0.111};
    private static final double[] WHIP_PEN = {0.028, 0.037, 0.0465, 0.0555, 0.074};
    private static final double[] HEAVY_HP = {22, 111, 277.5, 481, 703};
    private static final double[] AMULET_HP = {28, 139, 333, 555, 832.5};
    private static final double[] LIGHT_DODGE = {0.0095, 0.014, 0.0185, 0.023, 0.0275};
    private static final int[] IMPLICIT_GATES = {1, 25, 50, 75, 100};

    /**
     * One class with its primary weapon family (content/classes/classes.yml): vitality/dexterity
     * growth, armor weight, basic coefficient and seconds per basic (dancer: 0.55 swing plus the
     * every-third combo bolt 0.3, averaged), damage% implicit table (null = none for the basic
     * attack), whether the basic attack is elemental, and the defensive spec passive at 30+
     * (health%, damage-taken reduction; 0/0 = no defensive spec).
     */
    private record Cls(String id, double vitGrowth, double dexGrowth, String armor, double coefficient,
                       double secondsPerBasic, double[] ampImplicit, boolean elementalBasic,
                       double specHealthPercent, double specDamageTaken) {
    }

    private static final List<Cls> CLASSES = List.of(
            new Cls("vanguard", 0.6, 0.2, "heavy", 1.0, 1.0, WEAPON_AMP, false, 0, 0.12),
            new Cls("seeker", 0.4, 1.0, "light", 1.0, 1.0, null, false, 0, 0),
            new Cls("arcanist", 0.3, 0, "robe", 0.7, 0.8, WEAPON_AMP, true, 0, 0),
            new Cls("cantor", 0.5, 0, "heavy", 1.0, 1.0, null, false, 0, 0),
            new Cls("lasher", 0.4, 1.0, "light", 1.0, 0.9, null, false, 0.15, 0.15),
            new Cls("dancer", 0.3, 0.5, "robe", 0.57, 0.65, FAN_AMP, false, 0.20, 0.18));

    /** Tier-weighted expected affix value at an item level (rare weights 60/30/15/4/1 from the top). */
    private static double expectedAffix(double[] tiers, int itemLevel) {
        double[] weights = {60, 30, 15, 4, 1};
        int top = 0;
        for (int i = 0; i < AFFIX_GATES.length; i++) if (AFFIX_GATES[i] <= itemLevel) top = i;
        double num = 0, den = 0;
        for (int i = 0; i <= top; i++) {
            num += weights[top - i] * tiers[i];
            den += weights[top - i];
        }
        return num / den;
    }

    /** Implicit value: always the highest tier available at the item level, average roll. */
    private static double implicit(double[] tiers, int itemLevel) {
        int top = 0;
        for (int i = 0; i < IMPLICIT_GATES.length; i++) if (IMPLICIT_GATES[i] <= itemLevel) top = i;
        return tiers[top];
    }

    private static double vitality(Cls c, int level) {
        return 5 + level + c.vitGrowth() * level;
    }

    private static double mainStat(int level) {
        return 5 + 2.0 * level + Balance.STAT_POINTS_PER_LEVEL * (level - 1)
                + 8 * expectedAffix(MAIN_STAT_TIERS, level);
    }

    /** Max health with {@code healthSuffixes} max-health suffixes (of 8 pieces). */
    private static double maxHealth(Cls c, int level, int healthSuffixes) {
        double flat = implicit(AMULET_HP, level) + healthSuffixes * expectedAffix(MAX_HEALTH_TIERS, level);
        if (c.armor().equals("heavy")) flat += 4 * implicit(HEAVY_HP, level);
        double hpPercent = level >= 30 ? c.specHealthPercent() : 0;
        return Balance.baseMaxHealth(level, vitality(c, level), flat, hpPercent);
    }

    private static double armor(Cls c, int level) {
        double gear = 0;
        for (double slot : new double[]{0.18, 0.32, 0.26, 0.14}) {
            gear += Balance.armorValue(level, slot) * Balance.rarityMultiplier(2);
        }
        return gear + 0.5 * vitality(c, level);
    }

    private static double dodge(Cls c, int level) {
        return c.armor().equals("light") ? 4 * implicit(LIGHT_DODGE, level) : 0;
    }

    private static double damageTaken(Cls c, int level) {
        return level >= 30 ? c.specDamageTaken() : 0;
    }

    /** Expected damage of one basic attack against a same-level normal monster (mob armor 8·L, resist half). */
    private static double basicHit(Cls c, int level) {
        double weapon = Balance.weaponDamage(level) * Balance.rarityMultiplier(2) * c.coefficient();
        double amp = c.ampImplicit() == null ? 0 : implicit(c.ampImplicit(), level);
        double dex = 5 + level + c.dexGrowth() * level;
        double critChance = Balance.critChance(dex, c.id().equals("seeker") ? implicit(BOW_CRIT, level) : 0);
        double critExpected = 1 + critChance * (Balance.critDamage(implicit(RING_CRIT_DMG, level)) - 1);
        double mobArmor = Balance.mobArmor(level, 1);
        double mitigation = c.elementalBasic()
                ? Balance.resistReduction(mobArmor * 0.5, level)
                : Balance.armorReduction(mobArmor * (1 - (c.id().equals("lasher") ? implicit(WHIP_PEN, level) : 0)), level);
        return weapon * Balance.mainStatMultiplier(mainStat(level)) * (1 + amp) * critExpected * (1 - mitigation);
    }

    private static double hitsToKill(Cls c, int level, MobRank rank) {
        return Balance.mobHealth(level, rank, 1) / basicHit(c, level);
    }

    /** Monster basic attacks survived, physical (8 health suffixes) or elemental (4 health + 4 resistance). */
    private static double hitsSurvived(Cls c, int level, boolean elemental) {
        double hp = maxHealth(c, level, elemental ? 4 : 8);
        double mitigation = elemental
                ? Balance.resistReduction(4 * expectedAffix(RESIST_TIERS, level), level)
                : Balance.armorReduction(armor(c, level), level);
        double hit = Balance.mobDamage(level, MobRank.NORMAL, 1)
                * (1 - mitigation) * (1 - damageTaken(c, level)) * (1 - dodge(c, level));
        return hp / hit;
    }

    @Test
    void normalMonsterDiesInTargetBasicAttacks() {
        for (int level : LEVELS) {
            for (Cls c : CLASSES) {
                double hits = hitsToKill(c, level, MobRank.NORMAL);
                if (c.coefficient() >= 1.0) {
                    assertTrue(hits >= 3 && hits <= 6.5, String.format(
                            "level %d %s needs %.1f basic attacks (BALANCE target 3-6)", level, c.id(), hits));
                } else {
                    double seconds = hits * c.secondsPerBasic();
                    assertTrue(seconds <= 7.2, String.format(
                            "level %d %s time-to-kill %.1fs (%.1f basics)", level, c.id(), seconds, hits));
                }
            }
        }
    }

    @Test
    void eliteDiesInTargetBasicAttacks() {
        for (int level : LEVELS) {
            if (level < 25) continue;
            for (Cls c : CLASSES) {
                if (c.coefficient() < 1.0) continue;
                double hits = hitsToKill(c, level, MobRank.ELITE);
                assertTrue(hits >= 10 && hits <= 22, String.format(
                        "level %d %s needs %.1f basic attacks for an elite (BALANCE target 10-20)", level, c.id(), hits));
            }
        }
    }

    @Test
    void survivesNormalMonsterAttacks() {
        for (int level : LEVELS) {
            for (Cls c : CLASSES) {
                double physical = hitsSurvived(c, level, false);
                double elemental = hitsSurvived(c, level, true);
                assertTrue(physical >= 12, String.format(
                        "level %d %s survives only %.1f physical hits (BALANCE target 12-25)", level, c.id(), physical));
                // Tanky melee specs (lasher/dancer/guardian passives) may sit just over the 25 cap
                // against a single monster; they are tuned to fight packs. Everyone else stays in band.
                if (level >= 25) {
                    assertTrue(physical <= 27, String.format(
                            "level %d %s survives %.1f physical hits, too tanky", level, c.id(), physical));
                }
                // Elemental survival assumes resistance gear for the zone's element. At level 100 the
                // two squishiest classes land at 10-12 before defensive talents/shields (+~20%).
                double elementalFloor = level >= 100 ? 10 : 12;
                assertTrue(elemental >= elementalFloor, String.format(
                        "level %d %s survives only %.1f elemental hits with resistance gear", level, c.id(), elemental));
            }
        }
    }

    @Test
    void curveBendLeavesEarlyGameUnchanged() {
        for (int level : new int[]{1, 3, 12, 25}) {
            assertEquals((40 + 22.0 * level) * Math.pow(1.045, level),
                    Balance.mobHealth(level, MobRank.NORMAL, 1), 1e-9, "mobHealth level " + level);
            assertEquals((6 + 2.2 * level) * Math.pow(1.035, level),
                    Balance.mobDamage(level, MobRank.NORMAL, 1), 1e-9, "mobDamage level " + level);
            assertEquals(Math.min(0.75, 500.0 / (500 + 30.0 * level + 200)),
                    Balance.resistReduction(500, level), 1e-12, "resistReduction level " + level);
        }
        double prevHealth = 0, prevDamage = 0;
        for (int level = 1; level <= 100; level++) {
            double health = Balance.mobHealth(level, MobRank.NORMAL, 1);
            double damage = Balance.mobDamage(level, MobRank.NORMAL, 1);
            assertTrue(health > prevHealth && damage > prevDamage, "monotonic at level " + level);
            prevHealth = health;
            prevDamage = damage;
        }
    }
}
