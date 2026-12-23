package gg.resona.combat.display;

import com.google.gson.JsonParser;
import gg.resona.combat.Element;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class IndicatorTextTest {

    @Test
    void thePackDrawsEveryCharacterInEveryLook() throws Exception {
        try (Reader r = new InputStreamReader(IndicatorText.class.getResourceAsStream("/glyphs.json"), StandardCharsets.UTF_8)) {
            String pack = JsonParser.parseReader(r).toString();
            for (IndicatorText.Look look : IndicatorText.Look.values()) {
                for (char c : "0123456789,.KMB+-".toCharArray()) {
                    String name = look.prefix() + IndicatorText.suffix(c);
                    assertTrue(pack.contains('"' + name + '"'), name);
                }
            }
            assertTrue(pack.contains("\"font.damage.burst_s\"") && pack.contains("\"font.damage.burst_l\""));
        }
    }

    @Test
    void everyElementHasItsOwnLook() {
        for (Element e : Element.values()) assertEquals(e.name(), IndicatorText.Look.of(e).name());
    }
}
