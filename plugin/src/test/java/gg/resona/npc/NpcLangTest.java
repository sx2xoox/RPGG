package gg.resona.npc;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Every {@code npc.*} message the module shows exists in {@code lang/ko_kr/npc.yml}, colored via the palette, in UI tone. */
class NpcLangTest {

    private static final Path SOURCES = Path.of("src/main/java/gg/resona/npc");
    private static final Path LANG = Path.of("src/main/resources/lang/ko_kr/npc.yml");
    private static final Pattern LITERAL = Pattern.compile("\"(npc\\.[a-z_]+(?:\\.[a-z_]+)*)\"");
    /** Literal "npc.*" strings that are data keys or key prefixes, not messages. */
    private static final Set<String> NOT_MESSAGES = Set.of("npc.flags", "npc.cmd.state", "npc.marker");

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
                Matcher m = LITERAL.matcher(Files.readString(f, StandardCharsets.UTF_8));
                while (m.find()) if (!NOT_MESSAGES.contains(m.group(1))) used.add(m.group(1));
            }
        }
        for (String s : List.of("spawned", "unloaded", "unresolved")) used.add("npc.cmd.state." + s);
        for (String s : List.of("none", "available", "repeatable", "in_progress", "turn_in",
                    "main_available", "main_in_progress", "main_turn_in")) used.add("npc.marker." + s);
        List<String> missing = new ArrayList<>();
        for (String key : used) if (!lang.isString(key)) missing.add(key);
        assertEquals(List.of(), missing);
    }

    @Test
    void colorsOnlyComeFromThePaletteAndToneIsUi() throws Exception {
        YamlConfiguration lang = lang();
        List<String> bad = new ArrayList<>();
        Pattern raw = Pattern.compile("<(#|color|red|green|blue|yellow|gold|gray|white|black|aqua|dark_|light_|§)");
        for (String key : lang.getKeys(true)) {
            if (!lang.isString(key)) continue;
            String v = lang.getString(key);
            if (raw.matcher(v).find() || v.contains("§") || v.contains("&")) bad.add(key);
            if (v.contains("해요") || v.contains("세요")) bad.add(key + " (tone)");
        }
        assertEquals(List.of(), bad);
    }
}
