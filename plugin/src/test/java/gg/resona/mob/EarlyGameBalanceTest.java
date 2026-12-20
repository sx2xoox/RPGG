package gg.resona.mob;

import gg.resona.clazz.ClassModule;
import gg.resona.core.balance.Balance;
import gg.resona.core.balance.Balance.MobRank;
import gg.resona.item.model.EquipSlot;
import gg.resona.item.roll.ItemBalance;
import gg.resona.mob.model.MobDef;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Early-game difficulty at the fields drop point (HANDOFF §6-B): a fresh character leaves the tutorial at
 * level 2 with the starting kit and meets level 3–4 monsters (local level 3 at (0, 125); the breeze hawk
 * joins at local 4, see {@link SpawnLevelsTest}). Numbers follow the real formulas ({@link Balance},
 * {@link ItemBalance}) and the bundled fields mob multipliers, against the docs/BALANCE.md targets:
 * a normal monster dies in 3–6 basic attacks and the player survives 12–25 of its attacks.
 *
 * <p>Model: attribute points in the main stat, implicit averages (heavy armor +22 health per piece,
 * light armor 0.95% dodge per piece), expected crits, no random affixes, no skills. Bolt/swing families
 * trade hits for speed, so they are checked by time-to-kill instead of hit count. The wind dancer's swing
 * coefficient was raised 0.37 → 0.55 (combo bolt 0.6 → 0.3) after this model left it at roughly 1.7× the
 * other classes' time-to-kill; it now meets the same bounds as everyone else. The combo bolt is not
 * counted here (it can miss the cone target), so the real time-to-kill is a little faster still.
 */
class EarlyGameBalanceTest {

    private static final int PLAYER_LEVEL = 2;

    /** One class with its primary weapon family: vitality growth, armor weight, family factor, basic coefficient, seconds per basic. */
    private record Fresh(String id, double vitalityGrowth, String armor, double familyFactor,
                         double coefficient, double secondsPerBasic, double implicitDamagePercent) {
    }

    private static final List<Fresh> CLASSES = List.of(
            new Fresh("vanguard", 0.6, "heavy", 1.0, 1.0, 1.0, 0.037),
            new Fresh("seeker", 0.4, "light", 1.0, 1.0, 1.0, 0),
            new Fresh("arcanist", 0.3, "robe", 1.0, 0.7, 0.8, 0.037),
            new Fresh("cantor", 0.5, "heavy", 1.0, 1.0, 1.0, 0),
            new Fresh("lasher", 0.4, "light", 1.0, 0.7, 0.9, 0),
            new Fresh("dancer", 0.3, "robe", 1.0, 0.55, 0.65, 0.028));

    private final BundledMobContent c = BundledMobContent.get();

    private double maxHealth(Fresh f) {
        double vitality = 5 + PLAYER_LEVEL + f.vitalityGrowth() * PLAYER_LEVEL;
        double flat = f.armor().equals("heavy") ? 4 * 22 : 0; // implicit_heavy average, item level < 25 tier
        return Balance.baseMaxHealth(PLAYER_LEVEL, vitality, flat, 0);
    }

    private double armor(Fresh f) {
        double vitality = 5 + PLAYER_LEVEL + f.vitalityGrowth() * PLAYER_LEVEL;
        double gear = 0;
        for (EquipSlot slot : List.of(EquipSlot.HELMET, EquipSlot.CHEST, EquipSlot.LEGS, EquipSlot.BOOTS)) {
            gear += ItemBalance.armor(ClassModule.STARTER_KIT_ITEM_LEVEL, slot, ClassModule.STARTER_KIT_RARITY, 1.0);
        }
        return gear + 0.5 * vitality; // StatService.finish
    }

    /** Expected damage of one basic attack against a monster of the given level (mob armor = 8 × level). */
    private double basicHit(Fresh f, int mobLevel) {
        double weapon = ItemBalance.weaponAverage(ClassModule.STARTER_KIT_ITEM_LEVEL,
                ClassModule.STARTER_KIT_RARITY, 1.0) * f.familyFactor() * f.coefficient();
        double mainStat = 5 + PLAYER_LEVEL + PLAYER_LEVEL + 3.0 * (PLAYER_LEVEL - 1); // base + growth + points
        double critExpected = 1 + Balance.critChance(7, 0) * 0.5;
        return weapon * Balance.mainStatMultiplier(mainStat) * (1 + f.implicitDamagePercent()) * critExpected
                * (1 - Balance.armorReduction(Balance.mobArmor(mobLevel, 1), PLAYER_LEVEL))
                * Balance.levelDiffDamageFactor(PLAYER_LEVEL, mobLevel);
    }

