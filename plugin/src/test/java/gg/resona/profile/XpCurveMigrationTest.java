package gg.resona.profile;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import gg.resona.core.balance.Balance;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class XpCurveMigrationTest {

    private static CharacterRecord rec(int level, long xp) {
        return new CharacterRecord(1, UUID.randomUUID(), 0, "vanguard", level, xp, 0, 0, 0, 0, 0, DataContainer.decode(null));
    }

    @Test
    void keepsLevelAndFilledFraction() {
        long old = XpCurveMigration.curve1(37);
        CharacterRecord c = rec(37, old / 2);
        assertTrue(XpCurveMigration.apply(c));
        assertEquals(37, c.level());
        assertEquals(0.5, (double) c.xp() / Balance.xpToNext(37), 0.001);
    }

    @Test
    void overFullBarNeverLevelsUp() {
        CharacterRecord c = rec(35, XpCurveMigration.curve1(35) * 3);
        XpCurveMigration.apply(c);
        assertEquals(Balance.xpToNext(35) - 1, c.xp());
    }

    @Test
    void runsOnce() {
        CharacterRecord c = rec(20, 1000);
        XpCurveMigration.apply(c);
        long after = c.xp();
        assertTrue(!XpCurveMigration.apply(c));
        assertEquals(after, c.xp());
    }

    @Test
    void capAndZeroUntouched() {
        CharacterRecord cap = rec(Balance.MAX_LEVEL, 0);
        XpCurveMigration.apply(cap);
        assertEquals(0, cap.xp());
    }
}
