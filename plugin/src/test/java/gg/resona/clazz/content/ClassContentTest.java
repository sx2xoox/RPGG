package gg.resona.clazz.content;

import gg.resona.clazz.engine.Loadout;
import gg.resona.clazz.model.ClassDef;
import gg.resona.clazz.model.WeaponFamily;
import gg.resona.clazz.skill.Delivery;
import gg.resona.clazz.skill.Scaled;
import gg.resona.clazz.skill.SkillAction;
import gg.resona.clazz.skill.SkillDef;
import gg.resona.combat.status.StatusEffectDef;
import gg.resona.core.content.ContentContext;
import gg.resona.core.content.ContentIssues;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ClassContentTest {

    @Test
    void bundledContentHasNoIssues() {
        BundledClassContent c = BundledClassContent.get();
        assertEquals(List.of(), c.issues.all().stream().map(Object::toString).toList());
    }

    @Test
    void fourClassesWithEightBaseSkillsAndTwoSpecs() {
        BundledClassContent c = BundledClassContent.get();
        assertEquals(ClassContentValidator.REQUIRED_CLASSES, List.copyOf(c.classes.keySet()));
        for (ClassDef def : c.classes.values()) {
            assertEquals(ClassContentValidator.BASE_SKILLS_PER_CLASS, def.skills().size(), def.id());
            assertEquals(2, def.specs().size(), def.id());
            assertFalse(def.startingSkills().isEmpty(), def.id());
            assertTrue(def.startingSkills().size() <= Loadout.SLOTS, def.id());
            assertFalse(def.weapons().isEmpty(), def.id());
            for (String id : def.startingSkills()) assertEquals(1, c.skills.get(id).level(), id);
        }
        long base = c.skills.values().stream().filter(s -> s.isBase() && !s.tags().contains(ClassContentValidator.ULTIMATE_TAG)).count();
        assertEquals((long) ClassContentValidator.BASE_SKILLS_PER_CLASS * c.classes.size(), base);
        for (String id : BundledClassContent.ADVANCED_CLASSES) {
            ClassDef def = c.classes.get(id);
            assertNotNull(def.ultimate(), def.id());
            for (var sp : def.specs().values()) {
                assertEquals(3, sp.skills().size(), sp.id());
                for (int i = 0; i < 3; i++) {
                    SkillDef sk = c.skills.get(sp.skills().get(i));
                    assertEquals(gg.resona.clazz.model.SpecDef.SKILL_LEVELS.get(i), sk.level(), sk.id());
                    assertEquals(sp.id(), sk.spec(), sk.id());
                }
                assertFalse(sp.passive().isEmpty(), sp.id());
            }
        }
    }

    @Test
    void staffLikeWeaponsHaveBoltsAndBowsDoNotQuickCast() {
        for (ClassDef def : BundledClassContent.get().classes.values()) {
            for (WeaponFamily w : def.weapons().values()) {
                if (w.basic() == WeaponFamily.BasicAttack.BOLT) assertNotNull(w.bolt(), w.type().id());
                if (w.basic() == WeaponFamily.BasicAttack.BOW) assertFalse(w.quickCast(), w.type().id());
            }
        }
    }

    @Test
    void skillNumbersAreSane() {
        BundledClassContent c = BundledClassContent.get();
        for (SkillDef s : c.skills.values()) {
            for (int r = 1; r <= Scaled.MAX_RANK; r++) {
                assertTrue(s.cost().at(r) > 0 && s.cost().at(r) <= 60, s.id() + " cost");
                assertTrue(s.cooldown().at(r) >= 2, s.id() + " cooldown");
            }
            assertTrue(s.cost().nonIncreasing(), s.id());
            assertTrue(s.cooldown().nonIncreasing(), s.id());
            if (s.spec() != null) {
                ClassDef owner = c.classes.get(s.classId());
                assertTrue(owner.specs().containsKey(s.spec()), s.id());
            }
        }
    }

    @Test
    void statusDurationsFitTheEffectCaps() {
        BundledClassContent c = BundledClassContent.get();
        for (SkillDef s : c.skills.values()) {
            for (SkillAction a : allActions(s)) {
                if (!(a instanceof SkillAction.Status st)) continue;
                StatusEffectDef def = c.effects.get(st.effect());
                assertNotNull(def, s.id() + " " + st.effect());
                for (int r = 1; r <= Scaled.MAX_RANK; r++) {
                    assertTrue(st.duration().at(r) * 20 <= def.maxDurationTicks() + 1e-6,
                            s.id() + " " + st.effect() + " rank " + r + " exceeds max duration");
                }
                assertTrue(st.stacks() <= def.maxStacks(), s.id() + " " + st.effect() + " stacks");
            }
        }
    }

    @Test
    void everySkillDoesSomethingToCreatures() {
        for (SkillDef s : BundledClassContent.get().skills.values()) {
            boolean effect = allActions(s).stream().anyMatch(a -> a instanceof SkillAction.Damage || a instanceof SkillAction.Heal
                    || a instanceof SkillAction.Shield || a instanceof SkillAction.Status || a instanceof SkillAction.Cleanse
                    || a instanceof SkillAction.Taunt || a instanceof SkillAction.Knockback);
            assertTrue(effect || s.delivery() instanceof Delivery.Blink, s.id() + " has no gameplay effect");
        }
    }

    @Test
    void parserReportsBrokenSkills() {
        YamlConfiguration y = new YamlConfiguration();
        y.set("bad.class", "vanguard");
        y.set("bad.name", "x");
        y.set("bad.description", List.of("x"));
        y.set("bad.level", 0);
        y.set("bad.aim", "enemy");
        y.set("bad.range", 0);
        y.set("bad.cooldown", List.of(5, 6));
        y.set("bad.delivery.type", "leap");
        ContentIssues issues = new ContentIssues();
        new SkillParser(new FxParser(k -> true)).parse("bad", y.getConfigurationSection("bad"), new ContentContext(issues));
        List<String> msgs = issues.all().stream().map(Object::toString).toList();
        assertTrue(msgs.stream().anyMatch(m -> m.contains("level")), msgs.toString());
        assertTrue(msgs.stream().anyMatch(m -> m.contains("positive range")), msgs.toString());
        assertTrue(msgs.stream().anyMatch(m -> m.contains("leap delivery needs aim: ground")), msgs.toString());
        assertTrue(msgs.stream().anyMatch(m -> m.contains("no actions")), msgs.toString());
        assertTrue(msgs.stream().anyMatch(m -> m.contains("should not increase")), msgs.toString());
    }

    @Test
    void zoneSelectorsInheritTheZoneRadius() {
        SkillDef venom = BundledClassContent.get().skills.get("venom_arrow");
        SkillAction.Zone zone = (SkillAction.Zone) venom.actions().stream().filter(a -> a instanceof SkillAction.Zone).findFirst().orElseThrow();
        SkillAction.Damage dot = assertInstanceOf(SkillAction.Damage.class, zone.actions().getFirst());
        assertEquals(zone.radius(), dot.selector().radius(), 1e-9);
        assertTrue(dot.dot());
    }

    /** Every action including nested, wrapped, delivery and weapon-variant ones (the validator's walk). */
    static List<SkillAction> allActions(SkillDef s) {
        return ClassContentValidator.flatten(s);
    }

    @Test
    void skillIdsAreUniqueAcrossClasses() {
        Set<String> seen = new HashSet<>();
        for (ClassDef def : BundledClassContent.get().classes.values()) {
            for (String id : def.skills()) assertTrue(seen.add(id), id);
        }
    }
}
