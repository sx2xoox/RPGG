package gg.resona.hud.render;

import gg.resona.core.text.Glyphs;
import gg.resona.hud.HudConfig;
import gg.resona.hud.Toast;
import gg.resona.hud.art.HudArt;
import gg.resona.hud.layout.HudLine;
import gg.resona.ui.screen.text.TextLayout;

/**
 * Draws one notification strip centred on the screen: left cap with the kind's sigil (14 px), middle run sized to
 * the (optional icon +) text, right cap. The same layout is used on a top title line (base glyphs) and on an
 * action-bar row (glyph variant {@code @toast<r>} + the line font at the row's text top).
 */
public final class ToastStrip {

    private ToastStrip() {
    }

    /** Pixel width of the strip for a toast (caps included). */
    public static int width(HudArt.ToastArt art, TextFont font, HudConfig cfg, Toast t) {
        Glyphs.Glyph icon = art.icon(t.icon());
        int iconPx = icon == null ? 0 : HudLine.pixelWidth(icon) + 2;
        TextLayout.Line text = font.fit(t.text(), Math.max(20, cfg.toastTextWidth - iconPx));
        return HudLine.pixelWidth(art.cap(t.kind())) + iconPx + text.width() + 2 * cfg.toastMargin
                + HudLine.pixelWidth(art.right);
    }

    /** Draws the strip into {@code line}. Returns its left x. */
    public static int draw(HudLine line, HudArt.ToastArt art, TextFont font, HudConfig cfg, Toast t) {
        Glyphs.Glyph capL = art.cap(t.kind());
        int leftPx = HudLine.pixelWidth(capL);
        Glyphs.Glyph icon = art.icon(t.icon());
        int iconPx = icon == null ? 0 : HudLine.pixelWidth(icon) + 2;
        TextLayout.Line text = font.fit(t.text(), Math.max(20, cfg.toastTextWidth - iconPx));
        int inner = iconPx + text.width() + 2 * cfg.toastMargin;
        int total = leftPx + inner + HudLine.pixelWidth(art.right);
        int left = -Math.floorDiv(total, 2);
        line.glyph(left, capL);
        art.mid.draw(line, left + leftPx, inner, false);
        line.glyph(left + leftPx + inner, art.right);
        int cx = left + leftPx + cfg.toastMargin;
        if (icon != null) {
            line.glyph(cx, icon);
            cx += iconPx;
        }
        line.text(cx, font.font(), text.spans(), text.width());
        return left;
    }
}
