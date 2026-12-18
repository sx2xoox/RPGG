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

    public void copyDefaults() {
        try {
            Files.createDirectories(root);
            File jar = plugin.jarFile();
            if (jar == null || !jar.isFile()) return;
            try (JarFile jf = new JarFile(jar)) {
                Enumeration<JarEntry> en = jf.entries();
                while (en.hasMoreElements()) {
                    JarEntry e = en.nextElement();
                    if (e.isDirectory() || !e.getName().startsWith("content/")) continue;
                    Path target = plugin.getDataFolder().toPath().resolve(e.getName());
                    if (Files.exists(target)) continue;
                    Files.createDirectories(target.getParent());
                    try (InputStream in = jf.getInputStream(e)) {
                        Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
                    }
                }
            }
        } catch (IOException ex) {
            plugin.getLogger().log(Level.SEVERE, "Failed to copy default content", ex);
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