    /** Expected damage of one monster basic attack (dodge folded in for light armor). */
    private double mobHit(Fresh f, MobDef mob, int mobLevel) {
        double hit = Balance.mobDamage(mobLevel, mob.rank(), mob.damageMult())
                * (1 - Balance.armorReduction(armor(f), mobLevel))
                * Balance.levelDiffDamageFactor(mobLevel, PLAYER_LEVEL);
        return f.armor().equals("light") ? hit * (1 - 4 * 0.0095) : hit;
    }

    private double hitsToKill(Fresh f, String mobId, int mobLevel) {
        MobDef mob = c.mobs.get(mobId);
        return Balance.mobHealth(mobLevel, mob.rank(), mob.hpMult()) / basicHit(f, mobLevel);
    }

    @Test
    void freshCharacterKillsDropPointMonstersInTargetTime() {
        // Drop point spawns: rats and bandits at level 3, crossbowmen clamped to their minimum 4.
        String[][] targets = {{"echo_rat", "3"}, {"field_bandit", "3"}, {"field_bandit_archer", "4"}};
        for (Fresh f : CLASSES) {
            for (String[] t : targets) {
                double hits = hitsToKill(f, t[0], Integer.parseInt(t[1]));
                double seconds = hits * f.secondsPerBasic();
                if (f.coefficient() >= 1.0) {
                    assertTrue(hits <= 6.5, f.id() + " needs " + hits + " basic attacks for " + t[0]
                            + " (BALANCE target 3-6)");
                }
                assertTrue(seconds <= 7.0, f.id() + " time-to-kill " + t[0] + " is " + seconds + "s");
            }
        }
    }

    @Test
    void freshCharacterSurvivesDropPointMonsters() {
        String[][] targets = {{"echo_rat", "3"}, {"field_bandit", "3"}, {"field_bandit_archer", "4"}};
        for (Fresh f : CLASSES) {
            for (String[] t : targets) {
                MobDef mob = c.mobs.get(t[0]);
                double survived = maxHealth(f) / mobHit(f, mob, Integer.parseInt(t[1]));
                assertTrue(survived >= 12, f.id() + " survives only " + survived + " hits from " + t[0]
                        + " (BALANCE target 12-25)");
            }
        }
    }

    @Test
    void banditAndRatsPackDoesNotKillAFreshCharacter() {
        // The recorded death scenario: one bandit plus two rats, group aggro, every attack landing while
        // the player kills the bandit with basic attacks only (skills and potions only help).
        MobDef bandit = c.mobs.get("field_bandit");
        MobDef rat = c.mobs.get("echo_rat");
        for (Fresh f : CLASSES) {
            double incomingPerSecond = mobHit(f, bandit, 3) + 2 * mobHit(f, rat, 3); // melee: 1 attack/s
            double seconds = hitsToKill(f, "field_bandit", 3) * f.secondsPerBasic();
            double fraction = incomingPerSecond * seconds / maxHealth(f);
            assertTrue(fraction < 0.65, f.id() + " loses " + (fraction * 100) + "% health to bandit + 2 rats");
        }
    }

    @Test
    void fieldsElitesDieWithinTheEliteTarget() {
        // BALANCE target: elite 10-20 basic attacks at same level with rare gear (melee primary shown;
        // bolt/swing families land in the same time window). Level 11, rare item level 11 weapon.
        for (String id : List.of("bandit_captain", "old_ram")) {
            MobDef mob = c.mobs.get(id);
            double weapon = ItemBalance.weaponAverage(11, gg.resona.item.model.Rarity.RARE, 1.0);
            double mainStat = 5 + 11 + 11 + 3.0 * 10;
            double hit = weapon * Balance.mainStatMultiplier(mainStat) * (1 + Balance.critChance(12, 0) * 0.5)
                    * (1 - Balance.armorReduction(Balance.mobArmor(11, 1), 11));
            double hits = Balance.mobHealth(11, MobRank.ELITE, mob.hpMult()) / hit;
            assertTrue(hits >= 10 && hits <= 21, id + " takes " + hits + " basic attacks (BALANCE target 10-20)");
        }
    }

    @Test
    void fieldsWildsKeepsTheEntrancePackSmall() {
        assertTrue(c.groups.get("fields_wilds").perPlayer() <= 4,
                "fields per-player cap stays below the other zones (6) for fresh characters");
    }
}
