package gg.resona.core.balance;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Pins the played-hours pacing of the XP curves against the bundled quests, bounty, rift and constellation config
 * (GDD §12, docs/BALANCE.md "성장 속도"): 1→100 ≈ 200 h for a normal player, boards 4/5/6 ≈ 400 / 1,150 / 3,100 h
 * after 100, resonance still paying past 5,000 h.
 */
class PacingTest {

    static final Path RES = Path.of("src/main/resources");
    static final int[][] BANDS = {{1, 12}, {12, 25}, {25, 40}, {40, 55}, {55, 70}, {70, 85}, {85, 100}};

    static Map<Integer, Double> questShare = new HashMap<>();
    static double bountyPerDay;
    static double clearXpPerTier;
    static int tutorialToLevel;
    static List<Integer> boardUnlocks = new ArrayList<>();

    static YamlConfiguration yaml(Path p) throws Exception {
        YamlConfiguration y = new YamlConfiguration();
        y.loadFromString(Files.readString(p, StandardCharsets.UTF_8));
        return y;
    }

    @BeforeAll
    static void load() throws Exception {
        try (Stream<Path> files = Files.list(RES.resolve("content/quests"))) {
            for (Path f : files.filter(p -> p.toString().endsWith(".yml")).toList()) {
                YamlConfiguration y = yaml(f);
                for (String id : y.getKeys(false)) {
                    ConfigurationSection q = y.getConfigurationSection(id);
                    if (q == null || q.getInt("level") <= 0) continue;
                    questShare.merge(q.getInt("level"), q.getDouble("rewards.xp_share"), Double::sum);
                }
            }
        }
        YamlConfiguration quest = yaml(RES.resolve("modules/quest.yml"));
        bountyPerDay = quest.getInt("bounty.daily-count") * quest.getDouble("bounty.daily.xp-share")
                + quest.getInt("bounty.weekly-count") * quest.getDouble("bounty.weekly.xp-share") / 7;
        clearXpPerTier = yaml(RES.resolve("modules/dungeon.yml")).getDouble("rewards.clear-xp-per-tier");
        tutorialToLevel = yaml(RES.resolve("modules/tutorial.yml")).getInt("rewards.training.to-level", 1);
        YamlConfiguration boards = yaml(RES.resolve("content/constellations/constellations.yml"));
        for (String id : boards.getKeys(false)) boardUnlocks.add(boards.getInt(id + ".unlock"));
        boardUnlocks.sort(null);
    }

    static Pacing.Leveling normal() {
        return Pacing.Leveling.normal(bountyPerDay, l -> questShare.getOrDefault(l, 0.0), tutorialToLevel);
    }

    static String table(double[] h) {
        StringBuilder sb = new StringBuilder();
        for (int[] b : BANDS) sb.append(String.format("Lv.%d-%d %.1f h%n", b[0], b[1], h[b[1]] - h[b[0]]));
        return sb.append(String.format("1-10 %.1f h, 1-100 %.1f h%n", h[10], h[100])).toString();
    }

    @Test
    void normalPlayerReachesTheCapInAbout200Hours() {
        double[] h = Pacing.hoursAtLevel(normal());
        String report = table(h);
        System.out.print("normal\n" + report);
        assertTrue(h[100] >= 180 && h[100] <= 220, "1-100 " + h[100] + " h\n" + report);
        assertTrue(h[10] >= 1.0 && h[10] <= 2.0, "1-10 must stay quick: " + h[10] + " h\n" + report);
        double prev = 0;
        for (int[] b : BANDS) {
            double band = h[b[1]] - h[b[0]];
            assertTrue(band > prev, "each region takes longer than the one before: Lv." + b[0] + "\n" + report);
            prev = band;
        }
        // The late regions carry the bulk, the first two stay a short opening.
        assertTrue(h[25] < 0.06 * h[100], "fields + rustwood are the opening\n" + report);
        assertTrue(h[100] - h[55] > 0.6 * h[100], "mire, deep and belfry are the long haul\n" + report);
    }

