package gg.resona.economy;

import gg.resona.economy.market.Listing;
import gg.resona.economy.market.MarketFilter;
import gg.resona.economy.market.MarketFilter.Sort;
import gg.resona.economy.market.MarketFilter.Tab;
import gg.resona.item.model.EquipSlot;
import gg.resona.item.model.ItemCategory;
import gg.resona.item.model.Rarity;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MarketFilterTest {

    private static long ids = 1;

    private static Listing listing(String name, ItemCategory cat, EquipSlot slot, Set<String> classes, Rarity r, int ilvl, long price,
                                   int amount, long created) {
        return new Listing(ids++, UUID.randomUUID(), 1, "seller", new byte[0], name, r, ilvl, ilvl, amount, price, 1, created,
                Long.MAX_VALUE, cat, slot, classes, name);
    }

    private final Listing sword = listing("녹철 대검", ItemCategory.WEAPON, EquipSlot.MAIN_HAND, Set.of("vanguard"), Rarity.RARE, 20, 900, 1, 10);
    private final Listing bow = listing("들판 활", ItemCategory.WEAPON, EquipSlot.MAIN_HAND, Set.of("seeker"), Rarity.COMMON, 5, 100, 1, 20);
    private final Listing helm = listing("개척민 투구", ItemCategory.ARMOR, EquipSlot.HELMET, Set.of(), Rarity.UNCOMMON, 8, 300, 1, 30);
    private final Listing ring = listing("구리 반지", ItemCategory.ACCESSORY, EquipSlot.RING, Set.of(), Rarity.EPIC, 40, 5000, 1, 40);
    private final Listing relic = listing("바람 유물", ItemCategory.RELIC, EquipSlot.RELIC, Set.of(), Rarity.LEGENDARY, 60, 20000, 1, 50);
    private final Listing gems = listing("홍옥 원석", ItemCategory.GEM, null, Set.of(), Rarity.COMMON, 0, 640, 16, 60);
    private final List<Listing> all = List.of(sword, bow, helm, ring, relic, gems);

    private List<Listing> run(MarketFilter f) {
        List<Listing> out = new ArrayList<>();
        for (Listing l : all) if (f.test(l)) out.add(l);
        out.sort(f.sort().comparator());
        return out;
    }

    @Test
    void tabs() {
        assertEquals(6, run(MarketFilter.NONE).size());
        assertEquals(List.of(bow, sword), run(MarketFilter.NONE.withTab(Tab.WEAPON)));
        assertEquals(List.of(helm), run(MarketFilter.NONE.withTab(Tab.ARMOR)));
        assertEquals(List.of(ring, relic), run(MarketFilter.NONE.withTab(Tab.ACCESSORY)));
        assertEquals(List.of(gems), run(MarketFilter.NONE.withTab(Tab.OTHER)));
    }

    @Test
    void classFilterKeepsItemsWithoutClassList() {
        List<Listing> v = run(MarketFilter.NONE.withClass("vanguard"));
        assertTrue(v.contains(sword));
        assertFalse(v.contains(bow));
        assertTrue(v.contains(helm), "no class list = every class");
        assertTrue(v.contains(gems));
    }

    @Test
    void slotRarityAndLevels() {
        assertEquals(List.of(helm), run(MarketFilter.NONE.withSlot(EquipSlot.HELMET)));
        assertEquals(List.of(sword, ring, relic), run(MarketFilter.NONE.withRarity(Rarity.RARE)));
        assertEquals(List.of(helm, sword), run(MarketFilter.NONE.withLevels(8, 20)));
        assertEquals(List.of(ring, relic), run(MarketFilter.NONE.withLevels(30, 0)));
        assertEquals(List.of(gems, bow), run(MarketFilter.NONE.withLevels(0, 5)));
        assertEquals(List.of(helm, sword), run(MarketFilter.NONE.withLevels(20, 8)), "swapped bounds are normalised");
    }

    @Test
    void nameSearchIgnoresCaseAndSpaces() {
        assertEquals(List.of(sword), run(MarketFilter.NONE.withQuery("녹철대검")));
        assertEquals(List.of(sword), run(MarketFilter.NONE.withQuery(" 대검 ")));
        assertEquals(0, run(MarketFilter.NONE.withQuery("없는 물건")).size());
        assertFalse(MarketFilter.NONE.withQuery("   ").narrowed(), "blank search is no search");
    }

    @Test
    void sortsUseUnitPriceAndBreakTiesByAge() {
        assertEquals(List.of(gems, bow, helm, sword, ring, relic), run(MarketFilter.NONE.withSort(Sort.PRICE_ASC)),
                "16 gems for 640 = 40 each");
        assertEquals(List.of(relic, ring, sword, helm, bow, gems), run(MarketFilter.NONE.withSort(Sort.PRICE_DESC)));
        assertEquals(List.of(gems, relic, ring, helm, bow, sword), run(MarketFilter.NONE.withSort(Sort.NEWEST)));
        assertEquals(relic, run(MarketFilter.NONE.withSort(Sort.LEVEL)).getFirst());
        Listing a = listing("a", ItemCategory.GEM, null, Set.of(), Rarity.COMMON, 0, 100, 1, 5);
        Listing b = listing("b", ItemCategory.GEM, null, Set.of(), Rarity.COMMON, 0, 100, 1, 1);
        List<Listing> two = new ArrayList<>(List.of(a, b));
        two.sort(Sort.PRICE_ASC.comparator());
        assertEquals(List.of(b, a), two, "equal price: older listing first");
        assertEquals(Sort.PRICE_DESC, Sort.PRICE_ASC.next());
        assertEquals(Sort.PRICE_ASC, Sort.LEVEL.next());
        assertEquals(Sort.NEWEST, Sort.parse("newest"));
        assertEquals(Sort.PRICE_ASC, Sort.parse("bogus"));
    }

    @Test
    void levelRangeParsing() {
        assertArrayEquals(new int[]{10, 40}, MarketFilter.parseLevels("10-40"));
        assertArrayEquals(new int[]{10, 40}, MarketFilter.parseLevels(" 10 ~ 40 "));
        assertArrayEquals(new int[]{30, 30}, MarketFilter.parseLevels("30"));
        assertArrayEquals(new int[]{30, 0}, MarketFilter.parseLevels("30-"));
        assertArrayEquals(new int[]{0, 30}, MarketFilter.parseLevels("-30"));
        assertArrayEquals(new int[]{0, 0}, MarketFilter.parseLevels(""));
        assertNull(MarketFilter.parseLevels("-"));
        assertNull(MarketFilter.parseLevels("abc"));
        assertNull(MarketFilter.parseLevels("0"));
        assertNull(MarketFilter.parseLevels("5000"));
    }
}
