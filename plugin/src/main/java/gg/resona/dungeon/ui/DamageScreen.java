package gg.resona.dungeon.ui;

import gg.resona.core.text.Glyphs;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Palette;
import gg.resona.core.text.Text;
import gg.resona.core.util.Formats;
import gg.resona.dungeon.logic.DamageLog;
import gg.resona.ui.menu.Button;
import gg.resona.ui.screen.Art;
import gg.resona.ui.screen.Canvas;
import gg.resona.ui.screen.Grid;
import gg.resona.ui.screen.Screen;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

/**
 * Damage graph of a finished fight: row 0 picks the part (whole run, rooms, guardian) or, for a boss outside a rift,
 * shows the totals; rows 1–5 are one bar each in the class colour (tooltip: hits, hardest hit, damage taken, deaths).
 */
public final class DamageScreen extends Screen {

    private static final int ROWS = 5;
    private static final int ICON_X = -52;
    private static final int BAR_X = -39;
    private static final int BAR_W = Grid.TEXT_RIGHT - BAR_X;
    private static final int NAME_X = BAR_X + 5;
    private static final int TOTAL_RIGHT = 112;
    private static final int RATE_RIGHT = 188;
    private static final int SHARE_RIGHT = Grid.TEXT_RIGHT - 4;
    private static final DamageLog.Part[] TABS = {null, DamageLog.Part.ROOMS, DamageLog.Part.GUARDIAN};
    private static final String[] TAB_KEYS = {"dungeon.damage.tab_all", "dungeon.damage.tab_rooms", "dungeon.damage.tab_guardian"};

    private final DamageReport report;
    private DamageLog.Part part;

    public DamageScreen(Player viewer, DamageReport report) {
        super(viewer, Frame.INVENTORY);
        this.report = report;
    }

    private List<DamageLog.Row> ranking() {
        return DamageLog.visible(report.log().rows(part), ROWS, viewer.getUniqueId());
    }

    private boolean open(DamageLog.Part p) {
        return p == null || report.log().time(p) > 0;
    }

    @Override
    protected void compose(Canvas c) {
        header(c, report.title(), Component.text(RiftGateMenu.clock(report.log().time(part))));
        if (report.rift()) {
            for (int i = 0; i < TABS.length; i++) {
                boolean on = TABS[i] == part, can = open(TABS[i]);
                int x = Grid.slotX(i * 3);
                c.glyph(Art.button(3, on ? Art.Style.PRIMARY : can ? Art.Style.NORMAL : Art.Style.DISABLED, 0), x);
                Component label = Messages.get(TAB_KEYS[i]).color(on ? Palette.PRIMARY : can ? Palette.TEXT : Palette.DIM);
                c.text(fonts.body(), Grid.rowTop(0), x + 27, label, Canvas.Align.CENTER, 48);
            }
        } else {
            c.text(fonts.body(), Grid.rowTop(0), Grid.CENTER, Messages.get("dungeon.damage.total",
                    Text.ph("damage", Formats.integer(report.log().total(null)))), Canvas.Align.CENTER, Grid.TEXT_WIDTH);
        }
        int row = 1;
        for (DamageLog.Row r : ranking()) {
            DamageReport.Fighter f = report.fighters().get(r.id());
            if (f == null) continue;
            int top = Grid.rowTop(row);
            c.glyph(Art.row("damage.class." + f.classId(), row), ICON_X);
            bar(c, row, BAR_W, DamageArt.TRACK);
            bar(c, row, DamageArt.length(r.bar(), BAR_W), DamageArt.barColor(f.classId()));
            boolean self = r.id().equals(viewer.getUniqueId());
            Component name = Component.text(r.rank() > ROWS ? r.rank() + ". " + f.name() : f.name(), self ? Palette.GOLD : Palette.TEXT);
            c.text(fonts.body(), top, NAME_X, name, Canvas.Align.LEFT, 86);
            c.text(fonts.body(), top, TOTAL_RIGHT, Component.text(Formats.compact(r.damage()), Palette.TEXT), Canvas.Align.RIGHT, 60);
            c.text(fonts.body(), top, RATE_RIGHT, Messages.get("dungeon.damage.per_second",
                    Text.ph("damage", Formats.compact(r.perSecond()))), Canvas.Align.RIGHT, 72);
            c.text(fonts.body(), top, SHARE_RIGHT, Component.text(Formats.percent(r.share()), Palette.TEXT), Canvas.Align.RIGHT, 36);
            row++;
        }
    }

    private static void bar(Canvas c, int row, int width, TextColor color) {
        int[] x = {BAR_X};
        DamageArt.pieces(width, p -> {
            c.glyph(Art.row("damage.bar." + p, row), x[0], color);
            x[0] += p;
        });
    }

    @Override
    protected void render() {
        if (report.rift()) {
            for (int i = 0; i < TABS.length; i++) {
                DamageLog.Part p = TABS[i];
                Component name = Messages.item(TAB_KEYS[i]);
                Button b = p == part ? Button.display(Art.blank(name, List.of()))
                        : open(p) ? toggle(Art.blank(name, List.of()), ctx -> {
                            sound(Sound.ITEM_BOOK_PAGE_TURN, 1.1f);
                            part = p;
                            reopen();
                        }) : disabled(Art.blank(name, List.of(Messages.item("dungeon.damage.no_guardian"))));
                spanRow(b, 0, i * 3, i * 3 + 2);
            }
        }
        int row = 1;
        for (DamageLog.Row r : ranking()) {
            DamageReport.Fighter f = report.fighters().get(r.id());
            if (f == null) continue;
            List<Component> lore = new ArrayList<>();
            lore.add(Messages.item("dungeon.damage.tip.total", Text.ph("damage", Formats.integer(r.damage())),
                    Text.ph("share", Formats.percent(r.share()))));
            lore.add(Messages.item("dungeon.damage.tip.rate", Text.ph("damage", Formats.integer(r.perSecond()))));
            lore.add(Messages.item("dungeon.damage.tip.max", Text.ph("damage", Formats.integer(r.maxHit()))));
            lore.add(Messages.item("dungeon.damage.tip.hits", Text.ph("hits", Formats.integer(r.hits()))));
            if (f.damageTaken() >= 0) {
                lore.add(Component.empty());
                lore.add(Messages.item("dungeon.damage.tip.taken", Text.ph("damage", Formats.integer(f.damageTaken()))));
                lore.add(Messages.item("dungeon.damage.tip.deaths", Text.ph("deaths", f.deaths())));
            }
            spanRow(Button.display(Art.blank(Messages.item("dungeon.damage.tip.name", Text.ph("name", f.name()),
                    Text.ph("rank", r.rank())), lore)), row++, 0, 8);
        }
    }
}
