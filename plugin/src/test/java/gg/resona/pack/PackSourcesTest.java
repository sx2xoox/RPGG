package gg.resona.pack;

import gg.resona.pack.source.PackArtifact;
import gg.resona.pack.source.PackDigest;
import gg.resona.pack.source.PackSources;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PackSourcesTest {

    private static PackConfig cfg(String yaml) throws Exception {
        YamlConfiguration y = new YamlConfiguration();
        y.loadFromString(yaml);
        return PackConfig.load(y, w -> {
        });
    }

    @Test
    void embeddedReadsTheJarResource(@TempDir Path dir) throws Exception {
        byte[] data = "zip-bytes".getBytes(StandardCharsets.UTF_8);
        PackArtifact a = PackSources.load(cfg(""), name -> name.equals(PackConfig.EMBEDDED_RESOURCE) ? new ByteArrayInputStream(data) : null, dir);
        assertEquals(PackArtifact.Origin.EMBEDDED, a.origin());
        assertEquals(PackDigest.sha1Hex(data), a.sha1());
        IOException e = assertThrows(IOException.class, () -> PackSources.load(cfg(""), name -> null, dir));
        assertTrue(e.getMessage().contains("buildPack"), e.getMessage());
    }

    @Test
    void fileIsRelativeToTheDataFolder(@TempDir Path dir) throws Exception {
        Files.createDirectories(dir.resolve("packs"));
        Files.write(dir.resolve("packs/custom.zip"), new byte[]{9, 8, 7});
        PackArtifact a = PackSources.load(cfg("source: {mode: file, file: packs/custom.zip}"), n -> null, dir);
        assertEquals(PackArtifact.Origin.FILE, a.origin());
        assertEquals(3, a.size());
        assertThrows(IOException.class, () -> PackSources.load(cfg("source: {mode: file, file: packs/none.zip}"), n -> null, dir));
    }

    @Test
    void urlNeedsNoBytes(@TempDir Path dir) throws Exception {
        PackArtifact a = PackSources.load(cfg("source: {mode: url, url: 'https://cdn.example.com/p.zip', sha1: a9993e364706816aba3e25717850c26c9cd0d89d}"),
                n -> null, dir);
        assertFalse(a.hosted());
        assertEquals("https://cdn.example.com/p.zip", a.location());
    }

    @Test
    void sizeFormatting() {
        assertEquals("0 B", PackSources.bytes(0));
        assertEquals("1023 B", PackSources.bytes(1023));
        assertEquals("1 KB", PackSources.bytes(1024));
        assertEquals("820 KB", PackSources.bytes(820 * 1024));
        assertEquals("4.2 MB", PackSources.bytes(4_387_405));
        assertEquals("?", PackSources.bytes(-1));
    }
}
