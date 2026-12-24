package gg.resona.clazz.talent;

import gg.resona.clazz.model.ClassDef;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Function;

/**
 * Pure talent rules: points, tier gates, prerequisites and graph validation. No Bukkit types.
 *
 * <ul>
 *   <li>Points earned: {@code max(0, level − startLevel + 1) × pointsPerLevel + bonus} (1 per level from 10 → 91 at 100).</li>
 *   <li>Each rank costs one point. Class nodes and the chosen specialization's nodes share the pool.</li>
 *   <li>A node at tier t needs {@code tierPoints[t−1]} points spent on lower tiers of the same tree,
 *       every prerequisite at its required rank, and (spec nodes) the specialization chosen.</li>
 * </ul>
 */
public final class TalentGraph {

    /** Tunables from {@code modules/clazz.yml} → {@code talents}. */
    public record Rules(int startLevel, int pointsPerLevel, int[] classTierPoints, int[] specTierPoints) {
        public Rules {
            if (classTierPoints.length != TalentNode.CLASS_TIERS) throw new IllegalArgumentException("class tiers");
            if (specTierPoints.length != TalentNode.SPEC_TIERS) throw new IllegalArgumentException("spec tiers");
            classTierPoints = classTierPoints.clone();
            specTierPoints = specTierPoints.clone();
        }

        public static final Rules DEFAULT = new Rules(10, 1,
                new int[]{0, 2, 5, 8, 12, 16, 21, 26, 32, 38}, new int[]{0, 3, 6});

        public int tierPoints(TalentNode n) {
            int[] t = n.isSpecNode() ? specTierPoints : classTierPoints;
            return t[Math.clamp(n.tier() - 1, 0, t.length - 1)];
        }
    }

    /** Why a rank cannot be bought. Lang key {@code clazz.talents.check.<id>}. */
    public enum Check {
        OK, MAX_RANK, NO_POINTS, TIER, PREREQUISITE, SPEC, LEVEL, SYNERGY, WRONG_CLASS;

