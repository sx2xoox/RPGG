package gg.resona.clazz.balance;

import gg.resona.clazz.model.ClassDef;
import gg.resona.clazz.model.WeaponFamily;
import gg.resona.clazz.skill.SkillDef;
import gg.resona.item.model.AffixDef;
import gg.resona.stat.Stat;
import gg.resona.stat.StatSheet;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Heals and shields stay a share of a health bar at every level. They once added weapon damage × main stat × spirit, three things
 * that grow with monster health, and at level 100 one cast gave fifteen health bars while every damage test was green.
 */
class SupportBoundsTest {

    private static final int[] LEVELS = {10, 30, 60, 100};
    /** One cast, everything it does over its duration included. */
    private static final double MOST = 1.0, MOST_ULTIMATE = 1.5;
    /** A skill may double over a career (five ranks, spirit, gear), not outgrow the health it fills. */
    private static final double MOST_GROWTH = 2.4;

    @Test
    void oneCastNeverOutgrowsTheHealthBar() throws Exception {
        BalanceTable t = BalanceTable.get();
        Map<String, AffixDef> implicits = ClassReportTest.implicits();
        List<String> wrong = new ArrayList<>();
        for (ClassDef c : t.content.classes.values()) for (WeaponFamily w : c.weapons().values()) for (String spec : c.specs().keySet()) {
            Map<String, Double> first = new HashMap<>();
            for (int level : LEVELS) {
                String at = level >= ClassDef.SPEC_LEVEL ? spec : null;
                Map<Stat, Double> worn = new HashMap<>();
                ClassReportTest.add(worn, implicits.get("implicit_" + w.type().id()), level, 1);
                ClassReportTest.add(worn, implicits.get("implicit_" + c.armor().id()), level, 4);
                DpsSimulator.Build b = new DpsSimulator.Build(c, w, at, level, t.gear(c, level).with(worn), Map.of(), null);
                StatSheet s = DpsSimulator.sheet(b, t.sim.modifiers(b, Map.of()));
                double healing = 1 + s.get(Stat.HEALING_PERCENT);
                for (SkillDef raw : t.sim.available(c, at, level)) {
                    SkillDef d = raw.forFamily(w.type());
                    double[] got = new double[2];
                    ClassReportTest.collect(d.actions(), DpsSimulator.maxRankAt(d, level), 1, got);
                    double share = got[0] * healing;
                    if (share <= 0) continue;
                    String who = c.id() + "/" + w.type().id() + "/" + at + " Lv" + level + " " + d.id();
                    if (share > (d.id().equals(c.ultimate()) ? MOST_ULTIMATE : MOST)) wrong.add(String.format("%s gives %.0f%% of a health bar", who, share * 100));
                    double start = first.computeIfAbsent(d.id(), k -> share);
                    if (share > start * MOST_GROWTH) wrong.add(String.format("%s grew from %.0f%% to %.0f%%", who, start * 100, share * 100));
                }
            }
        }
        assertTrue(wrong.isEmpty(), String.join("\n", wrong));
    }
}
