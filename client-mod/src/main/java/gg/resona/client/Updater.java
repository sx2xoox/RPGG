package gg.resona.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.fabricmc.loader.api.Version;
import net.fabricmc.loader.api.VersionParsingException;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerList;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.network.chat.Component;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.HexFormat;

/**
 * Keeps the installation current: at every start it reads the release manifest (tools/client/publish_mod.py), keeps
 * RESONA's address in the server list right, and puts a newer mod next to this one. Fabric starts the newest version
 * it finds, so the update is used from the next start, which then removes the old file (Windows locks the running one).
 */
final class Updater {

    private static final String BASE = System.getProperty("resona.update", "https://resona-client.pixlab.workers.dev/");
    private static final int MAX_BYTES = 20 << 20;
    private static final String PREFIX = "resona-client-";
    private static final String SERVER_NAME = "RESONA";

    /** Where to go once the title screen of this start shows; null = nowhere (any more). */
    private static String joinAddress;
    private static boolean titleSeen;

    /**
     * Every tick: takes the player from the first title screen straight to the server, once per start. Going anywhere
     * else first (settings, another server) cancels it, and leaving the server later ends at the title as usual.
     */
    static void joinOnce(Minecraft mc) {
        if (titleSeen && !(mc.gui.screen() instanceof TitleScreen)) {
            joinAddress = null;
            return;
        }
        if (mc.gui.overlay() != null || !(mc.gui.screen() instanceof TitleScreen title)) return;
        titleSeen = true;
        if (joinAddress == null) return;
        String address = joinAddress;
        joinAddress = null;
        ServerList list = new ServerList(mc);
        list.load();
        ServerData data = list.get(address);
        if (data == null) data = new ServerData(SERVER_NAME, address, ServerData.Type.OTHER);
        ConnectScreen.startConnecting(title, mc, ServerAddress.parseString(address), data, false, null);
    }

    private Updater() {
    }

    static void start(ModContainer self) {
        Path jar = self.getOrigin().getPaths().getFirst().toAbsolutePath();
        if (!jar.getFileName().toString().startsWith(PREFIX)) return; // a development run
        Thread.ofVirtual().name("resona-update").start(() -> {
            try {
                removeOld(jar, self.getMetadata().getVersion());
                run(jar, self.getMetadata().getVersion());
            } catch (IOException | RuntimeException e) {
                ResonaClient.LOG.info("No update check this time: {}", e.toString());
            } catch (Exception e) {
                ResonaClient.LOG.warn("Update check failed", e);
            }
        });
    }

    private static void run(Path jar, Version current) throws Exception {
        try (HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build()) {
            JsonObject m = JsonParser.parseString(new String(get(http, "manifest.json"), java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
            if (m.has("server")) {
                String address = m.get("server").getAsString();
                Minecraft mc = Minecraft.getInstance();
                mc.execute(() -> {
                    listServer(mc, address);
                    joinAddress = address;
                });
            }
            // another Minecraft version needs the installer again
            String game = FabricLoader.getInstance().getModContainer("minecraft").orElseThrow().getMetadata().getVersion().getFriendlyString();
            String version = m.get("version").getAsString();
            if (!m.get("minecraft").getAsString().equals(game) || Version.parse(version).compareTo(current) <= 0) return;
            Path target = jar.resolveSibling(PREFIX + version + ".jar");
            if (!Files.exists(target)) {
                byte[] data = get(http, m.get("file").getAsString());
                String sha = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(data));
                if (!sha.equals(m.get("sha256").getAsString())) throw new IOException("checksum of " + version + " does not match");
                Path part = Files.createTempFile(jar.getParent(), PREFIX, ".part");
                Files.write(part, data);
                Files.move(part, target, StandardCopyOption.ATOMIC_MOVE);
            }
            ResonaClient.LOG.info("RESONA mod {} is ready for the next start", version);
            Minecraft mc = Minecraft.getInstance();
            mc.execute(() -> SystemToast.add(mc.gui.toastManager(), new SystemToast.SystemToastId(8000L),
                    Component.translatable("resona_client.update.title", version), Component.translatable("resona_client.update.text")));
        }
    }

    private static byte[] get(HttpClient http, String file) throws IOException, InterruptedException {
        HttpResponse<java.io.InputStream> r = http.send(HttpRequest.newBuilder(URI.create(BASE).resolve(file))
                .timeout(Duration.ofSeconds(60)).header("User-Agent", "resona-client").build(), HttpResponse.BodyHandlers.ofInputStream());
        try (var in = r.body()) {
            if (r.statusCode() != 200) throw new IOException("status " + r.statusCode() + " for " + file);
            byte[] data = in.readNBytes(MAX_BYTES + 1);
            if (data.length > MAX_BYTES) throw new IOException(file + " is too large");
            return data;
        }
    }

    private static void removeOld(Path jar, Version current) throws IOException {
        try (DirectoryStream<Path> files = Files.newDirectoryStream(jar.getParent(), PREFIX + "*")) {
            for (Path f : files) {
                String n = f.getFileName().toString();
                if (f.equals(jar)) continue;
                try {
                    if (n.endsWith(".part") || n.endsWith(".jar") && Version.parse(n.substring(PREFIX.length(), n.length() - 4)).compareTo(current) < 0)
                        Files.deleteIfExists(f);
                } catch (VersionParsingException | IOException e) {
                    ResonaClient.LOG.info("Left {} in place: {}", n, e.toString());
                }
            }
        }
    }

    /** Adds RESONA to the server list, or corrects the address of the entry with that name. */
    private static void listServer(Minecraft mc, String address) {
        ServerList list = new ServerList(mc);
        list.load();
        for (int i = 0; i < list.size(); i++) {
            ServerData d = list.get(i);
            if (d.ip.equalsIgnoreCase(address)) return;
            if (d.name.equals(SERVER_NAME)) {
                d.ip = address;
                list.save();
                return;
            }
        }
        ServerData d = new ServerData(SERVER_NAME, address, ServerData.Type.OTHER);
        d.setResourcePackStatus(ServerData.ServerPackStatus.ENABLED); // the pack is required anyway: skip the question
        list.add(d, false);
        list.save();
    }
}
