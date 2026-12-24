package gg.resona.clazz.content;

import gg.resona.clazz.model.ClassDef;
import gg.resona.clazz.model.SpecDef;
import gg.resona.clazz.talent.TalentEffect;
import gg.resona.clazz.talent.TalentGraph;
import gg.resona.clazz.talent.TalentNode;
import gg.resona.clazz.model.WeaponFamily;
import gg.resona.clazz.skill.Delivery;
import gg.resona.clazz.skill.SkillAction;
import gg.resona.clazz.skill.SkillDef;
import gg.resona.core.content.ContentIssues;
import gg.resona.item.model.ItemCategory;
import gg.resona.item.model.ItemDef;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;

/** Cross-reference checks between classes, skills, items and status effects. Pure; runs after parsing. */
public final class ClassContentValidator {

    /** Classes the GDD requires; character creation lists exactly these, in this order. */
    public static final List<String> REQUIRED_CLASSES = List.of("vanguard", "seeker", "arcanist", "cantor", "lasher", "dancer");
    public static final int BASE_SKILLS_PER_CLASS = 8;
    public static final int CLASS_TALENTS = 27;
    public static final int SPEC_TALENTS = 6;
    public static final int MIN_SYNERGIES = 2;
    /** Tag carried by exactly one skill per class: its level-50 ultimate. */
    public static final String ULTIMATE_TAG = "ultimate";

    private ClassContentValidator() {
    }

