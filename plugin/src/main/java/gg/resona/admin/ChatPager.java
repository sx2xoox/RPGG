package gg.resona.admin;

import java.util.List;

/** Splits report lines into chat pages. Pure. */
public final class ChatPager {

    public static final int DEFAULT_PER_PAGE = 10;

    /** One page: 1-based {@code page} clamped into range, {@code pages} ≥ 1. */
    public record Page<T>(List<T> items, int page, int pages, int total) {
        public boolean hasPrev() {
            return page > 1;
        }

        public boolean hasNext() {
            return page < pages;
        }
    }

    private ChatPager() {
    }

    public static <T> Page<T> page(List<T> all, int page, int perPage) {
        int per = Math.max(1, perPage);
        int pages = Math.max(1, (all.size() + per - 1) / per);
        int p = Math.clamp(page, 1, pages);
        int from = (p - 1) * per;
        int to = Math.min(all.size(), from + per);
        return new Page<>(List.copyOf(all.subList(Math.min(from, all.size()), to)), p, pages, all.size());
    }
}
