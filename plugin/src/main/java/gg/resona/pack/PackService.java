package gg.resona.pack;

import gg.resona.ResonaPlugin;
import gg.resona.core.text.Glyphs;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.pack.check.ManifestReport;
import gg.resona.pack.check.PackManifest;
import gg.resona.pack.check.PackReference;
import gg.resona.pack.delivery.DeliveryPolicy;
import gg.resona.pack.delivery.UrlResolver;
import gg.resona.pack.http.PackHttpServer;
import gg.resona.pack.http.PackRouter;
import gg.resona.pack.http.UpnpPortMapper;
import gg.resona.pack.source.PackArtifact;
import gg.resona.pack.source.PackSources;
import gg.resona.profile.PlayerSession;
import io.papermc.paper.connection.PlayerConfigurationConnection;
import net.kyori.adventure.resource.ResourcePackCallback;
import net.kyori.adventure.resource.ResourcePackInfo;
import net.kyori.adventure.resource.ResourcePackRequest;
import net.kyori.adventure.resource.ResourcePackStatus;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerKickEvent;
import org.bukkit.event.player.PlayerResourcePackStatusEvent;
import org.bukkit.scheduler.BukkitTask;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Resource pack delivery (docs/modules/pack.md).
 *
 * <p>Resolves the pack (bundled in the jar, a file, or an external URL with its SHA-1), serves hosted packs from an
 * embedded HTTP server, and offers the pack to every player: during the configuration phase (before the world
 * loads, so nothing renders without the pack) or, as a fallback, right after join. Answers decide what happens:
 * see {@link DeliveryPolicy}.
 *
 * <p>Other modules read {@link #state(Player)} / {@link #isLoaded(Player)} or the session attachment
 * {@link #LOADED_FLAG} ({@code pack.loaded}), and can defer pack-dependent UI with {@link #whenSettled}.
 * Answers given during the configuration phase are re-announced as {@link PlayerResourcePackStatusEvent} one tick
 * after join, so listeners of that event see the outcome no matter which phase delivered the pack.
 *
 * <p>Threading: {@link #configure} runs on the async configuration thread; everything else on the main thread.
 */
public final class PackService {

    /** Session flag: true while the player has a RESONA pack applied. Kept across character switches. */
    public static final PlayerSession.Attachment<Boolean> LOADED_FLAG = new PlayerSession.Attachment<>("pack.loaded", Boolean.class);

    /** Result of {@link #reload()}. {@code error} is null on success; {@code pushed} = players queued for the new pack. */
    public record ReloadResult(boolean ok, boolean changed, String oldSha1, String newSha1, String error, int pushed) {
    }

    /** A loaded, validated pack and its manifest, ready to be put in service. */
    private record Prepared(PackArtifact artifact, PackManifest manifest, boolean manifestFromEmbedded) {
    }

    /** One offer: the pack id is derived from the hash, so a new version is a new pack to the client. */
    record Offer(UUID id, URI uri, String sha1, long size) {
    }

    private final ResonaPlugin plugin;
    private final Logger log;
    private final Clock clock = Clock.systemUTC();
    private final PackRouter router = new PackRouter();
    private final PackHttpServer http;
    private final ConcurrentHashMap<UUID, Tracker> trackers = new ConcurrentHashMap<>();
    private final Map<String, Supplier<? extends Collection<PackReference>>> sources = new LinkedHashMap<>();
    /** Players waiting for an updated pack after a reload, in order (main thread). */
    private final Set<UUID> pushQueue = new LinkedHashSet<>();

    private volatile PackConfig config;
    private volatile PackArtifact artifact;
    private volatile PackManifest manifest = PackManifest.EMPTY;
    /** True when {@link #manifest} was read from the jar copy because the served pack is external. */
    private volatile boolean manifestFromEmbedded;
    /** Why players cannot get the pack right now; null when delivery works (or is switched off). */
    private volatile String problem;
    private volatile boolean warnedNoHost;
    private volatile String upnpResult = "UPnP not tried";
    /** Mirror base that was verified to serve the current pack hash; null = offer the embedded server. */
    private volatile String mirrorOk;
    private volatile String mirrorResult = "mirror not checked";
    private PackHttpServer.Settings httpSettings;
    private boolean replaying;
    private BukkitTask sweepTask;
    private BukkitTask upnpTask;
    private volatile CompletableFuture<ReloadResult> reloading;
    private volatile boolean stopped;

    public PackService(ResonaPlugin plugin) {
        this.plugin = plugin;
        this.log = plugin.getLogger();
        this.http = new PackHttpServer(router, log, clock);
    }

    // ------------------------------------------------------------------ lifecycle

    void start() {
        PackConfig cfg = loadConfig();
        config = cfg;
        try {
            install(cfg, prepare(cfg));
        } catch (IOException | RuntimeException e) {
            problem = e.getMessage();
            log.severe("Pack unavailable, players will not receive it: " + e.getMessage());
        }
        sweepTask = Bukkit.getScheduler().runTaskTimer(plugin, this::sweep, 20L, 20L);
        logSummary();
        for (Player p : Bukkit.getOnlinePlayers()) join(p);
    }

    void shutdown() {
        stopped = true;
        if (sweepTask != null) sweepTask.cancel();
        sweepTask = null;
        http.stop();
        router.clear();
        trackers.clear();
        pushQueue.clear();
    }

    /**
     * Re-reads {@code modules/pack.yml} and the pack. Reading, hashing and indexing the archive (several MB) runs on
     * an async thread; the result is put in service on the main thread, where the returned future completes. When
     * the hash changed, every online player is queued for the new version (sent in batches so the host is not
     * flooded); with the same hash, only players who were never offered a pack. A pack that fails to load leaves the
     * current one in service. A reload requested while one is running joins it.
     */
    public CompletableFuture<ReloadResult> reload() {
        CompletableFuture<ReloadResult> running = reloading;
        if (running != null && !running.isDone()) return running;
        CompletableFuture<ReloadResult> result = new CompletableFuture<>();
        reloading = result;
        PackConfig cfg = loadConfig();
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            Prepared next = null;
            Exception failure = null;
            try {
                next = prepare(cfg);
            } catch (IOException | RuntimeException e) {
                failure = e;
            }
            Prepared prepared = next;
            Exception error = failure;
            try {
                Bukkit.getScheduler().runTask(plugin, () -> result.complete(finishReload(cfg, prepared, error)));
            } catch (RuntimeException e) {
                // plugin disabled meanwhile
                result.complete(new ReloadResult(false, false, sha1(), sha1(), "plugin disabled", 0));
            }
        });
        return result;
    }

    /** Main thread: installs a prepared pack (or reports why it could not be prepared). */
    private ReloadResult finishReload(PackConfig cfg, Prepared next, Exception failure) {
        String old = artifact == null ? null : artifact.sha1();
        if (stopped) return new ReloadResult(false, false, old, old, "plugin disabled", 0);
        if (next == null) {
            String msg = failure == null ? "unknown error" : failure.getMessage();
            log.severe("Pack reload failed, keeping the current pack: " + msg);
            return new ReloadResult(false, false, old, old, msg, 0);
        }
        try {
            config = cfg;
            install(cfg, next);
        } catch (IOException e) {
            problem = e.getMessage();
            log.severe("Pack reload: " + e.getMessage());
            return new ReloadResult(false, false, old, next.artifact().sha1(), e.getMessage(), 0);
        }
        String sha1 = next.artifact().sha1();
        boolean changed = old == null || !old.equals(sha1);
        int queued = 0;
        if (problem == null && cfg.deliveryEnabled) {
            for (Player p : Bukkit.getOnlinePlayers()) {
                // a new version goes to everyone; the same version only to players who were never offered one
                // (they joined while delivery was off or the pack/port was broken)
                if (changed || state(p) == PackState.NONE) {
                    if (pushQueue.add(p.getUniqueId())) queued++;
                }
            }
        }
        logSummary();
        return new ReloadResult(true, changed, old, sha1, null, queued);
    }

    private PackConfig loadConfig() {
        return PackConfig.load(plugin.moduleConfig("pack"), msg -> log.warning("modules/pack.yml: " + msg));
    }

    /** Loads and validates the configured pack without touching the one in service. */
    private Prepared prepare(PackConfig cfg) throws IOException {
        PackArtifact a = PackSources.load(cfg, plugin::getResource, plugin.getDataFolder().toPath());
        if (a.hosted()) {
            PackManifest m = PackManifest.read(a.data());
            if (!m.hasMcmeta()) throw new IOException(a.location() + " is not a resource pack (no pack.mcmeta at the root)");
            return new Prepared(a, m, false);
        }
        byte[] copy = PackSources.embeddedOrNull(plugin::getResource);
        return new Prepared(a, copy == null ? PackManifest.EMPTY : PackManifest.read(copy), copy != null);
    }

    /** Makes the prepared pack the one in service: manifest, HTTP server, router. */
    private void install(PackConfig cfg, Prepared prepared) throws IOException {
        PackArtifact a = prepared.artifact();
        artifact = a;
        manifest = prepared.manifest();
        manifestFromEmbedded = prepared.manifestFromEmbedded();
        warnedNoHost = false;
        problem = null;
        if (!cfg.deliveryEnabled || !a.hosted()) {
            stopHosting();
            return;
        }
        if (!cfg.hostEnabled) {
            stopHosting();
            problem = "host.enabled is false but source.mode is " + cfg.sourceMode.name().toLowerCase(java.util.Locale.ROOT)
                    + "; only source.mode url works without the embedded HTTP server";
            log.severe("Pack: " + problem);
            return;
        }
        int port = cfg.port(Bukkit.getPort());
        PackHttpServer.Settings s = new PackHttpServer.Settings(cfg.hostBind, port, cfg.hostMaxConcurrent,
                cfg.hostMaxPerAddress, cfg.rateRequests, cfg.rateWindowSeconds * 1000L);
        if (!http.running() || !s.equals(httpSettings)) {
            try {
                http.start(s);
                httpSettings = s;
            } catch (IOException e) {
                httpSettings = null;
                router.clear();
                throw new IOException("cannot listen on " + cfg.hostBind + ":" + port + " (" + e.getMessage()
                        + "); set host.port in modules/pack.yml to a free port", e);
            }
        }
        router.publish(new PackRouter.Served(PackRouter.pathFor(cfg.hostPath, a.sha1()), a.sha1(), a.data()),
                clock.millis(), cfg.graceSeconds * 1000L);
        checkMirror(cfg, PackRouter.pathFor(cfg.hostPath, a.sha1()), a.size());
        if (cfg.hostUpnp && cfg.hostPublicUrl.isEmpty() && cfg.hostMirrorUrl.isEmpty()) {
            upnpResult = "UPnP trying";
            UpnpPortMapper.mapAsync(port).thenAccept(result -> {
                upnpResult = result;
                log.info("Pack: " + result);
            });
            // Renew the finite lease before it runs out (async: the SOAP calls block for seconds).
            if (upnpTask != null) upnpTask.cancel();
            long every = (UpnpPortMapper.LEASE_SECONDS - 600) * 20L;
            upnpTask = Bukkit.getScheduler().runTaskTimerAsynchronously(plugin,
                    () -> UpnpPortMapper.mapAsync(port).thenAccept(r -> upnpResult = r), every, every);
        } else {
            upnpResult = cfg.hostPublicUrl.isEmpty() ? "UPnP off" : "public-url in use";
        }
    }

    private void stopHosting() {
        if (upnpTask != null) {
            upnpTask.cancel();
            upnpTask = null;
        }
        if (http.running() && !"UPnP off".equals(upnpResult)) {
            int port = http.port();
            UpnpPortMapper.unmap(port);
        }
        http.stop();
        httpSettings = null;
        router.clear();
    }

    private void logSummary() {
        PackConfig cfg = config;
        PackArtifact a = artifact;
        if (a == null) return;
        String where = switch (a.origin()) {
            case EMBEDDED -> "bundled " + PackConfig.EMBEDDED_RESOURCE;
            case FILE -> "file " + a.location();
            case URL -> "external " + a.location();
        };
        String serving;
        if (!cfg.deliveryEnabled) serving = "delivery off";
        else if (problem != null) serving = "unavailable";
        else if (a.hosted()) serving = (cfg.hostPublicUrl.isEmpty()
                ? "http://<connect host>:" + http.port() + PackRouter.pathFor(cfg.hostPath, a.sha1())
                : UrlResolver.resolve(cfg.hostPublicUrl, null, "", http.port(), PackRouter.pathFor(cfg.hostPath, a.sha1())).toString())
                + " (listening on " + (cfg.hostBind.isBlank() ? "*" : cfg.hostBind) + ":" + http.port() + ")";
        else serving = "CDN";
        log.info(String.format("Pack: %s, %s, sha1 %s, %s; %s, %s enforcement; %d item models, %d glyphs",
                where, PackSources.bytes(a.size()), a.sha1(), serving,
                cfg.phase == PackConfig.Phase.CONFIGURATION ? "sent during configuration" : "sent after join",
                cfg.enforce ? "strict" : "soft", manifest.itemModels().size(), Glyphs.names().size()));
        if (Bukkit.getServer().getServerResourcePack() != null && cfg.deliveryEnabled) {
            log.warning("server.properties also defines resource-pack; clients receive both packs. Clear resource-pack there.");
        }
    }

    // ------------------------------------------------------------------ public API

    public PackConfig config() {
        return config;
    }

    /** The pack in service, if any. */
    public Optional<PackArtifact> artifact() {
        return Optional.ofNullable(artifact);
    }

    /** SHA-1 of the pack in service, or null. */
    public String sha1() {
        PackArtifact a = artifact;
        return a == null ? null : a.sha1();
    }

    /** Contents of the pack players download (for URL packs: the copy bundled in the jar, see {@link #manifestFromEmbedded()}). */
    public PackManifest manifest() {
        return manifest;
    }

    public boolean manifestFromEmbedded() {
        return manifestFromEmbedded;
    }

    /** Whether the pack in service has item model {@code id} ({@code ns:path}, bare paths mean {@code resona:}). */
    public boolean hasItemModel(String id) {
        return id != null && manifest.itemModels().contains(PackReference.model(id, "").id());
    }

    /** Whether players can currently be sent the pack. */
    public boolean available() {
        return config.deliveryEnabled && artifact != null && problem == null;
    }

    /** Why delivery is unavailable, or null. */
    public String problem() {
        return problem;
    }

    public PackState state(Player p) {
        Tracker t = trackers.get(p.getUniqueId());
        return t == null ? PackState.NONE : t.state;
    }

    /** True while the player has a RESONA pack applied (also while an updated version downloads). */
    public boolean isLoaded(Player p) {
        Tracker t = trackers.get(p.getUniqueId());
        return t != null && loadedFlag(t);
    }

    /**
     * Runs {@code action} on the main thread once the player's pack question is settled: with {@link PackState#LOADED},
     * {@link PackState#DECLINED}/{@link PackState#FAILED} (soft enforcement), or immediately with the current state when
     * nothing is pending (already loaded, delivery off, pack unavailable). Dropped if the player leaves first.
     */
    public void whenSettled(Player p, Consumer<PackState> action) {
        Tracker t = trackers.get(p.getUniqueId());
        if (t == null || !(t.state.waiting() || t.sendScheduled) || !available()) {
            action.accept(t == null ? PackState.NONE : t.state);
            return;
        }
        t.waiters.add(action);
    }

    /** Download URL a given player receives, if the pack can be offered. */
    public Optional<URI> url(Player p) {
        Offer o = offer(virtualHost(p), false);
        return o == null ? Optional.empty() : Optional.of(o.uri());
    }

    /** Download URL a client connecting through {@code host} would get; never logs. */
    public Optional<URI> url(String host) {
        Offer o = offer(host, false);
        return o == null ? Optional.empty() : Optional.of(o.uri());
    }

    public PackHttpServer.Stats httpStats() {
        return http.stats();
    }

    public boolean hosting() {
        return http.running();
    }

    /** Port the embedded server listens on, -1 when it is not running. */
    public int httpPort() {
        return http.port();
    }

    /**
     * Asks the mirror (async) whether it serves exactly this pack (same path, same size). Only then is it offered:
     * a jar built after the last upload, or no network, falls back to the embedded server instead of a 404.
     */
    private void checkMirror(PackConfig cfg, String path, long size) {
        mirrorOk = null;
        checkMirror(cfg, path, size, 0);
    }

    /** Pause before asking a mirror again that did not answer: one bad moment at start-up must not last until the next restart. */
    static long mirrorRetryTicks(int tries) {
        return 20L * Math.min(300, 15L << Math.min(tries, 5));
    }

    private void checkMirror(PackConfig cfg, String path, long size, int tries) {
        if (!cfg.hostPublicUrl.isEmpty() || cfg.hostMirrorUrl.isEmpty()) {
            mirrorResult = cfg.hostPublicUrl.isEmpty() ? "mirror off" : "public-url in use";
            return;
        }
        String base = cfg.hostMirrorUrl.replaceAll("/+$", "");
        URI uri = URI.create(base + path);
        if (tries == 0) mirrorResult = "mirror checking " + uri;
        java.net.http.HttpClient.newBuilder().connectTimeout(java.time.Duration.ofSeconds(5))
                .followRedirects(java.net.http.HttpClient.Redirect.NORMAL).build()
                .sendAsync(java.net.http.HttpRequest.newBuilder(uri).timeout(java.time.Duration.ofSeconds(8))
                        .method("HEAD", java.net.http.HttpRequest.BodyPublishers.noBody()).build(),
                        java.net.http.HttpResponse.BodyHandlers.discarding())
                .whenComplete((res, err) -> {
                    PackArtifact now = artifact;
                    // replaced or stopped while asking: the answer is about a pack no longer in service
                    if (stopped || config != cfg || now == null || !PackRouter.pathFor(cfg.hostPath, now.sha1()).equals(path)) return;
                    String before = mirrorResult;
                    if (err != null) {
                        mirrorResult = "mirror unreachable (" + err.getClass().getSimpleName() + "); offering the embedded server";
                    } else if (res.statusCode() != 200) {
                        mirrorResult = "mirror has no copy of this pack (HTTP " + res.statusCode() + "); offering the embedded server";
                    } else {
                        long len = res.headers().firstValueAsLong("content-length").orElse(-1);
                        if (len >= 0 && size >= 0 && len != size) {
                            mirrorResult = "mirror copy differs in size; offering the embedded server";
                        } else {
                            mirrorOk = base;
                            mirrorResult = "mirror " + uri;
                        }
                    }
                    if (tries == 0 || !mirrorResult.equals(before)) log.info("Pack: " + mirrorResult);
                    if (mirrorOk == null) {
                        try {
                            Bukkit.getScheduler().runTaskLaterAsynchronously(plugin, () -> {
                                if (!stopped && config == cfg) checkMirror(cfg, path, size, tries + 1);
                            }, mirrorRetryTicks(tries));
                        } catch (RuntimeException e) {
                            // plugin disabled meanwhile
                        }
                    }
                });
    }

    public String mirrorResult() {
        return mirrorResult;
    }

    /** Last UPnP port-mapping result, for {@code /rpgpack} status. */
    public String upnpResult() {
        return upnpResult;
    }

    /** Players per state (online only). */
    public Map<PackState, Integer> counts() {
        Map<PackState, Integer> m = new java.util.EnumMap<>(PackState.class);
        for (Player p : Bukkit.getOnlinePlayers()) m.merge(state(p), 1, Integer::sum);
        return m;
    }

    /**
     * Sends the current pack to an online player now (replacing any server pack they have). False when the pack
     * cannot be offered.
     */
    public boolean send(Player p) {
        Offer o = offer(virtualHost(p));
        if (o == null) return false;
        Tracker t = trackers.computeIfAbsent(p.getUniqueId(), id -> new Tracker(id));
        t.joined = true;
        t.offered(o.id(), true, clock.millis());
        mirror(p, t);
        boolean required = enforce(p.getName(), p.getUniqueId());
        p.sendResourcePacks(request(o, required, ResourcePackCallback.noOp()));
        log.info("Pack: offered to " + p.getName() + " via " + o.uri());
        return true;
    }

    /**
     * Player-requested resend (soft mode: a player who declined changes their mind). Rate limited per player.
     *
     * @return seconds to wait, 0 when sent, -1 when the pack cannot be offered
     */
    public long resendFor(Player p) {
        Tracker t = trackers.computeIfAbsent(p.getUniqueId(), id -> new Tracker(id));
        long now = clock.millis();
        long wait = t.lastSelfResend + config.resendCooldownSeconds * 1000L - now;
        if (wait > 0) return (wait + 999) / 1000;
        if (!send(p)) return -1;
        t.lastSelfResend = now;
        return 0;
    }

    /**
     * Adds a provider of pack references for {@code /rpgpack check}. Providers run on the main thread after content
     * has loaded; a provider registered again under the same id replaces the old one.
     */
    public void addReferenceSource(String id, Supplier<? extends Collection<PackReference>> source) {
        sources.put(id, source);
    }

    /** Compares every registered reference with the pack in service and the glyph table. Main thread. */
    public ManifestReport check() {
        List<PackReference> refs = new ArrayList<>();
        for (var e : sources.entrySet()) {
            try {
                Collection<PackReference> c = e.getValue().get();
                if (c != null) refs.addAll(c);
            } catch (RuntimeException ex) {
                log.log(Level.WARNING, "Pack reference source '" + e.getKey() + "' failed", ex);
            }
        }
        return ManifestReport.compare(manifest, Glyphs.names(), refs);
    }

    // ------------------------------------------------------------------ offers

    static UUID packId(String sha1) {
        return UUID.nameUUIDFromBytes(("resona-pack:" + sha1).getBytes(StandardCharsets.UTF_8));
    }

    private Offer offer(String virtualHost) {
        return offer(virtualHost, true);
    }

    /** @param warn log once when no host name is known (only for real deliveries, not admin queries) */
    private Offer offer(String virtualHost, boolean warn) {
        PackConfig cfg = config;
        PackArtifact a = artifact;
        if (cfg == null || a == null || !cfg.deliveryEnabled || problem != null) return null;
        if (!a.hosted()) return new Offer(packId(a.sha1()), URI.create(cfg.sourceUrl), a.sha1(), a.size());
        PackRouter.Served served = router.current();
        if (served == null || !http.running()) return null;
        String base = !cfg.hostPublicUrl.isEmpty() ? cfg.hostPublicUrl : mirrorOk != null ? mirrorOk : "";
        URI uri = UrlResolver.resolve(base, virtualHost, Bukkit.getIp(), http.port(), served.path());
        if (uri == null) {
            // Some clients send no handshake host (quick-play, IP-literal joins). Offering nothing would
            // silently bypass strict enforcement and leave the player without the pack, so fall back to
            // this machine's own address: reachable from the same PC and from the LAN.
            uri = UrlResolver.resolve("", localHostAddress(), null, http.port(), served.path());
            if (uri != null && warn && !warnedNoHost) {
                warnedNoHost = true;
                log.warning("Pack: client sent no host name; offering the pack via " + uri.getHost()
                        + " (set host.public-url for external players)");
            }
        }
        if (uri == null) {
            if (warn && !warnedNoHost) {
                warnedNoHost = true;
                log.warning("Pack: no host name for the download URL (client sent none, server-ip empty); set host.public-url");
            }
            return null;
        }
        return new Offer(packId(a.sha1()), uri, a.sha1(), a.size());
    }

    private ResourcePackRequest request(Offer o, boolean enforce, ResourcePackCallback callback) {
        // A client-side "required" pack disconnects the player itself when the download fails, before any
        // server policy runs. When download failure is soft the offer must be optional on the wire; the
        // prompt still says the pack is needed, and declining is still enforced by DeliveryPolicy.
        boolean required = enforce && !config.downloadFailureSoft;
        Component size = o.size() < 0 ? Component.empty() : Messages.get("pack.prompt.size", Text.ph("size", PackSources.bytes(o.size())));
        return ResourcePackRequest.resourcePackRequest()
                .packs(ResourcePackInfo.resourcePackInfo(o.id(), o.uri(), o.sha1()))
                .required(required)
                .replace(true)
                .prompt(Messages.get(enforce ? "pack.prompt.required" : "pack.prompt.optional", Text.ph("size", size)))
                .callback(callback)
                .build();
    }

    private static volatile String localHost;

    /** This machine's LAN address (or loopback), for clients that sent no handshake host. */
    private static String localHostAddress() {
        String cached = localHost;
        if (cached != null) return cached;
        // A private LAN address reaches same-PC and LAN clients. Without one (public IP only, or a
        // container), loopback is the best guess: the client that sent no host is most likely local.
        String found = "::1";
        try {
            var interfaces = java.net.NetworkInterface.getNetworkInterfaces();
            while (interfaces.hasMoreElements()) {
                var ni = interfaces.nextElement();
                if (!ni.isUp() || ni.isLoopback()) continue;
                var addrs = ni.getInetAddresses();
                while (addrs.hasMoreElements()) {
                    var addr = addrs.nextElement();
                    if (addr instanceof java.net.Inet4Address && addr.isSiteLocalAddress()) {
                        found = addr.getHostAddress();
                        interfaces = java.util.Collections.emptyEnumeration();
                        break;
                    }
                }
            }
        } catch (java.net.SocketException ignored) {
            // keep loopback
        }
        localHost = found;
        return found;
    }

    private static String virtualHost(Player p) {
        InetSocketAddress vh = p.getConnection().getVirtualHost();
        return vh == null ? null : vh.getHostString();
    }

    private boolean enforce(String name, UUID uuid) {
        PackConfig cfg = config;
        return cfg.enforce && !cfg.isExempt(name, uuid);
    }

    // ------------------------------------------------------------------ configuration phase (async thread)

    /**
     * Offers the pack while the connection is held in the configuration phase and waits for the final answer, so the
     * player enters the world with the pack applied. Strict enforcement disconnects here; otherwise the outcome is
     * stored and applied at join.
     */
    void configure(PlayerConfigurationConnection c) {
        PackConfig cfg = config;
        if (cfg == null || cfg.phase != PackConfig.Phase.CONFIGURATION) return;
        if (c.getProfile().getId() == null) return;
        UUID uuid = c.getProfile().getId();
        String name = c.getProfile().getName();
        // exempt connections (test bots that never answer) are not held here; they get the optional offer after join
        if (cfg.isExempt(name, uuid)) return;
        InetSocketAddress vh = c.getVirtualHost();
        Offer o = offer(vh == null ? null : vh.getHostString());
        if (o == null) return;
        // always offered, also on reconfiguration: a client that already has this version answers from its cache
        Tracker t = trackers.computeIfAbsent(uuid, id -> new Tracker(id));
        boolean required = enforce(name, uuid);
        CompletableFuture<ResourcePackStatus> done = new CompletableFuture<>();
        t.offered(o.id(), false, clock.millis());
        c.getAudience().sendResourcePacks(request(o, required, (id, status, audience) -> {
            if (!o.id().equals(id)) return;
            if (status == ResourcePackStatus.ACCEPTED) t.state = PackState.ACCEPTED;
            else if (status == ResourcePackStatus.DOWNLOADED) t.state = PackState.DOWNLOADED;
            else done.complete(status);
        }));
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(cfg.timeoutSeconds);
        ResourcePackStatus result = null;
        while (c.isConnected() && System.nanoTime() < deadline) {
            try {
                result = done.get(250, TimeUnit.MILLISECONDS);
                break;
            } catch (TimeoutException ignored) {
                // keep waiting while connected
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            } catch (ExecutionException e) {
                break;
            }
        }
        if (!c.isConnected()) {
            trackers.remove(uuid, t);
            return;
        }
        DeliveryPolicy.Decision d = result == null ? DeliveryPolicy.timeout(required, cfg.downloadFailureSoft)
                : DeliveryPolicy.decide(result, required, cfg.downloadFailureSoft);
        if (d.reaction() == DeliveryPolicy.Reaction.DISCONNECT || d.reaction() == DeliveryPolicy.Reaction.NOTIFY) {
            log.warning("Pack: " + name + " outcome " + (result == null ? "TIMEOUT" : result) + " for " + o.uri()
                    + " -> " + d.reaction() + " (" + d.reason() + ")");
        }
        switch (d.reaction()) {
            case LOADED -> {
                t.state = PackState.LOADED;
                t.hadPack = true;
                t.configOutcome = result;
            }
            case DISCONNECT -> {
                t.state = d.state();
                trackers.remove(uuid, t);
                c.disconnect(Messages.get("pack.kick." + d.reason()));
            }
            case NOTIFY -> {
                t.state = d.state();
                t.hadPack = false;
                t.configOutcome = result == null ? ResourcePackStatus.FAILED_DOWNLOAD : result;
                t.pendingNotice = d.reason();
            }
            case PROGRESS, IGNORE -> t.state = PackState.NONE; // discarded offer: the join fallback sends again
        }
    }

    // ------------------------------------------------------------------ main-thread events

    void join(Player p) {
        Tracker t = trackers.computeIfAbsent(p.getUniqueId(), id -> new Tracker(id));
        t.joined = true;
        mirror(p, t);
        ResourcePackStatus outcome = t.configOutcome;
        String notice = t.pendingNotice;
        t.configOutcome = null;
        t.pendingNotice = null;
        UUID offerId = t.offerId;
        if (outcome != null || notice != null) {
            // one tick later: every module's join handler (the HUD's included) has run by then
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (!p.isOnline()) return;
                if (outcome != null && offerId != null) replay(p, offerId, outcome);
                if (notice != null) Messages.send(p, "pack.notice." + notice);
            });
        }
        if (t.state == PackState.NONE && available() && !t.sendScheduled) {
            t.sendScheduled = true;
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                t.sendScheduled = false;
                if (!p.isOnline() || trackers.get(p.getUniqueId()) != t) return;
                if (t.state == PackState.NONE) {
                    if (!send(p)) settle(p, t);
                } else if (!t.state.waiting()) {
                    settle(p, t);
                }
            }, Math.max(1, config.joinDelayTicks));
        }
    }

    void quit(Player p) {
        Tracker t = trackers.remove(p.getUniqueId());
        if (t != null) t.waiters.clear();
        pushQueue.remove(p.getUniqueId());
    }

    /** A connection closed; forget trackers of players who never reached the world. */
    void connectionClosed(UUID uuid) {
        trackers.computeIfPresent(uuid, (k, t) -> t.joined ? t : null);
    }

    void characterLoaded(PlayerSession s) {
        Tracker t = trackers.get(s.uuid());
        s.attach(LOADED_FLAG, t != null && loadedFlag(t));
    }

    void status(Player p, UUID id, PlayerResourcePackStatusEvent.Status status) {
        if (replaying) return;
        Tracker t = trackers.get(p.getUniqueId());
        if (t == null || !id.equals(t.offerId) || !t.inGame) return;
        ResourcePackStatus s = DeliveryPolicy.fromBukkit(status);
        apply(p, t, DeliveryPolicy.decide(s, enforce(p.getName(), p.getUniqueId()), config.downloadFailureSoft));
    }

    private void apply(Player p, Tracker t, DeliveryPolicy.Decision d) {
        switch (d.reaction()) {
            case IGNORE -> {
                return;
            }
            case PROGRESS -> t.state = d.state();
            case LOADED -> {
                t.state = PackState.LOADED;
                t.hadPack = true;
            }
            case DISCONNECT -> {
                t.state = d.state();
                t.hadPack = false;
                p.kick(Messages.get("pack.kick." + d.reason()), PlayerKickEvent.Cause.RESOURCE_PACK_REJECTION);
                return;
            }
            case NOTIFY -> {
                t.state = d.state();
                t.hadPack = false;
                Messages.send(p, "pack.notice." + d.reason());
            }
        }
        mirror(p, t);
        if (!t.state.waiting()) settle(p, t);
    }

    /** Runs the {@link #whenSettled} callbacks queued for this player. */
    private void settle(Player p, Tracker t) {
        if (t.waiters.isEmpty()) return;
        List<Consumer<PackState>> run = new ArrayList<>(t.waiters);
        t.waiters.clear();
        for (Consumer<PackState> c : run) {
            try {
                c.accept(t.state);
            } catch (RuntimeException ex) {
                log.log(Level.SEVERE, "Pack waiter failed for " + p.getName(), ex);
            }
        }
    }

    /** Re-announces a configuration-phase answer to Bukkit listeners. */
    private void replay(Player p, UUID offerId, ResourcePackStatus outcome) {
        replaying = true;
        try {
            new PlayerResourcePackStatusEvent(p, offerId, DeliveryPolicy.toBukkit(outcome)).callEvent();
        } finally {
            replaying = false;
        }
    }

    /** Once a second: in-game offers that got no final answer in time, and the post-reload push queue. */
    private void sweep() {
        PackConfig cfg = config;
        long now = clock.millis();
        long timeout = cfg.timeoutSeconds * 1000L;
        for (Tracker t : trackers.values()) {
            if (!t.inGame || !t.state.waiting() || now - t.sentAt < timeout) continue;
            Player p = Bukkit.getPlayer(t.player);
            if (p != null) apply(p, t, DeliveryPolicy.timeout(enforce(p.getName(), p.getUniqueId()), cfg.downloadFailureSoft));
        }
        var it = pushQueue.iterator();
        for (int i = 0; i < cfg.reloadPushPerSecond && it.hasNext(); i++) {
            Player p = Bukkit.getPlayer(it.next());
            it.remove();
            if (p != null && send(p)) Messages.send(p, "pack.notice.updated");
        }
    }

    private void mirror(Player p, Tracker t) {
        PlayerSession s = plugin.sessions().get(p);
        if (s != null) s.attach(LOADED_FLAG, loadedFlag(t));
    }

    private static boolean loadedFlag(Tracker t) {
        return t.state == PackState.LOADED || (t.hadPack && t.state.waiting());
    }
}
