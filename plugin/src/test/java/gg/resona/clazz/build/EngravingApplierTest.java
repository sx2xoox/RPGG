package gg.resona.clazz.build;

import gg.resona.clazz.content.BundledClassContent;
import gg.resona.clazz.skill.Delivery;
import gg.resona.clazz.skill.Scaled;
import gg.resona.clazz.skill.SkillAction;
import gg.resona.clazz.skill.SkillDef;
import gg.resona.combat.Element;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Engraving transforms on real skills (docs/modules/diversity_builds.md §1.2). */
class EngravingApplierTest {

    static SkillDef skill(String id) {
        return BundledClassContent.get().skills.get(id);
    }

    static EngravingDef def(String skill, EngravingChange... changes) {
        return new EngravingDef("test_" + skill, skill, EngravingDef.Kind.FORM, "시험", List.of("시험 각인"), 1, List.of(changes), false);
    }

    static List<SkillAction> flat(SkillDef d) {
        List<SkillAction> out = new ArrayList<>();
        EngravingApplier.mapAll(d.actions(), a -> {
            out.add(a);
            return a;
        });
        if (d.delivery() instanceof Delivery.Projectile p) EngravingApplier.mapAll(p.detonateActions(), a -> {
            out.add(a);
            return a;
        });
        return out;
    }

    static EngravingChange.Form form(EngravingChange.FormType t, double radius, double power, int jumps, int count, int pierce) {
        return new EngravingChange.Form(t, radius, 4, 20, power, jumps, 6, 0.8, 20, 1.4, pierce, 0, count, 0, 1);
    }

    @Test
    void elementSwapChangesEveryDamageAndStatus() {
        SkillDef fb = skill("fireball");
        SkillDef out = EngravingApplier.apply(fb, def("fireball", new EngravingChange.ElementSwap(Element.FROST, Map.of("burn", "chill"), false)), null);
        for (SkillAction a : flat(out)) {
            if (a instanceof SkillAction.Damage d && !d.basic()) assertEquals(Element.FROST, d.element());
            if (a instanceof SkillAction.Status s) assertFalse(s.effect().equals("burn"), "burn left behind");
        }
        assertTrue(EngravingApplier.statuses(out).contains("chill"));
        assertEquals(fb.id(), out.id());
        assertEquals(fb.icon(), out.icon());
    }

    @Test
    void scaleMultipliesCoefficientsAndTimers() {
        SkillDef base = skill("earth_cleave");
        SkillDef out = EngravingApplier.apply(base, def("earth_cleave", new EngravingChange.Scale(0.5, 2, 1, 1)), null);
        double before = firstDamage(base).coefficient().at(3);
        double after = firstDamage(out).coefficient().at(3);
        assertEquals(before * 0.5, after, 1e-3);
        assertEquals(base.cooldown().at(2) * 2, out.cooldown().at(2), 1e-3);
    }

    @Test
    void zoneFormLeavesAPulsingFieldAtTheImpact() {
        SkillDef out = EngravingApplier.apply(skill("fireball"), def("fireball", form(EngravingChange.FormType.ZONE, 3, 0.25, 0, 0, 0)), null);
        SkillAction.Zone z = (SkillAction.Zone) out.actions().stream().filter(a -> a instanceof SkillAction.Zone).findFirst().orElseThrow();
        assertEquals(3, z.radius(), 1e-9);
        assertTrue(z.actions().stream().anyMatch(a -> a instanceof SkillAction.Damage));
        assertTrue(((Delivery.Projectile) out.delivery()).detonate(), "the projectile must burst where it lands to seed the field");
    }

    @Test
    void chainFormWrapsTheHit() {
        SkillDef out = EngravingApplier.apply(skill("bulwark_bash"), def("bulwark_bash", form(EngravingChange.FormType.CHAIN, 0, 1, 3, 0, 0)), null);
        SkillAction.Chain c = (SkillAction.Chain) out.actions().stream().filter(a -> a instanceof SkillAction.Chain).findFirst().orElseThrow();
        assertEquals(3, c.jumps().at(1), 1e-9);
        assertTrue(c.actions().stream().anyMatch(a -> a instanceof SkillAction.Damage));
    }

    @Test
    void echoRepeatsDelayedImpacts() {
        // the bell's damage sits inside a delay: the echo must repeat that delay instead of an empty one
        SkillDef out = EngravingApplier.apply(skill("bell_of_judgment"), def("bell_of_judgment",
                form(EngravingChange.FormType.ECHO, 3.5, 0.5, 0, 0, 0)), null);
        SkillAction.Delay last = (SkillAction.Delay) out.actions().getLast();
        assertTrue(last.actions().stream().anyMatch(a -> a instanceof SkillAction.Delay d
                && d.actions().stream().anyMatch(x -> x instanceof SkillAction.Damage)));
    }

