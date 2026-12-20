package gg.resona.activity;

import gg.resona.activity.content.ActivityValidator;
import gg.resona.activity.content.CommissionParser;
import gg.resona.activity.content.FishParser;
import gg.resona.activity.content.MilestoneParser;
import gg.resona.activity.content.RaceParser;
import gg.resona.activity.content.TournamentParser;
import gg.resona.activity.logic.CommissionRoller;
import gg.resona.activity.logic.PathPacing;
import gg.resona.activity.model.CommissionDef;
import gg.resona.activity.model.FishSpecies;
import gg.resona.activity.model.MilestoneDef;
import gg.resona.activity.model.RaceDef;
import gg.resona.activity.model.TournamentDef;
import gg.resona.core.content.ContentContext;
import gg.resona.core.content.ContentIssues;
import gg.resona.core.content.ContentManager;
import gg.resona.core.content.ContentParser;
import gg.resona.profession.content.Blocks;
import gg.resona.profession.content.GatheringParser;
import gg.resona.profession.content.RecipeParser;
import gg.resona.profession.model.FishEntry;
import gg.resona.profession.model.FishTableDef;
import gg.resona.profession.model.GatheringDef;
import gg.resona.profession.model.NodeDef;
import gg.resona.profession.model.RecipeDef;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The bundled activity content (fish records, tournaments, commissions, exploration milestones, races) parses and
 * passes the cross-reference validator against the bundled items, zones, titles, factions, points of interest,
 * recipes, gathering nodes and fishing tables, with zero errors and zero warnings. Also checks the volume the design
 * asks for and the hours-to-cap simulation of every play path (GDD §0.3).
 */
class BundledActivityContentTest {

    static final Path ROOT = Path.of("src/main/resources/content");
    static final ContentIssues issues = new ContentIssues();
    static final ContentIssues other = new ContentIssues();
    static Map<String, FishSpecies> fish;
    static Map<String, TournamentDef> tournaments;
    static Map<String, CommissionDef> commissions;
    static Map<String, MilestoneDef> milestones;
    static Map<String, RaceDef> races;
    static Map<String, GatheringDef> gathering;
    static Map<String, RecipeDef> recipes;
    static final Set<String> items = new HashSet<>();
    static final Set<String> zones = new HashSet<>();
    static final Set<String> titles = new HashSet<>();
    static final Set<String> factions = new HashSet<>();
    static final Set<String> pois = new HashSet<>();

    @BeforeAll
    static void load() throws Exception {
        for (String dir : List.of("items")) keys(dir, items);
        keys("zones", zones);
        keys("titles", titles);
        keys("factions", factions);
        keys("points_of_interest", pois);
        ContentContext otherCtx = new ContentContext(other);
        Blocks blocks = new Blocks(m -> true);
        gathering = load("gathering_nodes", new GatheringParser(blocks), otherCtx);
        recipes = load("recipes", new RecipeParser(), otherCtx);

        ContentContext ctx = new ContentContext(issues);
        fish = load("fish_records", new FishParser(), ctx);
        tournaments = load("tournaments", new TournamentParser(), ctx);
        commissions = load("commissions", new CommissionParser(), ctx);
        milestones = load("explore_milestones", new MilestoneParser(), ctx);
        races = load("races", new RaceParser(), ctx);
        ActivityValidator.validate(fish, tournaments, commissions, milestones, races, refs(), issues);
    }

    static ActivityValidator.Refs refs() {
        return new ActivityValidator.Refs() {
            public boolean zone(String id) { return zones.contains(id); }
            public boolean item(String id) { return items.contains(id); }
            public boolean title(String id) { return titles.contains(id); }
            public boolean faction(String id) { return factions.contains(id); }
            public boolean poi(String id) { return pois.contains(id); }
            public boolean profession(String id) { return gg.resona.profession.model.Profession.parse(id) != null; }
            public String recipeProfession(String id) {
                RecipeDef r = recipes.get(id);
                return r == null ? null : r.profession().id();
            }
            public String nodeProfession(String id) {
                GatheringDef g = gathering.get(id);
                return switch (g) {
                    case null -> null;
                    case NodeDef n -> n.profession().id();
                    case FishTableDef f -> "fishing";
                };
            }
            public Set<String> catchableFish() {
                Set<String> out = new HashSet<>();
                for (GatheringDef g : gathering.values()) if (g instanceof FishTableDef f) for (FishEntry e : f.fish()) out.add(e.item());
                return out;
            }
        };
    }

