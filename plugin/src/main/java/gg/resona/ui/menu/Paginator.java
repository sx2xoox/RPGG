package gg.resona.ui.menu;

import java.util.List;

/** Page math for list menus. */
public final class Paginator<T> {
    private final List<T> items;
    private final int perPage;
    private int page;

    public Paginator(List<T> items, int perPage) {
        this.items = items;
        this.perPage = Math.max(1, perPage);
    }

    public List<T> current() {
        int from = Math.min(page * perPage, items.size());
        return items.subList(from, Math.min(from + perPage, items.size()));
    }

    public int page() {
        return page;
    }

    public int pages() {
        return Math.max(1, (items.size() + perPage - 1) / perPage);
    }

    public boolean hasNext() {
        return page + 1 < pages();
    }

    public boolean hasPrev() {
        return page > 0;
    }

    public void next() {
        if (hasNext()) page++;
    }

    public void prev() {
        if (hasPrev()) page--;
    }

    public void setPage(int p) {
        page = Math.clamp(p, 0, pages() - 1);
    }
}
