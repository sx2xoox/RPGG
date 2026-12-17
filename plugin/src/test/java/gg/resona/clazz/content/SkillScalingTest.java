package gg.resona.clazz.content;

import gg.resona.clazz.engine.SkillEngine;
import gg.resona.clazz.skill.Scaled;
import gg.resona.clazz.skill.SkillDef;
import gg.resona.core.content.ContentContext;
import gg.resona.core.content.ContentIssues;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SkillScalingTest {

    @Test
    void scaledForms() {
        Scaled c = Scaled.constant(2);
        assertTrue(c.isConstant());
        assertEquals(2, c.at(1));
        assertEquals(2, c.at(5));

        Scaled lin = Scaled.linear(1.6, 0.15);
        assertEquals(1.6, lin.at(1), 1e-9);
        assertEquals(2.2, lin.at(5), 1e-9);
        assertFalse(lin.isConstant());
        assertFalse(lin.nonIncreasing());

        Scaled list = Scaled.of(5, 5, 4.5);
        assertEquals(4.5, list.at(3));
        assertEquals(4.5, list.at(5), "short lists repeat their last value");
        assertTrue(list.nonIncreasing());
        assertTrue(list.allAtLeast(4.5));
        assertFalse(list.allAtLeast(5));
    }

    @Test
    void rankIsClamped() {
        Scaled lin = Scaled.linear(1, 1);
        assertEquals(1, lin.at(0));
        assertEquals(1, lin.at(-3));
        assertEquals(5, lin.at(9));
    }

    @Test
    void parsesNumberListAndLinearRule() {
        YamlConfiguration y = new YamlConfiguration();
        y.set("a", 3.5);
        y.set("b", List.of(10, 9, 8));
        y.set("c.base", 1.2);
        y.set("c.per_rank", 0.1);
        ContentIssues issues = new ContentIssues();
        ContentContext ctx = new ContentContext(issues);
        assertEquals(Scaled.constant(3.5), SkillParser.scaled(ctx, y, "a", 0, 0, 100));
        assertEquals(Scaled.of(10, 9, 8), SkillParser.scaled(ctx, y, "b", 0, 0, 100));
        assertEquals(1.6, SkillParser.scaled(ctx, y, "c", 0, 0, 100).at(5), 1e-9);
        assertEquals(Scaled.constant(7), SkillParser.scaled(ctx, y, "missing", 7, 0, 100));
        assertEquals(0, issues.errorCount());
    }

    @Test
    void rejectsOutOfRangeAndMalformedValues() {
        YamlConfiguration y = new YamlConfiguration();
        y.set("big", List.of(1, 2, 300));
        y.set("long", List.of(1, 2, 3, 4, 5, 6));
        y.set("text", "fast");
        y.set("mixed", List.of(1, "x"));
        ContentIssues issues = new ContentIssues();
        ContentContext ctx = new ContentContext(issues);
        assertEquals(Scaled.constant(1), SkillParser.scaled(ctx, y, "big", 1, 0, 100));
        assertEquals(Scaled.constant(1), SkillParser.scaled(ctx, y, "long", 1, 0, 100));
        assertEquals(Scaled.constant(1), SkillParser.scaled(ctx, y, "text", 1, 0, 100));
        assertEquals(Scaled.constant(1), SkillParser.scaled(ctx, y, "mixed", 1, 0, 100));
        assertEquals(4, issues.errorCount());
    }

    @Test
    void manaCostFollowsRank() {
        SkillDef fireball = BundledClassContent.get().skills.get("fireball");
        assertEquals(14, SkillEngine.manaCost(fireball, 1));
        assertEquals(11, SkillEngine.manaCost(fireball, 5));
        YamlConfiguration y = new YamlConfiguration();
        y.set("s.class", "arcanist");
        y.set("s.name", "x");
        y.set("s.description", List.of("x"));
        y.set("s.level", 1);
        y.set("s.cost", List.of(30, 28, 26, 24, 20));
        y.set("s.actions", List.of(Map.of("type", "damage", "target", "primary")));
        ContentIssues issues = new ContentIssues();
        SkillDef s = new SkillParser(new FxParser(k -> true)).parse("s", y.getConfigurationSection("s"), new ContentContext(issues));
        assertEquals(0, issues.errorCount(), issues.all().toString());
        assertEquals(30, SkillEngine.manaCost(s, 1));
        assertEquals(26, SkillEngine.manaCost(s, 3));
        assertEquals(20, SkillEngine.manaCost(s, 5));
        assertEquals(20, SkillEngine.manaCost(s, 8));
    }

    @Test
    void bundledCostsFallWithRank() {
        for (SkillDef s : BundledClassContent.get().skills.values()) {
            assertTrue(s.cost().nonIncreasing(), s.id() + " cost must not rise with rank");
            assertTrue(s.cost().at(5) < s.cost().at(1), s.id() + " rank 5 should be cheaper than rank 1");
        }
    }

    @Test
    void coefficientsGrowWithRank() {
        for (SkillDef s : BundledClassContent.get().skills.values()) {
            for (var a : ClassContentTest.allActions(s)) {
                if (a instanceof gg.resona.clazz.skill.SkillAction.Damage d) {
                    assertTrue(d.coefficient().at(5) >= d.coefficient().at(1), s.id());
                    assertTrue(d.coefficient().at(1) > 0, s.id());
                }
            }
        }
    }
}
