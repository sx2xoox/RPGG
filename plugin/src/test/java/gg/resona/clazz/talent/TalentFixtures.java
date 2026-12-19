package gg.resona.clazz.talent;

import gg.resona.clazz.model.ClassDef;
import gg.resona.clazz.model.SpecDef;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Small hand-built talent trees and classes for the pure talent tests. */
final class TalentFixtures {

    static final TalentEffect DAMAGE = new TalentEffect.Damage(HitFilter.ANY, Condition.ALWAYS, 0.02);

    private TalentFixtures() {
    }

    static TalentNode node(String id, int tier, int column, int maxRank, Map<String, Integer> requires) {
        return new TalentNode(id, "vanguard", null, false, id, null, "offense", tier, column, maxRank, requires, List.of(),
                List.of(DAMAGE));
    }

    static TalentNode specNode(String id, String spec, int tier, int column, int maxRank) {
        return new TalentNode(id, "vanguard", spec, false, id, null, "offense", tier, column, maxRank, Map.of(), List.of(),
                List.of(DAMAGE));
    }

    static TalentNode synergy(String id, List<String> skills) {
        return new TalentNode(id, "vanguard", null, true, id, null, "synergy", 1, 0, 1, Map.of(), skills, List.of(DAMAGE));
    }

    static Map<String, TalentNode> index(TalentNode... nodes) {
        Map<String, TalentNode> m = new LinkedHashMap<>();
        for (TalentNode n : nodes) m.put(n.id(), n);
        return m;
    }

    /** A class with two specs and no content beyond ids (graph validation only reads ids and specs). */
    static ClassDef vanguard() {
        Map<String, SpecDef> specs = new LinkedHashMap<>();
        for (String id : List.of("breaker", "guardian")) {
            specs.put(id, new SpecDef(id, id, "role", List.of("x"), "gui/spec/" + id, SpecDef.Archetype.SINGLE, List.of(), "p",
                    List.of("p"), List.of(DAMAGE)));
        }
        return new ClassDef("vanguard", "워리어", "", List.of(), "", 1, "hp", gg.resona.stat.Stat.STRENGTH,
                gg.resona.stat.Stat.VITALITY, Map.of(), null, Map.of(), List.of(), List.of(), List.of(), specs, null);
    }

    /** Simple condition view with fixed answers. */
    record View(Map<String, Integer> stacks, double targetHealth, double distance, java.util.Set<String> self, double selfHealth,
                java.util.Set<String> marks) implements Condition.View {

        static View plain() {
            return new View(Map.of(), 1, 3, java.util.Set.of(), 1, java.util.Set.of());
        }

        @Override
        public int targetStacks(String status) {
            return stacks.getOrDefault(status, 0);
        }

        @Override
        public double targetHealthFraction() {
            return targetHealth;
        }

        @Override
        public boolean targetElite() {
            return false;
        }

        @Override
        public boolean marked(String skill, double seconds) {
            return marks.contains(skill);
        }

        @Override
        public double distance() {
            return distance;
        }

        @Override
        public boolean selfHas(String status) {
            return self.contains(status);
        }

        @Override
        public double selfHealthFraction() {
            return selfHealth;
        }
    }
}
