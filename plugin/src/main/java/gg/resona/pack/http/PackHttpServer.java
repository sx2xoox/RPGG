package gg.resona.pack.http;

import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.time.Clock;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.LongAdder;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Minimal HTTP server ({@code com.sun.net.httpserver}) that serves only the routes of a {@link PackRouter}.
 *
 * <p>Every request first spends a token of its client address ({@link RateLimiter}; 429 + Retry-After when empty),
 * then is routed: 405 for methods other than GET/HEAD, 404 for any other path, otherwise the pack with
 * {@code Content-Type: application/zip}, exact {@code Content-Length}, a strong ETag (the SHA-1) and an immutable
 * cache policy (the path is content-addressed). GET transfers are capped overall and per address
 * ({@link TransferSlots}); a request over the cap waits up to {@link #QUEUE_WAIT_SECONDS} for a slot before it gets
 * 503 + Retry-After, so a join wave queues instead of failing (the client does not retry a failed download).
 * Requests run on virtual threads, so slow clients and queued requests never starve the others of handler threads.
 * Responses other than 200 have no body.
 */
public final class PackHttpServer {

    public record Settings(String bind, int port, int maxConcurrent, int maxPerAddress, int rateRequests, long rateWindowMillis) {
    }

    /** How long a GET over the transfer cap waits for a slot before it is answered 503. */
    static final long QUEUE_WAIT_SECONDS = 45;

    private static final int BACKLOG = 128;
    private static final long PRUNE_INTERVAL_MS = 60_000;

    private final PackRouter router;
    private final Logger log;
    private final Clock clock;
    private HttpServer server;
    private ExecutorService executor;
    private volatile TransferSlots slots = new TransferSlots(1, 1);
    private volatile RateLimiter limiter = new RateLimiter(1, 1);
    private volatile long lastPrune;

    private final LongAdder served = new LongAdder();
    private final LongAdder headServed = new LongAdder();
    private final LongAdder bytesSent = new LongAdder();
    private final LongAdder notFound = new LongAdder();
    private final LongAdder rateLimited = new LongAdder();
    private final LongAdder busy = new LongAdder();
    private final LongAdder aborted = new LongAdder();

    public PackHttpServer(PackRouter router, Logger log, Clock clock) {
        this.router = router;
        this.log = log;
        this.clock = clock;
    }

    /** Binds and starts. Throws when the address is unavailable; the server is then not running. */
    public synchronized void start(Settings s) throws IOException {
        stop();
        InetSocketAddress addr = s.bind() == null || s.bind().isBlank() || s.bind().equals("*")
                ? new InetSocketAddress(s.port())
                : new InetSocketAddress(InetAddress.getByName(s.bind().trim()), s.port());
        HttpServer srv = HttpServer.create(addr, BACKLOG);
        slots = new TransferSlots(Math.max(1, s.maxConcurrent()), Math.max(1, s.maxPerAddress()));
        limiter = new RateLimiter(Math.max(1, s.rateRequests()), Math.max(1, s.rateWindowMillis()));
        ExecutorService ex = Executors.newThreadPerTaskExecutor(Thread.ofVirtual().name("Resona-PackHttp-", 0).factory());
        srv.setExecutor(ex);
        srv.createContext("/", this::handle);
        srv.start();
        server = srv;
        executor = ex;
    }

    public synchronized void stop() {
        if (server != null) {
            server.stop(0);
            server = null;
        }
        if (executor != null) {
            executor.shutdownNow();
            try {
                executor.awaitTermination(2, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            executor = null;
        }
    }

    public synchronized boolean running() {
        return server != null;
    }

    /** Bound port (useful with port 0), -1 when stopped. */
    public synchronized int port() {
        return server == null ? -1 : server.getAddress().getPort();
    }

    public Stats stats() {
        return new Stats(served.sum(), headServed.sum(), bytesSent.sum(), notFound.sum(), rateLimited.sum(), busy.sum(),
                aborted.sum(), slots.free(), limiter.trackedKeys());
    }

    public record Stats(long served, long headServed, long bytesSent, long notFound, long rateLimited, long busy,
                        long aborted, int freeSlots, int trackedClients) {
    }

    // ------------------------------------------------------------------ request handling

    void handle(HttpExchange ex) {
        try (ex) {
            long now = clock.millis();
            maybePrune(now);
            String client = ex.getRemoteAddress() == null || ex.getRemoteAddress().getAddress() == null
                    ? "?" : ex.getRemoteAddress().getAddress().getHostAddress();
            Headers out = ex.getResponseHeaders();
            out.set("Server", "Resona");
            if (!limiter.tryAcquire(client, now)) {
                rateLimited.increment();
                out.set("Retry-After", Long.toString(Math.max(1, (limiter.retryAfterMillis(client, now) + 999) / 1000)));
                ex.sendResponseHeaders(429, -1);
                return;
            }
            PackRouter.Route route = router.route(ex.getRequestMethod(), ex.getRequestURI().getRawPath(), now);
            switch (route) {
                case PackRouter.MethodNotAllowed m -> {
                    out.set("Allow", "GET, HEAD");
                    ex.sendResponseHeaders(405, -1);
                }
                case PackRouter.NotFound n -> {
                    notFound.increment();
                    ex.sendResponseHeaders(404, -1);
                }
                case PackRouter.Serve serve -> serve(ex, out, serve, client);
            }
        } catch (IOException e) {
            // client went away mid-transfer; nothing to answer
            aborted.increment();
        } catch (RuntimeException e) {
            log.log(Level.WARNING, "Pack HTTP request failed", e);
        }
    }

    private void serve(HttpExchange ex, Headers out, PackRouter.Serve serve, String client) throws IOException {
        PackRouter.Served pack = serve.pack();
        String etag = "\"" + pack.sha1() + "\"";
        out.set("Content-Type", "application/zip");
        out.set("ETag", etag);
        out.set("Cache-Control", "public, max-age=31536000, immutable");
        out.set("X-Content-Type-Options", "nosniff");
        String inm = ex.getRequestHeaders().getFirst("If-None-Match");
        if (inm != null && (inm.trim().equals(etag) || inm.trim().equals("*"))) {
            ex.sendResponseHeaders(304, -1);
            return;
        }
        if (serve.head()) {
            out.set("Content-Length", Integer.toString(pack.data().length));
            ex.sendResponseHeaders(200, -1);
            headServed.increment();
            return;
        }
        TransferSlots s = slots;
        if (!s.acquire(client, QUEUE_WAIT_SECONDS, TimeUnit.SECONDS)) {
            busy.increment();
            out.set("Retry-After", "5");
            ex.sendResponseHeaders(503, -1);
            return;
        }
        try {
            byte[] data = pack.data();
            ex.sendResponseHeaders(200, data.length);
            try (OutputStream os = ex.getResponseBody()) {
                os.write(data);
            }
            served.increment();
            bytesSent.add(data.length);
        } finally {
            s.release(client);
        }
    }

    private void maybePrune(long now) {
        if (now - lastPrune < PRUNE_INTERVAL_MS) return;
        lastPrune = now;
        limiter.prune(now);
    }

}
