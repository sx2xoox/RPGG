package gg.resona.clazz.balance;

import gg.resona.clazz.content.BundledClassContent;
import gg.resona.clazz.model.ClassDef;
import gg.resona.clazz.content.FxParser;
import gg.resona.clazz.content.SkillParser;
import gg.resona.clazz.skill.Selector;
import gg.resona.clazz.skill.SkillDef;
import gg.resona.combat.status.StatusEffectDef;
import gg.resona.combat.status.StatusMechanic;
import gg.resona.core.content.ContentContext;
import gg.resona.core.content.ContentIssues;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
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

    // ------------------------------------------------------------------ T1 (docs/modules/clazz_new_classes_advanced.md §9)

    static DpsSimulator.Build barBuild(String cls, String spec, int level, Map<String, Integer> bar) {
        ClassDef c = BundledClassContent.get().classes.get(cls);
        return new DpsSimulator.Build(c, c.defaultWeapon(), spec, level, new DpsSimulator.Gear(100, 200), Map.of(), bar);
    }

    static StatusEffectDef withMagnitude(StatusEffectDef d, double magnitude) {
        return new StatusEffectDef(d.id(), d.mechanic(), d.harmful(), d.icon(), d.maxStacks(), d.tickInterval(), d.durationTicks(),
                d.maxDurationTicks(), d.refresh(), magnitude, d.element(), d.cleansable(), d.persist(), d.particle(), d.convertAt(),
                d.convertInto(), d.convertDurationTicks());
    }

    static StatusEffectDef withMechanic(StatusEffectDef d, StatusMechanic mechanic) {
        return new StatusEffectDef(d.id(), mechanic, d.harmful(), d.icon(), d.maxStacks(), d.tickInterval(), d.durationTicks(),
                d.maxDurationTicks(), d.refresh(), d.magnitude(), d.element(), d.cleansable(), d.persist(), d.particle(), d.convertAt(),
                d.convertInto(), d.convertDurationTicks());
    }

    static final Map<String, Integer> DANCER_BAR = new LinkedHashMap<>(Map.of("wind_blade", 5, "fan_step", 5, "deflect", 5,
            "whirling_petals", 5, "gust_cut", 5));

    @Test
    void tempoStacksEmpowerTheCaster() {
        BundledClassContent c = BundledClassContent.get();
        Map<String, StatusEffectDef> flat = new LinkedHashMap<>(c.effects);
        flat.put("tempo", withMagnitude(c.effects.get("tempo"), 0));
        DpsSimulator.Build b = barBuild("dancer", "bladedancer", 30, DANCER_BAR);
        double with = sim().run(b, DpsSimulator.Scenario.SINGLE).dps();
        double without = new DpsSimulator(c.skills, c.talents, flat).run(b, DpsSimulator.Scenario.SINGLE).dps();
        assertTrue(with > without * 1.01, "tempo empower is counted: " + with + " vs " + without);
    }

    @Test
    void scaleByStacksReadsTheCastersTempoAndRepeatsBreakIt() {
        DpsSimulator s = sim();
        DpsSimulator.Result mixed = s.run(barBuild("dancer", "bladedancer", 30, DANCER_BAR), DpsSimulator.Scenario.SINGLE);
        DpsSimulator.Result alone = s.run(barBuild("dancer", "bladedancer", 30, Map.of("gust_cut", 5)), DpsSimulator.Scenario.SINGLE);
        double perMixed = mixed.bySource().get("gust_cut") / mixed.casts().get("gust_cut");
        double perAlone = alone.bySource().get("gust_cut") / alone.casts().get("gust_cut");
        // the same skill over and over keeps tempo at 0; weaving other skills builds it (+10% per stack on gust cut)
        assertTrue(perMixed > perAlone * 1.15, perMixed + " vs " + perAlone);
    }

    @Test
    void guardCountersHitMoreWhenMoreMonstersSwing() {
        DpsSimulator s = sim();
        DpsSimulator.Build b = barBuild("dancer", "bladedancer", 45, Map.of("counter_dance", 5));
        DpsSimulator.Result one = s.run(b, DpsSimulator.Scenario.SINGLE);
        DpsSimulator.Result five = s.run(b, DpsSimulator.Scenario.AREA);
        double perOne = one.bySource().getOrDefault("counter_dance", 0.0) / one.casts().get("counter_dance");
        double perFive = five.bySource().getOrDefault("counter_dance", 0.0) / five.casts().get("counter_dance");
        assertTrue(perOne > 0, "a guard counter deals damage");
        // one monster: 2 s × 0.5 hits/s = 1 counter on one target; five: capped at 3 counters on up to 3 targets
        assertTrue(perFive > perOne * 3, perFive + " vs " + perOne);
    }

    @Test
    void controlDiminishesInOneSharedWindow() {
        BundledClassContent c = BundledClassContent.get();
        YamlConfiguration y = new YamlConfiguration();
        y.set("snare.class", "lasher");
        y.set("snare.name", "x");
        y.set("snare.description", List.of("x"));
        y.set("snare.level", 1);
        y.set("snare.cost", 1);
        y.set("snare.cooldown", 2);
        y.set("snare.aim", "enemy");
        y.set("snare.range", 10);
        y.set("snare.actions", List.of(
                Map.of("type", "status", "target", "primary", "effect", "bind", "duration", 1.5),
                Map.of("type", "damage", "target", "primary", "coefficient", 1.0, "when", Map.of("status", "bind", "of", "target"))));
        ContentIssues issues = new ContentIssues();
        SkillDef snare = new SkillParser(new FxParser(k -> true)).parse("snare", y.getConfigurationSection("snare"), new ContentContext(issues));
        assertTrue(issues.all().isEmpty(), issues.all().toString());
        Map<String, SkillDef> skills = new LinkedHashMap<>(c.skills);
        skills.put("snare", snare);
        Map<String, StatusEffectDef> plain = new LinkedHashMap<>(c.effects);
        plain.put("bind", withMechanic(c.effects.get("bind"), StatusMechanic.WEAKEN));
        DpsSimulator.Build b = barBuild("lasher", null, 20, Map.of("snare", 1));
        DpsSimulator.Result dr = new DpsSimulator(skills, c.talents, c.effects).run(b, DpsSimulator.Scenario.SINGLE);
        DpsSimulator.Result free = new DpsSimulator(skills, c.talents, plain).run(b, DpsSimulator.Scenario.SINGLE);
        double ratio = dr.bySource().getOrDefault("snare", 0.0) / free.bySource().get("snare");
        // every 2 s: 1.5 → 0.75 → 0.35 → immune until 15 s after the last landed bind, so about a third of the casts
        assertTrue(ratio > 0.2 && ratio < 0.5, "bind bonus under diminishing returns: " + ratio);
    }
}
