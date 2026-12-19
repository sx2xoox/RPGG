package gg.resona.cosmetic.ui;

import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.core.util.ItemBuilder;
import gg.resona.cosmetic.CosmeticService;
import gg.resona.cosmetic.model.Source;
import gg.resona.item.render.ItemModels;
import gg.resona.profile.PlayerSession;
import gg.resona.core.text.Glyphs;
import gg.resona.ui.menu.Button;
import gg.resona.ui.menu.Menu;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Base of the cosmetic menus: six rows, a background glyph (generic frame while the pack lacks it), the service and
 * an optional {@code back} action. Every render checks that the viewer still has a loaded character.
 */
public abstract class CosmeticMenu extends Menu {

    /** Tab column (column 0, rows 0-4). */
    protected static final int[] TABS = {0, 9, 18, 27, 36};
    /** Entry grid: columns 2-8 of rows 0-4. */
    protected static final int[] GRID = grid();

    protected final CosmeticService svc;
    protected final @Nullable Runnable back;
    private final String background;

    private static int[] grid() {
        int[] out = new int[35];
        int n = 0;
        for (int r = 0; r < 5; r++) for (int c = 2; c < 9; c++) out[n++] = r * 9 + c;
        return out;
    }

    protected CosmeticMenu(Player viewer, CosmeticService svc, String background, @Nullable Runnable back) {
        super(viewer, 6);
        this.svc = svc;
        this.back = back;
        this.background = Glyphs.has(background) ? background : "menu.bg.generic_6";
    }

    protected abstract Component heading();

    protected abstract void render(PlayerSession s);

    @Override
    protected final Component title() {
        Component bg = Menu.title(background, heading());
        PlayerSession s = svc.session(viewer);
        Component over = s == null ? null : overlay(s);
        return over == null ? bg : Component.empty().append(over).append(bg);
    }

    /**
     * Extra title pieces drawn before the background title (positioned text and glyphs). Must leave the pen at x 8,
     * where {@link Menu#title} expects it. Null = none. Built when the menu opens (refresh keeps the title).
     */
    protected @Nullable Component overlay(PlayerSession s) {
        return null;
    }

    @Override
    protected final void render() {
        PlayerSession s = svc.session(viewer);
        if (s == null) {
            svc.plugin().sync(viewer::closeInventory);
            return;
        }
        render(s);
    }

    // ------------------------------------------------------------------ helpers

    public static ItemStack icon(String model, Material fallback, Component name, List<Component> lore, boolean glint) {
        boolean has = model != null && ItemModels.has(model);
        ItemBuilder b = ItemBuilder.of(has ? Material.PAPER : fallback).name(Text.noItalic(name)).hideVanillaTooltip().menuItem();
        if (lore != null && !lore.isEmpty()) b.lore(lore);
        if (has) b.model(model);
        if (glint) b.glint(true);
        return b.build();
    }

    public static ItemStack icon(String model, Material fallback, Component name, List<Component> lore) {
        return icon(model, fallback, name, lore, false);
    }

    protected static Component line(String key, TagResolver... r) {
        return Messages.item(key, r);
    }

    /** A multi-line lang entry as lore lines. */
    protected static List<Component> lines(String key, TagResolver... r) {
        List<Component> out = new ArrayList<>();
        for (String l : Messages.raw(key).split("<newline>")) out.add(Text.item(l, r));
        return out;
    }

    /**
     * Content text as muted lore, word-wrapped by pixel width (item tooltip flavor width). The client splits a
     * tooltip that does not fit beside the cursor, so lines stay well inside half a GUI-2 screen.
     */
    protected static List<Component> text(List<String> paragraphs) {
        List<Component> out = new ArrayList<>();
        for (String line : gg.resona.item.render.TextWrap.wrap(paragraphs, gg.resona.item.render.Tooltips.FLAVOR_WIDTH)) {
            out.add(Text.item("<c:muted>" + Text.escape(line) + "</c:muted>"));
        }
        return out;
    }

    /** "얻는 곳" lines of a cosmetic's sources. */
    protected List<Component> sources(List<Source> sources) {
        List<Component> out = new ArrayList<>();
        out.add(line("cosmetic.ui.sources"));
        for (Source src : sources) out.add(line("cosmetic.ui.source_line", Text.ph("source", Sources.describe(svc, src))));
        return out;
    }

    /** "▰▰▰▱▱" bar of {@code cells} cells. */
    protected static Component bar(int have, int total, int cells) {
        double f = total <= 0 ? 0 : Math.min(1, have / (double) total);
        int full = (int) Math.floor(f * cells + 1e-9);
        return Messages.item("cosmetic.ui.bar", Text.ph("full", "▰".repeat(full)), Text.ph("empty", "▱".repeat(cells - full)));
    }

    protected void backButton() {
        if (back != null) set(45, Button.of(icon("gui/back", Material.ARROW, line("cosmetic.ui.back"), List.of()), ctx -> back.run()));
        else set(45, Button.of(icon("gui/close", Material.BARRIER, line("cosmetic.ui.close"), List.of()), ctx -> viewer.closeInventory()));
    }

    protected void pager(int page, int pages, Runnable prev, Runnable next) {
        if (page > 0) set(48, Button.silent(icon("gui/arrow_prev", Material.ARROW, line("cosmetic.ui.prev"), List.of()), ctx -> prev.run()));
        if (page < pages - 1) set(50, Button.silent(icon("gui/arrow_next", Material.ARROW, line("cosmetic.ui.next"), List.of()), ctx -> next.run()));
    }

    protected void click() {
        gg.resona.ui.menu.MenuService.ownSound();
        viewer.playSound(viewer.getLocation(), Sound.UI_BUTTON_CLICK, 0.5f, 1.2f);
    }

    protected void deny() {
        gg.resona.ui.menu.MenuService.ownSound();
        viewer.playSound(viewer.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.5f, 1.0f);
    }

    protected Runnable reopen() {
        return () -> {
            if (svc.session(viewer) != null) open();
        };
    }
}
