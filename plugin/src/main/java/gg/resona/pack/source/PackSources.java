package gg.resona.pack.source;

import gg.resona.pack.PackConfig;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.function.Function;

/** Resolves the configured pack source into a {@link PackArtifact}. */
public final class PackSources {

    /** Larger archives are refused: the client rejects server packs above this size. */
    public static final long MAX_BYTES = 250L * 1024 * 1024;

    private PackSources() {
    }

    /**
     * @param resources opens a bundled plugin resource (null when absent)
     * @param dataDir   plugin data folder, base of relative {@code source.file} paths
     */
    public static PackArtifact load(PackConfig cfg, Function<String, InputStream> resources, Path dataDir) throws IOException {
        return switch (cfg.sourceMode) {
            case EMBEDDED -> PackArtifact.hosted(PackArtifact.Origin.EMBEDDED, PackConfig.EMBEDDED_RESOURCE,
                    embedded(resources));
            case FILE -> {
                Path p = Path.of(cfg.sourceFile);
                if (!p.isAbsolute()) p = dataDir.resolve(p);
                p = p.normalize();
                if (!Files.isRegularFile(p)) throw new IOException("pack file not found: " + p);
                long size = Files.size(p);
                if (size > MAX_BYTES) throw new IOException("pack file is " + bytes(size) + ", over the client limit of " + bytes(MAX_BYTES));
                yield PackArtifact.hosted(PackArtifact.Origin.FILE, p.toString(), Files.readAllBytes(p));
            }
            case URL -> PackArtifact.external(cfg.sourceUrl, cfg.sourceSha1);
        };
    }

    /** The pack bundled in the plugin jar, or null when the jar has none. */
    public static byte[] embeddedOrNull(Function<String, InputStream> resources) throws IOException {
        try (InputStream in = resources.apply(PackConfig.EMBEDDED_RESOURCE)) {
            return in == null ? null : in.readAllBytes();
        }
    }

    private static byte[] embedded(Function<String, InputStream> resources) throws IOException {
        byte[] data = embeddedOrNull(resources);
        if (data == null) {
            throw new IOException("the plugin jar has no " + PackConfig.EMBEDDED_RESOURCE
                    + " (build it with ./gradlew buildPack or set source.mode)");
        }
        return data;
    }

    /** Human-readable size: {@code 512 B}, {@code 820 KB}, {@code 4.2 MB}. */
    public static String bytes(long n) {
        if (n < 0) return "?";
        if (n < 1024) return n + " B";
        if (n < 1024 * 1024) return Math.round(n / 1024.0) + " KB";
        return String.format(Locale.ROOT, "%.1f MB", n / (1024.0 * 1024.0));
    }
}
