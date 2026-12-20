package gg.resona.pack;

import gg.resona.pack.delivery.UrlResolver;
import gg.resona.pack.http.PackRouter;
import gg.resona.pack.source.PackDigest;
import org.bukkit.configuration.ConfigurationSection;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Consumer;

/**
 * {@code modules/pack.yml}, validated. Invalid values are reported through the warning sink and replaced by
 * their defaults; an unusable combination (URL mode without a valid URL/SHA-1) turns delivery off rather than
 * sending players a broken offer.
 */
public final class PackConfig {

    public enum SourceMode { EMBEDDED, FILE, URL }

    public enum Phase { CONFIGURATION, JOIN }

    public static final String EMBEDDED_RESOURCE = "pack/resona-pack.zip";
    public static final int AUTO_PORT = -1;
    /** Where tools/pack/publish_mirror.py uploads every built pack, as /resona-pack/<sha1>.zip. */
    public static final String DEFAULT_MIRROR = "https://resona-pack.pixlab.workers.dev";
    /** Offset of the automatic pack port from the game port. */
    public static final int AUTO_PORT_OFFSET = 1000;

    public final SourceMode sourceMode;
    public final String sourceFile;
    public final String sourceUrl;
    public final String sourceSha1;

    public final boolean hostEnabled;
    public final String hostBind;
    /** Fixed port, or {@link #AUTO_PORT} for {@link #autoPort(int)}. */
    public final int hostPort;
    public final String hostPublicUrl;
    /**
     * Mirror base URL (default: the RESONA Cloudflare Pages mirror). Used when public-url is empty and the mirror
     * actually serves this pack's hash; otherwise the embedded server's own address is offered.
     */
    public final String hostMirrorUrl;
    public final String hostPath;
    public final int hostMaxConcurrent;
    /** Simultaneous transfers per client address (players behind one NAT share it). */
    public final int hostMaxPerAddress;
    public final int rateRequests;
    public final int rateWindowSeconds;
    public final int graceSeconds;
    /** Try UPnP IGD mapping for the pack port so home servers need no manual port forwarding. */
    public final boolean hostUpnp;

    public final boolean deliveryEnabled;
    public final Phase phase;
    public final boolean enforce;
    /** Download/URL/timeout failures let the player in (manual pack install still works) instead of kicking. */
    public final boolean downloadFailureSoft;
    public final int timeoutSeconds;
    public final int joinDelayTicks;
    public final Set<String> exempt;
    public final int resendCooldownSeconds;
    public final int reloadPushPerSecond;

    public final boolean checkOnStartup;

    private PackConfig(ConfigurationSection y, Consumer<String> warn) {
        Reader r = new Reader(y, warn);
        sourceMode = r.enumValue("source.mode", SourceMode.class, SourceMode.EMBEDDED);
        sourceFile = r.string("source.file", EMBEDDED_RESOURCE);
        String url = r.string("source.url", "").trim();
        String sha = r.string("source.sha1", "").trim();
        boolean urlOk = true;
        if (sourceMode == SourceMode.URL) {
            if (!UrlResolver.validHttpUrl(url)) {
                warn.accept("source.url: '" + url + "' is not an http(s) URL; delivery disabled");
                urlOk = false;
            }
            if (PackDigest.normalize(sha) == null) {
                warn.accept("source.sha1: a 40-digit SHA-1 of the file at source.url is required; delivery disabled");
                urlOk = false;
            }
        } else if (sourceMode == SourceMode.FILE && sourceFile.isBlank()) {
            warn.accept("source.file: empty; delivery disabled");
            urlOk = false;
        }
        sourceUrl = url;
        sourceSha1 = PackDigest.normalize(sha) == null ? "" : PackDigest.normalize(sha);

        hostEnabled = r.bool("host.enabled", true);
        hostBind = r.string("host.bind", "0.0.0.0").trim();
        Object port = y.get("host.port");
        if (port instanceof String ps && ps.trim().equalsIgnoreCase("auto")) {
            hostPort = AUTO_PORT;
        } else {
            hostPort = r.integer("host.port", AUTO_PORT, 1, 65535);
        }
        String pub = r.string("host.public-url", "").trim();
        if (!pub.isEmpty() && !UrlResolver.validHttpUrl(pub)) {
            warn.accept("host.public-url: '" + pub + "' is not an http(s) URL; using the connection address");
            pub = "";
        }
        hostPublicUrl = pub;
        String mirror = r.string("host.mirror-url", DEFAULT_MIRROR).trim();
        if (!mirror.isEmpty() && !UrlResolver.validHttpUrl(mirror)) {
            warn.accept("host.mirror-url: '" + mirror + "' is not an http(s) URL; mirror off");
            mirror = "";
        }
        hostMirrorUrl = mirror;
        String path = r.string("host.path", "resona-pack").trim().toLowerCase(Locale.ROOT);
        if (!PackRouter.PREFIX.matcher(path).matches()) {
            warn.accept("host.path: '" + path + "' must be one segment of [a-z0-9_-]; using resona-pack");
            path = "resona-pack";
        }
        hostPath = path;
        hostMaxConcurrent = r.integer("host.max-concurrent", 64, 1, 4096);
        hostMaxPerAddress = r.integer("host.max-per-address", 8, 1, 4096);
        rateRequests = r.integer("host.rate-limit.requests", 30, 1, 10_000);
        rateWindowSeconds = r.integer("host.rate-limit.per-seconds", 60, 1, 86_400);
        graceSeconds = r.integer("host.previous-grace-seconds", 600, 0, 86_400);
        hostUpnp = r.bool("host.upnp", false);

        boolean enabled = r.bool("delivery.enabled", true);
        deliveryEnabled = enabled && urlOk;
        phase = r.enumValue("delivery.phase", Phase.class, Phase.CONFIGURATION);
        String mode = r.string("delivery.enforce", "strict").trim().toLowerCase(Locale.ROOT);
        if (!mode.equals("strict") && !mode.equals("soft")) {
            warn.accept("delivery.enforce: '" + mode + "' must be strict or soft; using strict");
            mode = "strict";
        }
        enforce = mode.equals("strict");
        String failure = r.string("delivery.download-failure", "soft").trim().toLowerCase(Locale.ROOT);
        if (!failure.equals("strict") && !failure.equals("soft")) {
            warn.accept("delivery.download-failure: '" + failure + "' must be strict or soft; using soft");
            failure = "soft";
        }
        downloadFailureSoft = failure.equals("soft");
        timeoutSeconds = r.integer("delivery.timeout-seconds", 120, 10, 1800);
        joinDelayTicks = r.integer("delivery.join-delay-ticks", 10, 0, 200);
        Set<String> ex = new HashSet<>();
        for (String s : r.strings("delivery.exempt")) {
            String t = s.trim().toLowerCase(Locale.ROOT);
            if (!t.isEmpty()) ex.add(t);
        }
        exempt = Set.copyOf(ex);
        resendCooldownSeconds = r.integer("delivery.resend-cooldown-seconds", 30, 0, 3600);
        reloadPushPerSecond = r.integer("delivery.reload-push-per-second", 20, 1, 1000);

        checkOnStartup = r.bool("check.on-startup", true);
    }

