package gg.resona.mob.logic;

import java.util.List;
import java.util.function.ToIntFunction;

/**
 * Fill layer of a nameplate health bar (pure). Glyphs of one text line must never overlap: overlapping glyphs in a
 * text display are coplanar and z-fight, so health, damage trail and shield are laid side by side without overlap.
 * The frame is drawn by a separate display behind this layer.
 */
public final class BarLayout {
    private BarLayout() {
    }

    /** Run sizes of the bar glyph families ({@code <prefix><n>}), largest first. */
    public static final int[] RUNS = {32, 16, 8, 4, 2, 1};

    /**
     * @param width   glyph advance lookup (glyphs.json width)
     * @param total   advance of the whole line (the frame glyph's width) so both layers center identically
     * @param x0      first interior pixel of the frame
     * @param barW    interior width in pixels
     * @param hpPx    health pixels
     * @param trailPx recent-damage pixels measured from the bar start (only the part beyond {@code hpPx} is drawn)
     * @param shieldPx shield pixels drawn after the health
     * @param invuln  invulnerable: the whole bar shows the shield color instead of health
     * @param trail   trail glyphs exist
     * @param shield  shield glyphs exist
     */
    public static List<GlyphLine.Op> fill(ToIntFunction<String> width, int total, int x0, int barW, int hpPx, int trailPx,
                                          int shieldPx, boolean invuln, boolean trail, boolean shield) {
        GlyphLine line = new GlyphLine(width);
        if (invuln && shield) {
            line.runs(x0, barW, "hud.mob.shield_", RUNS);
            return line.finish(total);
        }
        int hp = Math.clamp(hpPx, 0, barW);
        line.runs(x0, hp, "hud.mob.hostile_", RUNS);
        int x = x0 + hp;
        if (shield && shieldPx > 0) {
            int sp = Math.min(shieldPx, barW - hp);
            line.runs(x, sp, "hud.mob.shield_", RUNS);
            x += sp;
        }
        if (trail && trailPx > hp) {
            int tp = Math.min(trailPx - hp, x0 + barW - x);
            if (tp > 0) line.runs(x, tp, "hud.mob.trail_", RUNS);
        }
        return line.finish(total);
    }
}
