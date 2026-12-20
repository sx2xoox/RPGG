package gg.resona.pack.http;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Best-effort UPnP IGD port mapping for the pack HTTP port, so external players can download the pack
 * from a home server without manual router port forwarding. Any failure (no gateway, UPnP disabled,
 * CGNAT) is reported as a short string for the log and {@code /rpgpack} status; it never blocks startup.
 */
public final class UpnpPortMapper {

    private static final Pattern LOCATION = Pattern.compile("(?im)^LOCATION:\\s*(\\S+)");
    private static final Pattern SERVICE = Pattern.compile(
            "<service>.*?<serviceType>(urn:schemas-upnp-org:service:WAN(?:IP|PPP)Connection:\\d+)</serviceType>.*?<controlURL>([^<]+)</controlURL>.*?</service>",
            Pattern.DOTALL);

    /** Finite lease: a crashed or removed server does not leave the port open forever. Renewed by {@link #mapAsync}. */
    public static final int LEASE_SECONDS = 3600;

    /** Gateway control endpoint of the last successful mapping, for {@link #unmap}. */
    private static volatile String[] lastMapping;

    private UpnpPortMapper() {
    }

    /** Removes the mapping made by {@link #map}; best effort, blocking up to a few seconds (call on disable). */
    public static void unmap(int port) {
        String[] last = lastMapping;
        if (last == null) return;
        lastMapping = null;
        try {
            String body = """
                    <?xml version="1.0"?>
                    <s:Envelope xmlns:s="http://schemas.xmlsoap.org/soap/envelope/" s:encodingStyle="http://schemas.xmlsoap.org/soap/encoding/">
                    <s:Body><u:DeletePortMapping xmlns:u="%s">
                    <NewRemoteHost></NewRemoteHost><NewExternalPort>%d</NewExternalPort><NewProtocol>TCP</NewProtocol>
                    </u:DeletePortMapping></s:Body></s:Envelope>""".formatted(last[0], port);
            HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build().send(
                    HttpRequest.newBuilder(URI.create(last[1])).timeout(Duration.ofSeconds(2))
                            .header("Content-Type", "text/xml; charset=\"utf-8\"")
                            .header("SOAPAction", "\"" + last[0] + "#DeletePortMapping\"")
                            .POST(HttpRequest.BodyPublishers.ofString(body)).build(),
                    HttpResponse.BodyHandlers.discarding());
        } catch (Exception ignored) {
            // the lease expires on its own
        }
    }

    /** Attempts the mapping off-thread; the future completes with a human-readable result. */
    public static CompletableFuture<String> mapAsync(int port) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                return map(port);
            } catch (Exception e) {
                return "UPnP failed (" + e.getClass().getSimpleName() + ") — forward " + port + " on the router";
            }
        });
    }

    static String map(int port) throws IOException, InterruptedException {
        URI description = discover();
        if (description == null) return "no UPnP gateway — forward " + port + " on the router";
        HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();
        String xml = http.send(HttpRequest.newBuilder(description).timeout(Duration.ofSeconds(3)).GET().build(),
                HttpResponse.BodyHandlers.ofString()).body();
        Matcher m = SERVICE.matcher(xml);
        if (!m.find()) return "no UPnP WAN service — forward " + port + " on the router";
        String serviceType = m.group(1);
        URI control = description.resolve(m.group(2).trim());
        String localIp = localAddressTowards(description.getHost());
        String body = """
                <?xml version="1.0"?>
                <s:Envelope xmlns:s="http://schemas.xmlsoap.org/soap/envelope/" s:encodingStyle="http://schemas.xmlsoap.org/soap/encoding/">
                <s:Body><u:AddPortMapping xmlns:u="%s">
                <NewRemoteHost></NewRemoteHost><NewExternalPort>%d</NewExternalPort><NewProtocol>TCP</NewProtocol>
                <NewInternalPort>%d</NewInternalPort><NewInternalClient>%s</NewInternalClient>
                <NewEnabled>1</NewEnabled><NewPortMappingDescription>RESONA resource pack</NewPortMappingDescription>
                <NewLeaseDuration>%d</NewLeaseDuration>
                </u:AddPortMapping></s:Body></s:Envelope>""".formatted(serviceType, port, port, localIp, LEASE_SECONDS);
        HttpResponse<String> res = http.send(HttpRequest.newBuilder(control).timeout(Duration.ofSeconds(3))
                        .header("Content-Type", "text/xml; charset=\"utf-8\"")
                        .header("SOAPAction", "\"" + serviceType + "#AddPortMapping\"")
                        .POST(HttpRequest.BodyPublishers.ofString(body)).build(),
                HttpResponse.BodyHandlers.ofString());
        if (res.statusCode() == 200) lastMapping = new String[] {serviceType, control.toString()};
        return res.statusCode() == 200
                ? "UPnP opened port " + port + " (" + localIp + ")"
                : "UPnP refused (HTTP " + res.statusCode() + ") — forward " + port + " on the router";
    }

    private static URI discover() throws IOException {
        String search = "M-SEARCH * HTTP/1.1\r\nHOST: 239.255.255.250:1900\r\nMAN: \"ssdp:discover\"\r\nMX: 2\r\n"
                + "ST: urn:schemas-upnp-org:device:InternetGatewayDevice:1\r\n\r\n";
        try (DatagramSocket socket = new DatagramSocket()) {
            socket.setSoTimeout(2500);
            byte[] data = search.getBytes(StandardCharsets.UTF_8);
            socket.send(new DatagramPacket(data, data.length,
                    InetAddress.getByName("239.255.255.250"), 1900));
            byte[] buf = new byte[4096];
            DatagramPacket reply = new DatagramPacket(buf, buf.length);
            socket.receive(reply);
            Matcher m = LOCATION.matcher(new String(reply.getData(), 0, reply.getLength(), StandardCharsets.UTF_8));
            return m.find() ? URI.create(m.group(1).trim()) : null;
        } catch (java.net.SocketTimeoutException e) {
            return null;
        }
    }

    private static String localAddressTowards(String host) throws IOException {
        // UDP connect only picks the route; nothing is sent, so it works even when the router's port 80 is closed.
        try (DatagramSocket socket = new DatagramSocket()) {
            socket.connect(new InetSocketAddress(host, 1900));
            return socket.getLocalAddress().getHostAddress();
        }
    }
}
