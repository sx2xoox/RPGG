package gg.resona.adventure;

import gg.resona.adventure.content.AdventureValidator;
import gg.resona.adventure.logic.BeamGrid;
import gg.resona.adventure.model.EventParams;
import gg.resona.adventure.model.EventType;
import gg.resona.adventure.model.PuzzleDef;
import gg.resona.adventure.model.PuzzleType;
import gg.resona.adventure.model.TreasureMapDef;
import gg.resona.adventure.model.VariantDef;
import gg.resona.adventure.model.WorldEventDef;
import gg.resona.adventure.puzzle.PuzzleService;
import gg.resona.core.content.ContentIssues;
import gg.resona.mob.model.MobDef;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The bundled world events, treasure maps, puzzles and variants parse, validate and fit the design (§2–§6). */
class AdventureContentTest {

    private static final List<String> ZONES = List.of("whispering_fields", "rustwood", "glass_dunes", "hushed_tundra",
            "ashen_mire", "hollow_deep", "fallen_belfry");

    private final BundledAdventureContent c = BundledAdventureContent.get();

    @Test
    void parsesAndValidatesWithoutIssues() {
        List<String> problems = new ArrayList<>();
        for (ContentIssues.Issue i : c.issues.all()) problems.add(i.toString());
        assertEquals(List.of(), problems);
    }

    @Test
    void hasEnoughOfEverything() {
        assertTrue(c.events.size() >= 30, "events " + c.events.size());
        assertEquals(7, c.maps.size());
        assertEquals(10, c.puzzles.size());
        assertEquals(21, c.variants.size());
        long merchants = c.events.values().stream().filter(e -> e.type() == EventType.WANDERING_MERCHANT).count();
        assertEquals(4, merchants);
        long rares = c.mobs.values().stream().filter(m -> m.tags().contains("rare")).count();
        assertEquals(7, rares);
        assertEquals(14, c.hiddenPois.stream().filter(h -> h.startsWith("hp_")).count());
    }

    @Test
    void everyZoneHasShardFallInvasionAndItsRareMonster() {
        for (String z : ZONES) {
            Set<EventType> kinds = EnumSet.noneOf(EventType.class);
            for (WorldEventDef e : c.events.values()) if (e.zones().contains(z)) kinds.add(e.type());
            assertTrue(kinds.containsAll(List.of(EventType.SHARD_FALL, EventType.DISCORD_INVASION, EventType.RARE_MONSTER)),
                    z + " has " + kinds);
            assertTrue(kinds.contains(EventType.WANDERING_MERCHANT), z + " never sees a merchant");
        }
    }

    @Test
    void rareMonstersOnlyComeFromEventsAndEachHasOne() {
        Map<String, Integer> used = new HashMap<>();
        for (WorldEventDef e : c.events.values()) {
            if (e.type() != EventType.RARE_MONSTER) continue;
            String mob = e.params(EventParams.RareMonster.class).mob();
            MobDef d = c.mobs.get(mob);
            assertNotNull(d, e.id());
            assertTrue(d.tags().contains("rare"), mob + " is not tagged rare");
            used.merge(mob, 1, Integer::sum);
        }
        for (MobDef m : c.mobs.values()) {
            if (m.tags().contains("rare")) assertEquals(1, used.getOrDefault(m.id(), 0), m.id() + " event count");
        }
    }

    @Test
    void merchantsSellFromTheirOwnShopsAndNoStatGear() {
        YamlConfiguration shops = c.yaml("shops/wandering_merchants.yml");
        Set<String> merchantShops = new HashSet<>();
        for (WorldEventDef e : c.events.values()) {
            if (e.type() != EventType.WANDERING_MERCHANT) continue;
            EventParams.Merchant m = e.params(EventParams.Merchant.class);
            assertTrue(shops.isConfigurationSection(m.shop()), e.id() + " shop " + m.shop());
            merchantShops.add(m.shop());
        }
        assertEquals(4, merchantShops.size(), "each merchant has its own stall");
        for (String shop : merchantShops) {
            ConfigurationSection cats = shops.getConfigurationSection(shop + ".categories");
            assertFalse(shops.getBoolean(shop + ".buys", true), shop + " must not buy");
            for (String cat : cats.getKeys(false)) {
                ConfigurationSection entries = cats.getConfigurationSection(cat + ".entries");
                for (String id : entries.getKeys(false)) {
                    assertFalse(entries.isConfigurationSection(id + ".gear"), shop + "." + id + " sells stat gear");
                }
            }
        }
    }

