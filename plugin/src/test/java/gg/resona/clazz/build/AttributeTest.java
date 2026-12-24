package gg.resona.clazz.build;

import gg.resona.clazz.content.BundledClassContent;
import gg.resona.clazz.model.ClassDef;
import gg.resona.clazz.model.WeaponFamily;
import gg.resona.clazz.skill.SkillAction;
import gg.resona.clazz.skill.SkillDef;
import gg.resona.clazz.talent.TalentEffect;
import gg.resona.clazz.talent.TalentNode;
import gg.resona.combat.Element;
import gg.resona.stat.Stat;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Turning the bundled content over to one element. */
class AttributeTest {

    private final BundledClassContent content = BundledClassContent.get();

    @Test
    void everyDamageSkillTakesTheChosenElementAndKeepsItsNumbers() {
        for (SkillDef base : content.skills.values()) {
            for (SkillDef def : variants(base)) {
                for (Element el : Element.values()) {
                    if (!el.isMagic() || !EngravingApplier.hasDamage(def)) continue;
                    SkillDef d = Attribute.convert(def, el, List.of());
                    assertEquals(Set.of(el), Attribute.elements(d), def.id() + " in " + el.id());
                    if (Attribute.elements(def).equals(Set.of(el))) continue; // already its own colours
                    String painted = d.actions() + " " + d.onCast() + " " + d.delivery();
                    for (String accent : List.of("legendary", "gold", "hp", "mythic", "uncommon")) {
                        assertTrue(!painted.contains("color=" + accent + ",") && !painted.contains("color=" + accent + "]"),
                                def.id() + " keeps " + accent + " in " + el.id());
                    }
                    assertEquals(def.cost(), d.cost(), def.id());
                    assertEquals(def.tags(), d.tags(), def.id());
                    assertEquals(coefficients(def), coefficients(d), def.id());
                }
            }
        }
    }

    private List<SkillDef> variants(SkillDef d) {
        java.util.LinkedHashSet<SkillDef> out = new java.util.LinkedHashSet<>();
        for (ClassDef c : content.classes.values()) for (WeaponFamily f : c.weapons().values()) out.add(d.forFamily(f.type()));
        return List.copyOf(out);
    }

    private static String coefficients(SkillDef d) {
        StringBuilder b = new StringBuilder();
        EngravingApplier.mapAll(d.actions(), a -> {
            if (a instanceof SkillAction.Damage x) b.append(x.coefficient()).append(' ');
            return a;
        });
        return b.toString();
    }

    @Test
    void basicAttacksConvert() {
        for (ClassDef c : content.classes.values()) {
            for (WeaponFamily f : c.weapons().values()) {
                if (f.bolt() != null) assertEquals(Element.VOID, Attribute.bolt(f.bolt(), Element.VOID).element());
                WeaponFamily.Swing w = Attribute.swing(f.swingAttack(), Element.VOID);
                if (w == null) continue;
                assertEquals(f.swingAttack().coefficient(), w.coefficient());
                assertEquals(f.swingAttack().strikes().size(), w.strikes().size());
            }
        }
    }

    @Test
    void elementTalentsFollowTheChoice() {
        for (TalentNode n : content.talents.values()) {
            for (TalentEffect e : Attribute.adapt(n.effects(), Element.HOLY)) {
                if (e instanceof TalentEffect.Damage d && !d.filter().elements().isEmpty()) assertEquals(Set.of(Element.HOLY), d.filter().elements(), n.id());
                if (e instanceof TalentEffect.StatBonus s) {
                    for (Element o : Element.values()) if (o.isMagic() && o != Element.HOLY) assertTrue(s.stat() != o.damageStat(), n.id());
                }
                if (e instanceof TalentEffect.Trigger t && t.outcome() instanceof TalentEffect.Apply a && !a.self()) {
                    Element o = Attribute.elementOf(a.effect());
                    assertTrue(o == null || o == Element.HOLY, n.id());
                }
            }
        }
        TalentEffect same = new TalentEffect.StatBonus(Stat.ARMOR, 1);
        assertSame(same, Attribute.adapt(same, Element.FIRE));
    }

    @Test
    void conditionsSeeTheOwnStatus() {
        Map<String, Integer> on = Map.of("brand", 2, "stun", 1);
        assertEquals(2, Attribute.stacks("bleed", Element.HOLY, id -> on.getOrDefault(id, 0)));
        assertEquals(0, Attribute.stacks("bleed", null, id -> on.getOrDefault(id, 0)));
        assertEquals(2, Attribute.stacks(Attribute.STATUS, null, id -> on.getOrDefault(id, 0)));
        assertEquals(0, Attribute.stacks("weaken", Element.HOLY, id -> on.getOrDefault(id, 0)));
    }

    @Test
    void everyElementHasAStatusEffect() {
        for (Element e : Element.values()) {
            assertNotNull(content.effects.get(Attribute.status(e)), e.id());
            assertEquals(e, Attribute.elementOf(Attribute.status(e)));
        }
        assertNull(Attribute.parse("physical"));
        assertNull(Attribute.parse("nonsense"));
        assertEquals(Element.FROST, Attribute.parse("frost"));
    }
}
