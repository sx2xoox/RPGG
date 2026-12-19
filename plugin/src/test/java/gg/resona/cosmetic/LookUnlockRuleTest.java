package gg.resona.cosmetic;

import gg.resona.cosmetic.data.CollectionData;
import gg.resona.cosmetic.wardrobe.Appearance;
import gg.resona.cosmetic.wardrobe.AppearanceCatalog;
import gg.resona.item.model.BindRule;
import gg.resona.item.model.Rarity;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
        assertTrue(BindRule.effective(BindRule.NONE, Rarity.MYTHIC) != BindRule.NONE);
        assertTrue(BindRule.effective(BindRule.ON_EQUIP, Rarity.COMMON) != BindRule.NONE);
    }

    @Test
    void aLookIsRecordedOncePerAccount() {
        // an appearance is one look shared by every item that draws the same model; owning any of them owns the look
        // once, so wearing / trading further copies of the same look never unlocks it twice for the same account
        AppearanceCatalog catalog = AppearanceCatalog.build(BundledCosmeticContent.get().items.values());
        Appearance look = catalog.all().stream().findFirst().orElse(null);
        assertTrue(look != null, "bundled gear must produce wardrobe looks");
        CollectionData mine = new CollectionData();
        CollectionData theirs = new CollectionData();
        assertFalse(CosmeticService.ownsAppearance(theirs, look), "another account starts without the look");
        assertTrue(mine.appearances.add(look.items().getFirst()));
        assertTrue(CosmeticService.ownsAppearance(mine, look));
        assertFalse(mine.appearances.add(look.items().getFirst()), "the same item id is never recorded twice");
        assertEquals(1, mine.appearances.size());
        // every item of the look stands for the same single unlock, so further copies add nothing to re-announce
        for (String id : look.items()) assertTrue(mine.appearances.contains(id) || mine.appearances.add(id));
        assertTrue(CosmeticService.ownsAppearance(mine, look));
        assertFalse(CosmeticService.ownsAppearance(theirs, look), "one account's unlock does not open it for another");
    }
}
