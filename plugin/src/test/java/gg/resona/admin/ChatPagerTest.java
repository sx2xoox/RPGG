package gg.resona.admin;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChatPagerTest {

    private static final List<Integer> ITEMS = IntStream.rangeClosed(1, 23).boxed().toList();

    @Test
    void pagesAndBounds() {
        ChatPager.Page<Integer> p1 = ChatPager.page(ITEMS, 1, 10);
        assertEquals(List.of(1, 2, 3, 4, 5, 6, 7, 8, 9, 10), p1.items());
        assertEquals(3, p1.pages());
        assertEquals(23, p1.total());
        assertFalse(p1.hasPrev());
        assertTrue(p1.hasNext());
        ChatPager.Page<Integer> p3 = ChatPager.page(ITEMS, 3, 10);
        assertEquals(List.of(21, 22, 23), p3.items());
        assertFalse(p3.hasNext());
        assertEquals(3, ChatPager.page(ITEMS, 99, 10).page(), "clamped to the last page");
        assertEquals(1, ChatPager.page(ITEMS, -4, 10).page(), "clamped to the first page");
    }

    @Test
    void emptyAndDegenerate() {
        ChatPager.Page<Integer> e = ChatPager.page(List.of(), 5, 10);
        assertEquals(1, e.pages());
        assertEquals(1, e.page());
        assertTrue(e.items().isEmpty());
        assertEquals(23, ChatPager.page(ITEMS, 1, 0).pages(), "per-page below 1 counts as 1");
        assertEquals(1, ChatPager.page(ITEMS.subList(0, 10), 1, 10).pages());
    }
}
