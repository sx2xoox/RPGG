package gg.resona.clazz.build;

import gg.resona.clazz.skill.Delivery;
import gg.resona.clazz.skill.SkillDef;
import gg.resona.core.content.ContentIssues;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

/** Cross-reference and compatibility checks for engravings (run after skills and status effects load). */
public final class EngravingValidator {

    private EngravingValidator() {
    }

    public static void validate(Map<String, EngravingDef> engravings, Map<String, SkillDef> skills, Predicate<String> effectExists,
                                ContentIssues issues) {
        Map<String, Integer> listed = new HashMap<>();
        Map<String, Set<String>> names = new HashMap<>();
        for (EngravingDef e : engravings.values()) {
            String where = "engravings/" + e.id();
            SkillDef skill = skills.get(e.skill());
            if (skill == null) {
                issues.error(where, "unknown skill " + e.skill());
                continue;
            }
            if (!e.hidden()) listed.merge(e.skill(), 1, Integer::sum);
            if (!names.computeIfAbsent(e.skill(), k -> new HashSet<>()).add(e.name())) issues.warn(where, "duplicate engraving name " + e.name());
            if (e.name().equals(skill.name())) issues.warn(where, "engraving name equals the skill name");
            for (gg.resona.item.model.WeaponType w : e.variants().keySet()) {
                if (!skill.variants().containsKey(w)) issues.error(where, "by_weapon." + w.id() + ": the skill has no such variant");
            }
            for (Map.Entry<EngravingDef, List<SkillDef>> form : forms(e, skill).entrySet()) for (EngravingChange c : form.getKey().changes()) {
                switch (c) {
                    case EngravingChange.ElementSwap s -> {
                        if (s.element() != null && !EngravingApplier.hasDamage(skill)) issues.error(where, "element change on a skill without damage");
                        Set<String> used = new HashSet<>();
                        for (SkillDef v : form.getValue()) used.addAll(EngravingApplier.statuses(v));
                        for (Map.Entry<String, String> m : s.statuses().entrySet()) {
                            if (!effectExists.test(m.getValue())) issues.error(where, "unknown status effect " + m.getValue());
                            if (!used.contains(m.getKey())) issues.warn(where, "status " + m.getKey() + " is not used by " + skill.id());
                        }
                    }
                    case EngravingChange.Form f -> {
                        for (SkillDef v : form.getValue()) {
                            String bad = formProblem(v, f);
                            if (bad == null && f.type() != EngravingChange.FormType.NOVA && f.type() != EngravingChange.FormType.PROJECTILE
                                    && f.type() != EngravingChange.FormType.VOLLEY && f.type() != EngravingChange.FormType.PIERCE
                                    && v.actions().stream().noneMatch(EngravingApplier::repeatable)) bad = "nothing to repeat (no damage, status, heal or shield impact)";
                            if (bad != null) {
                                issues.error(where, "form " + f.type().id() + ": " + bad);
                                break;
                            }
                        }
                    }
                    default -> {
                    }
                }
            }
            // every weapon variant must still produce something to run
            for (Map.Entry<EngravingDef, List<SkillDef>> form : forms(e, skill).entrySet()) for (SkillDef v : form.getValue()) {
                SkillDef out = EngravingApplier.apply(v, form.getKey(), null);
                if (out.actions().isEmpty() && out.onCast().isEmpty()) issues.error(where, "engraved skill has no actions");
                for (EngravingChange c : form.getKey().changes()) {
                    if (c instanceof EngravingChange.Add a && !a.onPath().isEmpty() && !(v.delivery() instanceof Delivery.Dash))
                        issues.error(where, "add_on_path needs a dash");
                    if (c instanceof EngravingChange.Add a && v.delivery() instanceof Delivery.Dash d && !d.toTarget()
                            && a.impact().stream().anyMatch(EngravingValidator::needsPrimary))
                        issues.error(where, "a free dash arrives at nobody: target primary belongs in add_on_path");
                }
            }
        }
        for (Map.Entry<String, Integer> en : listed.entrySet()) {
            if (en.getValue() > EngravingDef.MAX_PER_SKILL)
                issues.error("engravings/" + en.getKey(), "more than " + EngravingDef.MAX_PER_SKILL + " engravings on one skill");
        }
    }

    /** Null when the form fits the skill's delivery and aim. */
    static String formProblem(SkillDef skill, EngravingChange.Form f) {
        Delivery d = skill.delivery();
        return switch (f.type()) {
            case ZONE -> d instanceof Delivery.Channel ? "channels already pulse" : null;
            case CHAIN -> skill.aim() == SkillDef.Aim.ENEMY || d instanceof Delivery.Projectile ? null : "needs an enemy-aimed or projectile skill";
            case ECHO -> d instanceof Delivery.Channel ? "channels cannot echo" : null;
            case PROJECTILE -> skill.aim() == SkillDef.Aim.ENEMY && d instanceof Delivery.Instant ? null : "needs an instant enemy-aimed skill";
            case VOLLEY, PIERCE -> d instanceof Delivery.Projectile ? null : "needs a projectile skill";
            case NOVA -> skill.aim() == SkillDef.Aim.SELF || d instanceof Delivery.Channel || d instanceof Delivery.Dash
                    || d instanceof Delivery.Leap ? "needs a targeted instant or projectile skill" : null;
        };
    }

    /** Each wording of the engraving with the skill definitions it is applied to. */
    static Map<EngravingDef, List<SkillDef>> forms(EngravingDef e, SkillDef skill) {
        Map<EngravingDef, List<SkillDef>> out = new java.util.LinkedHashMap<>();
        out.computeIfAbsent(e, k -> new java.util.ArrayList<>()).add(skill);
        skill.variants().forEach((w, v) -> out.computeIfAbsent(e.forFamily(w), k -> new java.util.ArrayList<>()).add(v));
        return out;
    }

    private static boolean needsPrimary(gg.resona.clazz.skill.SkillAction a) {
        gg.resona.clazz.skill.Selector s = a instanceof gg.resona.clazz.skill.SkillAction.Status st ? st.selector()
                : a instanceof gg.resona.clazz.skill.SkillAction.Damage d ? d.selector() : null;
        return s != null && s.target() == gg.resona.clazz.skill.Selector.Target.PRIMARY;
    }

    static List<SkillDef> variantsOf(SkillDef skill) {
        if (!skill.hasVariants()) return List.of(skill);
        java.util.ArrayList<SkillDef> out = new java.util.ArrayList<>();
        out.add(skill);
        out.addAll(skill.variants().values());
        return out;
    }
}
