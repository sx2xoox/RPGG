package gg.resona.item.forge;

import java.util.Locale;

/** The four forge stations; one menu each, switched by the tab buttons (46, 47, 51, 52). */
public enum ForgeTab {
    ENHANCE(46), GEMS(47), REFORGE(51), SALVAGE(52);

    private final int tabSlot;
    private final String id = name().toLowerCase(Locale.ROOT);

    ForgeTab(int tabSlot) {
        this.tabSlot = tabSlot;
    }

    public int tabSlot() {
        return tabSlot;
    }

    public String id() {
        return id;
    }

    /** Menu background glyph {@code menu.bg.forge_<id>}. */
    public String background() {
        return "menu.bg.forge_" + id;
    }

    /** Tab button model {@code gui/feature/forge_<id>}. */
    public String model() {
        return "gui/feature/forge_" + id;
    }

    /** Tab by id ({@code enhance}, {@code gems}, {@code reforge}, {@code salvage}), or null. */
    public static ForgeTab parse(String raw) {
        if (raw == null) return null;
        for (ForgeTab t : values()) if (t.id.equals(raw.trim().toLowerCase(Locale.ROOT))) return t;
        return null;
    }
}
