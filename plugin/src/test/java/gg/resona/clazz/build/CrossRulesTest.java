package gg.resona.clazz.build;

import gg.resona.clazz.content.BundledClassContent;
import gg.resona.clazz.model.ClassDef;
import gg.resona.clazz.skill.SkillDef;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Resonance crossing eligibility and rank (docs/modules/diversity_builds.md §2). */
class CrossRulesTest {

    @Test
    void rankFollowsLevel() {
        assertEquals(0, CrossRules.rank(59, 60));
        assertEquals(3, CrossRules.rank(60, 60));
        assertEquals(3, CrossRules.rank(74, 60));
        assertEquals(4, CrossRules.rank(75, 60));
        assertEquals(5, CrossRules.rank(90, 60));
        assertEquals(5, CrossRules.rank(100, 60));
    }

    @Test
    void specUltimateGuardAndClassResourceSkillsCannotBeCrossed() {
        BundledClassContent c = BundledClassContent.get();
        assertEquals("spec", CrossRules.reject(c.skills.get("quake"), "titans_fall"));
        assertEquals("ultimate", CrossRules.reject(c.skills.get("titans_fall"), "titans_fall"));
        assertEquals("class_resource", CrossRules.reject(c.skills.get("grand_finale"), "twelve_fans"));
        assertEquals("guard", CrossRules.reject(c.skills.get("deflect"), "twelve_fans"));
        // only gains tempo: borrowable, the tempo just becomes a small empower elsewhere
        assertEquals(null, CrossRules.reject(c.skills.get("wind_blade"), "twelve_fans"));
        assertEquals(null, CrossRules.reject(c.skills.get("fireball"), "singularity"));
        assertEquals(null, CrossRules.reject(c.skills.get("holy_smite"), "grand_toll"));
    }

    @Test
    void everyClassLendsAtLeastThreeSkills() {
        BundledClassContent c = BundledClassContent.get();
        List<String> poor = new ArrayList<>();
        for (ClassDef cls : c.classes.values()) {
            int n = 0;
            for (String id : cls.skills()) {
                SkillDef d = c.skills.get(id);
                if (d != null && CrossRules.reject(d, cls.ultimate()) == null) n++;
            }
            if (n < 3) poor.add(cls.id() + "=" + n);
        }
        assertEquals(List.of(), poor, "classes with too few borrowable skills");
    }

    @Test
    void penaltiesAreBelowNative() {
        CrossRules.Limits l = CrossRules.Limits.DEFAULT;
        assertTrue(l.power() < 1 && l.cooldown() > 1);
        // short pokes are held to the floor, long cooldowns only get the multiplier
        assertEquals(l.minCooldown(), 3 * l.cooldownScale(3), 1e-9);
        assertEquals(l.cooldown(), l.cooldownScale(30), 1e-9);
    }
}
