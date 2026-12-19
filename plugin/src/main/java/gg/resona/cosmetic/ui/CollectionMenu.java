package gg.resona.cosmetic.ui;

import gg.resona.core.action.ActionRegistry;
import gg.resona.core.text.Glyphs;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Space;
import gg.resona.core.text.Text;
import gg.resona.cosmetic.CosmeticService;
import gg.resona.cosmetic.Kind;
import gg.resona.profile.PlayerSession;
import gg.resona.progression.title.TitleService;
import gg.resona.ui.menu.Button;
import gg.resona.ui.screen.Art;
import gg.resona.ui.screen.Canvas;
import gg.resona.ui.screen.ScreenService;
import gg.resona.ui.screen.text.FontMetrics;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Collection overview (수집 장부): one ledger row per kind (looks, dyes, pets, mounts, titles) with the name, owned /
 * total and a progress bar drawn on the background, so the whole collection reads at a glance; the tooltip adds the
 * newest entries. A click anywhere on a row opens that kind's screen. Footer: back, help, token balance, exchange.
 */
public final class CollectionMenu extends CosmeticMenu {

    /** Kind rows in ledger order (row index = position). Titles are row 4. */
    static final Kind[] ROWS = {Kind.APPEARANCE, Kind.DYE, Kind.PET, Kind.MOUNT};
    public static final int ROW_TITLE = 4;
    public static final int SLOT_EXCHANGE = 53;
    public static final int SLOT_INFO = 49;

    /** Progress track on the background (tools/pack/gen/cosmetic_menus.py BAR_X / BAR_W). */
    static final int BAR_X = 56;
    static final int BAR_W = 56;
    /** Name left edge and count right edge (GUI x), the token balance centre in the footer plate. */
    static final int NAME_X = 30;
    static final int COUNT_RIGHT = 166;
    static final int TOKEN_CENTER = 124;
    static final int FOOTER_TOP = 112;

    private final Screens screens;

    public CollectionMenu(Player viewer, CosmeticService svc, Screens screens, @Nullable Runnable back) {
        super(viewer, svc, "menu.bg.cosmetic_collection", back);
        this.screens = screens;
    }

    @Override
    protected Component heading() {
        return Messages.get("cosmetic.collection.title");
    }

    // ------------------------------------------------------------------ pure layout helpers (unit tested)

    /** Filled pixels of a {@code width}-px bar: 0 only when nothing is owned, full only when everything is. */
    static int fillWidth(int have, int total, int width) {
        if (total <= 0 || have <= 0) return 0;
        if (have >= total) return width;
        return Math.clamp(Math.round((float) have * width / total), 1, width - 1);
    }

    /** Fill runs (1..32 px glyphs) that add up to {@code width}, widest first. */
    static List<Integer> fillPieces(int width) {
        List<Integer> out = new ArrayList<>();
        int left = width;
        for (int p = 32; p >= 1; p >>= 1) {
            while (left >= p) {
                out.add(p);
                left -= p;
            }
        }
        return out;
    }

    /** Glyph name of a fill run on ledger row {@code row} (row 0 is the base glyph). */
    static String fillGlyph(int piece, int row) {
        return "menu.cosmetic.fill_" + piece + (row == 0 ? "" : "@r" + row);
    }

    // ------------------------------------------------------------------ title overlay

    private record Count(int have, int total) {
    }

    private Count count(PlayerSession s, int row) {
        if (row < ROWS.length) return new Count(svc.count(s, ROWS[row]), svc.total(ROWS[row]));
        TitleService titles = svc.plugin().services().find(TitleService.class).orElse(null);
        if (titles == null) return null;
        int total = 0;
        for (var t : titles.all()) if (!t.hidden() || titles.owns(s, t.id())) total++;
        return new Count(titles.ownedCount(s), total);
    }

    private static FontMetrics.Face body(CosmeticService svc) {
        return svc.plugin().services().find(ScreenService.class).map(ScreenService::fonts).orElseGet(FontMetrics::bundled).body();
    }

    @Override
    protected @Nullable Component overlay(PlayerSession s) {
        if (!Glyphs.has("menu.bg.cosmetic_collection")) return null; // generic frame: no ledger to write on
        FontMetrics.Face face = body(svc);
        Canvas c = Canvas.chest();
        int pen = c.originX();       // where the canvas pen ends up; moved back to the title origin at the end
        for (int row = 0; row <= ROW_TITLE; row++) {
            Count n = count(s, row);
            if (n == null) continue;
            int top = 22 + 18 * row;
            String kind = row < ROWS.length ? ROWS[row].id() : "title";
            int nw = c.text(face, top, NAME_X, Messages.get("cosmetic.collection.row_name",
                    Text.ph("name", Messages.get("cosmetic.kind." + kind))), Canvas.Align.LEFT, BAR_X - NAME_X - 4);
            if (nw > 0) pen = NAME_X + nw;
            int x = BAR_X;
            for (int piece : fillPieces(fillWidth(n.have(), n.total(), BAR_W))) {
                String g = fillGlyph(piece, row);
                if (Glyphs.get(g).width() > 0) {
                    c.glyph(g, x);
                    pen = x + Glyphs.get(g).width();
                }
                x += piece;
            }
            int cw = c.text(face, top, COUNT_RIGHT, Messages.get("cosmetic.collection.owned", Text.ph("have", n.have()),
                    Text.ph("total", n.total())), Canvas.Align.RIGHT, COUNT_RIGHT - BAR_X - BAR_W - 4);
            if (cw > 0) pen = COUNT_RIGHT;
        }
        int w = c.text(face, FOOTER_TOP, TOKEN_CENTER, Messages.get("cosmetic.collection.tokens_short", Text.ph("tokens", svc.tokens(s))),
                Canvas.Align.CENTER, 50);
        if (w > 0) pen = TOKEN_CENTER - w / 2 + w;
        return Component.empty().append(c.build()).append(Space.of(c.originX() - pen));
    }

