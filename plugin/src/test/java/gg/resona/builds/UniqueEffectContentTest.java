package gg.resona.builds;

import gg.resona.builds.content.UniqueEffectParser;
import gg.resona.builds.content.UniqueEffectValidator;
import gg.resona.builds.model.UniqueEffectDef;
import gg.resona.clazz.content.BundledClassContent;
import gg.resona.core.content.ContentContext;
import gg.resona.core.content.ContentIssues;
import gg.resona.core.content.ContentManager;
import gg.resona.core.content.ContentParser;
import gg.resona.item.content.ItemSetParser;
import gg.resona.item.model.ItemDef;
import gg.resona.item.model.ItemSetDef;
import gg.resona.item.model.Rarity;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Bundled unique effects parse, validate and cover the gear and synergy axes (docs/modules/diversity_builds.md §3–4). */
class UniqueEffectContentTest {

    static final Path ROOT = Path.of("src/main/resources/content");

    static <T> Map<String, T> load(String dir, ContentParser<T> parser, ContentIssues issues) throws Exception {
        ContentContext ctx = new ContentContext(issues);
        Map<String, T> out = new LinkedHashMap<>();
        List<Path> files;
        try (Stream<Path> s = Files.walk(ROOT.resolve(dir))) {
            files = s.filter(p -> p.toString().endsWith(".yml")).sorted().toList();
        }
        for (Path f : files) {
            ctx.setFile(dir + "/" + f.getFileName());
            YamlConfiguration y = new YamlConfiguration();
            y.loadFromString(Files.readString(f, StandardCharsets.UTF_8));
            for (String id : y.getKeys(false)) {
                if (!ContentManager.ID_PATTERN.matcher(id).matches()) issues.error(dir + ":" + id, "invalid id");
                if (out.containsKey(id)) issues.error(dir + ":" + id, "duplicate id");
                ConfigurationSection sec = y.getConfigurationSection(id);
                if (sec != null) out.put(id, parser.parse(id, sec, ctx));
            }
        }
        return out;
    }

    static Map<String, UniqueEffectDef> effects(ContentIssues issues) throws Exception {
        return load("unique_effects", new UniqueEffectParser(), issues);
    }

    static Set<String> hiddenEngravings() throws Exception {
        Set<String> out = new HashSet<>();
        YamlConfiguration y = new YamlConfiguration();
        y.loadFromString(Files.readString(ROOT.resolve("engravings/mythic.yml"), StandardCharsets.UTF_8));
        for (String id : y.getKeys(false)) if (y.getBoolean(id + ".hidden")) out.add(id);
        return out;
    }

    @Test
    void bundledUniqueEffectsAreValid() throws Exception {
        BundledClassContent c = BundledClassContent.get();
        ContentIssues issues = new ContentIssues();
        Map<String, UniqueEffectDef> all = effects(issues);
        Map<String, ItemSetDef> sets = load("item_sets", new ItemSetParser(), new ContentIssues());
        Set<String> hidden = hiddenEngravings();
        UniqueEffectValidator.validate(all, c.items::containsKey, id -> sets.containsKey(id) ? sets.get(id).pieces().size() : null,
                c.effects::containsKey, hidden::contains, issues);
        assertEquals(List.of(), issues.all().stream().map(Object::toString).toList(), "unique effect issues");
    }

    @Test
    void everyLegendaryAndMythicItemChangesHowItPlays() throws Exception {
        BundledClassContent c = BundledClassContent.get();
        Map<String, UniqueEffectDef> all = effects(new ContentIssues());
        Set<String> covered = new HashSet<>();
        for (UniqueEffectDef d : all.values()) covered.addAll(d.items());
        List<String> missing = new ArrayList<>();
        for (ItemDef d : c.items.values()) {
            boolean named = d.tags().contains("named");
            boolean fixedTop = d.rarity() == Rarity.LEGENDARY || d.rarity() == Rarity.MYTHIC;
            if (named && fixedTop && d.setId() == null && !covered.contains(d.id())) missing.add(d.id());
        }
        assertEquals(List.of(), missing, "named legendary/mythic items without a unique effect");
        for (UniqueEffectDef d : all.values()) {
            assertTrue(!d.procs().isEmpty() || d.isMythic(), d.id() + " is a stat line only");
        }
    }

    @Test
    void everySetHasAFourPieceMechanic() throws Exception {
        Map<String, UniqueEffectDef> all = effects(new ContentIssues());
        Map<String, ItemSetDef> sets = load("item_sets", new ItemSetParser(), new ContentIssues());
        Set<String> withMechanic = new HashSet<>();
        for (UniqueEffectDef d : all.values()) if (d.isSet() && d.setPieces() == 4 && !d.procs().isEmpty()) withMechanic.add(d.setId());
        assertEquals(sets.keySet(), withMechanic);
    }

    @Test
    void mythicsCoverEveryClassTwice() throws Exception {
        BundledClassContent c = BundledClassContent.get();
        Map<String, UniqueEffectDef> all = effects(new ContentIssues());
        Map<String, Integer> perClass = new LinkedHashMap<>();
        for (UniqueEffectDef d : all.values()) {
            if (!d.isMythic()) continue;
            for (String item : d.items()) for (String cls : c.items.get(item).classes()) perClass.merge(cls, 1, Integer::sum);
        }
        Map<String, Integer> expected = new LinkedHashMap<>();
        // one from level 70 (builds_mythic), one deep relic from level 90 (builds_mythic_deep)
        for (String cls : BundledClassContent.ADVANCED_CLASSES) expected.put(cls, 2);
        assertEquals(new java.util.TreeMap<>(expected), new java.util.TreeMap<>(perClass));
    }

    /** No single best build: every synergy axis is served by several sources, none by most of them. */
    @Test
    void synergyAxesAreSpreadOut() throws Exception {
        Map<String, UniqueEffectDef> all = effects(new ContentIssues());
        Map<UniqueEffectDef.Axis, Integer> count = new EnumMap<>(UniqueEffectDef.Axis.class);
        for (UniqueEffectDef d : all.values()) for (String a : d.axes()) count.merge(UniqueEffectDef.Axis.valueOf(a.toUpperCase()), 1, Integer::sum);
        for (UniqueEffectDef.Axis a : UniqueEffectDef.Axis.values()) {
            int n = count.getOrDefault(a, 0);
            assertTrue(n >= 4, a + " has only " + n + " sources");
            assertTrue(n <= all.size() / 2, a + " dominates with " + n + " of " + all.size());
        }
    }

    @Test
    void procsHaveSaneInternalCooldowns() throws Exception {
        for (UniqueEffectDef d : effects(new ContentIssues()).values()) {
            for (UniqueEffectDef.Proc p : d.procs()) {
                assertTrue(p.icd() >= 0.5 || p.actions().stream().allMatch(a -> a.type() == UniqueEffectDef.ActType.MANA),
                        d.id() + ": damage/heal procs need at least 0.5 s between activations");
                for (UniqueEffectDef.Act a : p.actions()) {
                    if (a.type() == UniqueEffectDef.ActType.SUMMON) assertTrue(p.icd() >= 1, d.id() + ": summons need icd >= 1 s");
                }
            }
        }
    }
}