        public String key() {
            return "clazz.talents.check." + name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    private TalentGraph() {
    }

    public static int earned(Rules rules, int level, int bonus) {
        int levels = Math.max(0, level - rules.startLevel() + 1);
        return Math.max(0, levels * Math.max(0, rules.pointsPerLevel()) + Math.max(0, bonus));
    }

    /** Nodes a character of this class and spec may hold ranks in (synergies excluded). */
    public static boolean inPool(TalentNode n, String classId, String spec) {
        if (n.synergy() || !n.classId().equals(classId)) return false;
        return n.spec() == null || n.spec().equals(spec);
    }

    /** Points spent on nodes of the class tree and the given spec tree; other ids are ignored. */
    public static int spent(Map<String, Integer> ranks, Function<String, TalentNode> nodes, String classId, String spec) {
        int sum = 0;
        for (Map.Entry<String, Integer> e : ranks.entrySet()) {
            TalentNode n = nodes.apply(e.getKey());
            if (n == null || !inPool(n, classId, spec)) continue;
            sum += Math.clamp(e.getValue() == null ? 0 : e.getValue(), 0, n.maxRank());
        }
        return sum;
    }

    /** Points spent in {@code tree}'s lower tiers (below {@code tier}). {@code spec == null} = class tree. */
    public static int spentBelow(Map<String, Integer> ranks, Function<String, TalentNode> nodes, String classId, String spec,
                                 int tier) {
        int sum = 0;
        for (Map.Entry<String, Integer> e : ranks.entrySet()) {
            TalentNode n = nodes.apply(e.getKey());
            if (n == null || n.synergy() || !n.classId().equals(classId) || !java.util.Objects.equals(n.spec(), spec)) continue;
            if (n.tier() < tier) sum += Math.clamp(e.getValue() == null ? 0 : e.getValue(), 0, n.maxRank());
        }
        return sum;
    }

    public static Check canRankUp(Rules rules, TalentNode n, Map<String, Integer> ranks, Function<String, TalentNode> nodes,
                                  String classId, String spec, int level, int available) {
        if (n.synergy()) return Check.SYNERGY;
        if (!n.classId().equals(classId)) return Check.WRONG_CLASS;
        if (n.spec() != null) {
            if (level < ClassDef.SPEC_LEVEL) return Check.LEVEL;
            if (!n.spec().equals(spec)) return Check.SPEC;
        }
        if (level < rules.startLevel()) return Check.LEVEL;
        int rank = ranks.getOrDefault(n.id(), 0);
        if (rank >= n.maxRank()) return Check.MAX_RANK;
        if (spentBelow(ranks, nodes, classId, n.spec(), n.tier()) < rules.tierPoints(n)) return Check.TIER;
        for (Map.Entry<String, Integer> req : n.requires().entrySet()) {
            if (ranks.getOrDefault(req.getKey(), 0) < req.getValue()) return Check.PREREQUISITE;
        }
        if (available < 1) return Check.NO_POINTS;
        return Check.OK;
    }

    /**
     * True when stored ranks are still a legal build: known nodes of the pool, ranks within limits, tier
     * gates and prerequisites met, and no more points spent than earned.
     */
    public static boolean legal(Rules rules, Map<String, Integer> ranks, Function<String, TalentNode> nodes, String classId,
                                String spec, int level, int earned) {
        if (spent(ranks, nodes, classId, spec) > earned) return false;
        for (Map.Entry<String, Integer> e : ranks.entrySet()) {
            TalentNode n = nodes.apply(e.getKey());
            int r = e.getValue() == null ? 0 : e.getValue();
            if (n == null || !inPool(n, classId, spec)) continue; // foreign or other-spec ranks are pruned, not illegal
            if (r < 1 || r > n.maxRank()) return false;
            if (n.isSpecNode() && level < ClassDef.SPEC_LEVEL) return false;
            if (spentBelow(ranks, nodes, classId, n.spec(), n.tier()) < rules.tierPoints(n)) return false;
            for (Map.Entry<String, Integer> req : n.requires().entrySet()) {
                if (ranks.getOrDefault(req.getKey(), 0) < req.getValue()) return false;
            }
        }
        return true;
    }

    // ------------------------------------------------------------------ content validation

    /**
     * Cross-checks a full talent set. Reports with {@code (nodeId, message)}.
     *
     * @param classes class id → class (spec ids)
     * @param skillClass skill id → owning class id (null when the skill does not exist)
     */
    public static void validate(Collection<TalentNode> all, Rules rules, Map<String, ClassDef> classes,
                                Function<String, String> skillClass, BiConsumer<String, String> error) {
        Map<String, TalentNode> byId = new LinkedHashMap<>();
        for (TalentNode n : all) byId.put(n.id(), n);
        Map<String, String> positions = new HashMap<>();
        for (TalentNode n : all) {
            ClassDef c = classes.get(n.classId());
            if (c == null) {
                error.accept(n.id(), "unknown class '" + n.classId() + "'");
                continue;
            }
            if (n.spec() != null && !c.specs().containsKey(n.spec())) {
                error.accept(n.id(), "class " + c.id() + " has no specialization '" + n.spec() + "'");
            }
            int maxTier = n.synergy() ? 5 : n.isSpecNode() ? TalentNode.SPEC_TIERS : TalentNode.CLASS_TIERS;
            int maxCol = n.isSpecNode() ? TalentNode.SPEC_COLUMNS : TalentNode.COLUMNS;
            if (n.tier() < 1 || n.tier() > maxTier) error.accept(n.id(), "tier " + n.tier() + " outside 1.." + maxTier);
            if (n.column() < 0 || n.column() >= maxCol) error.accept(n.id(), "column " + n.column() + " outside 0.." + (maxCol - 1));
            String tree = n.classId() + "/" + (n.synergy() ? "#synergy" : n.spec() == null ? "#class" : n.spec());
            String pos = tree + "@" + n.tier() + ":" + n.column();
            String other = positions.putIfAbsent(pos, n.id());
            if (other != null) error.accept(n.id(), "same tier and column as '" + other + "'");
            if (n.effects().isEmpty()) error.accept(n.id(), "talent has no effects");
            if (n.synergy()) {
                if (n.maxRank() != 1) error.accept(n.id(), "synergies have exactly one rank");
                if (!n.requires().isEmpty()) error.accept(n.id(), "synergies cannot require talents");
                if (n.skills().size() < 2) error.accept(n.id(), "synergy needs at least two skills");
                if (n.spec() != null) error.accept(n.id(), "synergies belong to the class, not a specialization");
            } else if (!n.skills().isEmpty()) {
                error.accept(n.id(), "only synergies list skills");
            }
            for (String sk : n.skills()) {
                String owner = skillClass.apply(sk);
                if (owner == null) error.accept(n.id(), "unknown skill '" + sk + "'");
                else if (!owner.equals(n.classId())) error.accept(n.id(), "skill '" + sk + "' belongs to class " + owner);
            }
            for (Map.Entry<String, Integer> req : n.requires().entrySet()) {
                TalentNode p = byId.get(req.getKey());
                if (p == null) {
                    error.accept(n.id(), "requires unknown talent '" + req.getKey() + "'");
                    continue;
                }
                if (!p.classId().equals(n.classId()) || !java.util.Objects.equals(p.spec(), n.spec()) || p.synergy()) {
                    error.accept(n.id(), "requires '" + p.id() + "' from another tree");
                }
                if (p.tier() >= n.tier()) error.accept(n.id(), "requires '" + p.id() + "' which is not on a lower tier");
                if (req.getValue() < 1 || req.getValue() > p.maxRank()) {
                    error.accept(n.id(), "requires rank " + req.getValue() + " of '" + p.id() + "' (max " + p.maxRank() + ")");
                }
            }
            for (String sk : referencedSkills(n.effects())) {
                String owner = skillClass.apply(sk);
                if (owner == null) error.accept(n.id(), "effect refers to unknown skill '" + sk + "'");
                else if (!owner.equals(n.classId())) error.accept(n.id(), "effect refers to skill '" + sk + "' of class " + owner);
            }
        }
        List<String> cycle = findCycle(byId);
        if (!cycle.isEmpty()) error.accept(cycle.getFirst(), "prerequisite cycle: " + String.join(" → ", cycle));
        // every tier gate must be reachable with the ranks available below it
        Map<String, List<TalentNode>> trees = new LinkedHashMap<>();
        for (TalentNode n : all) {
            if (n.synergy()) continue;
            trees.computeIfAbsent(n.classId() + "/" + (n.spec() == null ? "" : n.spec()), k -> new ArrayList<>()).add(n);
        }
        for (Map.Entry<String, List<TalentNode>> t : trees.entrySet()) {
            for (TalentNode n : t.getValue()) {
                int below = 0;
                for (TalentNode o : t.getValue()) if (o.tier() < n.tier()) below += o.maxRank();
                if (below < rules.tierPoints(n)) {
                    error.accept(n.id(), "tier " + n.tier() + " needs " + rules.tierPoints(n) + " points below it but only "
                            + below + " ranks exist there");
                }
            }
        }
    }

    /** Skill ids named by effect filters and refunds. */
    public static Set<String> referencedSkills(List<TalentEffect> effects) {
        Set<String> out = new HashSet<>();
        for (TalentEffect e : effects) {
            switch (e) {
                case TalentEffect.SkillPower p -> out.addAll(p.filter().skills());
                case TalentEffect.SkillCooldown c -> out.addAll(c.filter().skills());
                case TalentEffect.SkillCost c -> out.addAll(c.filter().skills());
                case TalentEffect.Damage d -> {
                    out.addAll(d.filter().skills());
                    if (d.when().markedBy() != null) out.add(d.when().markedBy());
                }
                case TalentEffect.CritDamage d -> {
                    out.addAll(d.filter().skills());
                    if (d.when().markedBy() != null) out.add(d.when().markedBy());
                }
                case TalentEffect.DamageTaken t -> {
                }
                case TalentEffect.Trigger t -> {
                    out.addAll(t.filter().skills());
                    if (t.when().markedBy() != null) out.add(t.when().markedBy());
                    if (t.outcome() instanceof TalentEffect.Refund r) out.addAll(r.skills());
                }
                case TalentEffect.StatBonus s -> {
                }
                case TalentEffect.AttributePower a -> {
                }
                case TalentEffect.AttributeBurst a -> {
                }
            }
        }
        return out;
    }

    /** Status effect ids named by conditions and trigger outcomes. */
    public static Set<String> referencedStatuses(List<TalentEffect> effects) {
        Set<String> out = new HashSet<>();
        for (TalentEffect e : effects) {
            Condition c = switch (e) {
                case TalentEffect.Damage d -> d.when();
                case TalentEffect.CritDamage d -> d.when();
                case TalentEffect.DamageTaken t -> t.when();
                case TalentEffect.Trigger t -> {
                    if (t.outcome() instanceof TalentEffect.Apply a) out.add(a.effect());
                    if (t.outcome() instanceof TalentEffect.Consume k) out.add(k.effect());
                    yield t.when();
                }
                default -> null;
            };
            if (c == null) continue;
            if (c.targetStatus() != null) out.add(c.targetStatus());
            if (c.targetMissing() != null) out.add(c.targetMissing());
            if (c.selfStatus() != null) out.add(c.selfStatus());
        }
        return out;
    }

    /** First prerequisite cycle found (ids in order, first repeated at the end), or empty. */
    static List<String> findCycle(Map<String, TalentNode> byId) {
        Map<String, Integer> state = new HashMap<>(); // 1 = on stack, 2 = done
        List<String> stack = new ArrayList<>();
        for (String id : byId.keySet()) {
            List<String> c = dfs(id, byId, state, stack);
            if (!c.isEmpty()) return c;
        }
        return List.of();
    }

    private static List<String> dfs(String id, Map<String, TalentNode> byId, Map<String, Integer> state, List<String> stack) {
        Integer s = state.get(id);
        if (s != null && s == 2) return List.of();
        if (s != null && s == 1) {
            List<String> out = new ArrayList<>(stack.subList(stack.indexOf(id), stack.size()));
            out.add(id);
            return out;
        }
        TalentNode n = byId.get(id);
        if (n == null) return List.of();
        state.put(id, 1);
        stack.add(id);
        for (String req : n.requires().keySet()) {
            List<String> c = dfs(req, byId, state, stack);
            if (!c.isEmpty()) return c;
        }
        stack.removeLast();
        state.put(id, 2);
        return List.of();
    }
}
