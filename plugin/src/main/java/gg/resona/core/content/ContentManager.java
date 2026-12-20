package gg.resona.core.content;

import gg.resona.ResonaPlugin;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.logging.Level;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Loads data-driven content from {@code plugins/Resona/content/<dir>/*.yml}.
 *
 * <p>Each file holds top-level entries {@code <id>: {...}}. Ids are global within a content type and
 * must match {@link #ID_PATTERN}. Default files bundled in the jar are copied on first start and new
 * bundled files are added on later starts (existing files are never overwritten).
 *
 * <p>Load order: every registered type is parsed (in registration order), then every validator runs.
 * Validators perform cross-references between types (e.g. a quest objective naming a mob id).
 */
public final class ContentManager {

    public static final Pattern ID_PATTERN = Pattern.compile("[a-z0-9_]+(\\.[a-z0-9_]+)*");

    private record Binding<T>(String dir, ContentRegistry<T> registry, ContentParser<T> parser) {
    }

    private final ResonaPlugin plugin;
    private final ContentIssues issues = new ContentIssues();
    private final List<Binding<?>> bindings = new ArrayList<>();
    private final List<Consumer<ContentIssues>> validators = new ArrayList<>();
    private final Path root;

    public ContentManager(ResonaPlugin plugin) {
        this.plugin = plugin;
        this.root = plugin.getDataFolder().toPath().resolve("content");
    }

    public Path root() {
        return root;
    }

    public ContentIssues issues() {
        return issues;
    }

    /** Registers a content type. Call during module enable; loading happens in {@link #loadAll()}. */
    public <T> ContentRegistry<T> register(String dir, ContentParser<T> parser) {
        ContentRegistry<T> reg = new ContentRegistry<>(dir);
        bindings.add(new Binding<>(dir, reg, parser));
        return reg;
    }

    /** Registers a cross-reference validator executed after all types are parsed. */
    public void validator(Consumer<ContentIssues> validator) {
        validators.add(validator);
    }

    /**
     * Extracts the bundled content into the data folder and keeps it current across jar updates.
     *
     * <p>{@code content/.bundled.properties} records the SHA-1 of every file as last extracted. On start, a
     * bundled file is (re)written when it is missing, or when the copy on disk is still exactly what was extracted
     * last time (the owner did not edit it) and the jar now carries a different version. Files the owner edited
     * are kept and reported. Installs from before this manifest existed have no record: their whole content folder
     * is moved to {@code content.backup-<time>} once and replaced by the bundled content, so stale definitions
     * from an old jar cannot block a new one.
     */
    public void copyDefaults() {
        try {
            File jar = plugin.jarFile();
            if (jar == null || !jar.isFile()) {
                Files.createDirectories(root);
                return;
            }
            Path manifestFile = root.resolve(".bundled.properties");
            java.util.Properties manifest = new java.util.Properties();
            boolean legacy = Files.isDirectory(root) && !Files.exists(manifestFile) && hasYaml(root);
            if (legacy) {
                Path backup = root.resolveSibling("content.backup-" + System.currentTimeMillis());
                Files.move(root, backup);
                plugin.getLogger().warning("Content from an older version moved to " + backup.getFileName()
                        + "; the bundled content of this version is used. Copy back any files you had edited.");
            }
            Files.createDirectories(root);
            if (Files.exists(manifestFile)) {
                try (InputStream in = Files.newInputStream(manifestFile)) {
                    manifest.load(in);
                }
            }
            int updated = 0;
            List<String> kept = new java.util.ArrayList<>();
            try (JarFile jf = new JarFile(jar)) {
                Enumeration<JarEntry> en = jf.entries();
                while (en.hasMoreElements()) {
                    JarEntry e = en.nextElement();
                    if (e.isDirectory() || !e.getName().startsWith("content/")) continue;
                    byte[] data;
                    try (InputStream in = jf.getInputStream(e)) {
                        data = in.readAllBytes();
                    }
                    String key = e.getName();
                    String bundled = sha1(data);
                    Path target = plugin.getDataFolder().toPath().resolve(key);
                    if (Files.exists(target)) {
                        String onDisk = sha1(Files.readAllBytes(target));
                        if (onDisk.equals(bundled)) {
                            manifest.setProperty(key, bundled);
                            continue;
                        }
                        String extracted = manifest.getProperty(key);
                        if (extracted == null || !extracted.equals(onDisk)) {
                            kept.add(key); // edited by the owner: never overwritten
                            continue;
                        }
                        updated++;
                    }
                    Files.createDirectories(target.getParent());
                    Files.write(target, data);
                    manifest.setProperty(key, bundled);
                }
            }
            try (var out = Files.newOutputStream(manifestFile)) {
                manifest.store(out, "SHA-1 of bundled content as last extracted; do not edit");
            }
            if (updated > 0) plugin.getLogger().info("Content: " + updated + " file(s) updated to this version");
            if (!kept.isEmpty()) {
                plugin.getLogger().warning("Content: " + kept.size() + " edited file(s) kept instead of this version's"
                        + " copy (delete them to take the new one): " + String.join(", ", kept.subList(0, Math.min(10, kept.size())))
                        + (kept.size() > 10 ? ", ..." : ""));
            }
        } catch (IOException ex) {
            plugin.getLogger().log(Level.SEVERE, "Failed to copy default content", ex);
        }
    }

    private static boolean hasYaml(Path dir) throws IOException {
        try (Stream<Path> s = Files.walk(dir)) {
            return s.anyMatch(p -> p.toString().endsWith(".yml"));
        }
    }

    private static String sha1(byte[] data) {
        try {
            return java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-1").digest(data));
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Parses every registered type and runs validators. Returns the number of errors. */
    public long loadAll() {
        issues.clear();
        ContentContext ctx = new ContentContext(issues);
        for (Binding<?> b : bindings) {
            load(b, ctx);
        }
        for (Consumer<ContentIssues> v : validators) {
            try {
                v.accept(issues);
            } catch (Exception ex) {
                issues.error("validator", ex.toString());
                plugin.getLogger().log(Level.SEVERE, "Content validator failed", ex);
            }
        }
        return issues.errorCount();
    }

    private <T> void load(Binding<T> b, ContentContext ctx) {
        Map<String, T> parsed = new LinkedHashMap<>();
        Path dir = root.resolve(b.dir());
        if (!Files.isDirectory(dir)) {
            b.registry().replace(parsed);
            return;
        }
        List<Path> files;
        try (Stream<Path> s = Files.walk(dir)) {
            files = s.filter(p -> p.toString().endsWith(".yml")).sorted().toList();
        } catch (IOException e) {
            issues.error(b.dir(), "cannot list directory: " + e);
            return;
        }
        for (Path file : files) {
            String rel = root.relativize(file).toString().replace('\\', '/');
            ctx.setFile(rel);
            YamlConfiguration yaml = new YamlConfiguration();
            try {
                yaml.loadFromString(Files.readString(file, StandardCharsets.UTF_8));
            } catch (Exception e) {
                issues.error(rel, "YAML syntax error: " + e.getMessage());
                continue;
            }
            for (String id : yaml.getKeys(false)) {
                if (!ID_PATTERN.matcher(id).matches()) {
                    issues.error(rel + ":" + id, "invalid id (use lower_snake_case)");
                    continue;
                }
                ConfigurationSection sec = yaml.getConfigurationSection(id);
                if (sec == null) {
                    issues.error(rel + ":" + id, "entry must be a section");
                    continue;
                }
                if (parsed.containsKey(id)) {
                    issues.error(rel + ":" + id, "duplicate " + b.dir() + " id");
                    continue;
                }
                try {
                    T value = b.parser().parse(id, sec, ctx);
                    if (value != null) parsed.put(id, value);
                } catch (Exception e) {
                    issues.error(rel + ":" + id, "parse failed: " + e);
                    plugin.getLogger().log(Level.FINE, "parse failure", e);
                }
            }
        }
        b.registry().replace(parsed);
    }

    /**
     * Read-only lookup of the registry bound to {@code dir} (the first one if a directory is registered twice).
     * For cross-cutting tools (resource-pack reference checks, admin reports) that inspect several content
     * types; gameplay code should keep using the owning module's service.
     */
    public java.util.Optional<ContentRegistry<?>> registry(String dir) {
        for (Binding<?> b : bindings) {
            if (b.dir().equals(dir)) return java.util.Optional.of(b.registry());
        }
        return java.util.Optional.empty();
    }

    public Map<String, Integer> counts() {
        Map<String, Integer> m = new LinkedHashMap<>();
        for (Binding<?> b : bindings) m.put(b.dir(), b.registry().size());
        return m;
    }

    public void clearBindings() {
        bindings.clear();
        validators.clear();
    }
}
