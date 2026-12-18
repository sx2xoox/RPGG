package gg.resona.activity.commission;

import gg.resona.activity.logic.CommissionRoller;
import gg.resona.activity.model.ActReward;
import gg.resona.activity.model.CommissionDef;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Which crafts, gathers and catches count toward a commission. */
class CommissionMatchTest {

    static CommissionDef def(CommissionDef.Kind kind, String profession, Set<String> keys, int quality, double cm) {
        return new CommissionDef("t", "t", kind, CommissionDef.Cadence.DAILY, profession, keys, quality, cm, 3, 1, 100, 1,
                null, ActReward.NONE, "누군가", List.of());
    }

    @Test
    void namedRecipesOnlyAndQualityFloor() {
        CommissionDef soup = def(CommissionDef.Kind.CRAFT, "cooking", Set.of("lenok_soup"), 2, 0);
        assertTrue(Commissions.matches(soup, CommissionDef.Kind.CRAFT, "lenok_soup", "cooking", 2, 0));
        assertTrue(Commissions.matches(soup, CommissionDef.Kind.CRAFT, "lenok_soup", "cooking", 4, 0));
        assertFalse(Commissions.matches(soup, CommissionDef.Kind.CRAFT, "lenok_soup", "cooking", 1, 0), "too poor");
        assertFalse(Commissions.matches(soup, CommissionDef.Kind.CRAFT, "fried_smelt", "cooking", 3, 0), "other recipe");
        assertFalse(Commissions.matches(soup, CommissionDef.Kind.GATHER, "lenok_soup", "cooking", 3, 0), "wrong kind");
    }

    @Test
    void emptyKeysMeanAnythingOfTheProfession() {
        CommissionDef ore = def(CommissionDef.Kind.GATHER, "mining", Set.of(), 0, 0);
        assertTrue(Commissions.matches(ore, CommissionDef.Kind.GATHER, "copper_vein_fields", "mining", 0, 0));
        assertFalse(Commissions.matches(ore, CommissionDef.Kind.GATHER, "oak_fields", "woodcutting", 0, 0));
    }

    @Test
    void fishNeedTheLength() {
        CommissionDef big = def(CommissionDef.Kind.FISH, "fishing", Set.of("golden_carp"), 0, 60);
        assertTrue(Commissions.matches(big, CommissionDef.Kind.FISH, "golden_carp", "fishing", 0, 60));
        assertFalse(Commissions.matches(big, CommissionDef.Kind.FISH, "golden_carp", "fishing", 0, 59.9));
        assertFalse(Commissions.matches(big, CommissionDef.Kind.FISH, "pale_chub", "fishing", 0, 80));
    }

    @Test
    void masterworkPaysHalfAgainAndScalesEveryPart() {
        assertEquals(1.5, CommissionRoller.masterworkBonus(true));
        assertEquals(1.0, CommissionRoller.masterworkBonus(false));
        ActReward r = new ActReward(10, 20, 40, 2, java.util.Map.of("wildbloom", 10), List.of(), java.util.Map.of("x", 2)).scaled(1.5);
        assertEquals(15, r.xp(), 1e-9);
        assertEquals(30, r.goldMin());
        assertEquals(60, r.goldMax());
        assertEquals(3, r.seals());
        assertEquals(15, r.reputation().get("wildbloom"));
    }
}