    /**
     * @param items        item definition lookup (null result = unknown)
     * @param statusExists true when a combat status effect id exists
     * @param materialOk   true when a material name is a valid item material
     */
    public static void validate(Map<String, ClassDef> classes, Map<String, SkillDef> skills,
                                Function<String, ItemDef> items, Predicate<String> statusExists,
                                Predicate<String> materialOk, ContentIssues issues) {
        for (String required : REQUIRED_CLASSES) {
            if (!classes.containsKey(required)) issues.error("classes:" + required, "required class missing");
        }
        for (ClassDef c : classes.values()) {
            String at = "classes:" + c.id();
            if (!REQUIRED_CLASSES.contains(c.id())) {
                issues.warn(at, "class is not one of " + REQUIRED_CLASSES + " and is hidden from character creation");
            }
            int base = 0;
            for (String id : c.skills()) {
                SkillDef s = skills.get(id);
                if (s == null) {
                    issues.error(at + ".skills", "unknown skill '" + id + "'");
                    continue;
                }
                if (!s.classId().equals(c.id())) issues.error(at + ".skills", "skill '" + id + "' belongs to class " + s.classId());
                if (!s.isBase()) issues.error(at + ".skills", "skill '" + id + "' is a spec skill; list it under specs");
                else base++;
            }
            if (base != BASE_SKILLS_PER_CLASS) {
                issues.warn(at + ".skills", "class has " + base + " base skills (design: " + BASE_SKILLS_PER_CLASS + ")");
            }
            for (String id : c.startingSkills()) {
                SkillDef s = skills.get(id);
                if (s != null && s.level() > 1) issues.error(at + ".starting_skills", "starting skill '" + id + "' requires level " + s.level());
            }
            for (WeaponFamily w : c.weapons().values()) {
                ItemDef def = items.apply(w.kitItem());
                String wat = at + ".weapons." + w.type().id();
                if (def == null) {
                    issues.error(wat + ".kit_item", "unknown item '" + w.kitItem() + "'");
                } else if (def.category() != ItemCategory.WEAPON || def.weaponType() != w.type()) {
                    issues.error(wat + ".kit_item", "item '" + w.kitItem() + "' is not a " + w.type().id() + " weapon");
                }
            }
            for (ClassDef.KitEntry k : c.kit()) {
                ItemDef def = items.apply(k.item());
                if (def == null) {
                    issues.error(at + ".kit", "unknown item '" + k.item() + "'");
                    continue;
                }
                if (def.category() == ItemCategory.WEAPON) {
                    issues.error(at + ".kit", "weapons come from the chosen weapon family, not the kit ('" + k.item() + "')");
                }
                if (!def.classes().isEmpty() && !def.classes().contains(c.id())) {
                    issues.error(at + ".kit", "item '" + k.item() + "' is not usable by class " + c.id());
                }
                if (def.isGear() && k.amount() != 1) issues.error(at + ".kit", "gear '" + k.item() + "' must have amount 1");
            }
            for (SpecDef spec : c.specs().values()) {
                String sat = at + ".specs." + spec.id();
                for (int i = 0; i < spec.skills().size(); i++) {
                    String id = spec.skills().get(i);
                    SkillDef s = skills.get(id);
                    if (s == null) {
                        issues.error(sat + ".skills", "unknown skill '" + id + "'");
                        continue;
                    }
                    if (!spec.id().equals(s.spec()) || !c.id().equals(s.classId())) {
                        issues.error(sat + ".skills", "skill '" + id + "' is not a " + spec.id() + " skill");
                    }
                    if (i < SpecDef.SKILL_LEVELS.size() && s.level() != SpecDef.SKILL_LEVELS.get(i)) {
                        issues.error(sat + ".skills", "spec skill " + (i + 1) + " '" + id + "' must unlock at level "
                                + SpecDef.SKILL_LEVELS.get(i) + " (is " + s.level() + ")");
                    }
                }
                if (advanced(c) && spec.skills().size() != SpecDef.SKILL_LEVELS.size()) {
                    issues.warn(sat + ".skills", "specialization has " + spec.skills().size() + " skills (design: "
                            + SpecDef.SKILL_LEVELS.size() + ")");
                }
                if (spec.basic() == null) issues.warn(sat + ".basic", "specialization does not change the basic attack");
                else checkFinisher(sat + ".basic", spec.basic().actions(), statusExists, issues);
                checkEffects(sat + ".passive", c, spec.passive(), skills, statusExists, issues);
            }
            if (c.ultimate() == null) {
                if (advanced(c)) issues.warn(at + ".ultimate", "class has no ultimate skill");
            } else {
                SkillDef u = skills.get(c.ultimate());
                if (u == null) issues.error(at + ".ultimate", "unknown skill '" + c.ultimate() + "'");
                else {
                    if (!u.classId().equals(c.id())) issues.error(at + ".ultimate", "ultimate belongs to class " + u.classId());
                    if (!u.isBase()) issues.error(at + ".ultimate", "ultimate cannot be a spec skill");
                    if (u.level() != ClassDef.ULTIMATE_LEVEL) {
                        issues.error(at + ".ultimate", "ultimate must unlock at level " + ClassDef.ULTIMATE_LEVEL);
                    }
                    if (!u.tags().contains(ULTIMATE_TAG)) issues.error(at + ".ultimate", "ultimate skill needs tag '" + ULTIMATE_TAG + "'");
                }
            }
            if (c.specs().size() != 2) issues.warn(at + ".specs", "class has " + c.specs().size() + " specializations (design: 2)");
        }

        for (SkillDef s : skills.values()) {
            String at = "skills:" + s.id();
            ClassDef c = classes.get(s.classId());
            if (c == null) {
                issues.error(at + ".class", "unknown class '" + s.classId() + "'");
                continue;
            }
            if (s.spec() != null && !c.specs().containsKey(s.spec())) {
                issues.error(at + ".spec", "class " + c.id() + " has no specialization '" + s.spec() + "'");
            }
            if (s.tags().contains(ULTIMATE_TAG) && !s.id().equals(c.ultimate())) {
                issues.error(at + ".tags", "only the class ultimate may carry tag '" + ULTIMATE_TAG + "'");
            }
            if (s.isBase() && !c.skills().contains(s.id()) && !s.id().equals(c.ultimate())) {
                issues.warn(at, "base skill is not listed in class " + c.id() + " and cannot be learned");
            }
            if (!materialOk.test(s.material())) issues.error(at + ".material", "unknown item material '" + s.material() + "'");
            for (var v : s.variants().entrySet()) {
                if (!v.getKey().classId().equals(s.classId())) {
                    issues.error(at + ".by_weapon." + v.getKey().id(), "weapon family " + v.getKey().id() + " belongs to class "
                            + v.getKey().classId());
                } else if (!c.weapons().containsKey(v.getKey())) {
                    issues.warn(at + ".by_weapon." + v.getKey().id(), "class " + c.id() + " does not wield " + v.getKey().id());
                }
                if (v.getValue().actions().isEmpty()) issues.error(at + ".by_weapon." + v.getKey().id(), "variant has no actions");
                if (v.getValue().delivery() instanceof Delivery.Projectile p && p.display() != null
                        && !materialOk.test(p.display().material())) {
                    issues.error(at + ".by_weapon." + v.getKey().id() + ".delivery.display",
                            "unknown display material '" + p.display().material() + "'");
                }
            }
            for (SkillAction a : flatten(s)) {
                String effect = switch (a) {
                    case SkillAction.Status st -> st.effect();
                    case SkillAction.RemoveStatus rs -> rs.effect();
                    case SkillAction.ScaleByStacks sb -> sb.effect();
                    case SkillAction.When w when w.condition() instanceof SkillAction.Condition.HasStatus hs -> hs.effect();
                    default -> null;
                };
                if (effect != null && !statusExists.test(effect)) {
                    issues.error(at, "unknown status effect '" + effect + "'");
                }
                if (a instanceof SkillAction.Status st && st.stacksFrom() != null && !statusExists.test(st.stacksFrom().effect())) {
                    issues.error(at, "unknown status effect '" + st.stacksFrom().effect() + "' in stacks_from");
                }
                if (a instanceof SkillAction.Zone z && z.display() != null && !materialOk.test(z.display().material())) {
                    issues.error(at, "unknown display material '" + z.display().material() + "'");
                }
            }
            if (s.delivery() instanceof Delivery.Projectile p && p.display() != null && !materialOk.test(p.display().material())) {
                issues.error(at + ".delivery.display", "unknown display material '" + p.display().material() + "'");
            }
        }
    }

