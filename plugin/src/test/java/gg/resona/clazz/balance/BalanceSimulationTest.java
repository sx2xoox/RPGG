package gg.resona.clazz.balance;

import gg.resona.clazz.model.ClassDef;
import gg.resona.clazz.model.SpecDef;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Balance pass over the bundled content (see {@link BalanceTable}): every class's best single-target build
 * stays within ±15% of the class average at levels 10, 30, 45, 50, 60 and 100 (45 and 50: spec skill and ultimate
 * steps), and area specializations trade
 * single-target damage for damage against groups (against a single-target sibling: less single-target and
 * more area damage; against a tank or support sibling: clearly more area damage).
 */
class BalanceSimulationTest {

    static final double SPREAD = 0.15;

    @Test
    void classesStayWithinFifteenPercentOnSingleTarget() {
        BalanceTable t = BalanceTable.get();
        for (int level : BalanceTable.LEVELS) {
            Map<String, Double> best = new LinkedHashMap<>();
            for (BalanceTable.Row r : t.tunedAt(level)) best.merge(r.classId(), r.single(), Math::max);
            double mean = best.values().stream().mapToDouble(Double::doubleValue).average().orElseThrow();
            for (Map.Entry<String, Double> e : best.entrySet()) {
                double ratio = e.getValue() / mean;
                assertTrue(Math.abs(ratio - 1) <= SPREAD, String.format("level %d: %s single-target %.1f is %+.1f%% of the mean %.1f %s",
                        level, e.getKey(), e.getValue(), (ratio - 1) * 100, mean, best));
            }
        }
    }

    @Test
    void areaSpecsTradeSingleTargetForGroups() {
        BalanceTable t = BalanceTable.get();
        for (int level : BalanceTable.LEVELS) {
            if (level < ClassDef.SPEC_LEVEL) continue;
            List<BalanceTable.Row> rows = t.tunedAt(level);
            for (BalanceTable.Row r : rows) {
                if (r.archetype() != SpecDef.Archetype.AREA) continue;
                BalanceTable.Row sibling = rows.stream().filter(o -> o.classId().equals(r.classId()) && !o.spec().equals(r.spec()))
                        .findFirst().orElseThrow();
                assertTrue(r.area() > sibling.area(), String.format("level %d: %s area %.1f should beat %s %.1f",
                        level, r.spec(), r.area(), sibling.spec(), sibling.area()));
                // whatever the sibling is, the area spec leans further towards groups: a larger share of its
                // damage comes from hitting several targets
                assertTrue(r.area() / r.single() > sibling.area() / sibling.single(), String.format(
                        "level %d: %s area/single %.2f should exceed %s %.2f", level, r.spec(), r.area() / r.single(),
                        sibling.spec(), sibling.area() / sibling.single()));
                // against a single-target sibling the area spec pays in single-target damage; a tank or support
                // sibling pays in damage for its defensive or healing kit instead, so only the area gap is required
                if (sibling.archetype() == SpecDef.Archetype.SINGLE) {
                    assertTrue(r.single() < sibling.single(), String.format("level %d: %s single %.1f should trail %s %.1f",
                            level, r.spec(), r.single(), sibling.spec(), sibling.single()));
                } else {
                    assertTrue(r.area() > sibling.area() * 1.05, String.format("level %d: %s area %.1f should clearly beat %s %.1f",
                            level, r.spec(), r.area(), sibling.spec(), sibling.area()));
                }
            }
        }
    }

    @Test
    void damageGrowsWithLevel() {
        BalanceTable t = BalanceTable.get();
        Map<String, Double> previous = new LinkedHashMap<>();
        for (int level : BalanceTable.LEVELS) {
            Map<String, Double> best = new LinkedHashMap<>();
            for (BalanceTable.Row r : t.tunedAt(level)) best.merge(r.classId(), r.single(), Math::max);
            for (Map.Entry<String, Double> e : best.entrySet()) {
                assertFalse(e.getValue().isNaN(), e.getKey());
                Double before = previous.get(e.getKey());
                if (before != null) assertTrue(e.getValue() > before, e.getKey() + " level " + level);
            }
            previous = best;
        }
    }
}