    static void keys(String dir, Set<String> into) throws Exception {
        try (Stream<Path> s = Files.walk(ROOT.resolve(dir))) {
            for (Path f : s.filter(p -> p.toString().endsWith(".yml")).toList()) {
                YamlConfiguration y = new YamlConfiguration();
                y.loadFromString(Files.readString(f, StandardCharsets.UTF_8));
                into.addAll(y.getKeys(false));
            }
        }
    }

    static <T> Map<String, T> load(String dir, ContentParser<T> parser, ContentContext ctx) throws Exception {
        Map<String, T> out = new LinkedHashMap<>();
        List<Path> files;
        try (Stream<Path> s = Files.walk(ROOT.resolve(dir))) {
            files = s.filter(p -> p.toString().endsWith(".yml")).sorted().toList();
        }
        for (Path f : files) {
            ctx.setFile(dir + "/" + f.getFileName());
            YamlConfiguration y = new YamlConfiguration();
            y.loadFromString(Files.readString(f, StandardCharsets.UTF_8));
            for (String id : y.getKeys(false)) {
                if (!ContentManager.ID_PATTERN.matcher(id).matches()) ctx.issues().error(dir + ":" + id, "invalid id");
                if (out.containsKey(id)) ctx.issues().error(dir + ":" + id, "duplicate id");
                ConfigurationSection sec = y.getConfigurationSection(id);
                T v = parser.parse(id, sec, ctx);
                if (v != null) out.put(id, v);
            }
        }
        return out;
    }

    @Test
    void contentHasNoErrorsOrWarnings() {
        List<String> all = issues.all().stream().map(Object::toString).toList();
        assertEquals(List.of(), all, String.join("\n", all));
    }

    @Test
    void enoughVarietyToFeelLikeAPlace() {
        assertTrue(fish.size() >= 15, "fish " + fish.size());
        assertTrue(tournaments.size() >= 8, "tournaments " + tournaments.size());
        long daily = commissions.values().stream().filter(c -> c.cadence() == CommissionDef.Cadence.DAILY).count();
        long weekly = commissions.values().stream().filter(c -> c.cadence() == CommissionDef.Cadence.WEEKLY).count();
        assertTrue(daily >= 40, "daily commissions " + daily);
        assertTrue(weekly >= 8, "weekly commissions " + weekly);
        for (CommissionDef.Kind k : CommissionDef.Kind.values()) {
            assertTrue(commissions.values().stream().anyMatch(c -> c.kind() == k), "no " + k + " commission");
        }
        Set<String> requesters = new HashSet<>();
        for (CommissionDef c : commissions.values()) requesters.add(c.requester());
        assertTrue(requesters.size() >= 15, "requesters " + requesters.size());
        assertTrue(milestones.size() >= 12, "milestones " + milestones.size());
        assertTrue(races.size() >= 6, "races " + races.size());
        Set<RaceDef.Mode> modes = new HashSet<>();
        for (RaceDef r : races.values()) modes.add(r.mode());
        assertEquals(Set.of(RaceDef.Mode.values()), modes, "on foot, mounted and either");
    }

    @Test
    void everyProfessionHasDailyWorkAtEveryLevel() {
        Map<String, Set<Integer>> covered = new HashMap<>();
        for (CommissionDef c : commissions.values()) {
            if (c.cadence() != CommissionDef.Cadence.DAILY) continue;
            for (int l = c.levelMin(); l <= Math.min(100, c.levelMax()); l++) covered.computeIfAbsent(c.profession(), k -> new HashSet<>()).add(l);
        }
        for (String prof : List.of("cooking", "alchemy", "smithing", "jewelcrafting", "mining", "woodcutting", "herbalism", "fishing")) {
            Set<Integer> got = covered.getOrDefault(prof, Set.of());
            for (int l = 1; l <= 100; l++) assertTrue(got.contains(l), prof + " has no daily commission at level " + l);
        }
    }

