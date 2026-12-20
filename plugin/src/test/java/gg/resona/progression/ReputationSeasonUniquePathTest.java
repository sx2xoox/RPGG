package gg.resona.progression;

import gg.resona.core.economy.Currency;
import gg.resona.core.content.ContentContext;
import gg.resona.core.content.ContentIssues;
import gg.resona.core.content.ContentParser;
import gg.resona.economy.shop.ShopDef;
import gg.resona.economy.shop.ShopEntry;
import gg.resona.economy.shop.ShopParser;
import gg.resona.economy.shop.StockLimit;
import gg.resona.progression.common.RewardItems;
import gg.resona.progression.reputation.FactionDef;
import gg.resona.progression.reputation.FactionParser;
import gg.resona.progression.season.SeasonDef;
import gg.resona.progression.season.SeasonParser;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.ZoneId;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The reputation-shop and season-reward paths to unique-effect gear (docs/modules/diversity_builds.md §3.1):
 * every faction has a shop, every legendary accessory and accessory-set piece is sold exactly once per
 * character behind that faction's reputation, and each season pays rubbings plus one accessory.
 */
class ReputationSeasonUniquePathTest {

    static final Path ROOT = Path.of("src/main/resources/content");

    static final List<String> ACCESSORIES = List.of("echo_collector_ring", "pilgrim_handbell", "rampart_stone",
            "keen_eye_ring", "festering_ring", "falconer_plume");
    /** Season-only legendary accessories (tier 45), one new effect per season after the first. */
    static final List<String> SEASONAL = List.of("wet_prayer_beads", "caravan_guide_ring", "windup_key_amulet", "founder_ring");
    static final List<String> SET_PIECES = List.of(
            "echo_keeper_ring_a", "echo_keeper_ring_b", "echo_keeper_amulet", "echo_keeper_relic",
            "edge_tempo_ring_a", "edge_tempo_ring_b", "edge_tempo_amulet", "edge_tempo_relic",
            "pilgrim_chord_ring_a", "pilgrim_chord_ring_b", "pilgrim_chord_amulet", "pilgrim_chord_relic");

    static <T> Map<String, T> load(String dir, ContentParser<T> parser, ContentIssues issues) throws Exception {
        ContentContext ctx = new ContentContext(issues);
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
                ConfigurationSection sec = y.getConfigurationSection(id);
                if (sec != null) out.put(id, parser.parse(id, sec, ctx));
            }
        }
        return out;
    }

    @Test
    void everyFactionShopSellsItsUniqueGearOncePerCharacter() throws Exception {
        ContentIssues issues = new ContentIssues();
        Map<String, FactionDef> factions = load("factions", new FactionParser(), issues);
        Map<String, ShopDef> shops = load("shops", new ShopParser(), issues);
        assertEquals(0, issues.errorCount(), () -> "content errors: " + issues.all());

        Map<String, ShopEntry> sold = new LinkedHashMap<>();
        for (FactionDef f : factions.values()) {
            assertNotNull(f.shop(), f.id() + " has no reputation shop");
            ShopDef shop = shops.get(f.shop());
            assertNotNull(shop, f.id() + " shop " + f.shop() + " does not exist");
            for (var cat : shop.categories()) {
                for (ShopEntry e : cat.entries()) {
                    if (!ACCESSORIES.contains(e.itemId()) && !SET_PIECES.contains(e.itemId())) continue;
                    assertTrue(e.gear(), e.itemId() + " must be sold as generated gear");
                    assertEquals(ShopEntry.PLAYER_LEVEL, e.gearLevel(), e.itemId() + " at buyer level");
                    assertEquals(new StockLimit(1, StockLimit.Period.LIFETIME), e.limit(),
                            e.itemId() + " is a once-per-character pity path, not a farm");
                    assertEquals(f.id(), e.requirement().faction(), e.itemId() + " gated by its own faction");
                    assertTrue(e.requirement().rank() >= 5, e.itemId() + " rank gate");
                    assertTrue(e.price().get(Currency.BOUNTY_TOKEN) >= 100, e.itemId() + " token price");
                    assertTrue(e.price().get(Currency.GOLD) >= 10_000, e.itemId() + " gold price");
                    assertTrue(sold.put(e.itemId(), e) == null, e.itemId() + " sold by two faction shops");
                }
            }
        }
        for (String id : ACCESSORIES) assertTrue(sold.containsKey(id), id + " has no reputation shop");
        for (String id : SET_PIECES) assertTrue(sold.containsKey(id), id + " has no reputation shop");
    }

    @Test
    void rubbingsAreSoldByEveryFactionShop() throws Exception {
        ContentIssues issues = new ContentIssues();
        Map<String, FactionDef> factions = load("factions", new FactionParser(), issues);
        Map<String, ShopDef> shops = load("shops", new ShopParser(), issues);
        for (FactionDef f : factions.values()) {
            ShopDef shop = shops.get(f.shop());
            assertNotNull(shop, f.id());
            Set<String> items = new java.util.HashSet<>();
            for (var cat : shop.categories()) for (ShopEntry e : cat.entries()) {
                items.add(e.itemId());
                if (e.itemId().startsWith("engraving_rubbing")) {
                    assertEquals(f.id(), e.requirement().faction(), e.itemId() + " in " + shop.id());
                    assertEquals(StockLimit.Period.WEEKLY, e.limit().period(), e.itemId() + " weekly ration");
                }
            }
            assertTrue(items.contains("engraving_rubbing"), shop.id() + " sells no rubbing");
            assertTrue(items.contains("engraving_rubbing_vivid"), shop.id() + " sells no vivid rubbing");
        }
    }

    @Test
    void eachSeasonPaysRubbingsAndOneAccessory() throws Exception {
        ContentIssues issues = new ContentIssues();
        Map<String, SeasonDef> seasons = load("seasons", new SeasonParser(() -> new SeasonParser.Clock(ZoneId.of("Asia/Seoul"), 6)), issues);
        assertEquals(0, issues.errorCount(), () -> "content errors: " + issues.all());
        assertTrue(seasons.size() >= 5);
        java.util.Set<String> seasonal = new java.util.HashSet<>();
        for (SeasonDef s : seasons.values()) {
            long rubbing = 0, vivid = 0;
            List<SeasonDef.Reward> accessories = new java.util.ArrayList<>();
            for (SeasonDef.Reward r : s.rewards()) {
                if (r.kind() != SeasonDef.RewardKind.ITEM) continue;
                if (r.id().equals("engraving_rubbing")) rubbing += r.amount();
                if (r.id().equals("engraving_rubbing_vivid")) vivid += r.amount();
                if (ACCESSORIES.contains(r.id()) || SEASONAL.contains(r.id())) accessories.add(r);
            }
            assertTrue(rubbing >= 1, s.id() + " pays no rubbing");
            assertTrue(vivid >= 1, s.id() + " pays no vivid rubbing");
            assertEquals(1, accessories.size(), s.id() + " pays exactly one unique accessory");
            assertTrue(accessories.get(0).tier() >= 40, s.id() + " accessory is a high-tier reward");
            assertEquals(1, accessories.get(0).amount());
            assertTrue(seasonal.add(accessories.get(0).id()), s.id() + " repeats another season's accessory");
        }
    }

    @Test
    void gearRewardsAreGeneratedAtCharacterLevel() {
        assertEquals(35, RewardItems.gearLevel(35, 150, 20));
        assertEquals(80, RewardItems.gearLevel(35, 150, 80));
        assertEquals(150, RewardItems.gearLevel(35, 150, 200));
    }
}