    @Test
    void focusedAndPureHuntingBracketTheNormalPace() {
        double normal = Pacing.hoursAtLevel(normal())[100];
        double focused = Pacing.hoursAtLevel(normal().withRate(Pacing.FOCUSED_MOBS_PER_MINUTE))[100];
        double pure = Pacing.hoursAtLevel(new Pacing.Leveling(Pacing.FOCUSED_MOBS_PER_MINUTE, 0, Pacing.SESSION_MINUTES,
                Balance.MAX_LEVEL, l -> 0, 1))[100];
        System.out.printf("focused %.1f h, pure hunting %.1f h, normal %.1f h%n", focused, pure, normal);
        assertTrue(focused < normal && focused > 100, "focused " + focused);
        assertTrue(pure > focused && pure < normal * 1.1, "pure hunting skips quests and bounties: " + pure);
    }

    @Test
    void bountiesStayABonusNotTheMainSource() {
        // At 99 a daily bounty pays a few minutes of hunting, not hours.
        double daily = 0.03 * Balance.xpToNext(99) / Balance.mobXp(99, Balance.MobRank.NORMAL);
        assertTrue(daily > 20 && daily < 80, "daily bounty at 99 = " + daily + " normal mobs");
        assertEquals(Balance.xpToNext(99), Balance.xpToNext(Balance.MAX_LEVEL), "share rewards keep the 99 basis at the cap");
    }

    @Test
    void constellationBoardsUnlockOnTheLongGoalSchedule() {
        assertEquals(List.of(0, 50, 150, 300, 500, 800), boardUnlocks, "board thresholds (docs/modules/progression.md §1.1)");
        double perHour = Pacing.resonanceXpPerHour(Pacing.Endgame.normal(clearXpPerTier, bountyPerDay));
        double b4 = Pacing.hoursToResonance(boardUnlocks.get(3), perHour);
        double b5 = Pacing.hoursToResonance(boardUnlocks.get(4), perHour);
        double b6 = Pacing.hoursToResonance(boardUnlocks.get(5), perHour);
        double b2 = Pacing.hoursToResonance(boardUnlocks.get(1), perHour);
        double b3 = Pacing.hoursToResonance(boardUnlocks.get(2), perHour);
        int at5000 = Pacing.resonanceAfter(5000, perHour);
        double hoursPerPointAt5000 = Balance.paragonXpToNext(at5000) / perHour;
        String report = String.format("%.0f XP/h; boards 2-6 at %.0f / %.0f / %.0f / %.0f / %.0f h; resonance %d at 5,000 h (%.1f h per point)%n",
                perHour, b2, b3, b4, b5, b6, at5000, hoursPerPointAt5000);
        System.out.print(report);
        assertTrue(b2 >= 10 && b2 <= 60, report);
        assertTrue(b3 >= 60 && b3 <= 200, report);
        assertTrue(b4 >= 300 && b4 <= 500, report);
        assertTrue(b5 >= 1000 && b5 <= 1500, report);
        assertTrue(b6 >= 2500 && b6 <= 3500, report);
        assertTrue(at5000 > boardUnlocks.getLast() + 100, "points keep coming after board 6: " + report);
        assertTrue(hoursPerPointAt5000 < 24, "still a point every play day or so at 5,000 h: " + report);
        assertTrue(Pacing.resonanceAfter(8000, perHour) > at5000, "infinite: " + report);
    }

    @Test
    void riftsAddToResonancePace() {
        Pacing.Endgame base = Pacing.Endgame.normal(clearXpPerTier, bountyPerDay);
        Pacing.Endgame noRift = new Pacing.Endgame(base.openWorldPerMinute(), 0, 0, 1, 1, clearXpPerTier,
                base.bountyLevelsPerDay(), base.sessionMinutes());
        assertTrue(Pacing.endgameMobsPerMinute(base) > Pacing.endgameMobsPerMinute(noRift) * 1.3,
                "rifts (kills + clear bonus) are the faster endgame XP");
    }

    @Test
    void resonanceRequirementGrowsWithoutBound() {
        long prev = 0;
        for (int p = 0; p <= 5000; p += 50) {
            long req = Balance.paragonXpToNext(p);
            assertTrue(req > prev, "strictly growing at " + p);
            prev = req;
        }
        assertEquals(500_000, Balance.paragonXpToNext(0));
    }
}
