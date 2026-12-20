package gg.resona.pack.http;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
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

    private UpnpPortMapper() {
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
                <NewLeaseDuration>0</NewLeaseDuration>
                </u:AddPortMapping></s:Body></s:Envelope>""".formatted(serviceType, port, port, localIp);
        HttpResponse<String> res = http.send(HttpRequest.newBuilder(control).timeout(Duration.ofSeconds(3))
                        .header("Content-Type", "text/xml; charset=\"utf-8\"")
                        .header("SOAPAction", "\"" + serviceType + "#AddPortMapping\"")
                        .POST(HttpRequest.BodyPublishers.ofString(body)).build(),
                HttpResponse.BodyHandlers.ofString());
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
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(host, 80), 2000);
            return socket.getLocalAddress().getHostAddress();
        }
    }
}
