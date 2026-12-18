package gg.resona.clazz.balance;

import gg.resona.clazz.content.BundledClassContent;
import gg.resona.clazz.model.ClassDef;
import gg.resona.clazz.model.SpecDef;
import gg.resona.clazz.talent.TalentGraph;
import gg.resona.core.content.ContentContext;
import gg.resona.core.content.ContentIssues;
import gg.resona.item.content.AffixParser;
import gg.resona.item.model.AffixDef;
import org.bukkit.configuration.file.YamlConfiguration;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Damage table of every class and specialization over the bundled content: planned talents, automatic
 * skill bar, level-appropriate rare gear, default weapon. Computed once per test run and written to
 * {@code build/reports/clazz-balance.txt}.
 */
final class BalanceTable {

    static final int[] LEVELS = {10, 30, 45, 50, 60, 100};

    /** One row: class, spec (null below 30), level, damage per second against 1 and 5 targets. */
    record Row(String classId, String spec, SpecDef.Archetype archetype, int level, double single, double area) {
    }

    final List<Row> rows = new ArrayList<>();
    final Map<String, AffixDef> prefixes = new LinkedHashMap<>();
    final DpsSimulator sim;
    final BundledClassContent content;

    private static BalanceTable cached;

    static synchronized BalanceTable get() {
        if (cached == null) cached = new BalanceTable();
        return cached;
    }

    private BalanceTable() {
        content = BundledClassContent.get();
        loadPrefixes();
        sim = new DpsSimulator(content.skills, content.talents, content.effects);
        StringBuilder out = new StringBuilder("class        spec           lvl     single       area\n");
        for (int level : LEVELS) {
            for (ClassDef c : content.classes.values()) {
                List<String> specs = new ArrayList<>();
                if (level >= ClassDef.SPEC_LEVEL) specs.addAll(c.specs().keySet());
                else specs.add(null);
                DpsSimulator.Gear gear = gear(c, level);
                for (String spec : specs) {
                    double single = dps(c, spec, level, gear, DpsSimulator.Scenario.SINGLE);
                    double area = dps(c, spec, level, gear, DpsSimulator.Scenario.AREA);
                    SpecDef.Archetype arch = spec == null ? null : c.specs().get(spec).archetype();
                    rows.add(new Row(c.id(), spec, arch, level, single, area));
                    out.append(String.format("%-12s %-14s %3d %10.1f %10.1f%s%n", c.id(), spec == null ? "-" : spec, level, single, area,
                            tuned(c.id()) ? "" : "   (not tuned: no ultimate/talents yet)"));
                }
            }
        }
        try {
            Path p = Path.of("build/reports/clazz-balance.txt");
            Files.createDirectories(p.getParent());
            Files.writeString(p, out.toString(), StandardCharsets.UTF_8);
        } catch (Exception ignored) {
            // the report is a convenience; assertions do not depend on it
        }
    }

    DpsSimulator.Gear gear(ClassDef c, int level) {
        return DpsSimulator.Gear.rare(level, prefixes.get("prefix_" + c.mainStat().id()));
    }

    double dps(ClassDef c, String spec, int level, DpsSimulator.Gear gear, DpsSimulator.Scenario sc) {
        Map<String, Integer> ranks = TalentPlanner.plan(sim, c, c.defaultWeapon(), spec, level, gear, content.talents.values(),
                TalentGraph.Rules.DEFAULT, sc);
        return sim.run(new DpsSimulator.Build(c, c.defaultWeapon(), spec, level, gear, ranks, null), sc).dps();
    }

    private void loadPrefixes() {
        ContentIssues issues = new ContentIssues();
        ContentContext ctx = new ContentContext(issues);
        YamlConfiguration y = new YamlConfiguration();
        try {
            y.loadFromString(Files.readString(Path.of("src/main/resources/content/affixes/prefixes.yml"), StandardCharsets.UTF_8));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
        AffixParser parser = new AffixParser();
        for (String id : y.getKeys(false)) {
            AffixDef a = parser.parse(id, y.getConfigurationSection(id), ctx);
            if (a != null) prefixes.put(id, a);
        }
    }

    List<Row> at(int level) {
        return rows.stream().filter(r -> r.level() == level).toList();
    }

    /**
     * Rows of classes whose level-30+ content (ultimate, spec skills, talents) is authored. Classes still
     * being written are listed in the report but not held to the balance bands yet.
     */
    List<Row> tunedAt(int level) {
        return at(level).stream().filter(r -> tuned(r.classId())).toList();
    }

    boolean tuned(String classId) {
        ClassDef c = content.classes.get(classId);
        return c != null && c.ultimate() != null && content.talents.values().stream().anyMatch(n -> n.classId().equals(classId));
    }
}
