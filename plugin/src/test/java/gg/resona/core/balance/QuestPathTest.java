package gg.resona.core.balance;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The story carries the leveling (docs/BALANCE.md "퀘스트 길"): a player who does the main quests and the region's side
 * quests, killing what the quests send them to plus a few monsters on the way, meets every main-quest level gate
 * without hunting in between. Bounties, events and rifts stay optional accelerators.
 */
class QuestPathTest {

    /** Largest shortfall allowed at any one gate, in levels. */
    static final double MAX_GATE_SHORTFALL = 0.5;
    /** Largest total shortfall allowed over one chapter, in levels. */
    static final double MAX_CHAPTER_SHORTFALL = 0.75;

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
            assertTrue(g.shortfall() <= MAX_GATE_SHORTFALL, g.quest() + " Lv." + g.gate() + " arrived at " + g.level() + "\n" + report);
        }
        Map<Integer, Double> perChapter = new TreeMap<>();
        for (Pacing.GateCheck g : walk) perChapter.merge(g.chapter(), g.shortfall(), Double::sum);
        perChapter.forEach((c, s) -> assertTrue(s <= MAX_CHAPTER_SHORTFALL, "chapter " + c + " total " + s + "\n" + report));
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
