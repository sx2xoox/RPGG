package gg.resona.economy;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

/** {@code shop:<id>[/<category>]} action arguments. */
class ShopTargetTest {

    @Test
    void bareShopIdOpensTheFirstTab() {
        assertArrayEquals(new String[]{"outfitter", ""}, ShopService.splitTarget("outfitter"));
    }

    @Test
    void categoryAfterSlash() {
        assertArrayEquals(new String[]{"outfitter", "armor"}, ShopService.splitTarget(" Outfitter/armor "));
    }

    @Test
    void emptyAndNullAreHarmless() {
        assertArrayEquals(new String[]{"", ""}, ShopService.splitTarget(null));
        assertArrayEquals(new String[]{"shop", ""}, ShopService.splitTarget("shop/"));
    }
}
