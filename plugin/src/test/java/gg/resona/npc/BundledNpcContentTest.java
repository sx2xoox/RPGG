package gg.resona.npc;

import gg.resona.core.action.ActionRegistry;
import gg.resona.core.content.ContentContext;
import gg.resona.core.content.ContentIssues;
import gg.resona.core.content.ContentParser;
import gg.resona.core.text.Glyphs;
import gg.resona.npc.content.DialogueParser;
import gg.resona.npc.content.NpcParser;
import gg.resona.npc.content.NpcValidator;
import gg.resona.npc.logic.CommandWhitelist;
import gg.resona.npc.logic.DialogueGraph;
import gg.resona.npc.model.DialogueDef;
import gg.resona.npc.model.NpcDef;
import gg.resona.npc.model.Placement;
import gg.resona.npc.runtime.Hooks;
import gg.resona.npc.runtime.RegistryAction;
import gg.resona.core.service.Services;
import gg.resona.ui.screen.text.FontMetrics;
import net.kyori.adventure.key.Key;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.logging.Logger;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The bundled NPCs and dialogues parse and validate with zero errors and zero warnings against the bundled zones,
 * items, classes, glyphs and screen fonts (the same checks the server runs at boot, without a server).
 */
class BundledNpcContentTest {

    static final Path ROOT = Path.of("src/main/resources/content");
    /** Hub anchors the zone module publishes (HubPlanner). */
    static final Set<String> ANCHORS = Set.of("spawn", "limbo", "plaza", "tutorial_start", "guide", "harbor", "fishing",
            "lighthouse", "market", "vendor_weapons", "vendor_armor", "vendor_potions", "vendor_general", "vendor_market",
            "vendor_provisions", "bank", "blacksmith", "guild_hall", "guild_hall_door", "quest_board", "trainer",
            "training_dummy_1", "training_dummy_2", "training_dummy_3", "training_dummy_4", "rift_gate", "gate_north",
            "gate_east", "gate_west");
    static final Set<String> FORGE_TABS = Set.of("enhance", "gems", "reforge", "salvage");

    static Map<String, NpcDef> npcs;
    static Map<String, DialogueDef> dialogues;
    static final ContentIssues issues = new ContentIssues();

    @BeforeAll
    static void load() throws Exception {
        try (InputStream in = Files.newInputStream(Path.of("src/main/resources/glyphs.json"))) {
            Glyphs.load(in, Logger.getLogger("test"));
        }
        ContentContext ctx = new ContentContext(issues);
        npcs = load("npcs", new NpcParser(BundledNpcContentTest::isItemMaterial), ctx);
        dialogues = load("dialogues", new DialogueParser(), ctx);
        NpcValidator.validate(npcs, dialogues, lookup(), issues);
    }

    static boolean isItemMaterial(String name) {
        Material m = Material.matchMaterial(name);
        return m != null && !m.isLegacy() && !m.name().endsWith("_SPAWN_EGG") && m != Material.AIR;
    }

    private static List<Path> files(String dir) throws Exception {
        try (Stream<Path> s = Files.walk(ROOT.resolve(dir))) {
            return s.filter(p -> p.toString().endsWith(".yml")).sorted().toList();
        }
    }

    private static <T> Map<String, T> load(String dir, ContentParser<T> parser, ContentContext ctx) throws Exception {
        Map<String, T> out = new LinkedHashMap<>();
        for (Path f : files(dir)) {
            ctx.setFile(dir + "/" + f.getFileName());
            YamlConfiguration y = new YamlConfiguration();
            y.loadFromString(Files.readString(f, StandardCharsets.UTF_8));
            for (String id : y.getKeys(false)) {
                ConfigurationSection sec = y.getConfigurationSection(id);
                if (sec == null) {
                    issues.error(dir + ":" + id, "not a section");
                    continue;
                }
                if (out.containsKey(id)) issues.error(dir + ":" + id, "duplicate id");
                T v = parser.parse(id, sec, ctx);
                if (v != null) out.put(id, v);
            }
        }
        return out;
    }

    private static Set<String> ids(String dir) throws Exception {
        Set<String> out = new HashSet<>();
        for (Path f : files(dir)) {
            YamlConfiguration y = new YamlConfiguration();
            y.loadFromString(Files.readString(f, StandardCharsets.UTF_8));
            out.addAll(y.getKeys(false));
        }
        return out;
    }

