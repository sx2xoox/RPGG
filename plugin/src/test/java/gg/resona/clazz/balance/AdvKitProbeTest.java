package gg.resona.clazz.balance;

import gg.resona.clazz.model.ClassDef;
import gg.resona.clazz.talent.TalentGraph;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/** TEMPORARY probe (advanced kit fix); deleted after use. Run with -Dprobe=1. */
class AdvKitProbeTest {
    @Test
    void probe() throws Exception {
        if (System.getProperty("probe") == null && System.getenv("PROBE") == null) return;
        BalanceTable t = BalanceTable.get();
        String lv = Optional.ofNullable(System.getenv("PROBE_LEVELS")).orElse("30,45,50,60");
        String only = System.getenv("PROBE_CLASSES");
        StringBuilder out = new StringBuilder();
        for (String ls : lv.split(",")) {
            int level = Integer.parseInt(ls.trim());
            Map<String, Double> best = new LinkedHashMap<>();
            for (ClassDef c : t.content.classes.values()) {
                DpsSimulator.Gear g = t.gear(c, level);
                for (String spec : c.specs().keySet()) {
                    StringBuilder line = new StringBuilder();
                    double[] v = new double[2];
                    int i = 0;
                    for (DpsSimulator.Scenario sc : List.of(DpsSimulator.Scenario.SINGLE, DpsSimulator.Scenario.AREA)) {
                        var ranks = TalentPlanner.plan(t.sim, c, c.defaultWeapon(), spec, level, g, t.content.talents.values(), TalentGraph.Rules.DEFAULT, sc);
                        var r = t.sim.run(new DpsSimulator.Build(c, c.defaultWeapon(), spec, level, g, ranks, null), sc);
                        v[i++] = r.dps();
                        if (only == null || only.contains(c.id())) {
                            line.append("   ").append(sc.id()).append(" bar=").append(r.bar()).append(" casts=").append(r.casts()).append("\n      tal=").append(ranks).append("\n      src=");
                            r.bySource().entrySet().stream().sorted(Map.Entry.<String, Double>comparingByValue().reversed())
                                .forEach(e -> line.append(String.format("%s %.0f%% ", e.getKey(), e.getValue() / (r.dps() * r.seconds()) * 100)));
                            line.append("\n");
                        }
                    }
                    best.merge(c.id(), v[0], Math::max);
                    out.append(String.format("L%d %-9s %-13s single %9.1f area %10.1f%n", level, c.id(), spec, v[0], v[1]));
                    out.append(line);
                }
            }
            double mean = best.values().stream().mapToDouble(d -> d).average().orElse(0);
            out.append(String.format("L%d mean %.1f :", level, mean));
            best.forEach((k, x) -> out.append(String.format(" %s %+.1f%%", k, (x / mean - 1) * 100)));
            out.append("\n\n");
        }
        Files.writeString(Path.of(System.getenv().getOrDefault("PROBE_OUT", "/tmp/claude-0/s/759015016384/scratchpad/adv/probe.txt")), out.toString());
    }
}