    public static PackConfig load(ConfigurationSection y, Consumer<String> warn) {
        return new PackConfig(y, warn);
    }

    /** Whether the embedded HTTP server is needed for this configuration. */
    public boolean hosting() {
        return hostEnabled && sourceMode != SourceMode.URL;
    }

    /**
     * Port of the embedded server for a game port: game port + 1000 (25565 → 26565), so several servers on one host
     * get distinct pack ports without configuration; game ports above 64535 go 1000 down instead.
     */
    public static int autoPort(int gamePort) {
        int p = gamePort + AUTO_PORT_OFFSET;
        return p <= 65535 ? p : gamePort - AUTO_PORT_OFFSET;
    }

    /** The port to bind for this configuration. */
    public int port(int gamePort) {
        return hostPort == AUTO_PORT ? autoPort(gamePort) : hostPort;
    }

    public boolean isExempt(String name, java.util.UUID uuid) {
        if (exempt.isEmpty()) return false;
        return (name != null && exempt.contains(name.toLowerCase(Locale.ROOT)))
                || (uuid != null && exempt.contains(uuid.toString()));
    }

    /** Typed reads with range checks; every problem goes to the warning sink and yields the default. */
    private record Reader(ConfigurationSection y, Consumer<String> warn) {

        String string(String key, String def) {
            Object v = y.get(key);
            if (v == null) return def;
            if (v instanceof ConfigurationSection || v instanceof List<?>) {
                warn.accept(key + ": expected text; using '" + def + "'");
                return def;
            }
            return String.valueOf(v);
        }

        boolean bool(String key, boolean def) {
            Object v = y.get(key);
            if (v == null) return def;
            if (v instanceof Boolean b) return b;
            warn.accept(key + ": expected true/false; using " + def);
            return def;
        }

        int integer(String key, int def, int min, int max) {
            Object v = y.get(key);
            if (v == null) return def;
            if (!(v instanceof Number n) || n.doubleValue() != Math.rint(n.doubleValue())) {
                warn.accept(key + ": expected a whole number; using " + def);
                return def;
            }
            long l = n.longValue();
            if (l < min || l > max) {
                warn.accept(key + ": " + l + " outside " + min + ".." + max + "; using " + def);
                return def;
            }
            return (int) l;
        }

        <E extends Enum<E>> E enumValue(String key, Class<E> type, E def) {
            String s = string(key, def.name()).trim().toUpperCase(Locale.ROOT).replace('-', '_');
            try {
                return Enum.valueOf(type, s);
            } catch (IllegalArgumentException e) {
                warn.accept(key + ": unknown value '" + s.toLowerCase(Locale.ROOT) + "'; using " + def.name().toLowerCase(Locale.ROOT));
                return def;
            }
        }

        List<String> strings(String key) {
            Object v = y.get(key);
            if (v == null) return List.of();
            if (!(v instanceof List<?>)) {
                warn.accept(key + ": expected a list");
                return List.of();
            }
            return y.getStringList(key);
        }
    }
}
