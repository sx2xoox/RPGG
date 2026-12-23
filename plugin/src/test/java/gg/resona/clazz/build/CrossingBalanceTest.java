package gg.resona.clazz.build;

import gg.resona.clazz.balance.DpsSimulator;
import gg.resona.clazz.balance.TalentPlanner;
import gg.resona.clazz.talent.TalentGraph;
import gg.resona.clazz.content.BundledClassContent;
import gg.resona.clazz.model.ClassDef;
import gg.resona.clazz.skill.SkillAction;
import gg.resona.clazz.skill.SkillDef;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Resonance crossing must widen choices without becoming the strongest pick (docs/modules/diversity_builds.md §2):
 * for every class, swapping the weakest bar skill for the best borrowed skill (power ×0.7, cooldown ×1.25, fixed rank)
 * gains single-target damage only by giving something up, and some borrowed skill always keeps the build playable.
 * The table is written to {@code build/reports/crossing-balance.txt}.
 */
class CrossingBalanceTest {

    static final int[] LEVELS = {60, 80, 100};
    /**
     * Single-target gain of the best borrow over the native bar. Above CEILING the swap must cost something:
     * either the replaced slot was a utility skill (under DAMAGE_SLOT of the bar's damage: the borrow trades away
     * healing, guarding or crowd control) or the build loses damage against groups. Nothing may pass HARD_CEILING.
     */
    static final double CEILING = 1.06;
    static final double HARD_CEILING = 1.15;
    static final double DAMAGE_SLOT = 0.08;
    /**
     * Swaps that beat a weak native skill outright. These are native kit balance notes (the borrowed skill is fine,
     * the replaced one is behind its class), listed so they stay visible in the report instead of being tuned away
     * by weakening crossing for everyone.
     */
    static final Map<String, String> KNOWN = Map.of(
            "lasher/thunderlash/100/arrow_rain", "lash_flurry falls behind at level 100 (content/skills/lasher*.yml)",
            "cantor/judicator/100/venom_arrow", "echo_wave falls behind at level 100, whatever the finisher deals (content/skills/cantor.yml)");
    /** ... and the best borrowed skill never leaves the build crippled. */
    static final double FLOOR = 0.80;

