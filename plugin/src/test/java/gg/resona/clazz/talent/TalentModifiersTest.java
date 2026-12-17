package gg.resona.clazz.talent;

import gg.resona.combat.Element;
import gg.resona.stat.Stat;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TalentModifiersTest {

    static final double EPS = 1e-9;

    static HitFilter skills(String... ids) {
        return new HitFilter(Set.of(ids), Set.of(), Set.of(), Set.of(), null);
    }

    static Condition status(String s) {
        return new Condition(s, 0, null, 0, 0, false, null, 0, 0, 0, null, 0, 0);
    }

    static TalentModifiers compile(TalentModifiers.Entry... e) {
        return TalentModifiers.compile(List.of(e));
    }

    static TalentModifiers.Entry e(TalentEffect fx, int rank) {
        return new TalentModifiers.Entry(fx, rank, "t");
    }

    static TalentModifiers.Hit hit(String skill, HitFilter.Kind kind, Element el, boolean area) {
        return new TalentModifiers.Hit(skill, skill == null ? Set.of() : Set.of("fire"), kind, el, area);
    }

    @Test
    void ranksMultiplyPerRankValuesAndStatsSum() {
        TalentModifiers m = compile(e(new TalentEffect.StatBonus(Stat.ARMOR, 25), 3), e(new TalentEffect.StatBonus(Stat.ARMOR, 10), 1),
                e(new TalentEffect.StatBonus(Stat.MANA_REGEN, 0.4), 0));
        assertEquals(85, m.stats().get(Stat.ARMOR), EPS);
        assertFalse(m.stats().containsKey(Stat.MANA_REGEN), "rank 0 contributes nothing");
    }

    @Test
    void skillPowerFollowsSkillAndTagFilters() {
        TalentModifiers m = compile(e(new TalentEffect.SkillPower(skills("fireball"), 0.06), 3),
                e(new TalentEffect.SkillPower(new HitFilter(Set.of(), Set.of("fire"), Set.of(), Set.of(), null), 0.05), 2),
                e(new TalentEffect.SkillPower(HitFilter.ANY, 0.01), 1));
        assertEquals(1 + 0.18 + 0.10 + 0.01, m.power("fireball", Set.of("fire")), EPS);
        assertEquals(1 + 0.10 + 0.01, m.power("meteor", Set.of("fire")), EPS);
        assertEquals(1.01, m.power("blink", Set.of()), EPS);
        assertEquals(0, compile(e(new TalentEffect.SkillPower(HitFilter.ANY, -0.9), 2)).power("x", Set.of()), EPS, "never negative");
    }

    @Test
    void cooldownAndCostReductionsAreCapped() {
        TalentModifiers m = compile(e(new TalentEffect.SkillCooldown(HitFilter.ANY, 0.2), 3), e(new TalentEffect.SkillCost(HitFilter.ANY, 0.25), 3));
        assertEquals(1 - TalentModifiers.COOLDOWN_CAP, m.cooldownFactor("x", Set.of()), EPS);
        assertEquals(1 - TalentModifiers.COST_CAP, m.costFactor("x", Set.of()), EPS);
        TalentModifiers small = compile(e(new TalentEffect.SkillCooldown(skills("a"), 0.03), 3));
        assertEquals(0.91, small.cooldownFactor("a", Set.of()), EPS);
        assertEquals(1, small.cooldownFactor("b", Set.of()), EPS);
    }

    @Test
    void conditionalDamageOnlyAppliesWhenTheConditionHolds() {
        TalentModifiers m = compile(
                e(new TalentEffect.Damage(HitFilter.ANY, Condition.ALWAYS, 0.02), 5),
                e(new TalentEffect.Damage(HitFilter.ANY, status("bleed"), 0.04), 3),
                e(new TalentEffect.Damage(new HitFilter(Set.of(), Set.of(), Set.of(HitFilter.Kind.BASIC), Set.of(), null), Condition.ALWAYS, 0.05), 2),
                e(new TalentEffect.Damage(new HitFilter(Set.of(), Set.of(), Set.of(), Set.of(Element.FIRE), true), Condition.ALWAYS, 0.1), 1));
        TalentFixtures.View plain = TalentFixtures.View.plain();
        TalentFixtures.View bleeding = new TalentFixtures.View(Map.of("bleed", 2), 1, 3, Set.of(), 1, Set.of());
        assertEquals(1.10, m.damage(hit("fireball", HitFilter.Kind.SKILL, Element.FIRE, false), plain), EPS);
        assertEquals(1.22, m.damage(hit("fireball", HitFilter.Kind.SKILL, Element.FIRE, false), bleeding), EPS);
        assertEquals(1.20, m.damage(hit("fireball", HitFilter.Kind.SKILL, Element.FIRE, true), plain), EPS);
        assertEquals(1.20, m.damage(hit(null, HitFilter.Kind.BASIC, Element.PHYSICAL, false), plain), EPS);
    }

    @Test
    void conditionsReadEveryField() {
        TalentFixtures.View v = new TalentFixtures.View(Map.of("shock", 2), 0.3, 11, Set.of("fortify"), 0.2, Set.of("hunters_mark"));
        assertTrue(new Condition("shock", 2, null, 0, 0, false, null, 0, 0, 0, null, 0, 0).test(v));
        assertFalse(new Condition("shock", 3, null, 0, 0, false, null, 0, 0, 0, null, 0, 0).test(v));
        assertFalse(new Condition(null, 0, "shock", 0, 0, false, null, 0, 0, 0, null, 0, 0).test(v));
        assertTrue(new Condition(null, 0, null, 0.35, 0, false, null, 0, 0, 0, null, 0, 0).test(v));
        assertFalse(new Condition(null, 0, null, 0, 0.5, false, null, 0, 0, 0, null, 0, 0).test(v));
        assertFalse(new Condition(null, 0, null, 0, 0, true, null, 0, 0, 0, null, 0, 0).test(v));
        assertTrue(new Condition(null, 0, null, 0, 0, false, "hunters_mark", 6, 0, 0, null, 0, 0).test(v));
        assertFalse(new Condition(null, 0, null, 0, 0, false, "snare_trap", 6, 0, 0, null, 0, 0).test(v));
        assertTrue(new Condition(null, 0, null, 0, 0, false, null, 0, 10, 0, null, 0, 0).test(v));
        assertFalse(new Condition(null, 0, null, 0, 0, false, null, 0, 0, 8, null, 0, 0).test(v));
        assertTrue(new Condition(null, 0, null, 0, 0, false, null, 0, 0, 0, "fortify", 0.35, 0).test(v));
        assertFalse(new Condition(null, 0, null, 0, 0, false, null, 0, 0, 0, null, 0, 0.5).test(v));
        assertTrue(Condition.ALWAYS.always());
    }

    @Test
    void critBonusAndDamageTakenSumWithCaps() {
        TalentModifiers m = compile(
                e(new TalentEffect.CritDamage(new HitFilter(Set.of(), Set.of(), Set.of(HitFilter.Kind.SKILL), Set.of(), null), Condition.ALWAYS, 0.1), 3),
                e(new TalentEffect.DamageTaken(Condition.ALWAYS, 0.2), 2),
                e(new TalentEffect.DamageTaken(new Condition(null, 0, null, 0, 0, false, null, 0, 0, 0, null, 0.35, 0), 0.2), 1));
        TalentFixtures.View plain = TalentFixtures.View.plain();
        assertEquals(0.3, m.critBonus(hit("x", HitFilter.Kind.SKILL, Element.PHYSICAL, false), plain), EPS);
        assertEquals(0, m.critBonus(hit(null, HitFilter.Kind.BASIC, Element.PHYSICAL, false), plain), EPS);
        assertEquals(0.4, m.takenReduction(plain), EPS);
        TalentFixtures.View low = new TalentFixtures.View(Map.of(), 1, 3, Set.of(), 0.2, Set.of());
        assertEquals(TalentModifiers.TAKEN_CAP, m.takenReduction(low), EPS);
        assertTrue(m.hasDamageHooks());
        assertTrue(m.hasTakenHooks());
        assertFalse(TalentModifiers.NONE.hasDamageHooks());
    }

    @Test
    void triggersCarryRankScaledValuesAndChances() {
        TalentEffect.Trigger mana = new TalentEffect.Trigger(TalentEffect.On.HIT, HitFilter.ANY, Condition.ALWAYS, 1, 0, 0.5,
                new TalentEffect.Mana(1.5));
        TalentEffect.Trigger perRank = new TalentEffect.Trigger(TalentEffect.On.CRIT, HitFilter.ANY,
                new Condition(null, 0, null, 0, 0, false, "hunters_mark", 6, 0, 0, null, 0, 0), 1, 0.1, 0,
                new TalentEffect.Refund(Set.of("rapid_volley"), 1));
        TalentModifiers m = compile(e(mana, 3), e(perRank, 2));
        assertEquals(2, m.triggers().size());
        assertEquals(4.5, m.triggers().get(0).value(), EPS);
        assertEquals(1.0, m.triggers().get(0).chance(), EPS);
        assertEquals(2.0, m.triggers().get(1).value(), EPS);
        assertEquals(0.2, m.triggers().get(1).chance(), EPS);
        assertEquals(Set.of("hunters_mark"), m.markSkills());
        assertTrue(!m.triggers().get(0).id().equals(m.triggers().get(1).id()), "trigger ids are unique for cooldown tracking");
    }

    @Test
    void hitFilterMatchesEveryNonEmptySet() {
        HitFilter f = new HitFilter(Set.of(), Set.of("trap"), Set.of(HitFilter.Kind.SKILL, HitFilter.Kind.DOT), Set.of(Element.FIRE), true);
        assertTrue(f.matchesHit("blast_trap", Set.of("trap"), HitFilter.Kind.SKILL, Element.FIRE, true));
        assertFalse(f.matchesHit("blast_trap", Set.of("trap"), HitFilter.Kind.BASIC, Element.FIRE, true));
        assertFalse(f.matchesHit("blast_trap", Set.of("trap"), HitFilter.Kind.SKILL, Element.FROST, true));
        assertFalse(f.matchesHit("blast_trap", Set.of("trap"), HitFilter.Kind.SKILL, Element.FIRE, false));
        assertFalse(f.matchesHit("fireball", Set.of(), HitFilter.Kind.SKILL, Element.FIRE, true));
        assertTrue(HitFilter.ANY.matchesHit(null, null, HitFilter.Kind.BASIC, Element.PHYSICAL, false));
        assertFalse(skills("a").matchesSkill(null, Set.of()));
    }
}
