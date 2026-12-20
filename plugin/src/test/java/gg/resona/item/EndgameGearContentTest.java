package gg.resona.item;

import gg.resona.builds.content.UniqueEffectParser;
import gg.resona.builds.model.UniqueEffectDef;
import gg.resona.core.content.ContentContext;
import gg.resona.core.content.ContentIssues;
import gg.resona.item.loot.LootEntry;
import gg.resona.item.loot.LootPool;
import gg.resona.item.loot.LootTable;
import gg.resona.item.model.ItemDef;
import gg.resona.item.model.ItemSetDef;
import gg.resona.item.model.Rarity;
import gg.resona.item.model.WeaponType;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Post-ending gear diversity (docs/modules/diversity_builds.md §3.1): every weapon family has build-defining legendaries,
 * every class a set, named gear resolves a pack model and a unique effect, and the loot that hands it out resolves.
 */
class EndgameGearContentTest {

    static final Path UNIQUE = Path.of("src/main/resources/content/unique_effects");
    static final Path PACK_ITEMS = Path.of("../resourcepack/items");
    static final List<String> CLASSES = List.of("vanguard", "seeker", "arcanist", "cantor", "lasher", "dancer");

    private final BundledContent c = BundledContent.get();

    static Map<String, UniqueEffectDef> uniqueEffects() throws Exception {
        ContentContext ctx = new ContentContext(new ContentIssues());
        UniqueEffectParser parser = new UniqueEffectParser();
        Map<String, UniqueEffectDef> out = new HashMap<>();
        List<Path> files;
        try (Stream<Path> s = Files.walk(UNIQUE)) {
            files = s.filter(p -> p.toString().endsWith(".yml")).sorted().toList();
        }
        for (Path f : files) {
            YamlConfiguration y = new YamlConfiguration();
            y.loadFromString(Files.readString(f, StandardCharsets.UTF_8));
            for (String id : y.getKeys(false)) out.put(id, parser.parse(id, y.getConfigurationSection(id), ctx));
        }
        return out;
    }

    /** Item model ids the resource pack sources define ({@code resourcepack/items/*.yml}, key {@code items}). */
    static Set<String> packModels() throws Exception {
        Set<String> out = new HashSet<>();
        List<Path> files;
        try (Stream<Path> s = Files.list(PACK_ITEMS)) {
            files = s.filter(p -> p.toString().endsWith(".yml")).sorted().toList();
        }
        for (Path f : files) {
            YamlConfiguration y = new YamlConfiguration();
            y.options().pathSeparator('|');
            y.loadFromString(Files.readString(f, StandardCharsets.UTF_8));
            ConfigurationSection items = y.getConfigurationSection("items");
            if (items != null) out.addAll(items.getKeys(false));
        }
        return out;
    }

    static boolean named(ItemDef d) {
        return d.tags().contains("named") && (d.rarity() == Rarity.LEGENDARY || d.rarity() == Rarity.MYTHIC);
    }

    @Test
    void bundledItemContentHasNoErrors() {
        assertEquals(0, c.issues.errorCount(), () -> c.issues.all().toString());
    }

    @Test
    void everyWeaponFamilyHasTwoNamedLegendaries() {
        Map<String, Integer> perType = new TreeMap<>();
        Map<String, Integer> perClass = new TreeMap<>();
        for (WeaponType t : WeaponType.values()) perType.put(t.id(), 0);
        for (ItemDef d : c.items.values()) {
            if (!named(d) || d.rarity() != Rarity.LEGENDARY || d.weaponType() == null) continue;
            perType.merge(d.weaponType().id(), 1, Integer::sum);
            perClass.merge(d.weaponType().classId(), 1, Integer::sum);
        }
        perType.forEach((t, n) -> assertTrue(n >= 2, t + " has only " + n + " named legendaries"));
        for (String cls : CLASSES) assertTrue(perClass.getOrDefault(cls, 0) >= 2, cls + " legendaries");
    }

    @Test
    void everyClassHasASetAndSeveralSetsFitAnyone() {
        Map<String, Integer> classSets = new TreeMap<>();
        int open = 0;
        for (ItemSetDef s : c.sets.values()) {
            Set<String> classes = new HashSet<>();
            boolean restricted = false;
            for (String piece : s.pieces()) {
                ItemDef d = c.items.get(piece);
                assertTrue(d != null, s.id() + " piece " + piece + " missing");
                assertEquals(s.id(), d.setId(), piece + " set id");
                if (d.weaponType() != null) {
                    classes.add(d.weaponType().classId());
                    restricted = true;
                }
                if (!d.classes().isEmpty()) {
                    classes.addAll(d.classes());
                    restricted = true;
                }
            }
            if (!restricted) open++;
            else {
                assertEquals(1, classes.size(), s.id() + " mixes classes " + classes);
                classSets.merge(classes.iterator().next(), 1, Integer::sum);
            }
        }
        for (String cls : CLASSES) assertTrue(classSets.getOrDefault(cls, 0) >= 1, cls + " has no set");
        assertTrue(open >= 3, "only " + open + " cross-class sets");
    }

