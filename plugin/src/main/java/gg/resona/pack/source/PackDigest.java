package gg.resona.pack.source;

import java.io.IOException;
import java.io.InputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * SHA-1 of resource-pack archives. The client verifies the download against this hash and caches packs by it,
 * so it must be computed over the exact bytes that are served.
 */
public final class PackDigest {

    private static final Pattern SHA1_HEX = Pattern.compile("[0-9a-f]{40}");

    private PackDigest() {
    }

    public static String sha1Hex(byte[] data) {
        MessageDigest md = sha1();
        md.update(data);
        return HexFormat.of().formatHex(md.digest());
    }

    /** Streams {@code in} to the end (does not close it). */
    public static String sha1Hex(InputStream in) throws IOException {
        MessageDigest md = sha1();
        byte[] buf = new byte[64 * 1024];
        int n;
        while ((n = in.read(buf)) > 0) md.update(buf, 0, n);
        return HexFormat.of().formatHex(md.digest());
    }

    /** Lower-case 40-digit hex, or null when {@code s} is not a SHA-1 hex string (case-insensitive input). */
    public static String normalize(String s) {
        if (s == null) return null;
        String t = s.trim().toLowerCase(Locale.ROOT);
        return SHA1_HEX.matcher(t).matches() ? t : null;
    }

    private static MessageDigest sha1() {
        try {
            return MessageDigest.getInstance("SHA-1");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-1 is required by every Java platform", e);
        }
    }
}
