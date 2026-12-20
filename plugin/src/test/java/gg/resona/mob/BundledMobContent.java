package gg.resona.mob;

import gg.resona.core.content.ContentContext;
import gg.resona.core.content.ContentIssues;
import gg.resona.core.content.ContentManager;
import gg.resona.core.content.ContentParser;
import gg.resona.mob.content.MobAffixParser;
import gg.resona.mob.content.MobContentValidator;
import gg.resona.mob.content.MobParser;
import gg.resona.mob.content.SpawnGroupParser;
import gg.resona.mob.model.MobAffixDef;
import gg.resona.mob.model.MobDef;
import gg.resona.mob.model.SpawnGroupDef;
import net.kyori.adventure.key.Key;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Parses the bundled mob content with the plugin's own parsers and validator. Cross references into other modules
 * (loot tables, items, status effects) are resolved against their bundled YAML ids; registry lookups that need a
 * running server (sounds, biomes, worlds) are accepted.
 */
final class BundledMobContent {

    static final Path ROOT = Path.of("src/main/resources/content");
    static final Path CONFIG = Path.of("src/main/resources/modules/mob.yml");
    static final Path PACK = Path.of("src/main/resources/pack/resona-pack.zip");
    /** Sound events of the bundled resource pack ({@code resona:mob.<family>.<event>} voices). */
    static final Set<String> PACK_SOUNDS = packSounds();

    final ContentIssues issues = new ContentIssues();
    final Map<String, MobDef> mobs;
    final Map<String, MobAffixDef> affixes;
    final Map<String, SpawnGroupDef> groups;
    final YamlConfiguration config = new YamlConfiguration();

    private static BundledMobContent cached;

    static synchronized BundledMobContent get() {
        if (cached == null) cached = new BundledMobContent();
        return cached;
    }

    private BundledMobContent() {
        try {
            config.loadFromString(Files.readString(CONFIG, StandardCharsets.UTF_8));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
        ContentContext ctx = new ContentContext(issues);
        mobs = load("mobs", new MobParser(BundledMobContent::materialExists), ctx);
        affixes = load("mob_affixes", new MobAffixParser(), ctx);
        groups = load("spawn_groups", new SpawnGroupParser(), ctx);
        Set<String> lootTables = ids("loot_tables");
        Set<String> items = ids("items");
        Set<String> effects = ids("status_effects");
        Set<String> zones = config.getConfigurationSection("zones.rings").getKeys(false);
        MobContentValidator.validate(mobs, affixes, groups, new MobContentValidator.Refs() {
            @Override
            public boolean lootTable(String id) {
                return lootTables.contains(id);
            }

            @Override
            public boolean item(String id) {
                return items.contains(id);
            }

            @Override
            public boolean effect(String id) {
                return effects.contains(id);
            }

            @Override
            public boolean zone(String id) {
                return zones.contains(id);
            }

            @Override
            public boolean sound(Key key) {
                // vanilla keys need a running server's registry; custom ones must be in the bundled pack
                return Key.MINECRAFT_NAMESPACE.equals(key.namespace()) || PACK_SOUNDS.contains(key.asString());
            }

            @Override
            public boolean biome(String key) {
                return true;
            }

            @Override
            public boolean world(String name) {
                return true;
            }
        }, issues);
        List<String> scheduled = config.getMapList("world-boss.bosses").stream().map(m -> String.valueOf(m.get("mob"))).toList();
        MobContentValidator.validateWorldBosses(scheduled, mobs, issues);
    }

    private static Set<String> packSounds() {
        try (var in = Files.newInputStream(PACK)) {
            return Set.copyOf(gg.resona.mob.content.PackSounds.read(in));
        } catch (Exception e) {
            throw new IllegalStateException("cannot read " + PACK + ": " + e.getMessage(), e);
        }
    }

    static boolean materialExists(String id) {
        Material m = Material.matchMaterial(id);
        return m != null && !m.isLegacy();
    }

    private static Set<String> ids(String dir) {
        Set<String> out = new java.util.HashSet<>();
        for (Path f : files(dir)) {
            YamlConfiguration y = new YamlConfiguration();
            try {
                y.loadFromString(Files.readString(f, StandardCharsets.UTF_8));
            } catch (Exception e) {
                throw new IllegalStateException(f + ": " + e.getMessage(), e);
            }
            out.addAll(y.getKeys(false));
        }
        return out;
    }

    private static List<Path> files(String dir) {
        try (Stream<Path> s = Files.walk(ROOT.resolve(dir))) {
            return s.filter(p -> p.toString().endsWith(".yml")).sorted().toList();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private <T> Map<String, T> load(String dir, ContentParser<T> parser, ContentContext ctx) {
        Map<String, T> out = new LinkedHashMap<>();
        for (Path f : files(dir)) {
            ctx.setFile(dir + "/" + f.getFileName());
            YamlConfiguration y = new YamlConfiguration();
            try {
                y.loadFromString(Files.readString(f, StandardCharsets.UTF_8));
            } catch (Exception e) {
                issues.error(f.toString(), "YAML syntax error: " + e.getMessage());
                continue;
            }
            for (String id : y.getKeys(false)) {
                if (!ContentManager.ID_PATTERN.matcher(id).matches()) issues.error(dir + ":" + id, "invalid id");
                if (out.containsKey(id)) issues.error(dir + ":" + id, "duplicate id");
                ConfigurationSection sec = y.getConfigurationSection(id);
                try {
                    T v = parser.parse(id, sec, ctx);
                    if (v != null) out.put(id, v);
                } catch (Exception e) {
                    issues.error(dir + ":" + id, "parse failed: " + e);
                }
            }
        }
        return out;
    }
}
