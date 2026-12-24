package gg.resona.clazz.balance;

import gg.resona.clazz.model.ClassDef;
import gg.resona.clazz.model.WeaponFamily;
import gg.resona.clazz.talent.TalentEffect;
import gg.resona.clazz.talent.TalentGraph;
import gg.resona.clazz.talent.TalentNode;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Greedy talent build for the balance simulation: spends every point the level grants, one rank at a time,
 * on the legal node with the largest damage gain in a short fight (ties: lower tier, then id). Nodes without
 * damage value are still bought when nothing better is legal, so tier gates open the way a player would.
 * Pure.
 */
public final class TalentPlanner {

    /** Length of the trial fights that rank candidates. */
    public static final double TRIAL_SECONDS = 45;

    private TalentPlanner() {
    }

    /**
     * The better of two greedy plans, with and without the attribute talents: their pay-off comes late (a chain of three
     * nodes), and a step-by-step choice alone gets stuck on it.
     */
    public static Map<String, Integer> plan(DpsSimulator sim, ClassDef c, WeaponFamily weapon, String spec, int level,
                                            DpsSimulator.Gear gear, Collection<TalentNode> nodes, TalentGraph.Rules rules,
                                            DpsSimulator.Scenario scenario) {
        Map<String, Integer> with = greedy(sim, c, weapon, spec, level, gear, nodes, rules, scenario);
        if (with.keySet().stream().noneMatch(id -> nodes.stream().anyMatch(n -> n.id().equals(id) && attribute(n)))) return with;
        Map<String, Integer> without = greedy(sim, c, weapon, spec, level, gear, nodes.stream().filter(n -> !attribute(n)).toList(),
                rules, scenario);
        double a = sim.run(new DpsSimulator.Build(c, weapon, spec, level, gear, with, null), scenario).dps();
        double b = sim.run(new DpsSimulator.Build(c, weapon, spec, level, gear, without, null), scenario).dps();
        return a >= b ? with : without;
    }

    private static boolean attribute(TalentNode n) {
        return n.effects().stream().anyMatch(e -> e instanceof TalentEffect.AttributePower || e instanceof TalentEffect.AttributeBurst
                || e instanceof TalentEffect.Damage d && gg.resona.clazz.build.Attribute.STATUS.equals(d.when().targetStatus()));
    }

    private static Map<String, Integer> greedy(DpsSimulator sim, ClassDef c, WeaponFamily weapon, String spec, int level,
                                               DpsSimulator.Gear gear, Collection<TalentNode> nodes, TalentGraph.Rules rules,
                                               DpsSimulator.Scenario scenario) {
        Map<String, TalentNode> byId = new HashMap<>();
        List<TalentNode> pool = new ArrayList<>();
        String activeSpec = level >= ClassDef.SPEC_LEVEL ? spec : null;
        for (TalentNode n : nodes) {
            byId.put(n.id(), n);
            if (TalentGraph.inPool(n, c.id(), activeSpec)) pool.add(n);
        }
        pool.sort(Comparator.comparingInt(TalentNode::tier).thenComparing(TalentNode::id));
        DpsSimulator.Scenario trial = scenario.withSeconds(TRIAL_SECONDS);
        Map<String, Integer> ranks = new LinkedHashMap<>();
        int points = TalentGraph.earned(rules, level, 0);
        while (points > 0) {
            TalentNode best = null;
            double bestDps = Double.NEGATIVE_INFINITY;
            for (TalentNode n : pool) {
                if (TalentGraph.canRankUp(rules, n, ranks, byId::get, c.id(), activeSpec, level, points) != TalentGraph.Check.OK) continue;
                Map<String, Integer> next = new LinkedHashMap<>(ranks);
                next.merge(n.id(), 1, Integer::sum);
                double dps = sim.run(new DpsSimulator.Build(c, weapon, spec, level, gear, next, null), trial).dps();
                if (dps > bestDps + 1e-9) {
                    bestDps = dps;
                    best = n;
                }
            }
            if (best == null) break;
            ranks.merge(best.id(), 1, Integer::sum);
            points--;
        }
        return ranks;
    }
}
