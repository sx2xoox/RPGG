package gg.resona.core.balance;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The story carries most of the leveling (docs/BALANCE.md "퀘스트 길"): a player who does the main quests and the
 * region's side quests, killing what the quests send them to plus a few monsters on the way, arrives at each main-quest
 * level gate at most a hunting stretch short, never the old "more than a level per quest" grind. The stretches grow
 * region by region (so each region takes longer than the one before, PacingTest), but stay spread over the gates
 * instead of piling up at one. Bounties, events and rifts shorten them further.
 */
class QuestPathTest {

    /** Largest shortfall allowed at any one gate of chapter 1..7 (index), in levels: rises with the region. */
    static final double[] MAX_GATE_SHORTFALL = {0, 0.6, 0.6, 0.65, 0.75, 0.9, 1.0, 1.25};
    /** Largest total shortfall allowed over chapter 1..7 (index), in levels. */
    static final double[] MAX_CHAPTER_SHORTFALL = {0, 1.0, 1.5, 2.0, 3.0, 3.0, 3.5, 4.5};
    /** Chapters 4-7 do leave some hunting, so 1-100 does not fall back to ~34 h. */
    static final double MIN_LATE_CHAPTER_SHORTFALL = 1.0;

    static QuestPath path;
    static List<Pacing.GateCheck> walk;

    @BeforeAll
    static void load() throws Exception {
        path = QuestPath.load();
        int start = QuestPath.yaml(QuestPath.RES.resolve("modules/tutorial.yml")).getInt("rewards.training.to-level", 1);
        walk = Pacing.walk(start, path.mains(), path.sides());
    }

    static String report() {
        Map<Integer, double[]> per = new TreeMap<>();
        for (Pacing.GateCheck g : walk) {
            double[] r = per.computeIfAbsent(g.chapter(), k -> new double[3]);
            r[0] = Math.max(r[0], g.shortfall());
            r[1] += g.shortfall();
            r[2]++;
        }
        StringBuilder sb = new StringBuilder();
        per.forEach((c, r) -> sb.append(String.format("ch%d gates %d, worst %.2f, total %.2f levels short%n", c, (int) r[2], r[0], r[1])));
        for (Pacing.GateCheck g : walk) {
            if (g.shortfall() > 0.01) sb.append(String.format("  %s Lv.%d arrived %.2f (%.2f short)%n", g.quest(), g.gate(), g.level(), g.shortfall()));
        }
        return sb.toString();
    }

    @Test
    void everyMainQuestIsOnThePath() {
        long mains = path.quests.values().stream().filter(l -> l.step().main()).count();
        long checked = walk.stream().map(Pacing.GateCheck::quest).filter(q -> path.quests.get(q).step().main()).distinct().count();
        assertEquals(mains, checked);
    }

    @Test
    void questsMeetEveryMainGate() {
        String report = report();
        System.out.print("quest path\n" + report);
        for (Pacing.GateCheck g : walk) {
            assertTrue(g.shortfall() <= MAX_GATE_SHORTFALL[g.chapter()], g.quest() + " Lv." + g.gate() + " arrived at " + g.level() + "\n" + report);
        }
        Map<Integer, Double> perChapter = new TreeMap<>();
        for (Pacing.GateCheck g : walk) perChapter.merge(g.chapter(), g.shortfall(), Double::sum);
        perChapter.forEach((c, s) -> {
            assertTrue(s <= MAX_CHAPTER_SHORTFALL[c], "chapter " + c + " total " + s + "\n" + report);
            if (c >= 4) assertTrue(s >= MIN_LATE_CHAPTER_SHORTFALL, "chapter " + c + " leaves some hunting: " + s + "\n" + report);
        });
        assertTrue(perChapter.get(7) > perChapter.get(4) && perChapter.get(4) > perChapter.get(2),
                "the hunting between quests grows toward the late regions\n" + report);
    }

    @Test
    void mainGatesClimbWithinEachChapter() {
        for (List<Pacing.QuestStep> chapter : path.mains()) {
            int prev = 0;
            for (Pacing.QuestStep q : chapter) {
                assertTrue(q.gate() >= prev, q.id() + " gate " + q.gate() + " after " + prev);
                prev = q.gate();
            }
        }
    }

    @Test
    void lateRegionsHaveAsManySideQuestsAsTheFirst() {
        for (int c = 1; c <= path.chapters(); c++) {
            int ch = c;
            long sides = path.quests.values().stream().filter(l -> !l.step().main() && l.chapter() == ch
                    && !l.step().id().startsWith("tut_") && !l.step().id().startsWith("lumen_")).count();
            assertTrue(sides >= 6, "chapter " + c + " side quests: " + sides);
        }
    }
}
