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
 * Twin daggers pay for standing next to the enemy: more damage on one target than the bow, about as much or less on a
 * group (docs/modules/clazz.md, "쌍단검"). The simulator never walks: its blades strike without a pause, while in the game the
 * skills themselves carry the player past and away from the target. The band therefore sits above the intended tenth.
 */
class DaggerFamilyBalanceTest {

    static final double SINGLE_MIN = 1.02, SINGLE_MAX = 1.33, AREA_MIN = 0.70, AREA_MAX = 1.15;

    @Test
    void everySeekerSkillHasItsOwnDaggerForm() {
        BalanceTable t = BalanceTable.get();
        for (SkillDef s : t.content.skills.values()) {
            if (!s.classId().equals("seeker")) continue;
            SkillDef d = s.forFamily(WeaponType.DAGGERS);
            assertTrue(d != s, s.id() + " has a daggers variant");
            assertNotEquals(s.description(), d.description(), s.id());
            assertTrue(d.description().stream().noneMatch(l -> l.contains("화살") || l.contains("시위")), s.id() + " still talks about arrows");
        }
    }

    @Test
    void daggersTradeReachForDamage() {
        BalanceTable t = BalanceTable.get();
        ClassDef c = t.content.classes.get("seeker");
        List<String> report = new ArrayList<>(), bad = new ArrayList<>();
        for (int level : BalanceTable.LEVELS) {
            List<String> specs = new ArrayList<>();
            if (level >= ClassDef.SPEC_LEVEL) specs.addAll(c.specs().keySet());
            else specs.add(null);
            DpsSimulator.Gear gear = t.gear(c, level);
            for (String spec : specs) {
                for (DpsSimulator.Scenario sc : List.of(DpsSimulator.Scenario.SINGLE, DpsSimulator.Scenario.AREA)) {
                    double bow = best(t, c, c.weapon(WeaponType.BOW), spec, level, gear, sc), blades = best(t, c, c.weapon(WeaponType.DAGGERS), spec, level, gear, sc);
                    double r = blades / bow;
                    boolean single = sc == DpsSimulator.Scenario.SINGLE;
                    String line = String.format("L%d %s %s %.2f", level, spec, sc.id(), r);
                    report.add(line);
                    if (r < (single ? SINGLE_MIN : AREA_MIN) || r > (single ? SINGLE_MAX : AREA_MAX)) bad.add(line);
                }
            }
        }
        System.out.println("daggers / bow: " + report);
        assertTrue(bad.isEmpty(), () -> bad + " of " + report);
    }

    /** Each weapon gets the better of the talent plans made for either. */
    private static double best(BalanceTable t, ClassDef c, WeaponFamily w, String spec, int level, DpsSimulator.Gear gear, DpsSimulator.Scenario sc) {
        double best = 0;
        for (WeaponType p : List.of(WeaponType.BOW, WeaponType.DAGGERS)) {
            Map<String, Integer> plan = TalentPlanner.plan(t.sim, c, c.weapon(p), spec, level, gear, t.content.talents.values(), TalentGraph.Rules.DEFAULT, sc);
            best = Math.max(best, t.sim.run(new DpsSimulator.Build(c, w, spec, level, gear, plan, null), sc).dps());
        }
        return best;
    }
}
