package gg.resona.profession;

import gg.resona.profession.craft.QualityRoller;
import org.junit.jupiter.api.Test;

import java.util.SplittableRandom;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class QualityRollerTest {

    @Test
    void chancesAlwaysSumToOne() {
        for (double margin : new double[]{-30, 0, 5, 10, 15, 25, 50, 99}) {
            for (double mw : new double[]{0, 0.03, 0.08, 0.5, 1}) {
                double[] p = QualityRoller.chances(margin, mw);
                double sum = 0;
                for (double v : p) {
                    assertTrue(v >= 0 && v <= 1, "margin " + margin + " mw " + mw);
                    sum += v;
                }
                assertEquals(1.0, sum, 1e-9, "margin " + margin + " mw " + mw);
            }
        }
    }

    @Test
    void higherMarginShiftsQualityUp() {
        double[] low = QualityRoller.chances(0, 0);
        double[] high = QualityRoller.chances(20, 0);
        assertTrue(high[QualityRoller.POOR] < low[QualityRoller.POOR]);
        assertTrue(high[QualityRoller.FINE] > low[QualityRoller.FINE]);
        assertTrue(high[QualityRoller.MASTERWORK] > low[QualityRoller.MASTERWORK]);
        assertEquals(0.18, low[QualityRoller.POOR], 1e-9);
        assertEquals(0.01, low[QualityRoller.MASTERWORK], 1e-9);
        // margin below zero is treated as zero (the recipe is never easier than "just learned")
        assertEquals(low[QualityRoller.POOR], QualityRoller.chances(-20, 0)[QualityRoller.POOR], 1e-9);
        // a fully outlevelled recipe never rolls poor and caps masterwork at 15 %
        double[] max = QualityRoller.chances(99, 0);
        assertEquals(0, max[QualityRoller.POOR], 1e-9);
        assertEquals(0.15, max[QualityRoller.MASTERWORK], 1e-9);
    }

    @Test
    void masterworkPerkAddsDirectly() {
        assertEquals(QualityRoller.chances(10, 0)[4] + 0.05, QualityRoller.chances(10, 0.05)[4], 1e-9);
        double[] all = QualityRoller.chances(99, 1);
        assertEquals(1.0, all[QualityRoller.MASTERWORK], 1e-9);
    }

    @Test
    void rollDistributionMatchesChances() {
        SplittableRandom rng = new SplittableRandom(42);
        int n = 200_000;
        for (double margin : new double[]{0, 12, 40}) {
            int[] counts = new int[5];
            for (int i = 0; i < n; i++) counts[QualityRoller.roll(margin, 0.02, rng)]++;
            double[] p = QualityRoller.chances(margin, 0.02);
            for (int q = 0; q < 5; q++) {
                assertEquals(p[q], counts[q] / (double) n, 0.006, "margin " + margin + " quality " + q);
            }
        }
    }

    @Test
    void bonusUnitsAverageToTheFraction() {
        SplittableRandom rng = new SplittableRandom(7);
        int n = 100_000;
        long fine = 0, master = 0, normal = 0;
        for (int i = 0; i < n; i++) {
            fine += QualityRoller.bonusUnits(QualityRoller.FINE, 3, rng);
            master += QualityRoller.bonusUnits(QualityRoller.MASTERWORK, 3, rng);
            normal += QualityRoller.bonusUnits(QualityRoller.STURDY, 3, rng);
        }
        assertEquals(1.5, fine / (double) n, 0.02);
        assertEquals(3.0, master / (double) n, 1e-9);
        assertEquals(0, normal);
        assertEquals(0, QualityRoller.bonusUnits(QualityRoller.FINE, 0, rng));
    }

    @Test
    void itemLevelBonusPerQuality() {
        assertEquals(0, QualityRoller.itemLevelBonus(QualityRoller.POOR));
        assertEquals(0, QualityRoller.itemLevelBonus(QualityRoller.NORMAL));
        assertEquals(1, QualityRoller.itemLevelBonus(QualityRoller.STURDY));
        assertEquals(2, QualityRoller.itemLevelBonus(QualityRoller.FINE));
        assertEquals(3, QualityRoller.itemLevelBonus(QualityRoller.MASTERWORK));
    }
}
