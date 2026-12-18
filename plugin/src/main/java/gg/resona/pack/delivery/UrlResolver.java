package gg.resona.pack.delivery;

import java.net.URI;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Builds the download URL a client receives for the embedded HTTP server.
 *
 * <p>Order: configured {@code public-url} (behind a reverse proxy / TLS terminator / different hostname), else
 * the host name the client itself used to connect (the handshake virtual host, so whatever the player typed into
 * the server list also reaches the pack port), else the configured {@code server-ip}. Client-supplied host names
 * are sanitised: Forge-style {@code \0} suffixes are cut, a trailing dot is dropped and anything that is not a
 * plain DNS name or IP literal is refused.
 */
public final class UrlResolver {

    private static final Pattern DNS = Pattern.compile("(?=.{1,253}$)([A-Za-z0-9](?:[A-Za-z0-9-]{0,61}[A-Za-z0-9])?)(\\.[A-Za-z0-9](?:[A-Za-z0-9-]{0,61}[A-Za-z0-9])?)*");
    private static final Pattern IPV6 = Pattern.compile("[0-9A-Fa-f:.]{2,45}");

    private UrlResolver() {
    }

    /**
     * @param publicUrl   configured base URL ({@code http(s)://host[:port][/base]}), blank for automatic
     * @param virtualHost host name from the client's handshake, may be null
     * @param serverIp    {@code server-ip} from server.properties, may be blank
     * @param port        embedded server port
     * @param path        pack path starting with '/'
     * @return absolute URI, or null when no usable host is known
     */
    public static URI resolve(String publicUrl, String virtualHost, String serverIp, int port, String path) {
        if (publicUrl != null && !publicUrl.isBlank()) {
            String base = publicUrl.trim();
            while (base.endsWith("/")) base = base.substring(0, base.length() - 1);
            return URI.create(base + path);
        }
        String host = sanitizeHost(virtualHost);
        if (host == null) host = sanitizeHost(serverIp);
        if (host == null || host.equals("0.0.0.0") || host.equals("::")) return null;
        String authority = host.indexOf(':') >= 0 ? "[" + host + "]" : host;
        return URI.create("http://" + authority + ":" + port + path);
    }

    /** Validated host (lower-case), or null. */
    public static String sanitizeHost(String raw) {
        if (raw == null) return null;
        String h = raw;
        int nul = h.indexOf('\0');
        if (nul >= 0) h = h.substring(0, nul);
        h = h.trim();
        if (h.startsWith("[") && h.endsWith("]")) h = h.substring(1, h.length() - 1);
        while (h.endsWith(".")) h = h.substring(0, h.length() - 1);
        if (h.isEmpty()) return null;
        if (h.indexOf(':') >= 0) return IPV6.matcher(h).matches() ? h.toLowerCase(Locale.ROOT) : null;
        return DNS.matcher(h).matches() ? h.toLowerCase(Locale.ROOT) : null;
    }

    /** Whether {@code url} is an absolute http(s) URL with a host. */
    public static boolean validHttpUrl(String url) {
        try {
            URI u = URI.create(url.trim());
            String scheme = u.getScheme() == null ? "" : u.getScheme().toLowerCase(Locale.ROOT);
            return (scheme.equals("http") || scheme.equals("https")) && u.getHost() != null;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }
}
