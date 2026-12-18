package gg.resona.pack;

import gg.resona.pack.source.PackArtifact;
import gg.resona.pack.source.PackDigest;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PackDigestTest {

    @Test
    void knownVectors() {
        assertEquals("da39a3ee5e6b4b0d3255bfef95601890afd80709", PackDigest.sha1Hex(new byte[0]));
        assertEquals("a9993e364706816aba3e25717850c26c9cd0d89d", PackDigest.sha1Hex("abc".getBytes(StandardCharsets.US_ASCII)));
        assertEquals("84983e441c3bd26ebaae4aa1f95129e5e54670f1",
                PackDigest.sha1Hex("abcdbcdecdefdefgefghfghighijhijkijkljklmklmnlmnomnopnopq".getBytes(StandardCharsets.US_ASCII)));
    }

    @Test
    void streamingMatchesInMemoryAcrossBufferBoundaries() throws Exception {
        byte[] data = new byte[64 * 1024 * 3 + 17];
        new Random(7).nextBytes(data);
        assertEquals(PackDigest.sha1Hex(data), PackDigest.sha1Hex(new ByteArrayInputStream(data)));
    }

    @Test
    void normalizeAcceptsOnlySha1Hex() {
        assertEquals("a9993e364706816aba3e25717850c26c9cd0d89d", PackDigest.normalize("  A9993E364706816ABA3E25717850C26C9CD0D89D "));
        assertNull(PackDigest.normalize("a9993e36"));
        assertNull(PackDigest.normalize("g9993e364706816aba3e25717850c26c9cd0d89d"));
        assertNull(PackDigest.normalize(""));
        assertNull(PackDigest.normalize(null));
    }

    @Test
    void artifactHashAlwaysMatchesItsBytes() {
        byte[] data = "pack".getBytes(StandardCharsets.UTF_8);
        PackArtifact a = PackArtifact.hosted(PackArtifact.Origin.EMBEDDED, "pack/resona-pack.zip", data);
        assertEquals(PackDigest.sha1Hex(data), a.sha1());
        assertEquals(4, a.size());
        assertTrue(a.hosted());
        PackArtifact ext = PackArtifact.external("https://cdn.example.com/p.zip", "A9993E364706816ABA3E25717850C26C9CD0D89D");
        assertFalse(ext.hosted());
        assertEquals("a9993e364706816aba3e25717850c26c9cd0d89d", ext.sha1());
        assertThrows(IllegalArgumentException.class, () -> PackArtifact.external("https://x", "nope"));
        assertThrows(IllegalArgumentException.class, () -> PackArtifact.hosted(PackArtifact.Origin.URL, "x", data));
    }
}
