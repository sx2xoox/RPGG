package gg.resona.tutorial;

import gg.resona.core.content.ContentContext;
import gg.resona.core.content.ContentIssues;
import gg.resona.core.content.ContentParser;
import gg.resona.tutorial.content.StopParser;
import gg.resona.tutorial.content.TipParser;
import gg.resona.tutorial.model.ObjectiveKind;
import gg.resona.tutorial.model.RewardKey;
import gg.resona.tutorial.model.StepId;
import gg.resona.tutorial.model.TipDef;
import gg.resona.tutorial.model.TipTrigger;
import gg.resona.tutorial.model.TourStop;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.logging.Logger;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Bundled tutorial content and config parse cleanly and point at content that exists. */
class BundledContentTest {

    private static final Path CONTENT = Path.of("src/main/resources/content");
    private static final Path CONFIG = Path.of("src/main/resources/modules/tutorial.yml");

    private static YamlConfiguration yaml(Path f) throws Exception {
        YamlConfiguration y = new YamlConfiguration();
        y.loadFromString(Files.readString(f, StandardCharsets.UTF_8));
        return y;
    }

    /** Top-level sections of every file in a content directory. */
    private static Map<String, ConfigurationSection> sections(String dir) throws Exception {
        Map<String, ConfigurationSection> out = new LinkedHashMap<>();
        try (Stream<Path> s = Files.walk(CONTENT.resolve(dir))) {
            for (Path f : s.filter(p -> p.toString().endsWith(".yml")).sorted().toList()) {
                YamlConfiguration y = yaml(f);
                for (String k : y.getKeys(false)) if (y.isConfigurationSection(k)) out.put(k, y.getConfigurationSection(k));
            }
        }
        return out;
    }

    private static <T> Map<String, T> parse(String dir, ContentParser<T> parser, ContentIssues issues) throws Exception {
        ContentContext ctx = new ContentContext(issues);
        Map<String, T> out = new LinkedHashMap<>();
        for (Map.Entry<String, ConfigurationSection> e : sections(dir).entrySet()) {
            ctx.setFile(dir);
            T v = parser.parse(e.getKey(), e.getValue(), ctx);
            if (v != null) out.put(e.getKey(), v);
        }
        return out;
    }

    private static List<String> problems(ContentIssues issues) {
        List<String> out = new ArrayList<>();
        for (ContentIssues.Issue i : issues.all()) out.add(i.toString());
        return out;
    }

    @Test
    void stopsParseAndReferToExistingNpcsAndWaystones() throws Exception {
        ContentIssues issues = new ContentIssues();
        Map<String, TourStop> stops = parse("tutorial_stops", new StopParser(), issues);
        assertEquals(List.of(), problems(issues));
        assertEquals(6, stops.size());
        Set<String> npcs = sections("npcs").keySet();
        Set<String> waystones = sections("waystones").keySet();
        for (TourStop s : stops.values()) {
            if (s.kind() == ObjectiveKind.TALK) assertTrue(npcs.contains(s.target()), s.id() + " npc " + s.target());
            else assertTrue(waystones.contains(s.target()), s.id() + " waystone " + s.target());
            assertFalse(s.description().isEmpty(), s.id() + " description");
        }
        assertEquals(1, stops.get("mira").order(), "the guide comes first");
    }

    @Test
    void everyTipTriggerHasATip() throws Exception {
        ContentIssues issues = new ContentIssues();
        Map<String, TipDef> tips = parse("tutorial_tips", new TipParser(), issues);
        assertEquals(List.of(), problems(issues));
        Set<TipTrigger> covered = EnumSet.noneOf(TipTrigger.class);
        for (TipDef t : tips.values()) covered.add(t.trigger());
        assertEquals(EnumSet.allOf(TipTrigger.class), covered);
        assertTrue(tips.get("waystone").suppressDuring().contains(StepId.GUIDE));
    }

    @Test
    void configLoadsAndPointsAtExistingContent() throws Exception {
        TutorialConfig cfg = TutorialConfig.load(yaml(CONFIG), Logger.getLogger("test"));
        assertTrue(cfg.autoOffer());
        assertEquals("mira", cfg.guideNpc());
        assertEquals(3, cfg.intro().scenes().size());
        assertEquals(List.of(1, 2), cfg.training().skillSlots());
        assertEquals(5, cfg.training().dummyHits());
        assertEquals(Set.of("field"), cfg.quest().departTypes());
        assertEquals(EnumSet.of(RewardKey.STARTER, RewardKey.TRAINING, RewardKey.EQUIP), cfg.rewards().onSkip());

        assertTrue(sections("npcs").containsKey(cfg.guideNpc()));
        ConfigurationSection quest = sections("quests").get(cfg.quest().main());
        assertNotNull(quest, "quest.main");
        assertEquals("main", quest.getString("type"));
        ConfigurationSection mob = sections("mobs").get(cfg.training().dodge().mob());
        assertNotNull(mob, "training.dodge.mob");
        boolean ability = false;
        for (Map<?, ?> a : mob.getMapList("abilities")) ability |= cfg.training().dodge().ability().equals(a.get("id"));
        if (!ability && mob.isConfigurationSection("abilities")) ability = mob.getConfigurationSection("abilities").contains(cfg.training().dodge().ability());
        assertTrue(ability, "training.dodge.ability");
        Set<String> items = sections("items").keySet();
        assertTrue(items.contains(cfg.rewards().equipItem()));
        for (TutorialConfig.ItemGrant g : cfg.rewards().completeItems()) assertTrue(items.contains(g.item()), g.item());
        Set<String> zoneTypes = new java.util.HashSet<>();
        for (ConfigurationSection z : sections("zones").values()) zoneTypes.add(z.getString("type", "").toLowerCase(Locale.ROOT));
        assertTrue(zoneTypes.containsAll(cfg.quest().departTypes()));
        assertTrue(sections("zones").containsKey(cfg.training().zone()));
    }

    @Test
    void missingConfigFallsBackToDefaults() {
        TutorialConfig cfg = TutorialConfig.load(new YamlConfiguration(), Logger.getLogger("test"));
        assertEquals("mira", cfg.guideNpc());
        assertTrue(cfg.intro().scenes().isEmpty());
        assertFalse(cfg.planSpec().intro());
        assertEquals(null, cfg.quest().main());
        assertFalse(cfg.rewards().onSkip().contains(RewardKey.COMPLETE));
    }
}
