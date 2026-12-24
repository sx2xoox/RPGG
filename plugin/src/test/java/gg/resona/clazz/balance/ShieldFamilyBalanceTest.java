package gg.resona.clazz.balance;

import gg.resona.clazz.model.ClassDef;
import gg.resona.clazz.model.WeaponFamily;
import gg.resona.clazz.skill.SkillDef;
import gg.resona.clazz.talent.TalentGraph;
import gg.resona.item.model.WeaponType;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The vanguard's sword-and-shield family plays its own defensive kit ({@code by_weapon.sword_shield}): it deals
 * less damage than the greatsword (weapon factor 0.85, guard counters and shields instead of bleed and launch) but
 * not so much less that the family is a trap. Band: 75–100% of the greatsword at every level and spec, single and
 * five targets. (Level 10 single target sits at ~99%: the faster one-handed swing evens out the 0.85 weapon factor
 * before the variants of leap slam and fissure unlock; the simulator gives shields, guard and weaken no value.)
 */
class ShieldFamilyBalanceTest {

    static final double MIN = 0.75, MAX = 1.0;
    /** The guardian is the shield's own specialization: against groups the shield may about match the greatsword. */
    static final double GUARDIAN_AREA_MAX = 1.05;

    @Test
    void shieldVariantsExistForTheDefensiveSkills() {
        BalanceTable t = BalanceTable.get();
        for (String id : List.of("charge_slash", "resonant_guard", "leap_slam", "fissure")) {
            SkillDef base = t.content.skills.get(id);
            assertTrue(base.hasVariants(), id);
            assertNotSame(base, base.forFamily(WeaponType.SWORD_SHIELD), id + " has a sword_shield variant");
            assertTrue(base.forFamily(WeaponType.GREATSWORD) == base, id + " greatsword plays the base skill");
        }
    }

    @Test
    void swordAndShieldTradesSomeDamageForDefence() {
        BalanceTable t = BalanceTable.get();
        ClassDef c = t.content.classes.get("vanguard");
        WeaponFamily great = c.weapon(WeaponType.GREATSWORD);
        WeaponFamily shield = c.weapon(WeaponType.SWORD_SHIELD);
        List<String> report = new ArrayList<>();
        List<String> bad = new ArrayList<>();
        for (int level : BalanceTable.LEVELS) {
            List<String> specs = new ArrayList<>();
            if (level >= ClassDef.SPEC_LEVEL) specs.addAll(c.specs().keySet());
            else specs.add(null);
            DpsSimulator.Gear gear = t.gear(c, level);
            for (String spec : specs) {
                for (DpsSimulator.Scenario sc : List.of(DpsSimulator.Scenario.SINGLE, DpsSimulator.Scenario.AREA)) {
                    // the planner is greedy and may stop at a lesser plan for one family: each gets the better of both plans
                    List<Map<String, Integer>> plans = List.of(plan(t, c, great, spec, level, gear, sc), plan(t, c, shield, spec, level, gear, sc));
                    double g = best(t, c, great, spec, level, gear, sc, plans);
                    double s = best(t, c, shield, spec, level, gear, sc, plans);
                    double ratio = s / g;
                    report.add(String.format("L%d %s %s %.2f", level, spec, sc.id(), ratio));
                    double max = "guardian".equals(spec) && sc == DpsSimulator.Scenario.AREA ? GUARDIAN_AREA_MAX : MAX;
                    if (ratio < MIN || ratio > max) bad.add(String.format(
                            "level %d %s %s: sword_shield %.1f vs greatsword %.1f = %.2f (band %.2f-%.2f)",
                            level, spec, sc.id(), s, g, ratio, MIN, max));
                }
            }
        }
        assertTrue(bad.isEmpty(), () -> bad + " " + report);
        System.out.println("sword_shield / greatsword: " + report);
    }

    private static Map<String, Integer> plan(BalanceTable t, ClassDef c, WeaponFamily w, String spec, int level, DpsSimulator.Gear gear,
                                             DpsSimulator.Scenario sc) {
        return TalentPlanner.plan(t.sim, c, w, spec, level, gear, t.content.talents.values(), TalentGraph.Rules.DEFAULT, sc);
    }

    private static double best(BalanceTable t, ClassDef c, WeaponFamily w, String spec, int level, DpsSimulator.Gear gear,
                               DpsSimulator.Scenario sc, List<Map<String, Integer>> plans) {
        return plans.stream().mapToDouble(p -> t.sim.run(new DpsSimulator.Build(c, w, spec, level, gear, p, null), sc).dps()).max().orElseThrow();
    }
}