    @Test
    void namedAndSetGearResolvesAPackModel() throws Exception {
        Set<String> models = packModels();
        assertFalse(models.isEmpty(), "no pack item sources found");
        List<String> missing = new ArrayList<>();
        for (ItemDef d : c.items.values()) {
            boolean chase = named(d) || (d.setId() != null && d.rarity() == Rarity.LEGENDARY) || d.tags().contains("seasonal");
            if (chase && !models.contains(d.model())) missing.add(d.id() + " -> " + d.model());
        }
        assertEquals(List.of(), missing, "chase items without a pack model");
    }

    @Test
    void namedGearAndSetsResolveAUniqueEffect() throws Exception {
        Map<String, UniqueEffectDef> effects = uniqueEffects();
        Set<String> items = new HashSet<>();
        Set<String> sets = new HashSet<>();
        for (UniqueEffectDef e : effects.values()) {
            items.addAll(e.items());
            if (e.isSet()) sets.add(e.setId());
            for (String i : e.items()) assertTrue(c.items.containsKey(i), e.id() + " names unknown item " + i);
            if (e.isSet()) assertTrue(c.sets.containsKey(e.setId()), e.id() + " names unknown set " + e.setId());
        }
        for (ItemDef d : c.items.values()) if (named(d)) assertTrue(items.contains(d.id()), d.id() + " has no unique effect");
        for (String s : c.sets.keySet()) assertTrue(sets.contains(s), s + " has no set effect");
    }

    @Test
    void everyLootReferenceResolves() {
        List<String> broken = new ArrayList<>();
        for (LootTable t : c.tables.values()) {
            for (LootPool p : t.pools()) for (LootEntry e : p.entries()) {
                if (e instanceof LootEntry.ItemEntry i && !c.items.containsKey(i.itemId())) broken.add(t.id() + " -> item " + i.itemId());
                if (e instanceof LootEntry.TableEntry r && !c.tables.containsKey(r.tableId())) broken.add(t.id() + " -> table " + r.tableId());
            }
        }
        assertEquals(List.of(), broken);
    }

    /** Every fixed legendary weapon, set piece and mythic relic can drop somewhere (seasonal accessories are season-only). */
    @Test
    void chaseGearIsWiredIntoLoot() {
        Set<String> dropped = new HashSet<>();
        for (LootTable t : c.tables.values())
            for (LootPool p : t.pools()) for (LootEntry e : p.entries()) if (e instanceof LootEntry.ItemEntry i) dropped.add(i.itemId());
        List<String> missing = new ArrayList<>();
        for (ItemDef d : c.items.values()) {
            boolean chase = (named(d) && !d.tags().contains("seasonal")) || (d.setId() != null && d.rarity() == Rarity.LEGENDARY);
            if (chase && !dropped.contains(d.id())) missing.add(d.id());
        }
        assertEquals(List.of(), missing, "chase gear no loot table drops");
    }

    /** Mythics stay rare: only rift guardians, world bosses and Velkar roll the mythic tables, each at a few percent. */
    @Test
    void mythicsComeOnlyFromTheHighEnd() {
        Set<String> mythicTables = Set.of("builds_mythic", "builds_mythic_deep");
        Map<String, Set<String>> rolledBy = new TreeMap<>();
        for (LootTable t : c.tables.values()) {
            for (LootPool p : t.pools()) for (LootEntry e : p.entries()) {
                if (e instanceof LootEntry.ItemEntry i && c.items.containsKey(i.itemId()) && c.items.get(i.itemId()).rarity() == Rarity.MYTHIC)
                    assertTrue(mythicTables.contains(t.id()), i.itemId() + " dropped directly by " + t.id());
                if (e instanceof LootEntry.TableEntry r && mythicTables.contains(r.tableId())) {
                    rolledBy.computeIfAbsent(r.tableId(), k -> new HashSet<>()).add(t.id());
                    assertTrue(p.chance() <= 0.08, t.id() + " rolls " + r.tableId() + " at " + p.chance());
                    int min = Math.max(p.condition().minLevel(), e.condition().minLevel());
                    assertTrue(min >= (r.tableId().equals("builds_mythic_deep") ? 90 : 70), t.id() + " rolls " + r.tableId() + " from level " + min);
                }
            }
        }
        Set<String> allowed = Set.of("rift_guardian", "world_boss", "velkar_boss");
        for (String table : mythicTables) {
            Set<String> by = rolledBy.getOrDefault(table, Set.of());
            assertEquals(allowed, by, table + " rolled by");
        }
    }
}
