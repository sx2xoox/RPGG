package gg.resona.clazz.content;

import gg.resona.clazz.model.ClassDef;
import gg.resona.clazz.model.SpecDef;
import gg.resona.clazz.model.WeaponFamily;
import gg.resona.clazz.skill.Delivery;
import gg.resona.clazz.skill.SkillAction;
import gg.resona.clazz.skill.SkillDef;
import gg.resona.core.content.ContentIssues;
import gg.resona.item.model.ItemCategory;
import gg.resona.item.model.ItemDef;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;

/** Cross-reference checks between classes, skills, items and status effects. Pure; runs after parsing. */
public final class ClassContentValidator {

    /** Classes the GDD requires; character creation lists exactly these, in this order. */
    public static final List<String> REQUIRED_CLASSES = List.of("vanguard", "seeker", "arcanist", "cantor");
    public static final int BASE_SKILLS_PER_CLASS = 8;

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
                for (String id : spec.skills()) {
                    SkillDef s = skills.get(id);
                    if (s == null) issues.error(at + ".specs." + spec.id() + ".skills", "unknown skill '" + id + "'");
                    else if (!spec.id().equals(s.spec()) || !c.id().equals(s.classId())) {
                        issues.error(at + ".specs." + spec.id() + ".skills", "skill '" + id + "' is not a " + spec.id() + " skill");
                    }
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
            if (s.isBase() && !c.skills().contains(s.id())) {
                issues.warn(at, "base skill is not listed in class " + c.id() + " and cannot be learned");
            }
            if (!materialOk.test(s.material())) issues.error(at + ".material", "unknown item material '" + s.material() + "'");
            for (SkillAction a : flatten(s)) {
                if (a instanceof SkillAction.Status st && !statusExists.test(st.effect())) {
                    issues.error(at, "unknown status effect '" + st.effect() + "'");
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

    /** Every action of a skill, including nested ones and delivery path actions, depth first. */
    public static List<SkillAction> flatten(SkillDef s) {
        List<SkillAction> out = new ArrayList<>();
        Consumer<List<SkillAction>> walk = new Consumer<>() {
            @Override
            public void accept(List<SkillAction> list) {
                for (SkillAction a : list) {
                    out.add(a);
                    switch (a) {
                        case SkillAction.Zone z -> accept(z.actions());
                        case SkillAction.Delay d -> accept(d.actions());
                        case SkillAction.Chain c -> accept(c.actions());
                        default -> {
                        }
                    }
                }
            }
        };
        walk.accept(s.onCast());
        walk.accept(s.actions());
        if (s.delivery() instanceof Delivery.Dash d) walk.accept(d.pathActions());
        if (s.delivery() instanceof Delivery.Blink b) walk.accept(b.departActions());
        return out;
    }
}
