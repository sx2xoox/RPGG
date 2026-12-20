package gg.resona.progression;

import gg.resona.core.content.ContentIssues;
import gg.resona.progression.season.SeasonClock;
import gg.resona.progression.season.SeasonDef;
import gg.resona.progression.season.SeasonParser;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The season calendar after the ending (docs/modules/progression.md §3.6): seasons follow each other with no gap for
 * more than a year, and each one has its own weekly mix, titles, cosmetics and seasonal accessory.
 */
class SeasonScheduleTest {

    static final ZoneId ZONE = ZoneId.of("Asia/Seoul");
    static final Path ROOT = Path.of("src/main/resources/content");

    static List<SeasonDef> seasons() throws Exception {
        ContentIssues issues = new ContentIssues();
        Map<String, SeasonDef> all = ReputationSeasonUniquePathTest.load("seasons",
                new SeasonParser(() -> new SeasonParser.Clock(ZONE, 6)), issues);
        assertEquals(0, issues.errorCount(), () -> "season errors: " + issues.all());
        assertEquals(List.of(), issues.all().stream().map(Object::toString).toList(), "season warnings");
        List<SeasonDef> out = new ArrayList<>(all.values());
        out.sort(Comparator.comparingLong(SeasonDef::start));
        return out;
    }

    /** Raw item YAML: id → tags. */
    static Map<String, List<String>> itemTags() throws Exception {
        Map<String, List<String>> out = new HashMap<>();
        try (Stream<Path> s = Files.walk(ROOT.resolve("items"))) {
            for (Path f : s.filter(p -> p.toString().endsWith(".yml")).toList()) {
                YamlConfiguration y = new YamlConfiguration();
                y.loadFromString(Files.readString(f, StandardCharsets.UTF_8));
                for (String id : y.getKeys(false)) {
                    ConfigurationSection sec = y.getConfigurationSection(id);
                    if (sec != null) out.put(id, sec.getStringList("tags"));
                }
            }
        }
        return out;
    }

    static Set<String> titles() throws Exception {
        Set<String> out = new HashSet<>();
        try (Stream<Path> s = Files.walk(ROOT.resolve("titles"))) {
            for (Path f : s.filter(p -> p.toString().endsWith(".yml")).toList()) {
                YamlConfiguration y = new YamlConfiguration();
                y.loadFromString(Files.readString(f, StandardCharsets.UTF_8));
                out.addAll(y.getKeys(false));
            }
        }
        return out;
    }

    @Test
    void seasonsRunBackToBackForMoreThanAYear() throws Exception {
        List<SeasonDef> list = seasons();
        assertTrue(list.size() >= 5, "only " + list.size() + " seasons");
        for (int i = 1; i < list.size(); i++) {
            assertEquals(list.get(i - 1).end(), list.get(i).start(), list.get(i - 1).id() + " -> " + list.get(i).id() + " leaves a gap or overlaps");
        }
        long firstEnd = list.getFirst().end();
        long lastEnd = list.getLast().end();
        assertTrue(lastEnd - firstEnd >= 365L * 24 * 3600 * 1000, "less than a year scheduled after the first season");
        // pre-scheduled at least a year past the ending's launch window
        assertTrue(lastEnd >= SeasonClock.instant(LocalDate.of(2027, 12, 31), ZONE, 6), "calendar ends too early");
        for (SeasonDef s : list) {
            long weeks = (s.end() - s.start()) / SeasonClock.WEEK_MILLIS;
            assertTrue(weeks >= 10 && weeks <= 16, s.id() + " lasts " + weeks + " weeks");
        }
    }

    @Test
    void eachSeasonHasItsOwnMixTitlesAndCosmetics() throws Exception {
        Map<String, List<String>> tags = itemTags();
        Set<String> titles = titles();
        Set<Set<String>> weeklyMixes = new HashSet<>();
        Set<String> cosmeticsSeen = new HashSet<>();
        Set<String> titlesSeen = new HashSet<>();
        for (SeasonDef s : seasons()) {
            Set<String> weekly = new HashSet<>();
            for (SeasonDef.Objective o : s.weekly()) weekly.add(o.id() + ":" + o.text());
            assertTrue(weeklyMixes.add(weekly), s.id() + " copies another season's weekly mix");
            assertTrue(s.weekly().size() >= 12, s.id() + " weekly pool too small to rotate");

            int seasonTitles = 0;
            int cosmetics = 0;
            for (SeasonDef.Reward r : s.rewards()) {
                switch (r.kind()) {
                    case TITLE -> {
                        assertTrue(titles.contains(r.id()), s.id() + " unknown title " + r.id());
                        assertTrue(titlesSeen.add(r.id()), r.id() + " given by two seasons");
                        seasonTitles++;
                    }
                    case ITEM -> {
                        List<String> t = tags.get(r.id());
                        assertNotNull(t, s.id() + " unknown item " + r.id());
                        if (t.contains("cosmetic")) {
                            cosmetics++;
                            if (!r.id().equals("pet_harbor_cat")) assertTrue(cosmeticsSeen.add(r.id()), r.id() + " given by two seasons");
                        }
                    }
                    default -> { }
                }
            }
            assertNotNull(s.finishTitle(), s.id() + " finish title");
            assertTrue(titles.contains(s.finishTitle()), s.id() + " unknown finish title");
            assertTrue(titlesSeen.add(s.finishTitle()), s.finishTitle() + " reused");
            assertTrue(seasonTitles >= 1, s.id() + " has no tier title");
            assertTrue(cosmetics >= 1, s.id() + " has no cosmetic reward");
        }
    }
}
