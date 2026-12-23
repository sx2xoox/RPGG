package gg.resona.clazz.engine;

import gg.resona.clazz.content.BundledClassContent;
import gg.resona.clazz.model.BasicGrowth;
import gg.resona.clazz.model.ClassDef;
import gg.resona.clazz.model.SpecDef;
import gg.resona.clazz.model.WeaponFamily;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BasicGrowthTest {

    @Test
    void growsWithTheSpecSkills() {
        SpecDef spec = BundledClassContent.get().classes.get("vanguard").specs().get("breaker");
        assertSame(BasicGrowth.NONE, BasicGrowth.of(null, 100));
        assertSame(BasicGrowth.NONE, BasicGrowth.of(spec, 29));
        assertEquals(1, BasicGrowth.of(spec, 30).step());
        assertEquals(1, BasicGrowth.of(spec, 44).step());
        assertEquals(2, BasicGrowth.of(spec, 45).step());
        assertEquals(3, BasicGrowth.of(spec, 100).step());
        assertEquals(45, BasicGrowth.next(30).level());
        assertEquals(null, BasicGrowth.next(60));
    }

    /** Every specialization has its own finisher, and what is drawn keeps matching what is hit at every step. */
    @Test
    void everySpecChangesEveryWeapon() {
        java.util.Set<String> names = new java.util.HashSet<>();
        for (ClassDef c : BundledClassContent.get().classes.values()) {
            for (SpecDef sp : c.specs().values()) {
                assertNotNull(sp.basic(), sp.id());
                assertTrue(names.add(sp.basic().name()), sp.id() + " shares its finisher's name");
                assertTrue(sp.basic().coefficient() > 0 && !sp.basic().actions().isEmpty(), sp.id());
                for (WeaponFamily f : c.weapons().values()) {
                    for (BasicGrowth.Tier t : BasicGrowth.TIERS) {
                        if (f.swingAttack() != null) {
                            WeaponFamily.Swing a = f.swingAttack(), b = BasicGrowth.grow(a, t, sp.basic().color());
                            assertEquals(a.reach() * t.size(), b.reach(), 1e-9);
                            assertEquals(a.meanStrikeFactor(), b.meanStrikeFactor(), 1e-9);
                            if (!a.strikes().isEmpty()) {
                                var x = a.strikes().getFirst().books().getFirst();
                                var y = b.strikes().getFirst().books().getFirst();
                                assertEquals(x.scale() * t.size(), y.scale(), 1e-4);
                                assertEquals(sp.basic().color(), y.look().color());
                            }
                        }
                        if (f.bolt() != null) assertTrue(BasicGrowth.grow(f.bolt(), t).hitRadius() > f.bolt().hitRadius());
                    }
                }
            }
        }
        assertEquals(12, names.size());
    }
}