    @Test
    void bestCrossingStaysNearTheNativeBar() throws Exception {
        BundledClassContent c = BundledClassContent.get();
        CrossRules.Limits lim = CrossRules.Limits.DEFAULT;
        Map<String, SkillDef> skills = new HashMap<>(c.skills);
        // borrowable base skills of every class, as the borrowing character would cast them
        Map<String, List<String>> lendable = new LinkedHashMap<>();
        for (ClassDef cls : c.classes.values()) {
            for (String id : cls.skills()) {
                SkillDef d = c.skills.get(id);
                if (d == null || CrossRules.reject(d, cls.ultimate()) != null) continue;
                skills.put("cross_" + id, crossed(d, lim));
                lendable.computeIfAbsent(cls.id(), k -> new ArrayList<>()).add(id);
            }
        }
        DpsSimulator sim = new DpsSimulator(skills, c.talents, c.effects);
        StringBuilder out = new StringBuilder("class        spec           lvl   native  best-cross  single  area  slot%  borrowed\n");
        List<String> bad = new ArrayList<>();
        for (int level : LEVELS) {
            for (ClassDef cls : c.classes.values()) {
                for (String spec : cls.specs().keySet()) {
                    DpsSimulator.Gear gear = DpsSimulator.Gear.rare(level, null);
                    // talents planned for the native kit; the borrowed skill gets whatever general bonuses they give
                    Map<String, Integer> ranks = TalentPlanner.plan(sim, cls, cls.defaultWeapon(), spec, level, gear, c.talents.values(),
                            TalentGraph.Rules.DEFAULT, DpsSimulator.Scenario.SINGLE);
                    DpsSimulator.Result base = sim.run(new DpsSimulator.Build(cls, cls.defaultWeapon(), spec, level, gear, ranks, null),
                            DpsSimulator.Scenario.SINGLE);
                    if (base.bar().size() < 2 || base.dps() <= 0) continue;
                    String weakest = null;
                    for (String id : base.bar().keySet()) weakest = id;   // auto bar is ordered best first
                    double best = 0;
                    String bestId = "-";
                    Map<String, Integer> bestBar = null;
                    int rank = CrossRules.rank(level, lim.unlockLevel());
                    for (Map.Entry<String, List<String>> e : lendable.entrySet()) {
                        if (e.getKey().equals(cls.id())) continue;
                        for (String id : e.getValue()) {
                            Map<String, Integer> bar = new LinkedHashMap<>(base.bar());
                            bar.remove(weakest);
                            bar.put("cross_" + id, rank);
                            double dps = sim.run(new DpsSimulator.Build(cls, cls.defaultWeapon(), spec, level, gear, ranks, bar),
                                    DpsSimulator.Scenario.SINGLE).dps();
                            if (dps > best) {
                                best = dps;
                                bestId = id;
                                bestBar = bar;
                            }
                        }
                    }
                    double ratio = best / base.dps();
                    double total = base.bySource().values().stream().mapToDouble(Double::doubleValue).sum();
                    double share = total <= 0 ? 0 : base.bySource().getOrDefault(weakest, 0.0) / total;
                    double area = sim.run(new DpsSimulator.Build(cls, cls.defaultWeapon(), spec, level, gear, ranks, base.bar()),
                            DpsSimulator.Scenario.AREA).dps();
                    double areaRatio = bestBar == null || area <= 0 ? 1 : sim.run(new DpsSimulator.Build(cls, cls.defaultWeapon(), spec, level,
                            gear, ranks, bestBar), DpsSimulator.Scenario.AREA).dps() / area;
                    out.append(String.format("%-12s %-14s %3d %8.1f %10.1f %6.2f %6.2f %5.0f%%  %s (for %s)%n", cls.id(), spec, level, base.dps(),
                            best, ratio, areaRatio, share * 100, bestId, weakest));
                    boolean freeLunch = ratio > CEILING && share >= DAMAGE_SLOT && areaRatio > 1.01;
                    String key = cls.id() + "/" + spec + "/" + level + "/" + bestId;
                    if (KNOWN.containsKey(key) && ratio <= HARD_CEILING) continue;
                    if (ratio > HARD_CEILING || ratio < FLOOR || freeLunch)
                        bad.add(String.format("%s/%s L%d: %.2f (area %.2f) with %s for %s", cls.id(), spec, level, ratio, areaRatio, bestId, weakest));
                }
            }
        }
        Path p = Path.of("build/reports/crossing-balance.txt");
        Files.createDirectories(p.getParent());
        Files.writeString(p, out.toString(), StandardCharsets.UTF_8);
        assertTrue(bad.isEmpty(), "crossing out of band: " + bad + "\n" + out);
    }

    static gg.resona.clazz.skill.Scaled cooldown(gg.resona.clazz.skill.Scaled cd, CrossRules.Limits lim) {
        double[] v = new double[gg.resona.clazz.skill.Scaled.MAX_RANK];
        for (int i = 0; i < v.length; i++) v[i] = cd.at(i + 1) * lim.cooldownScale(cd.at(i + 1));
        return gg.resona.clazz.skill.Scaled.of(v);
    }

    /** A borrowed copy as the engine casts it: power, status duration and cooldown penalties applied. */
    static SkillDef crossed(SkillDef native_, CrossRules.Limits lim) {
        SkillDef d = EngravingApplier.borrowed(native_, lim.power());
        UnaryOperator<SkillAction> pw = EngravingApplier.power(lim.power());
        return new SkillDef("cross_" + d.id(), d.classId(), null, d.name(), d.description(), d.icon(), d.material(), d.level(),
                d.rankStep(), d.cost(), cooldown(d.cooldown(), lim), d.castTime(), d.castSlow(), d.aim(), d.range(),
                EngravingApplier.mapDelivery(d.delivery(), pw), EngravingApplier.mapAll(d.onCast(), pw), EngravingApplier.mapAll(d.actions(), pw),
                d.tags());
    }
}
