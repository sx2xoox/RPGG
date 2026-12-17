package gg.resona.hud;

import gg.resona.hud.layout.DayPhase;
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
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Every {@code hud.*} message the module shows exists in {@code lang/ko_kr/hud.yml}, coloured via the palette. */
class HudLangKeysTest {

    private static final Path SOURCES = Path.of("src/main/java/gg/resona/hud");
    private static final Path LANG = Path.of("src/main/resources/lang/ko_kr/hud.yml");
    /** A message key literal passed to Messages.get/send/has (first or second argument). */
    private static final Pattern CALL = Pattern.compile("Messages\\.(?:get|send|has)\\((?:[^\"()]*,\\s*)?\"(hud\\.[a-z0-9_.]+)\"");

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
                Matcher m = CALL.matcher(Files.readString(f, StandardCharsets.UTF_8));
                while (m.find()) {
                    String key = m.group(1);
                    if (!key.endsWith(".")) used.add(key);
                }
            }
        }
        // keys built from a prefix in code
        for (DayPhase p : DayPhase.values()) used.add("hud.time." + p.id());
        for (String w : List.of("n", "ne", "e", "se", "s", "sw", "w", "nw")) used.add("hud.compass." + w);
        for (MarkerKind k : MarkerKind.values()) used.add("hud.text.marker." + k.id());
        for (String d : List.of("ahead", "left", "right")) used.add("hud.text.dir." + d);
        for (Toast.Kind k : Toast.Kind.values()) used.add("hud.text.toast." + k.id());
        for (String o : List.of("compact", "tracker", "damage", "scale", "text")) {
            used.add("hud.setting." + o + ".name");
            used.add("hud.setting." + o + ".desc");
        }
        assertTrue(used.size() > 60, "scan found " + used.size() + " keys");
        List<String> missing = new ArrayList<>();
        for (String key : used) {
            if (!lang.isString(key)) missing.add(key);
        }
        assertEquals(List.of(), missing);
    }

    @Test
    void colorsOnlyComeFromThePaletteAndToneIsPlain() throws Exception {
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
