package gg.resona.cosmetic;

import gg.resona.item.model.BindRule;
import gg.resona.item.model.Rarity;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Looks are learned by wearing, and binding gear only once it is bound to the wearer's account, so a set piece or a
 * legendary passed around a guild (or bought on the market and relisted) teaches its look to one account only.
 */
class LookUnlockRuleTest {

    private static final UUID ME = UUID.randomUUID();
    private static final UUID OTHER = UUID.randomUUID();

    @Test
    void neverBindingGearTeachesWhenWorn() {
        assertTrue(CosmeticService.teachesLook(BindRule.NONE, null, ME));
    }

    @Test
    void bindingGearTeachesOnlyOnceBoundToTheWearer() {
        assertFalse(CosmeticService.teachesLook(BindRule.ON_EQUIP, null, ME), "worn but not bound yet (bind lands next tick)");
        assertTrue(CosmeticService.teachesLook(BindRule.ON_EQUIP, ME, ME));
        assertFalse(CosmeticService.teachesLook(BindRule.ON_EQUIP, OTHER, ME), "someone else's bound piece");
        assertTrue(CosmeticService.teachesLook(BindRule.ON_PICKUP, ME, ME));
        assertFalse(CosmeticService.teachesLook(BindRule.ON_PICKUP, null, ME));
    }

    @Test
    void setsAndLegendariesAlwaysBind() {
        // the pacing in the design doc (sets and legendaries are drop luck) relies on these binding on equip
        assertTrue(BindRule.effective(BindRule.NONE, Rarity.LEGENDARY) != BindRule.NONE);
        assertTrue(BindRule.effective(BindRule.ON_EQUIP, Rarity.COMMON) != BindRule.NONE);
    }
}
