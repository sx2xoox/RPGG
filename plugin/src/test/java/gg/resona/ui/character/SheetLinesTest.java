package gg.resona.ui.character;

import gg.resona.stat.Stat;
import gg.resona.stat.StatSheet;
import org.junit.jupiter.api.Test;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SheetLinesTest {

    private static SheetLines.Input input(StatSheet s, int level, Stat main, int str) {
        Map<Stat, Integer> alloc = new EnumMap<>(Stat.class);
        alloc.put(Stat.STRENGTH, str);
        return new SheetLines.Input(s, level, main, alloc);
    }

    private static boolean hasKey(List<SheetLines.Line> lines, String key) {
        return lines.stream().anyMatch(l -> l.key().equals(key));
    }

    @Test
    void everyGroupProducesStatLinesWithValues() {
        StatSheet s = new StatSheet();
        s.set(Stat.ARMOR, 1400);
        s.set(Stat.MAX_HEALTH, 1000);
        s.set(Stat.CRIT_CHANCE, 0.2);
        s.set(Stat.CRIT_DAMAGE, 1.5);
        SheetLines.Input in = input(s, 20, Stat.STRENGTH, 0);
        for (SheetLines.Group g : SheetLines.Group.values()) {
            List<SheetLines.Line> lines = SheetLines.group(g, in);
            assertFalse(lines.isEmpty(), g + " is empty");
            assertEquals(SheetLines.Line.Kind.STAT, lines.getFirst().kind(), g + " starts with a stat");
            for (SheetLines.Line l : lines) {
                assertTrue(l.key().startsWith("ui.character."), l.key());
                if (l.kind() == SheetLines.Line.Kind.STAT) assertNotNull(l.stat());
            }
        }
    }

    @Test
    void armorExplainsReductionAgainstSameAndHarderEnemies() {
        StatSheet s = new StatSheet();
        s.set(Stat.ARMOR, 1400);
        s.set(Stat.MAX_HEALTH, 1000);
        List<SheetLines.Line> lines = SheetLines.group(SheetLines.Group.DEFENSE, input(s, 20, null, 0));
        SheetLines.Line same = lines.stream().filter(l -> l.key().endsWith("armor_same")).findFirst().orElseThrow();
        assertEquals("50%", same.arg("pct"));
        SheetLines.Line hard = lines.stream().filter(l -> l.key().endsWith("armor_hard")).findFirst().orElseThrow();
        assertEquals(String.valueOf(StatFormulas.HARDER_ENEMY_GAP), hard.arg("gap"));
        SheetLines.Line ehp = lines.stream().filter(l -> l.key().endsWith("note.ehp")).findFirst().orElseThrow();
        assertEquals("2,000", ehp.arg("ehp").replace(" ", ""));
    }

    @Test
    void cappedStatsAreFlagged() {
        StatSheet s = new StatSheet();
        s.set(Stat.CRIT_CHANCE, 0.75);
        assertTrue(hasKey(SheetLines.group(SheetLines.Group.OFFENSE, input(s, 10, null, 0)), "ui.character.fx.capped"));
        s.set(Stat.CRIT_CHANCE, 0.3);
        assertFalse(hasKey(SheetLines.group(SheetLines.Group.OFFENSE, input(s, 10, null, 0)), "ui.character.fx.capped"));
    }

    @Test
    void breakdownSplitsLevelAllocationAndOther() {
        StatSheet s = new StatSheet();
        s.set(Stat.STRENGTH, 5 + 10 + 7 + 12); // base (level 10) + 7 allocated + 12 from gear
        SheetLines.Breakdown b = SheetLines.breakdown(Stat.STRENGTH, input(s, 10, Stat.STRENGTH, 7));
        assertEquals(15, b.base());
        assertEquals(7, b.allocated());
        assertEquals(12, b.other(), 1e-9);
        assertEquals(34, b.total(), 1e-9);
    }

    @Test
    void primaryEffectsDependOnMainStat() {
        StatSheet s = new StatSheet();
        s.set(Stat.STRENGTH, 100);
        assertTrue(hasKey(SheetLines.primaryEffects(Stat.STRENGTH, input(s, 10, Stat.STRENGTH, 0)), "ui.character.fx.main_stat"));
        assertTrue(hasKey(SheetLines.primaryEffects(Stat.STRENGTH, input(s, 10, Stat.INTELLIGENCE, 0)), "ui.character.fx.no_effect"));
        List<SheetLines.Line> dex = SheetLines.perPoint(Stat.DEXTERITY, Stat.STRENGTH);
        assertEquals("0.05%", dex.getFirst().arg("pct"));
        assertEquals(4, SheetLines.perPoint(Stat.SPIRIT, null).size());
    }

    @Test
    void valueFormatting() {
        assertEquals("12.5%", SheetLines.value(Stat.CRIT_CHANCE, 0.125));
        assertEquals("-3%", SheetLines.signed(Stat.DAMAGE_REDUCTION, -0.03));
        assertTrue(SheetLines.signed(Stat.STRENGTH, 4).startsWith("+"));
    }
}
