package gg.resona.clazz.build;

import gg.resona.clazz.skill.SkillAction;
import gg.resona.clazz.skill.SkillDef;

import java.util.Set;
import java.util.function.UnaryOperator;

/**
 * Resonance crossing (공명 교차) rules: which skills may be borrowed by another class, at what rank and with
 * which penalties (docs/modules/diversity_builds.md §2). Pure.
 */
public final class CrossRules {

    /** Balance limits and unlock level. */
    public record Limits(int unlockLevel, double power, double cooldown, long swapGoldPerLevel, double minCooldown) {
        public static final Limits DEFAULT = new Limits(60, 0.7, 1.25, 60, 8);

        /** Cooldown multiplier of a borrowed skill whose own cooldown is {@code seconds}: ×cooldown, never below minCooldown. */
        public double cooldownScale(double seconds) {
            return seconds <= 0 ? cooldown : Math.max(cooldown, minCooldown / seconds);
        }
    }

    /** Class resources whose stacks only build up inside their own class (skills that scale with or require them are refused). */
    static final Set<String> CLASS_RESOURCES = Set.of("tempo", "shared_tempo");

    private CrossRules() {
    }

    /** Reason a skill cannot be borrowed, or null when it can. */
    public static String reject(SkillDef def, String ultimateOfClass) {
        if (def == null) return "missing";
        if (def.spec() != null) return "spec";
        if (def.id().equals(ultimateOfClass) || def.tags().contains("ultimate")) return "ultimate";
        if (def.tags().contains("no_cross")) return "tagged";
        if (def.isChannel()) return null;
        String[] why = {null};
        UnaryOperator<SkillAction> probe = a -> {
            if (why[0] != null) return a;
            switch (a) {
                // granting or spending tempo is harmless elsewhere (a small empower, a no-op removal); reading it is not
                case SkillAction.Status s -> {
                    if (s.stacksFrom() != null) why[0] = "stacks_from";
                }
                case SkillAction.ScaleByStacks sb -> {
                    if (CLASS_RESOURCES.contains(sb.effect())) why[0] = "class_resource";
                }
                case SkillAction.When w -> {
                    // the dancer's "same/different skill as last time" tempo rule only moves tempo, so it may come along
                    if (w.condition() instanceof SkillAction.Condition.PreviousSkill && !movesClassResource(w.action())) why[0] = "previous_skill";
                    else if (w.condition() instanceof SkillAction.Condition.HasStatus h && CLASS_RESOURCES.contains(h.effect()))
                        why[0] = "class_resource";
                }
                case SkillAction.Guard g -> why[0] = "guard";
                default -> {
                }
            }
            return a;
        };
        EngravingApplier.mapAll(def.actions(), probe);
        EngravingApplier.mapAll(def.onCast(), probe);
        EngravingApplier.mapDelivery(def.delivery(), probe);
        if (why[0] == null && def.hasVariants()) {
            for (SkillDef v : def.variants().values()) {
                String r = reject(new SkillDef(v.id(), v.classId(), v.spec(), v.name(), v.description(), v.icon(), v.material(), v.level(),
                        v.rankStep(), v.cost(), v.cooldown(), v.castTime(), v.castSlow(), v.aim(), v.range(), v.delivery(), v.onCast(),
                        v.actions(), v.tags()), ultimateOfClass);
                if (r != null) return r;
            }
        }
        return why[0];
    }

    private static boolean movesClassResource(SkillAction a) {
        return a instanceof SkillAction.Status s && CLASS_RESOURCES.contains(s.effect()) && s.stacksFrom() == null
                || a instanceof SkillAction.RemoveStatus r && CLASS_RESOURCES.contains(r.effect());
    }

    /** Fixed rank of a borrowed skill at a character level (60: 3, 75: 4, 90: 5). */
    public static int rank(int level, int unlockLevel) {
        if (level < unlockLevel) return 0;
        int r = 3 + (level - unlockLevel) / 15;
        return Math.clamp(r, 1, gg.resona.clazz.skill.Scaled.MAX_RANK);
    }
}