    /** Cross-checks talent nodes and synergies against classes, skills and status effects. */
    public static void validateTalents(Map<String, ClassDef> classes, Map<String, SkillDef> skills,
                                       Collection<TalentNode> talents, Predicate<String> statusExists,
                                       TalentGraph.Rules rules, ContentIssues issues) {
        TalentGraph.validate(talents, rules, classes, id -> {
            SkillDef s = skills.get(id);
            return s == null ? null : s.classId();
        }, (id, msg) -> issues.error("talents:" + id, msg));
        Map<String, int[]> perClass = new java.util.LinkedHashMap<>();
        for (TalentNode n : talents) {
            ClassDef c = classes.get(n.classId());
            if (c == null) continue;
            for (String st : TalentGraph.referencedStatuses(n.effects())) {
                if (!st.equals(gg.resona.clazz.build.Attribute.STATUS) && !statusExists.test(st)) issues.error("talents:" + n.id(), "unknown status effect '" + st + "'");
            }
            if (n.isSpecNode()) {
                for (String sk : TalentGraph.referencedSkills(n.effects())) {
                    SkillDef s = skills.get(sk);
                    if (s != null && s.spec() != null && !s.spec().equals(n.spec())) {
                        issues.error("talents:" + n.id(), "refers to skill '" + sk + "' of specialization " + s.spec());
                    }
                }
            }
            if (n.synergy()) {
                // synergies switch on and off as skills are learned, which does not rebuild the stat sheet
                if (n.effects().stream().anyMatch(e -> e instanceof gg.resona.clazz.talent.TalentEffect.StatBonus)) {
                    issues.error("talents:" + n.id(), "synergies cannot grant stats (use damage, skill_power or trigger)");
                }
                for (String sk : n.skills()) {
                    SkillDef s = skills.get(sk);
                    if (s != null && s.spec() != null) {
                        issues.error("talents:" + n.id(), "synergy skill '" + sk + "' is a specialization skill (use base skills or the ultimate)");
                    }
                }
            }
            int[] counts = perClass.computeIfAbsent(n.classId(), k -> new int[2]);
            if (n.isClassNode()) counts[0]++;
            if (n.synergy()) counts[1]++;
        }
        for (ClassDef c : classes.values()) {
            int[] counts = perClass.getOrDefault(c.id(), new int[2]);
            boolean hasTalents = talents.stream().anyMatch(t -> c.id().equals(t.classId()));
            // a class whose advanced content (spec skills, ultimate, talents) is not authored at all stays silent
            if (!hasTalents && !advanced(c)) continue;
            if (counts[0] != CLASS_TALENTS) {
                issues.warn("classes:" + c.id(), "class tree has " + counts[0] + " talents (design: " + CLASS_TALENTS + ")");
            }
            if (counts[1] < MIN_SYNERGIES) {
                issues.warn("classes:" + c.id(), "class has " + counts[1] + " synergies (design: at least " + MIN_SYNERGIES + ")");
            }
            for (SpecDef sp : c.specs().values()) {
                long n = talents.stream().filter(t -> c.id().equals(t.classId()) && sp.id().equals(t.spec())).count();
                if (n != SPEC_TALENTS) {
                    issues.warn("classes:" + c.id() + ".specs." + sp.id(), "spec tree has " + n + " talents (design: " + SPEC_TALENTS + ")");
                }
            }
        }
    }

