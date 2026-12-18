package gg.resona.pack.http;

import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Decides what the pack HTTP server answers. Only the exact content-addressed paths
 * {@code /<prefix>/<sha1>.zip} of the current pack (and, for a grace period after a reload, the previous one)
 * exist; everything else is 404. Only GET and HEAD are allowed. Pure and thread-safe: the published
 * pair of packs is swapped atomically.
 */
public final class PackRouter {

    /** Allowed path prefix: one lower-case segment. */
    public static final Pattern PREFIX = Pattern.compile("[a-z0-9][a-z0-9_-]{0,63}");

    /** A pack the server can send. {@code data} is shared and never modified. */
    public record Served(String path, String sha1, byte[] data) {
        public Served {
            Objects.requireNonNull(path);
            Objects.requireNonNull(sha1);
            Objects.requireNonNull(data);
        }
    }

    public sealed interface Route permits Serve, NotFound, MethodNotAllowed {
    }

    /** Send {@code pack}; {@code head}: headers only. */
    public record Serve(Served pack, boolean head) implements Route {
    }

    public record NotFound() implements Route {
    }

    public record MethodNotAllowed() implements Route {
    }

    private record Published(Served current, Served previous, long previousUntil) {
    }

    private volatile Published published = new Published(null, null, 0);

    public static String pathFor(String prefix, String sha1) {
        if (!PREFIX.matcher(prefix).matches()) throw new IllegalArgumentException("invalid path prefix '" + prefix + "'");
        return "/" + prefix + "/" + sha1 + ".zip";
    }

    /**
     * Makes {@code next} the current pack. The pack it replaces stays downloadable until {@code nowMillis + graceMillis}
     * so clients that started downloading it before a reload can finish.
     */
    public synchronized void publish(Served next, long nowMillis, long graceMillis) {
        Published p = published;
        Served old = p.current();
        Served prev = p.previous();
        long until = p.previousUntil();
        if (old != null && (next == null || !old.path().equals(next.path()))) {
            prev = old;
            until = nowMillis + Math.max(0, graceMillis);
        }
        published = new Published(next, prev, prev == null ? 0 : until);
    }

    public synchronized void clear() {
        published = new Published(null, null, 0);
    }

    public Served current() {
        return published.current();
    }

    /**
     * @param method  request method as sent
     * @param rawPath undecoded request path without query string
     */
    public Route route(String method, String rawPath, long nowMillis) {
        boolean head = "HEAD".equals(method);
        if (!head && !"GET".equals(method)) return new MethodNotAllowed();
        if (rawPath == null) return new NotFound();
        Published p = published;
        if (p.current() != null && p.current().path().equals(rawPath)) return new Serve(p.current(), head);
        if (p.previous() != null && nowMillis < p.previousUntil() && p.previous().path().equals(rawPath)) {
            return new Serve(p.previous(), head);
        }
        return new NotFound();
    }
}
