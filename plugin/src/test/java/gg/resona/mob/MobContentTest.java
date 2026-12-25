package gg.resona.mob;

import gg.resona.core.balance.Balance.MobRank;
import gg.resona.core.content.ContentIssues;
import gg.resona.mob.logic.RingLayout;
import gg.resona.mob.model.AffixMechanic;
import gg.resona.mob.model.MobAffixDef;
import gg.resona.mob.model.MobDef;
import gg.resona.mob.model.SpawnGroupDef;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MobContentTest {

    /** Zone id → level band of docs/GDD.md. */
    static final String[] ZONES = {"fields", "rustwood", "dunes", "tundra", "mire", "deep", "belfry"};
    static final int[][] BANDS = {{1, 12}, {12, 25}, {25, 40}, {40, 55}, {55, 70}, {70, 85}, {85, 100}};

    private final BundledMobContent c = BundledMobContent.get();

    @Test
    void bundledContentLoadsWithoutIssues() {
        List<ContentIssues.Issue> all = c.issues.all();
        assertTrue(all.isEmpty(), () -> all.stream().map(Object::toString).collect(Collectors.joining("\n")));
    }

    /** Custom mobs never sound like vanilla mobs: every voice is a generated resona:mob.* event in the pack. */
    @Test
    void mobVoicesAreCustomPackSounds() {
        List<String> bad = new ArrayList<>();
        for (MobDef m : c.mobs.values()) {
            for (var s : new gg.resona.mob.model.SoundSpec[]{m.ambient(), m.hurt(), m.death()}) {
                if (s == null) continue;
                String k = s.key().asString();
                if (gg.resona.mob.content.MobContentValidator.isVanillaMobVoice(s.key()) || !k.startsWith("resona:mob.")
                        || !BundledMobContent.PACK_SOUNDS.contains(k)) {
                    bad.add(m.id() + " -> " + k);
                }
            }
        }
        assertTrue(bad.isEmpty(), () -> "mob voices must be resona:mob.* sounds from the pack:\n" + String.join("\n", bad));
        assertTrue(BundledMobContent.PACK_SOUNDS.size() >= 30 * 3, "pack sounds.json " + BundledMobContent.PACK_SOUNDS.size());
    }

    @Test
    void vanillaMobVoiceIsRejected() {
        assertTrue(gg.resona.mob.content.MobContentValidator.isVanillaMobVoice(net.kyori.adventure.key.Key.key("entity.wolf.ambient")));
        assertFalse(gg.resona.mob.content.MobContentValidator.isVanillaMobVoice(net.kyori.adventure.key.Key.key("resona:mob.hound.ambient")));
    }

    /** {@code type: signature} runs only through the rule of the boss that has it, and every such boss uses its rule. */
    @Test
    void signatureAttacksExist() {
        List<String> bad = new ArrayList<>();
        Set<String> used = new HashSet<>();
        for (MobDef m : c.mobs.values()) {
            List<gg.resona.mob.model.AbilityDef> all = new ArrayList<>(m.abilities());
            if (m.boss() != null) m.boss().phases().forEach(p -> all.addAll(p.abilities()));
            for (var a : all) {
                if (a.type() != gg.resona.mob.model.AbilityType.SIGNATURE) continue;
                used.add(m.id());
                if (!gg.resona.mob.rule.RuleBook.knows(m.id(), a.script())) bad.add(m.id() + " " + a.id() + " -> " + a.script());
            }
        }
        assertTrue(bad.isEmpty(), () -> String.join("\n", bad));
        assertEquals(gg.resona.mob.rule.RuleBook.bosses(), used);
    }

    @Test
    void everyZoneHasItsRoster() {
        for (String zone : ZONES) {
            Set<MobDef> roster = new HashSet<>();
            for (SpawnGroupDef g : c.groups.values()) {
                if (zone.equals(g.zone())) g.mobs().keySet().forEach(id -> roster.add(c.mobs.get(id)));
            }
            long normals = roster.stream().filter(d -> d.rank() == MobRank.NORMAL).count();
            long elites = roster.stream().filter(d -> d.rank() == MobRank.ELITE).count();
            List<MobDef> bosses = roster.stream().filter(d -> d.rank() == MobRank.BOSS).toList();
            assertTrue(normals >= 6, zone + " normals " + normals);
            assertTrue(elites >= 2, zone + " elites " + elites);
            assertEquals(1, bosses.size(), zone + " bosses");
            int phases = bosses.getFirst().boss().phases().size();
            assertTrue(phases >= 2 && phases <= 3, zone + " boss phases " + phases);
        }
        List<MobDef> world = c.mobs.values().stream().filter(d -> d.rank() == MobRank.WORLD_BOSS).toList();
        // the herald plus the four that woke after the ending (one per region, scheduled in modules/mob.yml)
        assertEquals(5, world.size());
        for (MobDef d : world) {
            assertNotNull(d.boss(), d.id());
            int phases = d.boss().phases().size();
            assertTrue(phases >= 2 && phases <= 3, d.id() + " phases " + phases);
        }
    }

    /** Every world boss is on the schedule (modules/mob.yml world-boss.bosses) in a ring zone, and no weekday gets two evenings. */
    @Test
    void everyWorldBossIsScheduled() {
        List<String> warnings = new ArrayList<>();
        gg.resona.mob.MobConfig cfg = gg.resona.mob.MobConfig.load(c.config, "world", warnings::add);
        assertEquals(List.of(), warnings);
        RingLayout rings = rings();
        Set<String> scheduled = new HashSet<>();
        java.util.Map<java.time.DayOfWeek, List<String>> evenings = new java.util.EnumMap<>(java.time.DayOfWeek.class);
        for (gg.resona.mob.MobConfig.WorldBossEntry e : cfg.worldBoss().bosses()) {
            MobDef d = c.mobs.get(e.mob());
            assertNotNull(d, e.mob());
            assertEquals(MobRank.WORLD_BOSS, d.rank(), e.mob());
            assertNotNull(rings.ring(e.zone()), e.mob() + " zone " + e.zone());
            assertTrue(scheduled.add(e.mob()), e.mob() + " scheduled twice");
            if (e.days().isEmpty()) continue;
            for (java.time.DayOfWeek day : e.days()) {
                for (java.time.LocalTime t : e.times()) {
                    if (t.getHour() >= 18) evenings.computeIfAbsent(day, k -> new ArrayList<>()).add(e.mob());
                }
            }
        }
        for (MobDef d : c.mobs.values()) {
            if (d.rank() == MobRank.WORLD_BOSS) assertTrue(scheduled.contains(d.id()), d.id() + " is never scheduled");
        }
        evenings.forEach((day, list) -> assertEquals(1, list.size(), day + " evenings " + list));
        assertEquals(7, evenings.size(), "weekday rotation " + evenings.keySet());
    }

    @Test
    void everyRegularMobHasASpawnGroupInItsZone() {
        RingLayout rings = rings();
        Set<String> spawned = new HashSet<>();
        for (SpawnGroupDef g : c.groups.values()) {
            assertNotNull(rings.ring(g.zone()), g.id() + " zone");
            spawned.addAll(g.mobs().keySet());
            int band = List.of(ZONES).indexOf(g.zone());
            for (String id : g.mobs().keySet()) {
                MobDef d = c.mobs.get(id);
                assertTrue(d.level().min() >= BANDS[band][0] && d.level().max() <= BANDS[band][1],
                        id + " level outside " + g.zone());
            }
        }
        for (MobDef d : c.mobs.values()) {
            if (d.rank() == MobRank.WORLD_BOSS) continue;
            // colour/empowered variants replace a spawn-group roll; rares come from world events (adventure module)
            if (d.tags().contains("variant") || d.tags().contains("rare")) continue;
            // region bosses live in their dens (RegionBosses), duelists wait at their rings (duel module)
            if (d.tags().contains("region_boss") || d.tags().contains("duelist")) continue;
            // staged bosses are spawned by their encounter on a built stage (the final boss on the spire), not a group
            if (d.tags().contains("staged")) continue;
            // rift guardians only appear in the last room of a rift (content/rifts/themes.yml guardians)
            if (d.tags().contains("rift_guardian")) continue;
            // summon-only minions come from their boss's summon ability
            if (d.tags().contains("summoned")) {
                assertTrue(summoned().contains(d.id()), d.id() + " is tagged summoned but nothing summons it");
                continue;
            }
            assertTrue(spawned.contains(d.id()), d.id() + " is never spawned");
        }
    }

    @Test
    void bossesSpawnAtAnnouncedArenas() {
        for (SpawnGroupDef g : c.groups.values()) {
            boolean boss = g.mobs().keySet().stream().anyMatch(id -> c.mobs.get(id).isBoss());
            if (!boss) continue;
            assertFalse(g.anchors().isEmpty(), g.id());
            assertTrue(g.announce(), g.id());
            assertEquals(1, g.maxAlive(), g.id());
        }
    }

    /**
     * Boss anchors sit on the layout arena's {@code boss} anchor (docs/WORLD.md §11.1), not the old
     * concentric-ring spots: fixed Y included, because several arenas have chains, arches or a nave
     * overhead and the surface search would put the boss on top of them. The expected points are the
     * site planners' boss anchors for the seven {@code kind: arena} sites in world/layout.yml.
     */
    @Test
    void bossAnchorsMatchTheLayoutArenas() throws Exception {
        java.util.Map<String, double[]> expected = java.util.Map.of(
                "fields_boss", new double[]{-29.5, 86, -607.5},
                "rustwood_boss", new double[]{-763.5, 91, -1439.5},
                "dunes_boss", new double[]{1320.5, 73, -1370.5},
                "tundra_boss", new double[]{120.5, 177, -2209.5},
                "mire_boss", new double[]{-1299.5, 63, 60.5},
                "deep_boss", new double[]{130.84, -38, -1167.57},
                "belfry_boss", new double[]{1491.5, 234, -1959.5});
        // the layout still declares exactly these seven arenas, one per boss group
        String layout = Files.readString(Path.of("src/main/resources/world/layout.yml"), StandardCharsets.UTF_8);
        assertEquals(7, layout.lines().filter(l -> l.contains("kind: arena")).count(), "layout arenas");
        for (var e : expected.entrySet()) {
            SpawnGroupDef g = c.groups.get(e.getKey());
            assertNotNull(g, e.getKey());
            assertEquals(1, g.anchors().size(), e.getKey());
            SpawnGroupDef.Anchor a = g.anchors().getFirst();
            assertTrue(a.hasY(), e.getKey() + " anchor needs a fixed Y");
            assertEquals(e.getValue()[0], a.x(), 0.01, e.getKey() + " x");
            assertEquals(e.getValue()[1], a.y(), 0.01, e.getKey() + " y");
            assertEquals(e.getValue()[2], a.z(), 0.01, e.getKey() + " z");
        }
    }

    private static final Set<gg.resona.mob.model.AbilityType> DAMAGING = EnumSet.of(
            gg.resona.mob.model.AbilityType.SIGNATURE, gg.resona.mob.model.AbilityType.CHARGE, gg.resona.mob.model.AbilityType.LEAP_SLAM,
            gg.resona.mob.model.AbilityType.PROJECTILE_VOLLEY, gg.resona.mob.model.AbilityType.AOE_PULSE,
            gg.resona.mob.model.AbilityType.BEAM, gg.resona.mob.model.AbilityType.GROUND_ZONE,
            gg.resona.mob.model.AbilityType.TELEPORT_BEHIND);

    @Test
    void bossPhasesAreCumulativeAndEveryPhaseCanHurt() {
        for (MobDef d : c.mobs.values()) {
            if (d.boss() == null) continue;
            var phases = d.boss().phases();
            assertTrue(phases.size() >= 2 && phases.size() <= 3, d.id() + " phases");
            int prev = 0;
            for (int i = 0; i < phases.size(); i++) {
                var through = d.boss().abilitiesThrough(i);
                assertEquals(prev + phases.get(i).abilities().size(), through.size(), d.id() + " phase " + i);
                prev = through.size();
                // From the first phase on every boss has at least one damaging ability in its active set.
                assertTrue(through.stream().anyMatch(a -> a.coefficient() > 0 && DAMAGING.contains(a.type())), d.id() + " phase " + i + " deals no ability damage");
            }
            assertEquals(prev, d.boss().abilitiesThrough(99).size());
        }
    }

    @Test
    void everyAffixMechanicIsBundledOnce() {
        Set<AffixMechanic> seen = EnumSet.noneOf(AffixMechanic.class);
        for (MobAffixDef a : c.affixes.values()) assertTrue(seen.add(a.mechanic()), "duplicate " + a.mechanic());
        assertEquals(EnumSet.allOf(AffixMechanic.class), seen);
    }

    @Test
    void ringLayoutMatchesTheDocumentedBands() {
        RingLayout rings = rings();
        double[][] expected = {{80, 400}, {400, 800}, {800, 1200}, {1200, 1600}, {1600, 2000}, {2000, 2400}, {2400, 2800}};
        for (int i = 0; i < ZONES.length; i++) {
            RingLayout.Ring r = rings.ring(ZONES[i]);
            assertEquals(expected[i][0], r.inner(), ZONES[i]);
            assertEquals(expected[i][1], r.outer(), ZONES[i]);
        }
        assertEquals(null, rings.zoneAt(10, 10));
        assertEquals("tundra", rings.zoneAt(0, 1400));
    }

    private Set<String> summoned() {
        Set<String> out = new HashSet<>(gg.resona.mob.rule.RuleBook.bodies());
        for (MobDef d : c.mobs.values()) {
            List<gg.resona.mob.model.AbilityDef> all = new ArrayList<>(d.abilities());
            if (d.boss() != null) d.boss().phases().forEach(p -> all.addAll(p.abilities()));
            for (gg.resona.mob.model.AbilityDef a : all) if (a.summon() != null) out.add(a.summon());
        }
        return out;
    }

    private RingLayout rings() {
        ConfigurationSection s = c.config.getConfigurationSection("zones.rings");
        List<RingLayout.Ring> list = new ArrayList<>();
        for (String k : s.getKeys(false)) {
            List<?> l = s.getList(k);
            list.add(new RingLayout.Ring(k, ((Number) l.get(0)).doubleValue(), ((Number) l.get(1)).doubleValue()));
        }
        return new RingLayout(0, 0, list);
    }

    // ------------------------------------------------------------------ language file

    private static final Path SOURCES = Path.of("src/main/java/gg/resona/mob");
    private static final Path LANG = Path.of("src/main/resources/lang/ko_kr/mob.yml");
    private static final Pattern LITERAL = Pattern.compile("\"(mob\\.[a-z_]+\\.[a-z_.]*[a-z_])\"");

    @Test
    void everyUsedMessageKeyExists() throws Exception {
        YamlConfiguration lang = lang();
        Set<String> used = new TreeSet<>();
        try (Stream<Path> files = Files.walk(SOURCES)) {
            for (Path f : files.filter(p -> p.toString().endsWith(".java")).toList()) {
                Matcher m = LITERAL.matcher(Files.readString(f, StandardCharsets.UTF_8));
                while (m.find()) used.add(m.group(1));
            }
        }
        for (MobRank r : MobRank.values()) used.add("mob.rank." + r.name().toLowerCase());
        for (String z : ZONES) used.add("mob.zone." + z);
        for (MobDef d : c.mobs.values()) used.add("mob.codex." + d.codex());
        List<String> missing = new ArrayList<>();
        for (String key : used) if (!lang.isString(key)) missing.add(key);
        assertEquals(List.of(), missing);
    }

    @Test
    void langHasNoYamlBooleanKeysOrPoliteEndings() throws Exception {
        String raw = Files.readString(LANG, StandardCharsets.UTF_8);
        for (String line : raw.split("\n")) {
            String t = line.strip();
            assertFalse(t.matches("(?i)(yes|no|on|off|true|false|y|n):.*"), "YAML boolean key: " + t);
            assertFalse(t.contains("해요") || t.contains("세요"), "UI tone: " + t);
        }
        assertFalse(lang().getKeys(true).isEmpty());
    }

    private static YamlConfiguration lang() throws Exception {
        YamlConfiguration lang = new YamlConfiguration();
        lang.loadFromString(Files.readString(LANG, StandardCharsets.UTF_8));
        return lang;
    }
}
