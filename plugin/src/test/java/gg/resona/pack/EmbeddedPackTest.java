package gg.resona.pack;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gg.resona.pack.check.PackManifest;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The pack the jar embeds (written by tools/pack/build.py) is a valid resource pack and agrees with the glyph table
 * built in the same run: every font a glyph points to is in the archive.
 */
class EmbeddedPackTest {

    private static final Path PACK = Path.of("src/main/resources/pack/resona-pack.zip");
    private static final Path GLYPHS = Path.of("src/main/resources/glyphs.json");

    @Test
    void embeddedPackIsPresentAndConsistentWithGlyphs() throws Exception {
        assertTrue(Files.isRegularFile(PACK), PACK + " missing: run ./gradlew buildPack");
        PackManifest m = PackManifest.read(Files.readAllBytes(PACK));
        assertTrue(m.hasMcmeta(), "pack.mcmeta missing");
        assertTrue(m.minFormat() > 0, "pack format unreadable");
        assertTrue(!m.itemModels().isEmpty(), "no item models");
        JsonObject glyphs = JsonParser.parseString(Files.readString(GLYPHS, StandardCharsets.UTF_8)).getAsJsonObject().getAsJsonObject("glyphs");
        Set<String> missing = new TreeSet<>();
        for (var e : glyphs.entrySet()) {
            String font = e.getValue().getAsJsonObject().get("font").getAsString();
            if (!font.contains(":")) font = "minecraft:" + font;
            if (!m.fonts().contains(font)) missing.add(font);
        }
        assertEquals(Set.of(), missing, "glyphs.json points at fonts the embedded pack lacks (stale build?)");
    }
}
