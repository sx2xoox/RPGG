package gg.resona.hud.render;

import gg.resona.core.text.Palette;
import gg.resona.ui.screen.text.FontMetrics;
import gg.resona.ui.screen.text.Span;
import gg.resona.ui.screen.text.TextLayout;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;

import java.util.logging.Logger;

/**
 * Text drawn inside HUD frames (zone plate, boss plate, notifications) uses a pixel line font of the screen
 * framework ({@code resona:screen/<face>_<top>}, Galmuri, exact advance table), so plates are sized to the text
 * exactly. On a title line, the font of top {@code t} puts the top of a Hangul syllable at {@code line top + t − 6}
 * (fonts are built for a title drawn at y 6); the default {@code body_6} sits inside the plate and toast bodies.
 */
public final class TextFont {

    private final FontMetrics.Face face;
    private final Key font;

    private TextFont(FontMetrics.Face face, Key font) {
        this.face = face;
        this.font = font;
    }

    /** Resolves the configured face/top; null when the metrics or the line font are missing. */
    public static TextFont resolve(String faceId, int top, Logger log) {
        try {
            FontMetrics m = FontMetrics.bundled();
            FontMetrics.Face f = m.face(faceId);
            if (!f.hasLine(top)) {
                log.warning("HUD text font: face '" + faceId + "' has no line font at top " + top + " (have " + f.tops() + "); text HUD fallback for frames");
                return null;
            }
            return new TextFont(f, f.font(top));
        } catch (RuntimeException ex) {
            log.warning("HUD text font unavailable (" + ex.getMessage() + "); text HUD fallback for frames");
            return null;
        }
    }

    /** For tests: an explicit face and font key. */
    public static TextFont of(FontMetrics.Face face, Key font) {
        return new TextFont(face, font);
    }

    /** The same face at another line top (e.g. an action-bar notification row), or null when the pack has none. */
    public TextFont at(int top) {
        return face.hasLine(top) ? new TextFont(face, face.font(top)) : null;
    }

    public Key font() {
        return font;
    }

    public FontMetrics.Face face() {
        return face;
    }

    /** One line of text cut with an ellipsis at maxWidth (colour and bold kept, inline glyphs dropped). */
    public TextLayout.Line fit(Component text, int maxWidth) {
        return TextLayout.fit(Span.of(text, Palette.TEXT), face, maxWidth);
    }
}
