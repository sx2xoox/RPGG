package gg.resona.adventure;

import gg.resona.adventure.menu.AdventureMenu;
import gg.resona.adventure.model.EventType;
import gg.resona.adventure.model.PuzzleType;
import gg.resona.adventure.model.VariantDef;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Every {@code adventure.*} message the module shows exists in {@code lang/ko_kr/adventure.yml}, coloured via the palette. */
class AdventureLangKeysTest {

    private static final Path SOURCES = Path.of("src/main/java/gg/resona/adventure");
    private static final Path LANG = Path.of("src/main/resources/lang/ko_kr/adventure.yml");
    /** Any adventure message key literal in the sources (calls, finish reasons, say(...)). */
    private static final Pattern KEY = Pattern.compile("\"(adventure\\.[a-z0-9_.]+)\"");
    /** Data keys that share the prefix but are not messages. */
    private static final Set<String> NOT_MESSAGES = Set.of("adventure.account", "adventure.progress");

    private static YamlConfiguration lang() throws Exception {
        YamlConfiguration y = new YamlConfiguration();
        y.loadFromString(Files.readString(LANG, StandardCharsets.UTF_8));
        return y;
    }

    @Test
    void everyUsedKeyExists() throws Exception {
        YamlConfiguration lang = lang();
        Set<String> used = new TreeSet<>();
        try (Stream<Path> files = Files.walk(SOURCES)) {
            for (Path f : files.filter(p -> p.toString().endsWith(".java")).toList()) {
                Matcher m = KEY.matcher(Files.readString(f, StandardCharsets.UTF_8));
                while (m.find()) {
                    String key = m.group(1);
                    if (!key.endsWith(".") && !key.endsWith("_") && !NOT_MESSAGES.contains(key)) used.add(key);
                }
            }
        }
        // keys built from a prefix in code
        for (String d : List.of("n", "ne", "e", "se", "s", "sw", "w", "nw", "here")) used.add("adventure.dir." + d);
        for (EventType t : EventType.values()) {
            used.add("adventure.event.type." + t.id());
            used.add("adventure.event.end.timeout." + t.id());
            used.add("adventure.menu.event.about." + t.id());
        }
        used.add("adventure.event.announce.rare_monster");
        used.add("adventure.event.announce.discord_invasion");
        for (PuzzleType t : PuzzleType.values()) {
            used.add("adventure.puzzle.type." + t.id());
            used.add("adventure.puzzle.wrong." + t.id());
        }
        for (VariantDef.Kind k : VariantDef.Kind.values()) used.add("adventure.menu.variant.kind." + k.name().toLowerCase(Locale.ROOT));
        for (String s : List.of("kill", "fishing", "event", "gift")) used.add("adventure.treasure.found." + s);
        for (String s : List.of("fork", "broken", "halted")) used.add("adventure.event.caravan.plate_" + s);
        for (int r = 1; r <= gg.resona.adventure.content.AdventureValidator.PLATE_PICTURES; r++) used.add("adventure.puzzle.rune.name." + r);
        // twist lines (Twist.key): every kind has its intro and status; storms warn, chill bites, blossoms open
        for (var e : gg.resona.adventure.model.EventTwist.KINDS.entrySet()) {
            for (String kind : e.getValue()) {
                String base = "adventure.twist." + e.getKey().id() + "." + kind + ".";
                List<String> parts = switch (e.getKey()) {
                    case STORM -> List.of("intro", "warn", "exposed", "status", "status_warn");
                    case CHILL -> List.of("intro", "cold", "bite", "status");
                    case HAZARD -> List.of("intro", "status");
                    case BOON -> List.of("intro", "open", "blessed", "status");
                    case BREAKDOWN -> List.of("broke", "fixing", "fixed");
                };
                for (String part : parts) used.add(base + part);
            }
        }
        for (AdventureMenu.Tab t : AdventureMenu.Tab.values()) {
            String id = t.name().toLowerCase(Locale.ROOT);
            used.add("adventure.menu.title." + id);
            used.add("adventure.menu.tab." + id);
            used.add("adventure.menu.tab_help." + id);
        }
        assertTrue(used.size() > 120, "scan found " + used.size() + " keys");
        List<String> missing = new ArrayList<>();
        for (String key : used) if (!lang.isString(key)) missing.add(key);
        assertEquals(List.of(), missing);
    }

    @Test
    void colorsOnlyComeFromThePaletteAndToneIsPlain() throws Exception {
        YamlConfiguration lang = lang();
        List<String> bad = new ArrayList<>();
        Pattern raw = Pattern.compile("<(#|color|red|green|blue|yellow|gold>|gray|white|black|aqua|dark_|light_|§)");
        for (String key : lang.getKeys(true)) {
            if (!lang.isString(key)) continue;
            String v = lang.getString(key);
            if (raw.matcher(v).find() || v.contains("§") || v.contains("&")) bad.add(key);
            if (v.contains("해요") || v.contains("세요")) bad.add(key + " (tone)");
        }
        assertEquals(List.of(), bad);
    }
}
