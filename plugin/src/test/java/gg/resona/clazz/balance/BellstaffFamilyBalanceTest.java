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

import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The bell staff sends its sound where it is needed while the hammer stands in front: about the same damage
 * (docs/modules/clazz.md, "성종 지팡이").
 */
class BellstaffFamilyBalanceTest {

    static final double SINGLE_MIN = 0.82, SINGLE_MAX = 1.15, AREA_MIN = 0.8, AREA_MAX = 1.2;

    @Test
    void everyCantorSkillHasItsOwnBellstaffForm() {
        BalanceTable t = BalanceTable.get();
        for (SkillDef s : t.content.skills.values()) {
            if (!s.classId().equals("cantor")) continue;
            SkillDef d = s.forFamily(WeaponType.BELLSTAFF);
            assertTrue(d != s, s.id() + " has a bellstaff variant");
            assertNotEquals(s.description(), d.description(), s.id());
            assertNotEquals(s.name(), d.name(), s.id());
        }
    }

    @Test
    void bellstaffKeepsUpWithTheHammer() {
        BalanceTable t = BalanceTable.get();
        ClassDef c = t.content.classes.get("cantor");
        List<String> report = new ArrayList<>(), bad = new ArrayList<>();
        for (int level : BalanceTable.LEVELS) {
            List<String> specs = new ArrayList<>();
            if (level >= ClassDef.SPEC_LEVEL) specs.addAll(c.specs().keySet());
            else specs.add(null);
            DpsSimulator.Gear gear = t.gear(c, level);
            for (String spec : specs) {
                for (DpsSimulator.Scenario sc : List.of(DpsSimulator.Scenario.SINGLE, DpsSimulator.Scenario.AREA)) {
                    double old = best(t, c, c.weapon(WeaponType.BELLHAMMER), spec, level, gear, sc), own = best(t, c, c.weapon(WeaponType.BELLSTAFF), spec, level, gear, sc);
                    double r = own / old;
                    boolean single = sc == DpsSimulator.Scenario.SINGLE;
                    String line = String.format("L%d %s %s %.2f", level, spec, sc.id(), r);
                    report.add(line);
                    if (r < (single ? SINGLE_MIN : AREA_MIN) || r > (single ? SINGLE_MAX : AREA_MAX)) bad.add(line);
                }
            }
        }
        System.out.println("bellstaff / bellhammer: " + report);
        assertTrue(bad.isEmpty(), () -> bad + " of " + report);
    }

    /** Each weapon gets the better of the talent plans made for either. */
    private static double best(BalanceTable t, ClassDef c, WeaponFamily w, String spec, int level, DpsSimulator.Gear gear, DpsSimulator.Scenario sc) {
        double best = 0;
        for (WeaponType p : List.of(WeaponType.BELLHAMMER, WeaponType.BELLSTAFF)) {
            Map<String, Integer> plan = TalentPlanner.plan(t.sim, c, c.weapon(p), spec, level, gear, t.content.talents.values(), TalentGraph.Rules.DEFAULT, sc);
            best = Math.max(best, t.sim.run(new DpsSimulator.Build(c, w, spec, level, gear, plan, null), sc).dps());
        }
        return best;
    }
}
