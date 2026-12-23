package gg.resona.dungeon.ui;

import gg.resona.clazz.ClassService;
import gg.resona.clazz.model.ClassDef;
import gg.resona.core.text.Glyphs;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Palette;
import gg.resona.core.text.Space;
import gg.resona.core.text.Text;
import gg.resona.core.util.Formats;
import gg.resona.dungeon.logic.DamageLog;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.TextColor;
import gg.resona.ResonaPlugin;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.IntConsumer;

/** Bars of the damage graph: class colours, bar pieces and the live sidebar lines. */
public final class DamageArt {

    /** Bar piece widths (glyphs {@code damage.bar.<w>} and {@code damage.live.<w>}). */
    private static final int[] PIECES = {128, 64, 32, 16, 8, 4, 2, 1};
    static final TextColor TRACK = TextColor.color(0x2A2631);
    /** Width of a live bar, px. */
    private static final int LIVE = 144;
    private static final int LIVE_NAME_X = 13;

    private DamageArt() {
    }

    /** Class colour, darkened so light text on the bar stays readable. */
    static TextColor barColor(String classId) {
        TextColor c = ResonaPlugin.get().services().find(ClassService.class).flatMap(s -> s.find(classId))
                .map(ClassDef::color).map(Text::color).orElse(Palette.MUTED);
        return TextColor.lerp(0.32f, c, TextColor.color(0x120F18));
    }

    /** Splits a bar into pieces, widest first. */
    static void pieces(int width, IntConsumer piece) {
        int left = width;
        for (int p : PIECES) {
            while (left >= p) {
                piece.accept(p);
                left -= p;
            }
        }
    }

    /** Bar length: at least 2 px for any damage. */
    static int length(double fraction, int full) {
        return fraction <= 0 ? 0 : Math.clamp(Math.round(fraction * full), 2, full);
    }

    public static Component liveTitle(DamageLog.Part part) {
        return Messages.get(part == DamageLog.Part.GUARDIAN ? "dungeon.damage.live_guardian" : "dungeon.damage.live_rooms");
    }

    /** Sidebar lines: one bar per player, name on the left, damage per second and share on the right. */
    public static List<Component> live(List<DamageLog.Row> rows, Map<UUID, DamageReport.Fighter> fighters, UUID viewer) {
        List<Component> out = new ArrayList<>(rows.size());
        for (DamageLog.Row r : DamageLog.visible(rows, 5, viewer)) {
            DamageReport.Fighter f = fighters.get(r.id());
            if (f != null) out.add(liveLine(r, f, r.id().equals(viewer)));
        }
        return out;
    }

    private static Component liveLine(DamageLog.Row r, DamageReport.Fighter f, boolean self) {
        TextComponent.Builder b = Component.text();
        int[] pen = {0};
        liveBar(b, pen, LIVE, TRACK);
        b.append(Space.of(-pen[0]));
        pen[0] = 0;
        liveBar(b, pen, length(r.bar(), LIVE), barColor(f.classId()));
        String share = Math.round(r.share() * 100) + "%";
        String rate = Formats.compact(r.perSecond());
        int shareX = LIVE - 2 - width(share);
        int rateX = LIVE - 30 - width(rate);
        move(b, pen, rateX);
        b.append(Component.text(rate, Palette.TEXT));
        pen[0] += width(rate);
        move(b, pen, shareX);
        b.append(Component.text(share, Palette.TEXT));
        pen[0] += width(share);
        Glyphs.Glyph icon = Glyphs.get("icon.class." + f.classId());
        move(b, pen, 2);
        b.append(icon.component());
        pen[0] += icon.width();
        move(b, pen, LIVE_NAME_X);
        String name = cut(f.name(), rateX - 4 - LIVE_NAME_X);
        b.append(Component.text(name, self ? Palette.GOLD : Palette.TEXT));
        pen[0] += width(name);
        move(b, pen, LIVE);              // the client sizes the sidebar by where the line ends
        return b.build();
    }

    private static void liveBar(TextComponent.Builder b, int[] pen, int width, TextColor color) {
        pieces(width, p -> {
            Glyphs.Glyph g = Glyphs.get("damage.live." + p);
            b.append(g.component(color)).append(Space.of(p - g.width()));
            pen[0] += p;
        });
    }

    private static void move(TextComponent.Builder b, int[] pen, int x) {
        if (x != pen[0]) b.append(Space.of(x - pen[0]));
        pen[0] = x;
    }

    /** Client width in the default font: exact for digits, units and Hangul, close for Latin names. */
    static int width(String s) {
        int w = 0;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            w += c >= 0x1100 ? 9 : ".,i!|".indexOf(c) >= 0 ? 2 : c == 'l' ? 3 : " tI".indexOf(c) >= 0 ? 4 : c == 'f' || c == 'k' ? 5 : 6;
        }
        return w;
    }

    private static String cut(String name, int max) {
        String s = name;
        while (!s.isEmpty() && width(s) > max) s = s.substring(0, s.length() - 1);
        return s;
    }
}
