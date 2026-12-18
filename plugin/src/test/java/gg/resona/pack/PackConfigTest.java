package gg.resona.pack;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PackConfigTest {

    private static YamlConfiguration bundled() throws Exception {
        YamlConfiguration y = new YamlConfiguration();
        y.loadFromString(Files.readString(Path.of("src/main/resources/modules/pack.yml"), StandardCharsets.UTF_8));
        return y;
    }

    /** Server copy on top of the bundled defaults, as ResonaPlugin.moduleConfig does. */
    private static PackConfig load(String server, List<String> warnings) throws Exception {
        YamlConfiguration y = new YamlConfiguration();
        y.loadFromString(server);
        y.setDefaults(bundled());
        return PackConfig.load(y, warnings::add);
    }

    @Test
    void bundledDefaultsAreValid() throws Exception {
        List<String> w = new ArrayList<>();
        PackConfig c = load("", w);
        assertEquals(List.of(), w);
        assertEquals(PackConfig.SourceMode.EMBEDDED, c.sourceMode);
        assertTrue(c.hosting());
        assertTrue(c.deliveryEnabled);
        assertEquals(PackConfig.Phase.CONFIGURATION, c.phase);
        assertTrue(c.enforce);
        assertEquals(PackConfig.AUTO_PORT, c.hostPort);
        assertEquals(26565, c.port(25565));
        assertEquals("resona-pack", c.hostPath);
        assertEquals("", c.hostPublicUrl);
        assertEquals(30, c.rateRequests);
        assertEquals(60, c.rateWindowSeconds);
        assertEquals(120, c.timeoutSeconds);
        assertTrue(c.checkOnStartup);
    }

    @Test
    void invalidValuesFallBackWithWarnings() throws Exception {
        List<String> w = new ArrayList<>();
        PackConfig c = load("""
                host:
                  port: 70000
                  path: "../etc"
                  public-url: "pack.example.com"
                  max-per-address: two
                delivery:
                  phase: lobby
                  enforce: maybe
                  timeout-seconds: 1.5
                """, w);
        assertEquals(PackConfig.AUTO_PORT, c.hostPort);
        assertEquals("resona-pack", c.hostPath);
        assertEquals("", c.hostPublicUrl);
        assertEquals(8, c.hostMaxPerAddress);
        assertEquals(PackConfig.Phase.CONFIGURATION, c.phase);
        assertTrue(c.enforce);
        assertEquals(120, c.timeoutSeconds);
        assertEquals(7, w.size(), String.join("\n", w));
    }

    @Test
    void urlModeNeedsUrlAndHash() throws Exception {
        List<String> w = new ArrayList<>();
        PackConfig bad = load("source: {mode: url, url: 'cdn/p.zip', sha1: abc}", w);
        assertFalse(bad.deliveryEnabled);
        assertFalse(bad.hosting());
        assertEquals(2, w.size());
        w.clear();
        PackConfig ok = load("source: {mode: url, url: 'https://cdn.example.com/p.zip', sha1: A9993E364706816ABA3E25717850C26C9CD0D89D}", w);
        assertEquals(List.of(), w);
        assertTrue(ok.deliveryEnabled);
        assertFalse(ok.hosting());
        assertEquals("a9993e364706816aba3e25717850c26c9cd0d89d", ok.sourceSha1);
    }

    @Test
    void exemptMatchesNameOrUuidCaseInsensitively() throws Exception {
        UUID id = UUID.fromString("0f8fad5b-d9cb-469f-a165-70867728950e");
        PackConfig c = load("delivery: {exempt: [ResonaBot, '0F8FAD5B-D9CB-469F-A165-70867728950E']}", new ArrayList<>());
        assertTrue(c.isExempt("resonabot", null));
        assertTrue(c.isExempt("Someone", id));
        assertFalse(c.isExempt("Someone", UUID.randomUUID()));
        assertFalse(load("", new ArrayList<>()).isExempt("ResonaBot", id));
    }

    @Test
    void portIsFixedOrFollowsTheGamePort() throws Exception {
        assertEquals(8163, load("host: {port: 8163}", new ArrayList<>()).port(25565));
        assertEquals(26565, PackConfig.autoPort(25565));
        assertEquals(26597, PackConfig.autoPort(25597));
        assertEquals(64535, PackConfig.autoPort(65535));
        assertEquals(PackConfig.AUTO_PORT, load("host: {port: AUTO}", new ArrayList<>()).hostPort);
    }

    @Test
    void softModeAndJoinPhase() throws Exception {
        PackConfig c = load("delivery: {enforce: soft, phase: join}", new ArrayList<>());
        assertFalse(c.enforce);
        assertEquals(PackConfig.Phase.JOIN, c.phase);
    }
}