    @Test
    void boardRollsAreStableAndVaried() {
        List<CommissionDef> all = List.copyOf(commissions.values());
        long seed = CommissionRoller.seed(42, "2026-12-18", 0);
        List<String> a = CommissionRoller.roll(all, CommissionDef.Cadence.DAILY, 3, p -> 30, seed, Set.of());
        List<String> b = CommissionRoller.roll(all, CommissionDef.Cadence.DAILY, 3, p -> 30, seed, Set.of());
        assertEquals(a, b, "same character, same day, same board");
        assertEquals(3, a.size());
        Set<String> profs = new HashSet<>();
        for (String id : a) profs.add(commissions.get(id).profession());
        assertEquals(3, profs.size(), "three different professions while possible: " + a);
        List<String> other = CommissionRoller.roll(all, CommissionDef.Cadence.DAILY, 3, p -> 30, CommissionRoller.seed(42, "2026-12-19", 0), Set.of());
        assertNotEquals(a, other, "a new day brings a new board");
        List<String> rerolled = CommissionRoller.roll(all, CommissionDef.Cadence.DAILY, 1, p -> 30, CommissionRoller.seed(42, "2026-12-18", 1), Set.copyOf(a));
        assertTrue(!a.contains(rerolled.getFirst()), "a reroll never repeats a card on the board");
        for (String id : a) assertTrue(commissions.get(id).offeredAt(30));
    }

    /** GDD §0.3: every path reaches the cap; none is faster than hunting, none more than twice as slow. */
    @Test
    void everyPathReachesTheCapWithinTwiceTheHuntingTime() throws Exception {
        YamlConfiguration prof = new YamlConfiguration();
        prof.loadFromString(Files.readString(Path.of("src/main/resources/modules/profession.yml"), StandardCharsets.UTF_8));
        YamlConfiguration cfg = new YamlConfiguration();
        cfg.loadFromString(Files.readString(Path.of("src/main/resources/modules/activity.yml"), StandardCharsets.UTF_8));
        double daily = commissions.values().stream().filter(c -> c.cadence() == CommissionDef.Cadence.DAILY)
                .mapToDouble(c -> c.rewards().xp()).average().orElse(0) * cfg.getInt("commissions.daily");
        double weekly = commissions.values().stream().filter(c -> c.cadence() == CommissionDef.Cadence.WEEKLY)
                .mapToDouble(c -> c.rewards().xp()).average().orElse(0) * cfg.getInt("commissions.weekly");
        double tourney = tournaments.values().stream().mapToDouble(t -> t.participation().xp()).average().orElse(0);
        PathPacing.Inputs in = PathPacing.Inputs.defaults(prof.getDouble("gather.character-xp"), prof.getDouble("fishing.character-xp"),
                prof.getDouble("craft.character-xp"), cfg.getDouble("arena.win-xp"), cfg.getDouble("arena.loss-xp"),
                cfg.getInt("arena.full-reward-matches"), daily, weekly, tourney);
        List<PathPacing.Path> paths = PathPacing.paths(in);
        double hunting = paths.getFirst().hours();
        assertTrue(hunting > 160 && hunting < 210, "hunting " + hunting + " h (pure hunting, no quests or bounties; docs/BALANCE.md)");
        StringBuilder report = new StringBuilder();
        for (PathPacing.Path p : paths) report.append(String.format("%s %.2f/min %.1f h%n", p.id(), p.perMinute(), p.hours()));
        for (PathPacing.Path p : paths) {
            double ratio = p.hours() / hunting;
            assertTrue(Double.isFinite(p.hours()), p.id() + " never reaches the cap\n" + report);
            assertTrue(ratio >= 1.0 - 1e-9 && ratio <= 2.0, p.id() + " ratio " + ratio + "\n" + report);
        }
        System.out.print(report);
    }
}
