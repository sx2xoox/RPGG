package gg.resona.combat.display;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class IndicatorMotionTest {

    @Test
    void everyPosePlaysOnceAndTheBlendsFillTheWholeLife() {
        for (int base : new int[]{1, 8, 16, 40}) {
            for (IndicatorMotion m : IndicatorMotion.values()) {
                int life = m.lifetime(base);
                int played = 0;
                int end = 1;
                for (int age = 1; age < life; age++) {
                    IndicatorMotion.Key k = m.at(age, life);
                    if (k == null) continue;
                    played++;
                    assertEquals(end, age, m + " leaves no gap at base " + base);
                    assertSame(m.keys().get(played), k);
                    assertTrue(m.duration(age, life) > 0);
                    end = age + m.duration(age, life);
                }
                assertEquals(m.keys().size() - 1, played, m.toString());
                assertEquals(life, end, m.toString());
            }
        }
    }
}
