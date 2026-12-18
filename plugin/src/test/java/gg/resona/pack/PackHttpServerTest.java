package gg.resona.pack;

import gg.resona.pack.http.PackHttpServer;
import gg.resona.pack.http.PackRouter;
import gg.resona.pack.source.PackDigest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Clock;
import java.time.Duration;
import java.util.Random;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The real HTTP stack on an ephemeral loopback port. */
class PackHttpServerTest {

    private final HttpClient client = HttpClient.newBuilder().proxy(HttpClient.Builder.NO_PROXY).connectTimeout(Duration.ofSeconds(5)).build();
    private PackHttpServer server;

    private PackRouter.Served start(int rate) throws Exception {
        byte[] data = new byte[200_000];
        new Random(1).nextBytes(data);
        String sha = PackDigest.sha1Hex(data);
        PackRouter router = new PackRouter();
        PackRouter.Served served = new PackRouter.Served(PackRouter.pathFor("resona-pack", sha), sha, data);
        router.publish(served, System.currentTimeMillis(), 0);
        server = new PackHttpServer(router, Logger.getLogger("test"), Clock.systemUTC());
        server.start(new PackHttpServer.Settings("127.0.0.1", 0, 2, 4, rate, 60_000));
        return served;
    }

    @AfterEach
    void stop() {
        if (server != null) server.stop();
    }

    private URI uri(String path) {
        return URI.create("http://127.0.0.1:" + server.port() + path);
    }

    private HttpResponse<byte[]> send(String method, String path) throws Exception {
        HttpRequest req = HttpRequest.newBuilder(uri(path)).method(method, HttpRequest.BodyPublishers.noBody()).timeout(Duration.ofSeconds(10)).build();
        return client.send(req, HttpResponse.BodyHandlers.ofByteArray());
    }

    @Test
    void getServesTheExactBytesWithZipHeaders() throws Exception {
        PackRouter.Served p = start(100);
        HttpResponse<byte[]> r = send("GET", p.path());
        assertEquals(200, r.statusCode());
        assertArrayEquals(p.data(), r.body());
        assertEquals(p.sha1(), PackDigest.sha1Hex(r.body()));
        assertEquals("application/zip", r.headers().firstValue("Content-Type").orElse(""));
        assertEquals(String.valueOf(p.data().length), r.headers().firstValue("Content-Length").orElse(""));
        assertEquals("\"" + p.sha1() + "\"", r.headers().firstValue("ETag").orElse(""));
        assertTrue(r.headers().firstValue("Cache-Control").orElse("").contains("immutable"));
        assertEquals(1, server.stats().served());
        assertEquals(p.data().length, server.stats().bytesSent());
    }

    @Test
    void headReturnsLengthWithoutBody() throws Exception {
        PackRouter.Served p = start(100);
        HttpResponse<byte[]> r = send("HEAD", p.path());
        assertEquals(200, r.statusCode());
        assertEquals(0, r.body().length);
        assertEquals(String.valueOf(p.data().length), r.headers().firstValue("Content-Length").orElse(""));
        assertEquals("application/zip", r.headers().firstValue("Content-Type").orElse(""));
    }

    @Test
    void otherPathsAndMethodsAreRefused() throws Exception {
        PackRouter.Served p = start(100);
        assertEquals(404, send("GET", "/").statusCode());
        assertEquals(404, send("GET", "/resona-pack/").statusCode());
        assertEquals(404, send("GET", "/resona-pack/../plugins").statusCode());
        assertEquals(404, send("GET", p.path() + "x").statusCode());
        HttpResponse<byte[]> post = send("POST", p.path());
        assertEquals(405, post.statusCode());
        assertEquals("GET, HEAD", post.headers().firstValue("Allow").orElse(""));
        assertEquals(0, post.body().length);
        // the query string is not part of the path
        assertEquals(200, send("GET", p.path() + "?v=1").statusCode());
    }

    @Test
    void conditionalRequestGets304() throws Exception {
        PackRouter.Served p = start(100);
        HttpRequest req = HttpRequest.newBuilder(uri(p.path())).header("If-None-Match", "\"" + p.sha1() + "\"").build();
        HttpResponse<byte[]> r = client.send(req, HttpResponse.BodyHandlers.ofByteArray());
        assertEquals(304, r.statusCode());
        assertEquals(0, r.body().length);
    }

    @Test
    void rateLimitAnswers429WithRetryAfter() throws Exception {
        PackRouter.Served p = start(2);
        assertEquals(200, send("HEAD", p.path()).statusCode());
        assertEquals(404, send("GET", "/nope").statusCode());
        HttpResponse<byte[]> r = send("GET", p.path());
        assertEquals(429, r.statusCode());
        long retry = Long.parseLong(r.headers().firstValue("Retry-After").orElse("0"));
        assertTrue(retry >= 1 && retry <= 30, "Retry-After " + retry);
        assertEquals(1, server.stats().rateLimited());
    }

    @Test
    void stopReleasesThePort() throws Exception {
        start(10);
        int port = server.port();
        assertTrue(port > 0);
        server.stop();
        assertEquals(-1, server.port());
        server = null;
    }
}