    @Test
    void volleyAddsProjectilesAndNovaCentresOnTheCaster() {
        SkillDef ps = skill("piercing_shot");
        SkillDef v = EngravingApplier.apply(ps, def("piercing_shot", form(EngravingChange.FormType.VOLLEY, 0, 0.5, 0, 2, 0)), null);
        assertEquals(((Delivery.Projectile) ps.delivery()).count() + 2, ((Delivery.Projectile) v.delivery()).count());
        SkillDef nova = EngravingApplier.apply(skill("earth_cleave"), def("earth_cleave", form(EngravingChange.FormType.NOVA, 5, 1, 0, 0, 0)), null);
        assertEquals(SkillDef.Aim.SELF, nova.aim());
        assertInstanceOf(Delivery.Instant.class, nova.delivery());
    }

    @Test
    void projectileFormTurnsATargetedSkillIntoAShot() {
        SkillDef out = EngravingApplier.apply(skill("hunters_mark"), def("hunters_mark", form(EngravingChange.FormType.PROJECTILE, 0, 1, 0, 0, 0)), null);
        assertInstanceOf(Delivery.Projectile.class, out.delivery());
        assertEquals(SkillDef.Aim.DIRECTION, out.aim());
    }

    @Test
    void addAppendsActionsAndDescriptionLines() {
        SkillDef base = skill("blink");
        SkillAction extra = new SkillAction.RestoreMana(Scaled.constant(0), Scaled.constant(0.05), null);
        SkillDef out = EngravingApplier.apply(base, def("blink", new EngravingChange.Add(List.of(extra), List.of())), e -> List.of("각인 줄"));
        assertEquals(base.actions().size() + 1, out.actions().size());
        assertEquals("각인 줄", out.description().getLast());
        assertNotSame(base, out);
    }

    @Test
    void formsRejectIncompatibleSkills() {
        assertTrue(EngravingValidator.formProblem(skill("earth_cleave"), form(EngravingChange.FormType.VOLLEY, 0, 1, 0, 2, 0)) != null);
        assertTrue(EngravingValidator.formProblem(skill("whirlwind"), form(EngravingChange.FormType.ZONE, 3, 0.3, 0, 0, 0)) != null);
        assertTrue(EngravingValidator.formProblem(skill("resonant_guard"), form(EngravingChange.FormType.NOVA, 4, 1, 0, 0, 0)) != null);
        assertEquals(null, EngravingValidator.formProblem(skill("fireball"), form(EngravingChange.FormType.CHAIN, 0, 1, 3, 0, 0)));
    }

    @Test
    void borrowedSkillsLoseTheLendersResourceAndHalfTheirDebuffs() {
        SkillDef circle = EngravingApplier.borrowed(skill("rhythm_circle"), 0.7);
        List<SkillAction> all = new ArrayList<>(flat(circle));
        EngravingApplier.mapAll(circle.onCast(), a -> {
            all.add(a);
            return a;
        });
        assertTrue(all.stream().noneMatch(a -> a instanceof SkillAction.Status st && st.effect().equals("tempo")
                || a instanceof SkillAction.RemoveStatus r && r.effect().equals("tempo")), "tempo stays with the dancer");
        assertTrue(all.stream().anyMatch(a -> a instanceof SkillAction.Status st && st.effect().equals("weaken")), "the rest stays");

        SkillDef mark = skill("hunters_mark");
        SkillAction.Status before = (SkillAction.Status) flat(mark).stream().filter(a -> a instanceof SkillAction.Status).findFirst().orElseThrow();
        SkillAction.Status after = (SkillAction.Status) flat(EngravingApplier.borrowed(mark, 0.7)).stream()
                .filter(a -> a instanceof SkillAction.Status).findFirst().orElseThrow();
        assertEquals(1, after.stacks());
        assertEquals(before.duration().at(5) * 0.7, after.duration().at(5), 1e-3);
        assertEquals(mark, EngravingApplier.borrowed(mark, 1.0));
    }

    private static SkillAction.Damage firstDamage(SkillDef d) {
        return (SkillAction.Damage) flat(d).stream().filter(a -> a instanceof SkillAction.Damage x && !x.basic()).findFirst().orElseThrow();
    }
}
