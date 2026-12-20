package gg.resona.mob;

import gg.resona.core.balance.Balance.MobRank;
import gg.resona.core.content.ContentContext;
import gg.resona.core.content.ContentIssues;
import gg.resona.mob.content.MobAffixParser;
import gg.resona.mob.content.MobParser;
import gg.resona.mob.logic.AbilityConditions;
import gg.resona.mob.logic.AbilityShapes;
import gg.resona.mob.logic.AffixRoller;
import gg.resona.mob.logic.CooldownTracker;
import gg.resona.mob.model.AbilityDef;
import gg.resona.mob.model.AbilityType;
import gg.resona.mob.model.MobAffixDef;
import gg.resona.mob.model.MobDef;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Ability cooldowns, use conditions, parser rules and affix rolling. */
class AbilityLogicTest {

    private static MobDef mob(String yaml, ContentIssues issues) {
        YamlConfiguration y = new YamlConfiguration();
        try {
            y.loadFromString(yaml);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
        ContentContext ctx = new ContentContext(issues);
        ctx.setFile("test.yml");
        return new MobParser(BundledMobContent::materialExists).parse("t", y.getConfigurationSection("t"), ctx);
    }

    private static AbilityDef ability(String inline) {
        ContentIssues issues = new ContentIssues();
        MobDef d = mob("t:\n  name: 시험\n  entity: zombie\n  level: 10\n  abilities:\n    - " + inline + "\n", issues);
        assertTrue(issues.all().isEmpty(), () -> issues.all().toString());
        return d.abilities().getFirst();
    }

    private static AbilityConditions.Snapshot snap(double hp, double dist, int players) {
        return new AbilityConditions.Snapshot(hp, dist, players, 0, 0, false, 0.0);
    }

    // ------------------------------------------------------------------ cooldowns

    @Test
    void cooldownsAndGlobalCooldown() {
        CooldownTracker t = new CooldownTracker(3);
        assertTrue(t.ready(0, 0));
        t.trigger(0, 100, 200, 30);
        assertFalse(t.ready(0, 299));
        assertTrue(t.ready(0, 300));
        assertFalse(t.ready(1, 120), "global cooldown blocks the others");
        assertTrue(t.ready(1, 130));
        assertEquals(170, t.remaining(0, 130));
        t.delay(2, 500);
        assertFalse(t.ready(2, 499));
        t.delay(2, 50); // never shortens
        assertFalse(t.ready(2, 499));
        assertFalse(t.ready(7, 1000), "out of range");
        t.reset();
        assertTrue(t.ready(0, 0) && t.ready(2, 0));
        t.resize(5);
        assertTrue(t.ready(4, 0));
    }

    // ------------------------------------------------------------------ conditions

    @Test
    void rangeAndHealthWindow() {
        AbilityDef charge = ability("{type: charge, range: [4, 14], hp_below: 0.8, hp_above: 0.2}");
        assertTrue(AbilityConditions.usable(charge, snap(0.5, 8, 1)));
        assertFalse(AbilityConditions.usable(charge, snap(0.5, 2, 1)), "too close");
        assertFalse(AbilityConditions.usable(charge, snap(0.5, 20, 1)), "too far");
        assertFalse(AbilityConditions.usable(charge, snap(0.9, 8, 1)), "too healthy");
        assertFalse(AbilityConditions.usable(charge, snap(0.1, 8, 1)), "too hurt");
        assertTrue(AbilityConditions.usable(charge, snap(0.8, 8, 1)), "threshold inclusive");
        assertFalse(AbilityConditions.usable(charge, snap(0.5, Double.NaN, 1)), "no target");
    }

    @Test
    void enrageDefaultsToOnceBelowThirty() {
        AbilityDef enrage = ability("{type: enrage}");
        assertTrue(enrage.once());
        assertEquals(100, enrage.priority());
        assertFalse(AbilityConditions.usable(enrage, snap(0.5, 5, 1)));
        assertTrue(AbilityConditions.usable(enrage, snap(0.3, 5, 1)));
        assertFalse(AbilityConditions.usable(enrage,
                new AbilityConditions.Snapshot(0.2, 5, 1, 0, 0, true, 0)), "used already");
    }

    @Test
    void summonCapsAndHealNeedsWounded() {
        AbilityDef summon = ability("{type: summon, summon: echo_rat, count: 2, max_summons: 3}");
        assertTrue(AbilityConditions.usable(summon, new AbilityConditions.Snapshot(1, 5, 1, 2, 0, false, 0)));
        assertFalse(AbilityConditions.usable(summon, new AbilityConditions.Snapshot(1, 5, 1, 3, 0, false, 0)));
        AbilityDef heal = ability("{type: heal_allies}");
        assertFalse(AbilityConditions.usable(heal, new AbilityConditions.Snapshot(0.9, 5, 1, 0, 0, false, 0)));
        assertTrue(AbilityConditions.usable(heal, new AbilityConditions.Snapshot(0.9, 5, 1, 0, 2, false, 0)));
        assertTrue(AbilityConditions.usable(heal, new AbilityConditions.Snapshot(0.5, 5, 1, 0, 0, false, 0)));
    }

    @Test
    void pulseNeedsPlayersAndChanceRolls() {
        AbilityDef pulse = ability("{type: aoe_pulse, min_players: 2, chance: 0.4}");
        assertFalse(AbilityConditions.usable(pulse, snap(1, 3, 1)));
        assertTrue(AbilityConditions.usable(pulse, new AbilityConditions.Snapshot(1, 3, 2, 0, 0, false, 0.39)));
        assertFalse(AbilityConditions.usable(pulse, new AbilityConditions.Snapshot(1, 3, 2, 0, 0, false, 0.41)));
    }

    @Test
    void parserDefaultsAndTelegraphMinimum() {
        AbilityDef leap = ability("{type: leap_slam}");
        assertEquals(AbilityType.LEAP_SLAM, leap.type());
        assertEquals(240, leap.cooldown());
        assertEquals(24, leap.cast());
        assertEquals(3.5, leap.radius());
        ContentIssues issues = new ContentIssues();
        mob("t:\n  name: 시험\n  entity: zombie\n  level: 10\n  abilities:\n    - {type: aoe_pulse, cast: 0.3}\n", issues);
        assertEquals(1, issues.errorCount(), "area abilities need a 1 s telegraph");
        ContentIssues dup = new ContentIssues();
        mob("t:\n  name: 시험\n  entity: zombie\n  level: 10\n  abilities:\n    - {id: a, type: charge}\n    - {id: a, type: beam}\n", dup);
        assertEquals(1, dup.errorCount(), "duplicate ability id");
    }

    @Test
    void rejectsBadEntitiesAndBossesWithoutBossSection() {
        ContentIssues issues = new ContentIssues();
        mob("t:\n  name: 시험\n  entity: ender_dragon\n  level: 10\n", issues);
        mob("t:\n  name: 시험\n  entity: armor_stand\n  level: 10\n", issues);
        mob("t:\n  name: 시험\n  entity: zombie\n  rank: boss\n  level: 10\n", issues);
        assertEquals(3, issues.errorCount(), () -> issues.all().toString());
    }

    // ------------------------------------------------------------------ affixes

    private static List<MobAffixDef> affixes() {
        List<MobAffixDef> out = new ArrayList<>();
        ContentIssues issues = new ContentIssues();
        ContentContext ctx = new ContentContext(issues);
        YamlConfiguration y = new YamlConfiguration();
        try {
            y.loadFromString("""
                    a: {name: 광폭한, mechanic: berserk, weight: 10}
                    b: {name: 흡혈하는, mechanic: vampiric, weight: 10, excludes: [c]}
                    c: {name: 보호막, mechanic: shielding, weight: 10}
                    d: {name: 강철 피부, mechanic: iron_skin, weight: 10, ranks: [champion]}
                    e: {name: 또 광폭한, mechanic: berserk, weight: 10}
                    """);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
        for (String k : y.getKeys(false)) out.add(new MobAffixParser().parse(k, y.getConfigurationSection(k), ctx));
        assertTrue(issues.all().isEmpty(), () -> issues.all().toString());
        return out;
    }

    @Test
    void affixRollRespectsRanksExclusionsAndMechanics() {
        List<MobAffixDef> pool = affixes();
        SplittableRandom rng = new SplittableRandom(42);
        Map<String, Integer> seen = new HashMap<>();
        for (int i = 0; i < 4000; i++) {
            List<MobAffixDef> rolled = AffixRoller.roll(pool, MobRank.ELITE, 3, rng);
            var ids = rolled.stream().map(MobAffixDef::id).collect(Collectors.toSet());
            assertFalse(ids.contains("d"), "champion-only affix on an elite");
            assertFalse(ids.contains("b") && ids.contains("c"), "excluded pair");
            assertEquals(rolled.size(), new HashSet<>(rolled.stream().map(MobAffixDef::mechanic).toList()).size(),
                    "same mechanic twice");
            for (String id : ids) seen.merge(id, 1, Integer::sum);
        }
        assertTrue(seen.keySet().containsAll(List.of("a", "b", "c", "e")), seen.toString());
        assertTrue(AffixRoller.roll(pool, MobRank.CHAMPION, 4, rng).size() <= 4);
        assertTrue(AffixRoller.roll(pool, MobRank.ELITE, 0, rng).isEmpty());
        assertEquals(0, AffixRoller.defaultCount(MobRank.NORMAL, rng));
        assertEquals(3, AffixRoller.defaultCount(MobRank.CHAMPION, rng));
        int c = AffixRoller.defaultCount(MobRank.ELITE, rng);
        assertTrue(c == 1 || c == 2);
    }

    @Test
    void affixParamsAreValidated() {
        ContentIssues issues = new ContentIssues();
        ContentContext ctx = new ContentContext(issues);
        YamlConfiguration y = new YamlConfiguration();
        try {
            y.loadFromString("""
                    a: {name: x, mechanic: vampiric, params: {leech: 3}}
                    b: {name: y, mechanic: reflect, params: {bogus: 1}}
                    c: {name: z, mechanic: berserk, ranks: [normal]}
                    """);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
        for (String k : y.getKeys(false)) new MobAffixParser().parse(k, y.getConfigurationSection(k), ctx);
        assertEquals(3, issues.errorCount(), () -> issues.all().toString());
    }

    // ------------------------------------------------------------------ boss shapes (ring, spokes, multi-zone, share)

    @Test
    void ringPulseSparesTheInside() {
        assertTrue(AbilityShapes.inRing(0, 0, 5), "no inner ring: the centre is hit");
        assertFalse(AbilityShapes.inRing(4 * 4, 5, 12), "inside the safe ring");
        assertTrue(AbilityShapes.inRing(6 * 6, 5, 12), "on the ring");
        assertFalse(AbilityShapes.inRing(13 * 13, 5, 12), "outside the radius");
    }

    @Test
    void beamSpokesAreEvenAndStartAtTheAim() {
        List<double[]> four = AbilityShapes.spokes(3, 0, 4);
        assertEquals(4, four.size());
        assertEquals(1, four.get(0)[0], 1e-9);
        assertEquals(0, four.get(0)[1], 1e-9);
        assertEquals(0, four.get(1)[0], 1e-9);
        assertEquals(1, four.get(1)[1], 1e-9);
        assertEquals(-1, four.get(2)[0], 1e-9);
        List<double[]> fallback = AbilityShapes.spokes(0, 0, 1);
        assertEquals(1, fallback.get(0)[1], 1e-9, "zero aim falls back to +z");
        assertEquals(1.5, AbilityShapes.sweepPerTick(30), 1e-9);
    }

    @Test
    void zoneTargetsPutThePrimaryFirstAndCap() {
        assertEquals(List.of(2, 0, 1), AbilityShapes.zoneTargets(4, 2, 3));
        assertEquals(List.of(0, 1), AbilityShapes.zoneTargets(2, -1, 6));
        assertEquals(List.of(0), AbilityShapes.zoneTargets(5, 0, 1));
        assertEquals(List.of(), AbilityShapes.zoneTargets(0, -1, 3));
    }

    @Test
    void sharedHitsSplitEvenly() {
        assertEquals(1.0, AbilityShapes.shareFactor(0), 1e-9);
        assertEquals(1.0, AbilityShapes.shareFactor(1), 1e-9);
        assertEquals(0.25, AbilityShapes.shareFactor(4), 1e-9);
    }

    @Test
    void bossShapeKeysParseAndAreChecked() {
        AbilityDef ring = ability("{type: aoe_pulse, radius: 12, inner: 5}");
        assertEquals(5, ring.inner());
        AbilityDef spokes = ability("{type: beam, count: 4, sweep: 30, duration: 4}");
        assertEquals(4, spokes.beams());
        assertTrue(spokes.radialBeam());
        assertEquals(30, spokes.sweep());
        assertFalse(ability("{type: beam}").radialBeam());
        assertEquals(3, ability("{type: ground_zone, count: 3}").zoneTargets());
        assertTrue(ability("{type: leap_slam, share: true}").share());
        String[] bad = {"{type: charge, inner: 2}", "{type: aoe_pulse, radius: 5, inner: 4.5}", "{type: beam, sweep: 20}",
                "{type: aoe_pulse, sweep: 20}", "{type: beam, share: true}", "{type: aoe_pulse, radius: 8, inner: 3, share: true}",
                "{type: beam, count: 13}"};
        for (String b : bad) {
            ContentIssues issues = new ContentIssues();
            mob("t:\n  name: 시험\n  entity: zombie\n  level: 10\n  abilities:\n    - " + b + "\n", issues);
            assertTrue(issues.errorCount() >= 1, b);
        }
    }
}
