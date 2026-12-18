package gg.resona.pack.source;

import java.util.Objects;

/**
 * One resolved pack version: where it came from, its SHA-1 and, for packs served by the embedded HTTP server,
 * the archive bytes. {@link Origin#URL} packs live on an external host (CDN) and carry no bytes.
 *
 * <p>The byte array is shared, never copied, and must not be modified after construction.
 */
public final class PackArtifact {

    public enum Origin { EMBEDDED, FILE, URL }

    private final Origin origin;
    private final String location;
    private final byte[] data;
    private final String sha1;
    private final long size;

    private PackArtifact(Origin origin, String location, byte[] data, String sha1, long size) {
        this.origin = Objects.requireNonNull(origin);
        this.location = Objects.requireNonNull(location);
        this.data = data;
        this.sha1 = Objects.requireNonNull(sha1);
        this.size = size;
    }

    /** A pack served from memory; the hash is computed here so it always matches the bytes. */
    public static PackArtifact hosted(Origin origin, String location, byte[] data) {
        if (origin == Origin.URL) throw new IllegalArgumentException("URL packs are not hosted");
        return new PackArtifact(origin, location, Objects.requireNonNull(data), PackDigest.sha1Hex(data), data.length);
    }

    /** A pack on an external host. {@code sha1} must be the hash of the file at {@code url}. */
    public static PackArtifact external(String url, String sha1) {
        String h = PackDigest.normalize(sha1);
        if (h == null) throw new IllegalArgumentException("invalid SHA-1 '" + sha1 + "'");
        return new PackArtifact(Origin.URL, url, null, h, -1);
    }

    public Origin origin() {
        return origin;
    }

    /** Jar resource path, file path or external URL. */
    public String location() {
        return location;
    }

    public boolean hosted() {
        return data != null;
    }

    /** Archive bytes of a hosted pack, null for {@link Origin#URL}. */
    public byte[] data() {
        return data;
    }

    public String sha1() {
        return sha1;
    }

    /** Archive size in bytes, -1 when unknown (external). */
    public long size() {
        return size;
    }
}
