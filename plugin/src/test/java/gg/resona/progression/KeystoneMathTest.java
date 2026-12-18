package gg.resona.progression;

import gg.resona.combat.DamageType;
import gg.resona.combat.Element;
import gg.resona.progression.paragon.KeystoneMath;
import gg.resona.stat.Stat;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class KeystoneMathTest {

    @Test
    void firstStrikeAndVessel() {
        assertEquals(1.4, KeystoneMath.firstStrike(0.95, 0.9, 0.4, 0.1), 1e-9);
        assertEquals(0.9, KeystoneMath.firstStrike(0.5, 0.9, 0.4, 0.1), 1e-9);
        assertEquals(1.35, KeystoneMath.emptyVessel(DamageType.SKILL, 0.2, 0.3, 0.35, 0.1), 1e-9);
        assertEquals(0.9, KeystoneMath.emptyVessel(DamageType.SKILL, 0.8, 0.3, 0.35, 0.1), 1e-9);
        assertEquals(1.0, KeystoneMath.emptyVessel(DamageType.MELEE, 0.1, 0.3, 0.35, 0.1), 1e-9, "only skills");
    }

    @Test
    void bulwarkCaps() {
        assertEquals(1.1, KeystoneMath.bulwark(3000, 300, 0.4), 1e-9);
        assertEquals(1.4, KeystoneMath.bulwark(300_000, 300, 0.4), 1e-9);
        assertEquals(1.0, KeystoneMath.bulwark(0, 300, 0.4), 1e-9);
    }

    @Test
    void lingeringSplitsDotAndDirect() {
        assertEquals(1.5, KeystoneMath.lingering(DamageType.DOT, 0.5, 0.15), 1e-9);
        assertEquals(0.85, KeystoneMath.lingering(DamageType.SKILL, 0.5, 0.15), 1e-9);
        assertEquals(1.0, KeystoneMath.lingering(DamageType.THORNS, 0.5, 0.15), 1e-9);
    }

    @Test
    void dominantElementNeedsAClearLead() {
        Map<Stat, Double> s = Map.of(Stat.FIRE_DAMAGE_PERCENT, 0.3, Stat.FROST_DAMAGE_PERCENT, 0.1);
        assertEquals(Element.FIRE, KeystoneMath.dominant(st -> s.getOrDefault(st, 0.0)));
        Map<Stat, Double> tie = Map.of(Stat.FIRE_DAMAGE_PERCENT, 0.2, Stat.VOID_DAMAGE_PERCENT, 0.2);
        assertNull(KeystoneMath.dominant(st -> tie.getOrDefault(st, 0.0)));
        assertNull(KeystoneMath.dominant(st -> 0.0));
        assertEquals(1.3, KeystoneMath.singleNote(Element.FIRE, Element.FIRE, 0.3, 0.3), 1e-9);
        assertEquals(0.7, KeystoneMath.singleNote(Element.HOLY, Element.FIRE, 0.3, 0.3), 1e-9);
        assertEquals(1.0, KeystoneMath.singleNote(Element.HOLY, null, 0.3, 0.3), 1e-9);
        assertEquals(1.2, KeystoneMath.huntFlow(4, 0.05), 1e-9);
    }
}