    @Test
    void variantsHaveTheirOwnBodyDropsAndCodexEntry() {
        for (VariantDef v : c.variants.values()) {
            MobDef d = c.mobs.get(v.id()), base = c.mobs.get(v.base());
            assertNotNull(d, v.id());
            assertNotNull(base, v.base());
            assertTrue(d.tags().contains("variant"), v.id() + " tag");
            assertTrue(d.tags().contains(v.kind() == VariantDef.Kind.COLOUR ? "colour" : "empowered"), v.id() + " kind tag");
            assertNotNull(d.codex(), v.id() + " codex category");
            assertFalse(d.name().equals(base.name()), v.id() + " needs its own name");
            assertFalse(String.valueOf(d.loot()).equals(String.valueOf(base.loot())), v.id() + " needs its own drops");
            assertTrue(v.chance() > 0 && v.chance() <= 0.02, v.id() + " chance " + v.chance());
        }
    }

    @Test
    void everyHiddenPlaceHasLoreAndSomethingPointsToIt() {
        Set<String> targeted = new HashSet<>();
        for (TreasureMapDef m : c.maps.values()) targeted.addAll(m.chain().hidden());
        for (PuzzleDef p : c.puzzles.values()) if (p.hidden() != null) targeted.add(p.hidden());
        for (String hp : c.hiddenPois) {
            if (!hp.startsWith("hp_")) continue; // older hidden landmarks belong to the zone module
            String lore = c.poiCodex.get(hp);
            assertNotNull(lore, hp + " names no lore");
            assertTrue(c.lore.containsKey(lore), hp + " lore " + lore + " missing");
            assertTrue(targeted.contains(hp), "no treasure chain or puzzle points to " + hp);
        }
    }

    @Test
    void puzzleLoreUnlocksOnTheFlagThePuzzleSets() {
        for (PuzzleDef p : c.puzzles.values()) {
            assertNotNull(p.lore(), p.id());
            ConfigurationSection l = c.lore.get(p.lore());
            assertNotNull(l, p.lore());
            boolean found = false;
            for (Map<?, ?> u : l.getMapList("unlocks")) {
                if (PuzzleService.flag(p.id()).equals(u.get("flag"))) found = true;
            }
            assertTrue(found, p.lore() + " must unlock on flag " + PuzzleService.flag(p.id()));
        }
    }

    @Test
    void puzzlesCoverAllKindsAndZones() {
        Set<PuzzleType> kinds = EnumSet.noneOf(PuzzleType.class);
        Set<String> zones = new HashSet<>();
        for (PuzzleDef p : c.puzzles.values()) {
            kinds.add(p.type());
            zones.add(p.zone());
            assertTrue(p.hint().size() >= 2, p.id() + " needs a hint");
            assertEquals(List.of(), AdventureValidator.rules(p), p.id());
        }
        assertEquals(EnumSet.allOf(PuzzleType.class), kinds);
        assertEquals(new HashSet<>(ZONES), zones);
    }

    @Test
    void beamPuzzlesNeedSeveralFlips() {
        for (PuzzleDef p : c.puzzles.values()) {
            if (p.type() != PuzzleType.LIGHT_BEAM) continue;
            PuzzleDef.Element em = p.elements("emitter").getFirst();
            List<PuzzleDef.Element> mirrors = p.elements("mirror");
            Set<BeamGrid.Cell> blockers = new HashSet<>();
            for (PuzzleDef.Element b : p.elements("blocker")) blockers.add(AdventureValidator.cell(b));
            int best = Integer.MAX_VALUE;
            for (int mask = 0; mask < (1 << mirrors.size()); mask++) {
                Map<BeamGrid.Cell, Integer> m = new HashMap<>();
                int flips = 0;
                for (int i = 0; i < mirrors.size(); i++) {
                    int st = (mask >> i) & 1;
                    m.put(AdventureValidator.cell(mirrors.get(i)), st);
                    if (st != (mirrors.get(i).value() & 1)) flips++;
                }
                if (BeamGrid.trace(AdventureValidator.cell(em), em.value() & 3, m,
                        AdventureValidator.cell(p.elements("target").getFirst()), blockers, 64).hit()) best = Math.min(best, flips);
            }
            assertTrue(best >= 3 && best < Integer.MAX_VALUE, p.id() + " min flips " + best);
        }
    }

