package gg.resona.pack;

import gg.resona.pack.delivery.UrlResolver;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UrlResolverTest {

    private static final String PATH = "/resona-pack/a9993e364706816aba3e25717850c26c9cd0d89d.zip";

    private static String r(String pub, String vh, String ip) {
        var u = UrlResolver.resolve(pub, vh, ip, 8163, PATH);
        return u == null ? null : u.toString();
    }

    @Test
    void publicUrlWins() {
        assertEquals("https://cdn.example.com/packs" + PATH, r("https://cdn.example.com/packs/", "play.example.com", "1.2.3.4"));
        assertEquals("http://pack.example.com:9000" + PATH, r("http://pack.example.com:9000", null, ""));
    }

    @Test
    void clientHostThenServerIp() {
        assertEquals("http://play.example.com:8163" + PATH, r("", "Play.Example.com.", "1.2.3.4"));
        assertEquals("http://1.2.3.4:8163" + PATH, r("", null, "1.2.3.4"));
        assertEquals("http://localhost:8163" + PATH, r(null, "localhost", null));
        assertEquals("http://[::1]:8163" + PATH, r("", "::1", ""));
        assertEquals("http://[2001:db8::7]:8163" + PATH, r("", "[2001:db8::7]", ""));
        assertNull(r("", null, ""));
        assertNull(r("", "", "0.0.0.0"));
    }

    @Test
    void externalPlayerGetsConnectHostPackPort() {
        // friend joins via external IP or domain: pack URL is that same host on the pack port
        assertEquals("http://203.0.113.7:26565" + PATH,
                UrlResolver.resolve("", "203.0.113.7", "", 26565, PATH).toString());
        assertEquals("http://play.example.com:26565" + PATH,
                UrlResolver.resolve("", "play.example.com", "", 26565, PATH).toString());
    }

    @Test
    void clientSuppliedHostIsSanitised() {
        assertEquals("http://play.example.com:8163" + PATH, r("", "play.example.com\0FML3\0", ""));
        assertEquals("http://1.2.3.4:8163" + PATH, r("", "evil.com/../x", "1.2.3.4"));
        assertEquals("http://1.2.3.4:8163" + PATH, r("", "user@evil.com", "1.2.3.4"));
        assertEquals("http://1.2.3.4:8163" + PATH, r("", "a b", "1.2.3.4"));
        assertEquals("http://1.2.3.4:8163" + PATH, r("", "-bad-.com", "1.2.3.4"));
        assertNull(UrlResolver.sanitizeHost("x".repeat(64) + ".com"));
        assertEquals("ok-host.example", UrlResolver.sanitizeHost("ok-host.example"));
    }

    @Test
    void httpUrlValidation() {
        assertTrue(UrlResolver.validHttpUrl("https://cdn.example.com/p.zip"));
        assertTrue(UrlResolver.validHttpUrl("http://1.2.3.4:8080/x"));
        assertFalse(UrlResolver.validHttpUrl("ftp://cdn.example.com/p.zip"));
        assertFalse(UrlResolver.validHttpUrl("cdn.example.com/p.zip"));
        assertFalse(UrlResolver.validHttpUrl("https://"));
        assertFalse(UrlResolver.validHttpUrl("http://exa mple.com"));
    }
}
