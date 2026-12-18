package gg.resona.hud.dialogue;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** Message keys the dialogue code builds from a prefix (not caught by HudLangKeysTest's literal scan). */
class DialogueLangTest {

    @Test
    void builtKeysExist() throws Exception {
        YamlConfiguration y = new YamlConfiguration();
        y.loadFromString(Files.readString(Path.of("src/main/resources/lang/ko_kr/hud.yml"), StandardCharsets.UTF_8));
        List<String> keys = new ArrayList<>();
        for (String h : List.of("skip", "next", "close", "choose", "confirm", "leave")) keys.add("hud.dialogue.hint." + h);
        for (DialogueSettings.Speed s : DialogueSettings.Speed.values()) keys.add("hud.dialogue.settings.speed_" + s.name().toLowerCase(Locale.ROOT));
        for (DialogueSettings.Mode m : DialogueSettings.Mode.values()) keys.add("hud.dialogue.settings.mode_" + m.name().toLowerCase(Locale.ROOT));
        for (String c : List.of("more", "xp", "gold", "tokens", "items", "sep")) keys.add("hud.dialogue.card." + c);
        List<String> missing = keys.stream().filter(k -> !y.isString(k)).toList();
        assertTrue(missing.isEmpty(), "missing " + missing);
        // hint labels are drawn in the pixel font: plain words, no tags
        for (String h : List.of("skip", "next", "close", "choose", "confirm", "leave")) {
            String v = y.getString("hud.dialogue.hint." + h);
            assertTrue(v.length() <= 6, h + " = " + v);
        }
    }
}
