package gg.resona.ui.world;

import gg.resona.mob.logic.GlyphLine;
import gg.resona.npc.model.NpcKind;
import gg.resona.ui.screen.text.FontMetrics;
import gg.resona.ui.screen.text.Span;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.function.ToIntFunction;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlateLayoutTest {

    /** Advances as glyphs.json would give them for tools/pack/gen/plates.py images. */
    static final ToIntFunction<String> WIDTHS = n -> {
        if (n.endsWith(".left") || n.endsWith(".right")) return PlateStyle.CAP + 1;
        int i = n.indexOf(".run_");
        if (i >= 0) return Integer.parseInt(n.substring(i + 5)) + 1;
        if (n.startsWith("plate.gem.")) return PlateStyle.GEM_SIZE + 1;
        if (n.startsWith("plate.icon.")) return PlateStyle.ICON_WIDTH + 1;
        if (n.startsWith("plate.pointer.")) return PlateStyle.POINTER_WIDTH + 1;
        throw new IllegalArgumentException(n);
    };

    final FontMetrics fm = FontMetrics.bundled();

    /** Final pen of a back layer. */
    static int advance(List<GlyphLine.Op> ops) {
        int pen = 0;
        for (GlyphLine.Op op : ops) pen += op.glyph() == null ? op.shift() : WIDTHS.applyAsInt(op.glyph());
        return pen;
    }

    record Placed(PlateLayout.Piece piece, int x) {
    }

    List<Placed> front(PlateLayout.Result r, FontMetrics.Face[] faces) {
        List<Placed> out = new ArrayList<>();
        int pen = 0;
        int textIndex = 0;
        for (PlateLayout.Piece p : r.front()) {
            switch (p) {
                case PlateLayout.Shift s -> pen += s.px();
                case PlateLayout.Glyph g -> {
                    out.add(new Placed(p, pen));
                    pen += WIDTHS.applyAsInt(g.name());
                }
                case PlateLayout.Text t -> {
                    out.add(new Placed(p, pen));
                    pen += faces[Math.min(textIndex++, faces.length - 1)].width(t.text());
                }
            }
        }
        assertEquals(r.width(), pen, "front layer ends at the plate width");
        return out;
    }

    @Test
    void tallPlateCentresBothRowsAndEndsAtItsWidth() {
        var name = PlateLayout.Row.name(fm, List.of(Span.of("가론", PlateStyle.UI_TEXT)), null);
        var role = PlateLayout.Row.second(fm, List.of(Span.of("무기상", PlateStyle.GOLD_5)), "plate.icon.merchant@role");
        var spec = new PlateLayout.Spec(PlateStyle.Size.TALL, name, role, PlateStyle.gem(NpcKind.MERCHANT), 0);
        PlateLayout.Result r = PlateLayout.layout(spec, WIDTHS);

        int nameW = fm.heading().width("가론");
        int roleW = PlateStyle.ICON_WIDTH + PlateStyle.ICON_GAP + fm.body().width("무기상");
        assertEquals(Math.max(nameW, roleW) + 2 * PlateStyle.PAD, r.width());
        assertEquals(r.width(), advance(r.back()), "back layer ends at the plate width");
        assertEquals("plate.tall.left", r.back().getFirst().glyph());

        List<Placed> f = front(r, new FontMetrics.Face[]{fm.heading(), fm.body()});
        assertEquals(new Placed(new PlateLayout.Glyph("plate.gem.merchant"), PlateStyle.GEM_X), f.getFirst());
        assertEquals(r.width() - PlateStyle.GEM_X - PlateStyle.GEM_SIZE, f.getLast().x());
        Placed nameText = f.get(1);
        assertEquals((r.width() - nameW) / 2, nameText.x());
        assertEquals(fm.heading().font(PlateStyle.HEADING_TOP), ((PlateLayout.Text) nameText.piece()).font());
        Placed icon = f.get(2);
        assertEquals("plate.icon.merchant@role", ((PlateLayout.Glyph) icon.piece()).name());
        assertEquals((r.width() - roleW) / 2, icon.x(), "icon + role are centred together");
        Placed roleText = f.get(3);
        assertEquals(icon.x() + PlateStyle.ICON_WIDTH + PlateStyle.ICON_GAP, roleText.x());
        assertEquals(fm.body().font(PlateStyle.BODY_SECOND_TOP), ((PlateLayout.Text) roleText.piece()).font());
    }

    @Test
    void shortPlatesHaveAMinimumWidthAndNoGemWhenNoneIsGiven() {
        var spec = new PlateLayout.Spec(PlateStyle.Size.SHORT,
                PlateLayout.Row.name(fm, List.of(Span.of("보", PlateStyle.UI_TEXT)), null), null, null, 0);
        PlateLayout.Result r = PlateLayout.layout(spec, WIDTHS);
        assertTrue(r.width() >= PlateStyle.MIN_WIDTH);
        assertEquals(r.width(), advance(r.back()));
        List<Placed> f = front(r, new FontMetrics.Face[]{fm.heading()});
        assertEquals(1, f.size());
    }

    @Test
    void liveRowKeepsTheGivenWidth() {
        int widest = fm.body().width("DPS 999,999");
        var name = PlateLayout.Row.name(fm, List.of(Span.of("훈련용 허수아비", PlateStyle.UI_TEXT)), null);
        var spec = new PlateLayout.Spec(PlateStyle.Size.TALL, name,
                PlateLayout.Row.second(fm, List.of(Span.of("DPS 1", PlateStyle.UI_TEXT)), null), PlateStyle.GEM_DUMMY, widest);
        PlateLayout.Result first = PlateLayout.layout(spec, WIDTHS);
        var later = new PlateLayout.Spec(PlateStyle.Size.TALL, name,
                PlateLayout.Row.second(fm, List.of(Span.of("DPS 123,456", PlateStyle.UI_TEXT)), null), PlateStyle.GEM_DUMMY, widest);
        PlateLayout.Result second = PlateLayout.layout(later, first.width(), WIDTHS);
        assertEquals(first.width(), second.width());
        front(second, new FontMetrics.Face[]{fm.heading(), fm.body()});
    }

    @Test
    void bandsUseHysteresisAtEdges() {
        double[] e = {0, 4, 8, 16, 32, 48};
        assertEquals(0, PlateBands.band(1, e, -1, 0.5));
        assertEquals(1, PlateBands.band(4.2, e, -1, 0.5));
        assertEquals(0, PlateBands.band(4.2, e, 0, 0.5), "stays near until the edge + hysteresis");
        assertEquals(1, PlateBands.band(4.6, e, 0, 0.5));
        assertEquals(1, PlateBands.band(3.7, e, 1, 0.5), "stays mid until the edge - hysteresis");
        assertEquals(0, PlateBands.band(3.4, e, 1, 0.5));
        assertEquals(4, PlateBands.band(48.3, e, 4, 0.5));
        assertEquals(-1, PlateBands.band(48.6, e, 4, 0.5));
        assertEquals(-1, PlateBands.band(48.3, e, -1, 0.5), "enters only inside the last edge");
        assertEquals(3, PlateBands.band(20, e, 0, 0.5), "jumps straight to the right band");
    }

    @Test
    void kindsFollowTheRoleIcon() {
        assertEquals(NpcKind.MERCHANT, NpcKind.ofIcon("icon.ui.npc_blacksmith"));
        assertEquals(NpcKind.FACILITY, NpcKind.ofIcon("guide"));
        assertEquals(NpcKind.GUARD, NpcKind.ofIcon("icon.ui.npc_guard"));
        assertEquals(NpcKind.RESIDENT, NpcKind.ofIcon(null));
        assertEquals(NpcKind.RESIDENT, NpcKind.ofIcon("icon.ui.crit"));
        assertEquals("plate.icon.rift@role", PlateStyle.plateIcon("icon.ui.npc_rift", true));
        assertNull(PlateStyle.plateIcon(null, false));
    }
}