    /** Whether any level-30+ content (spec skills or an ultimate) is authored for the class. */
    private static void checkFinisher(String at, List<gg.resona.clazz.skill.SkillAction> actions, java.util.function.Predicate<String> statusExists,
                                      ContentIssues issues) {
        for (gg.resona.clazz.skill.SkillAction a : actions) {
            if (a instanceof gg.resona.clazz.skill.SkillAction.Status st && !statusExists.test(st.effect())) {
                issues.error(at + ".actions", "unknown status effect '" + st.effect() + "'");
            }
        }
    }

    private static boolean advanced(ClassDef c) {
        return c.ultimate() != null || c.specs().values().stream().anyMatch(sp -> !sp.skills().isEmpty());
    }

    private static void checkEffects(String at, ClassDef c, List<TalentEffect> effects, Map<String, SkillDef> skills,
                                     Predicate<String> statusExists, ContentIssues issues) {
        for (String sk : TalentGraph.referencedSkills(effects)) {
            SkillDef s = skills.get(sk);
            if (s == null) issues.error(at, "unknown skill '" + sk + "'");
            else if (!s.classId().equals(c.id())) issues.error(at, "skill '" + sk + "' belongs to class " + s.classId());
        }
        for (String st : TalentGraph.referencedStatuses(effects)) {
            if (!statusExists.test(st)) issues.error(at, "unknown status effect '" + st + "'");
        }
    }

    /**
     * Every action of a skill, including nested ones, wrapped ones, delivery path/detonation actions and
     * {@code by_weapon} variants, depth first.
     */
    public static List<SkillAction> flatten(SkillDef s) {
        List<SkillAction> out = new ArrayList<>();
        collect(s, out);
        for (SkillDef v : s.variants().values()) collect(v, out);
        return out;
    }

    private static void collect(SkillDef s, List<SkillAction> out) {
        Consumer<List<SkillAction>> walk = new Consumer<>() {
            @Override
            public void accept(List<SkillAction> list) {
                for (SkillAction a : list) {
                    out.add(a);
                    switch (a) {
                        case SkillAction.Zone z -> accept(z.actions());
                        case SkillAction.Delay d -> accept(d.actions());
                        case SkillAction.Chain c -> accept(c.actions());
                        case SkillAction.Dart d -> accept(d.actions());
                        case SkillAction.Rewind r -> accept(r.actions());
                        case SkillAction.When w -> accept(List.of(w.action()));
                        case SkillAction.ScaleByStacks sb -> accept(List.of(sb.action()));
                        case SkillAction.Guard g -> accept(g.counter());
                        default -> {
                        }
                    }
                }
            }
        };
        walk.accept(s.onCast());
        walk.accept(s.actions());
        if (s.delivery() instanceof Delivery.Dash d) walk.accept(d.pathActions());
        if (s.delivery() instanceof Delivery.Flank f) walk.accept(f.retreatActions());
        if (s.delivery() instanceof Delivery.Blink b) walk.accept(b.departActions());
        if (s.delivery() instanceof Delivery.Projectile p) walk.accept(p.detonateActions());
    }
}
