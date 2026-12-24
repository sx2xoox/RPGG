package gg.resona.clazz.balance;

import gg.resona.clazz.model.ClassDef;
import gg.resona.clazz.talent.TalentGraph;
import gg.resona.combat.Element;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Choosing a resonance attribute must not be worth much by itself: without weakness and element gear every class does
 * about the same damage in every element. Report: {@code build/reports/clazz-attributes.txt}.
 */
class AttributeBalanceTest {

    /**
     * Most a build may gain or lose with an element (the arcanist mixes the most, so gains the most from one element), and
     * how far an element may be off over all builds.
     */
    private static final double SPREAD = 0.35;
    private static final double MEAN_SPREAD = 0.08;

    @Test
    void noElementIsStrongerByItself() throws Exception {
        BalanceTable t = BalanceTable.get();
        StringBuilder out = new StringBuilder();
        List<String> bad = new ArrayList<>();
        Map<String, List<Double>> all = new java.util.TreeMap<>();
        for (int level : new int[]{45, 100}) {
            for (ClassDef c : t.content.classes.values()) {
                for (String spec : c.specs().keySet()) {
                    DpsSimulator.Gear gear = t.gear(c, level);
                    for (DpsSimulator.Scenario sc : List.of(DpsSimulator.Scenario.SINGLE, DpsSimulator.Scenario.AREA)) {
                        Map<String, Integer> ranks = TalentPlanner.plan(t.sim, c, c.defaultWeapon(), spec, level, gear, t.content.talents.values(),
                                TalentGraph.Rules.DEFAULT, sc);
                        DpsSimulator.Build b = new DpsSimulator.Build(c, c.defaultWeapon(), spec, level, gear, ranks, null);
                        double base = t.sim.run(b, sc).dps();
                        out.append(String.format("%-9s %-13s %3d %-6s %9.1f", c.id(), spec, level, sc.id(), base));
                        for (Element e : Element.values()) {
                            if (!e.isMagic()) continue;
                            double r = t.sim.run(b.with(e), sc).dps() / base;
                            out.append(String.format("  %s %.3f", e.id(), r));
                            all.computeIfAbsent(e.id() + " " + sc.id(), k -> new ArrayList<>()).add(r);
                            if (Math.abs(r - 1) > SPREAD) bad.add(String.format("%s/%s lv%d %s %s %.3f", c.id(), spec, level, sc.id(), e.id(), r));
                        }
                        out.append('\n');
                    }
                }
            }
        }
        all.forEach((k, v) -> {
            double mean = v.stream().mapToDouble(Double::doubleValue).average().orElseThrow();
            out.append(String.format("mean %-16s %.3f%n", k, mean));
            if (Math.abs(mean - 1) > MEAN_SPREAD) bad.add(String.format("mean %s %.3f", k, mean));
        });
        Files.createDirectories(Path.of("build/reports"));
        Files.writeString(Path.of("build/reports/clazz-attributes.txt"), out.toString());
        assertTrue(bad.isEmpty(), () -> String.join("\n", bad));
    }
}
