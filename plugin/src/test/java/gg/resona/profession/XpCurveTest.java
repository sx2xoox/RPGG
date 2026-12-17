package gg.resona.profession;

import gg.resona.profession.progress.XpCurve;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class XpCurveTest {

    @Test
    void requirementGrowsAndStopsAtTheCap() {
        assertEquals(90, XpCurve.toNext(1));
        long prev = 0;
        for (int l = 1; l < XpCurve.MAX_LEVEL; l++) {
            long n = XpCurve.toNext(l);
            assertTrue(n > prev, "level " + l);
            prev = n;
        }
        assertEquals(0, XpCurve.toNext(XpCurve.MAX_LEVEL));
        assertEquals(0, XpCurve.toNext(150));
    }

    @Test
    void totalIsTheSumOfSteps() {
        assertEquals(0, XpCurve.total(1));
        assertEquals(XpCurve.toNext(1) + XpCurve.toNext(2), XpCurve.total(3));
        long sum = 0;
        for (int l = 1; l < 100; l++) sum += XpCurve.toNext(l);
        assertEquals(sum, XpCurve.total(100));
        // the whole climb is long but bounded: roughly 2-3 million XP
        assertTrue(sum > 1_500_000 && sum < 3_500_000, "total " + sum);
    }

    @Test
    void addCarriesOverSeveralLevels() {
        XpCurve.Result r = XpCurve.add(1, 0, XpCurve.toNext(1) + XpCurve.toNext(2) + 5);
        assertEquals(3, r.level());
        assertEquals(5, r.xp());
        assertEquals(2, r.gained());

        XpCurve.Result none = XpCurve.add(10, 3, 0);
        assertEquals(10, none.level());
        assertEquals(3, none.xp());
        assertEquals(0, none.gained());

        XpCurve.Result negative = XpCurve.add(5, 10, -100);
        assertEquals(5, negative.level());
        assertEquals(10, negative.xp());
    }

    @Test
    void capDropsLeftoverXp() {
        XpCurve.Result r = XpCurve.add(99, 0, Long.MAX_VALUE / 4);
        assertEquals(100, r.level());
        assertEquals(0, r.xp());
        XpCurve.Result at = XpCurve.add(100, 0, 1000);
        assertEquals(100, at.level());
        assertEquals(0, at.gained());
        assertEquals(1.0, XpCurve.progress(100, 0));
    }

    @Test
    void grayFactorFadesOutPastTenLevels() {
        assertEquals(1.0, XpCurve.grayFactor(10, 1));
        assertEquals(1.0, XpCurve.grayFactor(11, 1));
        assertEquals(1.0, XpCurve.grayFactor(1, 50));
        assertEquals(0.5, XpCurve.grayFactor(21, 1), 1e-9);
        assertEquals(0.1, XpCurve.grayFactor(40, 1), 1e-9);
        assertEquals(0.1, XpCurve.grayFactor(100, 1), 1e-9);
    }

    @Test
    void progressIsAFraction() {
        assertEquals(0.0, XpCurve.progress(5, 0));
        assertEquals(0.5, XpCurve.progress(5, XpCurve.toNext(5) / 2), 0.01);
        assertEquals(1.0, XpCurve.progress(5, XpCurve.toNext(5) * 3));
    }
}
