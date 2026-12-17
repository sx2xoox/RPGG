package gg.resona.clazz.balance;

import gg.resona.clazz.content.BundledClassContent;
import gg.resona.clazz.model.ClassDef;
import gg.resona.clazz.skill.Selector;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DpsSimulatorTest {

    static DpsSimulator sim() {
        BundledClassContent c = BundledClassContent.get();
        return new DpsSimulator(c.skills, c.talents, c.effects);
    }

    static DpsSimulator.Build build(String cls, String spec, int level, Map<String, Integer> ranks) {
        ClassDef c = BundledClassContent.get().classes.get(cls);
        return new DpsSimulator.Build(c, c.defaultWeapon(), spec, level, new DpsSimulator.Gear(100, 200), ranks, null);
    }

    @Test
    void deterministicAndPositive() {
        DpsSimulator s = sim();
        double a = s.run(build("vanguard", null, 20, Map.of()), DpsSimulator.Scenario.SINGLE).dps();
        double b = s.run(build("vanguard", null, 20, Map.of()), DpsSimulator.Scenario.SINGLE).dps();
        assertEquals(a, b, 1e-9);
        assertTrue(a > 0);
    }

    @Test
    void damageTalentsRaiseDamage() {
        DpsSimulator s = sim();
        double base = s.run(build("arcanist", null, 20, Map.of()), DpsSimulator.Scenario.SINGLE).dps();
        double more = s.run(build("arcanist", null, 20, Map.of("arc_amplify", 5)), DpsSimulator.Scenario.SINGLE).dps();
        double perRank = ((gg.resona.clazz.talent.TalentEffect.Damage) gg.resona.clazz.content.BundledClassContent.get()
                .talents.get("arc_amplify").effects().getFirst()).perRank();
        assertEquals(1 + 5 * perRank, more / base, 0.01, "unconditional damage per rank on every hit");
    }

    @Test
    void groupsTakeMoreDamageThanOneTarget() {
        DpsSimulator s = sim();
        DpsSimulator.Build b = build("seeker", null, 40, Map.of());
        assertTrue(s.run(b, DpsSimulator.Scenario.AREA).dps() > s.run(b, DpsSimulator.Scenario.SINGLE).dps());
    }

    @Test
    void barHoldsAtMostFiveSkillsTheLevelAllows() {
        DpsSimulator s = sim();
        DpsSimulator.Result r = s.run(build("cantor", "judicator", 60, Map.of()), DpsSimulator.Scenario.SINGLE);
        assertTrue(r.bar().size() <= 5 && !r.bar().isEmpty());
        for (String id : r.bar().keySet()) assertTrue(BundledClassContent.get().skills.get(id).level() <= 60, id);
        DpsSimulator.Result low = s.run(build("cantor", "judicator", 20, Map.of()), DpsSimulator.Scenario.SINGLE);
        for (String id : low.bar().keySet()) assertEquals(null, BundledClassContent.get().skills.get(id).spec(), "no spec skills below 30");
    }

    @Test
    void areaShapesHitExpectedCounts() {
        DpsSimulator.Scenario five = DpsSimulator.Scenario.AREA;
        Selector wide = new Selector(Selector.Target.AREA, null, Selector.Shape.CIRCLE, 4, 0, 0, 0, Selector.Anchor.ORIGIN, 12, true, true);
        Selector small = new Selector(Selector.Target.AREA, null, Selector.Shape.CIRCLE, 2, 0, 0, 0, Selector.Anchor.ORIGIN, 12, true, true);
        Selector capped = new Selector(Selector.Target.AREA, null, Selector.Shape.CIRCLE, 6, 0, 0, 0, Selector.Anchor.ORIGIN, 2, true, true);
        assertEquals(5, DpsSimulator.targets(wide, five, 1));
        assertEquals(3, DpsSimulator.targets(small, five, 1));
        assertEquals(2, DpsSimulator.targets(capped, five, 1));
        assertEquals(1, DpsSimulator.targets(wide, DpsSimulator.Scenario.SINGLE, 1));
        assertEquals(0, DpsSimulator.targets(Selector.self(), five, 1));
    }

    @Test
    void rareGearFollowsItemFormulas() {
        DpsSimulator.Gear g = DpsSimulator.Gear.rare(30, null);
        assertEquals(gg.resona.item.roll.ItemBalance.weaponAverage(30, gg.resona.item.model.Rarity.RARE, 1.0), g.weaponAverage(), 1e-9);
        assertEquals(0, g.mainStat(), 1e-9);
    }
}