    @Test
    void zonesPlayDifferentlyThroughTwists() {
        Set<String> kinds = new HashSet<>();
        Map<String, Set<String>> byZone = new HashMap<>();
        for (WorldEventDef e : c.events.values()) {
            if (e.type() == EventType.WANDERING_MERCHANT) {
                assertEquals(null, e.twist(), e.id() + ": merchants carry no twist");
                continue;
            }
            if (e.twist() == null) continue;
            kinds.add(e.twist().type().id() + "." + e.twist().kind());
            for (String z : e.zones()) byZone.computeIfAbsent(z, k -> new HashSet<>()).add(e.twist().type().id() + "." + e.twist().kind());
        }
        assertTrue(kinds.size() >= 8, "twist kinds " + kinds);
        for (String z : ZONES) assertTrue(byZone.containsKey(z), z + " has no twist");
        assertTrue(!byZone.get("glass_dunes").equals(byZone.get("hushed_tundra")));
    }

    @Test
    void dailyPuzzleVariantsStaySolvable() {
        for (PuzzleDef p : c.puzzles.values()) {
            for (long day = 20_000; day < 20_060; day++) {
                long seed = gg.resona.adventure.logic.PuzzleDaily.seed(p.id(), day);
                switch (p.type()) {
                    case BELL_SEQUENCE -> {
                        List<Integer> m = gg.resona.adventure.logic.PuzzleDaily.melody(p.solution(), seed);
                        assertEquals(p.solution().getFirst(), m.getFirst());
                        assertEquals(p.solution().getLast(), m.getLast());
                    }
                    case PRESSURE_PLATES -> {
                        int[] perm = gg.resona.adventure.logic.PuzzleDaily.plateRunes(p.elements("plate").size(), seed);
                        List<Integer> walk = gg.resona.adventure.logic.PuzzleDaily.plateSolution(p.solution(), perm);
                        for (int i = 0; i < walk.size(); i++) {
                            assertEquals(p.elements("plate").get(p.solution().get(i)).value(),
                                    p.elements("plate").get(perm[walk.get(i)]).value(), p.id() + " day " + day);
                        }
                        assertTrue(p.clue(gg.resona.adventure.logic.PuzzleDaily.riddle(p.riddles().size(), seed)).size() >= 1);
                    }
                    case LIGHT_BEAM -> {
                        PuzzleDef.Element em = p.elements("emitter").getFirst();
                        BeamGrid.Cell e = AdventureValidator.cell(em), t = AdventureValidator.cell(p.elements("target").getFirst());
                        List<BeamGrid.Cell> cells = new ArrayList<>();
                        Map<BeamGrid.Cell, Integer> authored = new HashMap<>();
                        for (PuzzleDef.Element m : p.elements("mirror")) {
                            cells.add(AdventureValidator.cell(m));
                            authored.put(AdventureValidator.cell(m), m.value() & 1);
                        }
                        Set<BeamGrid.Cell> blockers = new HashSet<>();
                        for (PuzzleDef.Element b : p.elements("blocker")) blockers.add(AdventureValidator.cell(b));
                        BeamGrid.Cell extra = gg.resona.adventure.logic.PuzzleDaily.beamBlocker(e, em.value() & 3, cells, t, blockers, seed);
                        if (extra != null) blockers.add(extra);
                        assertTrue(BeamGrid.solvable(e, em.value() & 3, cells, t, blockers, 64), p.id() + " day " + day);
                        Map<BeamGrid.Cell, Integer> start = gg.resona.adventure.logic.PuzzleDaily.beamStart(e, em.value() & 3, cells, authored, t, blockers, seed);
                        assertFalse(BeamGrid.trace(e, em.value() & 3, start, t, blockers, 64).hit(), p.id() + " starts solved on day " + day);
                    }
                }
            }
        }
        assertTrue(c.puzzles.values().stream().filter(p -> p.type() == PuzzleType.PRESSURE_PLATES).allMatch(p -> !p.riddles().isEmpty()),
                "every plate puzzle has an alternative riddle");
    }

    @Test
    void treasureMapsHaveEnoughSitesAndSaneLevels() {
        for (TreasureMapDef m : c.maps.values()) {
            assertTrue(m.sites().size() + m.randomSites() >= 3, m.id());
            assertTrue(m.levelMin() >= 1 && m.levelMax() >= m.levelMin(), m.id());
            assertTrue(ZONES.contains(m.zone()), m.id());
        }
    }

    @Test
    void eventRewardsStayWithinTheBalanceBand() {
        for (WorldEventDef e : c.events.values()) {
            if (!e.type().rewarded()) continue;
            double xp = e.rewards().xp();
            assertTrue(xp >= 10 && xp <= 60, e.id() + " xp " + xp);
            assertTrue(e.duration() >= 120 && e.duration() <= 900, e.id() + " duration " + e.duration());
            assertTrue(e.cooldown() >= e.duration(), e.id() + " cooldown shorter than the event");
        }
    }
}
