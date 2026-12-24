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

    private static final Set<String> DUST = Set.of("dim", "shade", "muted", "common", "stone");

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
                    Map<String, Integer> was = Attribute.colors(def), now = Attribute.colors(d);
                    String at = def.id() + " in " + el.id() + ": " + was + " -> " + now;
                    long own = now.keySet().stream().filter(c -> !c.equals(el.id()) && !DUST.contains(c)).count();
                    assertTrue(own <= 1, at);
                    if (was.keySet().stream().anyMatch(c -> !DUST.contains(c))) assertTrue(now.containsKey(el.id()), at);
                    for (Element e : Element.values()) {
                        if (e != el && e != Element.PHYSICAL && e != Element.HOLY) assertTrue(!now.containsKey(e.id()), at);
                    }
                    if (el != Element.FIRE) for (String hot : List.of("hp", "warning", "legendary")) assertTrue(!now.containsKey(hot), at);
                    assertEquals(def.cost(), d.cost(), def.id());
                    assertEquals(def.tags(), d.tags(), def.id());
                    assertEquals(coefficients(def), coefficients(d), def.id());
                }
            }
        }
    }

    /** The main colour turns, the second stays; red beside another element becomes gold or silver. */
    @Test
    void aSecondColourStays() {
        assertEquals(new Paint(true, "gold", "gold"), Paint.of(Map.of("mythic", 7, "gold", 4), Element.FROST));
        assertEquals(new Paint(true, "hp", "gold"), Paint.of(Map.of("legendary", 4, "hp", 2), Element.VOID));
        assertEquals(new Paint(true, "hp", "physical"), Paint.of(Map.of("legendary", 4, "hp", 2), Element.LIGHTNING));
        assertEquals(new Paint(true, "hp", "hp"), Paint.of(Map.of("legendary", 4, "hp", 2), Element.FIRE));
        assertEquals(Paint.ALL, Paint.of(Map.of("void", 4, "frost", 2), Element.HOLY));
        assertEquals(Paint.ALL, Paint.of(Map.of("mythic", 7), Element.FROST));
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