    // ------------------------------------------------------------------ slots

    @Override
    protected void render(PlayerSession s) {
        Runnable self = reopen();
        row(s, 0, Kind.APPEARANCE, "gui/cosmetic/tab_appearance", Material.LEATHER_CHESTPLATE, () -> screens.wardrobe(viewer, self));
        row(s, 1, Kind.DYE, "gui/cosmetic/tab_dye", Material.CYAN_DYE, () -> screens.wardrobeDyes(viewer, self));
        row(s, 2, Kind.PET, "gui/cosmetic/tab_pet", Material.PARROT_SPAWN_EGG, () -> screens.pets(viewer, self));
        row(s, 3, Kind.MOUNT, "gui/cosmetic/tab_mount", Material.SADDLE, () -> screens.mounts(viewer, self));
        titles(s);
        int tokens = svc.tokens(s);
        List<Component> ex = new ArrayList<>();
        ex.add(line("cosmetic.collection.tokens", Text.ph("tokens", tokens)));
        ex.add(Component.empty());
        ex.addAll(lines("cosmetic.collection.exchange_lore"));
        ex.add(Component.empty());
        ex.add(line("cosmetic.ui.open_hint"));
        set(SLOT_EXCHANGE, Button.silent(icon("gui/cosmetic/tab_exchange", Material.GOLD_NUGGET, line("cosmetic.collection.exchange"), ex),
                ctx -> {
                    click();
                    screens.exchange(viewer, self);
                }));
        backButton();
        int have = 0;
        int total = 0;
        for (Kind k : Kind.values()) {
            have += svc.count(s, k);
            total += svc.total(k);
        }
        List<Component> info = new ArrayList<>();
        info.add(line("cosmetic.collection.total", Text.ph("have", have), Text.ph("total", total)));
        info.add(bar(have, total, 12));
        info.add(Component.empty());
        info.addAll(lines("cosmetic.collection.rules"));
        set(SLOT_INFO, Button.display(icon("gui/info", Material.BOOK, line("cosmetic.collection.info"), info)));
    }

    /** Icon in column 0 and the same tooltip and click on the rest of the row (the drawn name, bar and count). */
    private void fill(int row, Component name, List<Component> lore, String model, Material fallback, boolean fresh, Runnable open) {
        Button icon = Button.silent(icon(model, fallback, name, lore, fresh), ctx -> {
            click();
            open.run();
        });
        set(row * 9, icon);
        Button cell = Button.silent(Art.blank(Text.noItalic(name), lore), ctx -> {
            click();
            open.run();
        });
        for (int col = 1; col < 9; col++) set(row * 9 + col, cell);
    }

    private void row(PlayerSession s, int row, Kind kind, String model, Material fallback, Runnable open) {
        int have = svc.count(s, kind);
        int total = svc.total(kind);
        List<Component> lore = new ArrayList<>();
        lore.add(line("cosmetic.collection.owned", Text.ph("have", have), Text.ph("total", total)));
        lore.add(bar(have, total, 10));
        List<String> recent = svc.recent(s, kind, 3);
        if (!recent.isEmpty()) {
            lore.add(Component.empty());
            lore.add(line("cosmetic.collection.recent"));
            for (String n : recent) lore.add(line("cosmetic.collection.recent_line", Text.ph("name", n)));
        }
        lore.add(Component.empty());
        lore.addAll(lines("cosmetic.collection.lore." + kind.id()));
        lore.add(Component.empty());
        lore.add(line("cosmetic.ui.open_hint"));
        boolean fresh = svc.peek(s).fresh.stream().anyMatch(f -> f.startsWith(kind.id() + ":"));
        Component name = line(fresh ? "cosmetic.collection.tile_fresh" : "cosmetic.collection.tile",
                Text.ph("name", Messages.get("cosmetic.kind." + kind.id())));
        fill(row, name, lore, model, fallback, fresh, open);
    }

    private void titles(PlayerSession s) {
        TitleService titles = svc.plugin().services().find(TitleService.class).orElse(null);
        if (titles == null) return;
        Count n = count(s, ROW_TITLE);
        List<Component> lore = new ArrayList<>();
        lore.add(line("cosmetic.collection.owned", Text.ph("have", n.have()), Text.ph("total", n.total())));
        lore.add(bar(n.have(), n.total(), 10));
        String eq = titles.equipped(s);
        var cur = titles.def(eq);
        if (cur != null) lore.add(line("cosmetic.collection.title_worn", Text.ph("title", titles.name(cur))));
        lore.add(Component.empty());
        lore.addAll(lines("cosmetic.collection.lore.title"));
        lore.add(Component.empty());
        lore.add(line("cosmetic.ui.open_hint"));
        fill(ROW_TITLE, line("cosmetic.collection.tile", Text.ph("name", Messages.get("cosmetic.kind.title"))), lore,
                "gui/cosmetic/tab_title", Material.NAME_TAG, false,
                () -> ActionRegistry.of(svc.plugin().services()).run(viewer, "titles"));
    }
}