    private static NpcValidator.Lookup lookup() throws Exception {
        Set<String> zones = ids("zones");
        Set<String> waystones = ids("waystones");
        Set<String> pois = ids("points_of_interest");
        Set<String> items = ids("items");
        Set<String> classes = new HashSet<>();
        Set<String> specs = new HashSet<>();
        for (Path f : files("classes")) {
            YamlConfiguration y = new YamlConfiguration();
            y.loadFromString(Files.readString(f, StandardCharsets.UTF_8));
            for (String c : y.getKeys(false)) {
                classes.add(c);
                ConfigurationSection s = y.getConfigurationSection(c + ".specs");
                if (s != null) specs.addAll(s.getKeys(false));
            }
        }
        YamlConfiguration cfg = new YamlConfiguration();
        cfg.loadFromString(Files.readString(Path.of("src/main/resources/modules/npc.yml"), StandardCharsets.UTF_8));
        CommandWhitelist commands = NpcConfig.load(cfg).commands();
        Set<String> shops = new HashSet<>();
        try (Stream<Path> files = Files.list(ROOT.resolve("shops"))) {
            for (Path f : files.filter(f -> f.toString().endsWith(".yml")).toList()) {
                YamlConfiguration y = new YamlConfiguration();
                y.loadFromString(Files.readString(f, StandardCharsets.UTF_8));
                shops.addAll(y.getKeys(false));
            }
        }
        // Mirrors the economy module's ActionRegistry handlers (shop:<id>, bank[:shared], market, mail).
        ActionRegistry registry = ActionRegistry.of(new Services());
        registry.register("shop", (p, a) -> true, shops::contains, "shop");
        registry.register("bank", (p, a) -> true, a -> a.isEmpty() || a.equals("shared"), "bank");
        registry.register("market", (p, a) -> true, String::isEmpty, "market");
        registry.register("mail", (p, a) -> true, String::isEmpty, "mail");
        return new NpcValidator.Lookup() {
            public boolean zone(String id) { return zones.contains(id); }
            public boolean waystone(String id) { return waystones.contains(id); }
            public boolean poi(String id) { return pois.contains(id); }
            public Set<String> anchors() { return ANCHORS; }
            public boolean item(String id) { return items.contains(id); }
            public boolean classId(String id) { return classes.contains(id); }
            public boolean spec(String id) { return specs.contains(id); }
            public boolean sound(String key) { return Key.parseable(key); }
            public boolean glyph(String name) { return Glyphs.has(name); }
            public boolean openTarget(String name) { return Hooks.BUILTIN_OPEN.contains(name) || registry.hasPrefix(name); }
            public boolean reservedOpenTarget(String name) { return Hooks.RESERVED_OPEN.contains(name); }
            public String validateOpen(String name, Map<String, String> args) {
                if (name.equals("forge")) return FORGE_TABS.contains(args.getOrDefault("tab", "enhance")) ? null : "bad tab";
                if (registry.hasPrefix(name)) return new RegistryAction(registry, name).validate(args);
                return null;
            }
            public boolean conditionType(String type) { return false; }
            public boolean reservedConditionType(String type) { return Hooks.RESERVED_CONDITIONS.contains(type); }
            public String validateCondition(String type, Map<String, String> args) { return null; }
            public String validateQuest(String id) { return null; }
            public CommandWhitelist commands() { return commands; }
            public FontMetrics fonts() { return FontMetrics.bundled(); }
        };
    }

    @Test
    void contentHasNoErrorsOrWarnings() {
        List<String> all = issues.all().stream().map(Object::toString).toList();
        assertEquals(List.of(), all, String.join("\n", all));
    }

    @Test
    void fontChecksAreLive() {
        FontMetrics f = FontMetrics.bundled();
        assertTrue(f.body().width("가나다라마바사") > 30, "body font measures Hangul");
        assertTrue(f.body().supports('가') && f.body().supports('…'));
        int widest = 0;
        String which = "";
        for (DialogueDef d : dialogues.values()) {
            for (var n : d.nodes().values()) {
                for (var c : n.choices()) {
                    int w = f.body().width(NpcValidator.plainForTest(c.text()));
                    if (w > widest) {
                        widest = w;
                        which = d.id() + "." + n.id();
                    }
                }
            }
        }
        assertTrue(widest > 60 && widest <= NpcValidator.LABEL_WIDTH, "widest label " + widest + " px at " + which);
    }

    @Test
    void contentIsThere() {
        assertTrue(npcs.size() >= 30, "npcs: " + npcs.size());
        assertEquals(npcs.values().stream().filter(n -> n.dialogue() != null).count(), dialogues.size(),
                "one dialogue per talking npc");
    }

    @Test
    void everyHubFunctionHasAnNpc() {
        Set<String> used = new HashSet<>();
        for (NpcDef n : npcs.values()) if (n.placement().kind() == Placement.Kind.ANCHOR) used.add(n.placement().ref());
        for (String a : List.of("vendor_weapons", "vendor_armor", "vendor_potions", "vendor_general", "vendor_market",
                "vendor_provisions", "bank", "blacksmith", "guild_hall", "quest_board", "trainer", "rift_gate", "guide")) {
            assertTrue(used.contains(a), "no npc at hub anchor " + a);
        }
    }

    @Test
    void everyFieldZoneHasLoreNpcs() {
        for (String z : List.of("whispering_fields", "rustwood", "glass_dunes", "hushed_tundra", "ashen_mire", "hollow_deep",
                "fallen_belfry")) {
            long n = npcs.values().stream().filter(d -> z.equals(d.zone()) && d.body() == null).count();   // duelists are extra
            assertTrue(n >= 5 && n <= 10, z + " has " + n + " npcs");
        }
    }

    @Test
    void everyNodeIsReachable() {
        for (DialogueDef d : dialogues.values()) assertEquals(List.of(), DialogueGraph.unreachable(d), d.id());
    }

    @Test
    void waystoneNpcsStandOutsideTheShrine() {
        for (NpcDef n : npcs.values()) {
            Placement p = n.placement();
            if (p.kind() != Placement.Kind.WAYSTONE) continue;
            double d = Math.max(Math.abs(p.x()), Math.abs(p.z()));
            assertTrue(d >= 5, n.id() + " stands on the 7x7 shrine (offset " + p.x() + ", " + p.z() + ")");
        }
    }
}
