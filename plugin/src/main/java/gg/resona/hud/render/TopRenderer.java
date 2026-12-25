package gg.resona.hud.render;

import gg.resona.core.text.Glyphs;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.hud.HudConfig;
import gg.resona.hud.HudSettings;
import gg.resona.hud.MarkerKind;
import gg.resona.hud.Toast;
import gg.resona.hud.art.HudArt;
import gg.resona.hud.layout.CompassRibbon;
import gg.resona.hud.layout.Drain;
import gg.resona.hud.layout.FillSet;
import gg.resona.hud.layout.HudLine;
import gg.resona.hud.layout.HudText;
import gg.resona.ui.screen.text.TextLayout;
import net.kyori.adventure.text.Component;

/**
 * Builds the boss-bar title lines of the top HUD (ART.md §13.1: title line i has its top at y = 3 + 19·i):
 * line 0 compass ribbon (+ time-of-day icon), line 1 zone name plate or boss name plate with the boss health bar
 * 12 px below, lines 2… notification strips. Every line is a zero-width {@link HudLine}.
 */
public final class TopRenderer {

    /** Widest text inside a name plate. */
    public static final int PLATE_TEXT_MAX = 200;

    private final HudLine line;
    private HudArt art;
    private HudConfig cfg;
    private TextFont font;
    private CompassRibbon ribbon;
    private int compassLeft;

    public TopRenderer(HudArt art, HudConfig cfg, TextFont font) {
        this.line = new HudLine(cfg.spacesInGlyphFonts);
        configure(art, cfg, font);
    }

    public void configure(HudArt art, HudConfig cfg, TextFont font) {
        this.art = art;
        this.cfg = cfg;
        this.font = font;
        int framePx = HudLine.pixelWidth(art.compassFrame);
        if (framePx == 0) framePx = 161;
        compassLeft = -Math.floorDiv(framePx, 2);
        ribbon = new CompassRibbon(cfg.pxPerDegree, compassLeft + cfg.compassInset, compassLeft + framePx - 1 - cfg.compassInset);
    }

    /** Ribbon used for marker placement (the gatherer and the renderer must agree). */
    public CompassRibbon ribbon() {
        return ribbon;
    }

    /** Interior (fill) width of this boss's health bar in pixels. */
    public int bossInterior(BossView b) {
        if (art.bossSkin(b.mob()) != null) return HudArt.BossSkin.INTERIOR;
        int framePx = HudLine.pixelWidth(art.bossFrame);
        if (framePx == 0) return 160;
        return Math.max(1, framePx - 2 * cfg.bossInset);
    }

    /** True when this boss's bar moves, so it has to be sent every frame. */
    public boolean flows(BossView b) {
        return art.bossSkin(b.mob()) != null;
    }

    /** True when the whole top HUD can be drawn with art. */
    public boolean glyphReady() {
        return font != null && art.compassReady && art.plateReady && art.toastReady && art.bossReady;
    }

    // ------------------------------------------------------------------ line 0: compass

    public Component compass(CompassFrame f) {
        line.reset();
        if (!f.visible) return Component.empty();
        int framePx = HudLine.pixelWidth(art.compassFrame);
        line.glyph(compassLeft, art.compassFrame);
        for (int b = 0; b < 360; b += cfg.tickStep) {
            Glyphs.Glyph g = switch (CompassRibbon.kind(b)) {
                case NORTH -> art.north;
                case EAST -> art.east;
                case SOUTH -> art.south;
                case WEST -> art.west;
                case MAJOR -> art.tickMajor;
                case MINOR -> art.tick;
            };
            int pw = HudLine.pixelWidth(g);
            int x = ribbon.position(b, f.offset);
            if (ribbon.fits(x, pw)) line.glyph(CompassRibbon.leftOf(x, pw), g);
        }
        for (MarkerKind k : MarkerKind.values()) {
            for (int i = 0; i < f.markers; i++) {
                if (f.kind[i] != k) continue;
                Glyphs.Glyph g = art.markers.getOrDefault(k, art.markers.get(MarkerKind.WAYPOINT));
                if (g == null) continue;
                int pw = HudLine.pixelWidth(g);
                switch (f.side[i]) {
                    case ON_RIBBON -> {
                        line.glyph(CompassRibbon.leftOf(f.x[i], pw), g);
                        Glyphs.Glyph v = f.vertical[i] > 0 ? art.above : f.vertical[i] < 0 ? art.below : null;
                        if (v != null) line.glyph(CompassRibbon.leftOf(f.x[i], HudLine.pixelWidth(v)), v);
                    }
                    case LEFT_EDGE -> line.glyph(ribbon.lo(), art.edgeLeft);
                    case RIGHT_EDGE -> {
                        if (art.edgeRight != null) line.glyph(ribbon.hi() - HudLine.pixelWidth(art.edgeRight) + 1, art.edgeRight);
                    }
                }
            }
        }
        line.glyph(CompassRibbon.leftOf(0, HudLine.pixelWidth(art.needle)), art.needle);
        if (f.phase != null) {
            Glyphs.Glyph g = art.time.get(f.phase);
            int x = compassLeft + framePx + 2;
            if (g != null) {
                line.glyph(x, g);
            } else {
                TextLayout.Line t = font.fit(Messages.get("hud.time." + f.phase.id()), 40);
                line.text(x + 1, font.font(), t.spans(), t.width());
            }
        }
        return line.build();
    }

    // ------------------------------------------------------------------ line 1: zone plate / boss

    /** Zone name plate; {@code label} is the full plate text (name + level range). */
    public Component zonePlate(Component label) {
        line.reset();
        plate(label, false);
        return line.build();
    }

    private void plate(Component label, boolean hostile) {
        TextLayout.Line t = font.fit(label, PLATE_TEXT_MAX);
        Glyphs.Glyph capL = hostile && art.hostileLeft != null ? art.hostileLeft : art.plateLeft;
        Glyphs.Glyph capR = hostile && art.hostileRight != null ? art.hostileRight : art.plateRight;
        FillSet mid = hostile && art.hostileMid != null ? art.hostileMid : art.plateMid;
        int capPx = HudLine.pixelWidth(capL);
        int inner = t.width() + 2 * cfg.plateMargin;
        int left = -Math.floorDiv(inner + 2 * capPx, 2);
        line.glyph(left, capL);
        mid.draw(line, left + capPx, inner, false);
        line.glyph(left + capPx + inner, capR);
        line.text(left + capPx + cfg.plateMargin, font.font(), t.spans(), t.width());
    }

    /**
     * Boss name with the boss health bar under it: the boss's own bar, or the hostile plate with the common bar.
     *
     * @param flow picture of the flowing fluid, counted up by the caller
     */
    public Component boss(BossView b, Component label, Drain drain, HudSettings.Scale scale, int flow) {
        line.reset();
        HudArt.BossSkin skin = art.bossSkin(b.mob());
        if (skin != null) return skinned(b, skin, drain, flow);
        plate(label, true);
        int framePx = HudLine.pixelWidth(art.bossFrame);
        int bx = -Math.floorDiv(framePx, 2);
        int x0 = bx + cfg.bossInset, interior = Math.max(1, framePx - 2 * cfg.bossInset);
        line.glyph(bx, b.enraged() && art.bossFrameEnrage != null ? art.bossFrameEnrage : art.bossFrame);
        FillSet fill = b.enraged() && art.bossEnrage != null ? art.bossEnrage : art.bossFill;
        FillSet trail = art.bossTrail, shield = art.bossShield;
        Glyphs.Glyph pip = art.pip, pipSpent = art.pipSpent != null ? art.pipSpent : art.pip;
        int w = BottomRenderer.fillPx(b.fraction(), interior);
        int wt = BottomRenderer.fillPx(drain.value(), interior);
        if (trail != null && wt > w) trail.draw(line, x0, wt, false);
        fill.draw(line, x0, w, false);
        if (shield != null) {
            if (b.invulnerable()) {
                shield.draw(line, x0, w, false);
            } else if (b.shieldFraction() > 0) {
                int ws = BottomRenderer.shieldPx(w, b.shieldFraction(), interior);
                shield.draw(line, x0 + BottomRenderer.shieldStart(w, ws, interior), ws, false);
            }
        }
        marks(b, x0, interior, pip, pipSpent);
        HudText pct = art.numerals(scale == HudSettings.Scale.COMPACT ? HudText.Family.SMALL : HudText.Family.FONT, "boss");
        if (!pct.complete()) pct = art.numerals(HudText.Family.SMALL, "boss");
        String label2 = b.percent() + "%";
        if (pct.supports(label2)) pct.drawCentered(line, x0 + interior / 2, label2);
        return line.build();
    }

    private Component skinned(BossView b, HudArt.BossSkin skin, Drain drain, int flow) {
        HudArt.SkinParts art = this.art.skin;
        final int full = HudArt.BossSkin.INTERIOR, x0 = -full / 2;
        line.glyph(x0 - 1, b.enraged() ? art.rageLeft() : skin.frameLeft());
        line.glyph(0, b.enraged() ? art.rageRight() : skin.frameRight());
        int k = Math.floorMod(flow, HudArt.BossSkin.FLOW);
        line.glyph(x0, skin.left()[k]);
        line.glyph(0, skin.right()[k]);
        int w = BottomRenderer.fillPx(b.fraction(), full), empty = full - w;
        if (empty > 0) {
            int cap = Math.min(empty, HudArt.BossSkin.CAP);
            int lost = Math.max(0, Math.min(BottomRenderer.fillPx(drain.value(), full), full - cap) - w);
            veil(art, x0 + w, lost, drain.heat());
            art.empty().draw(line, x0 + w + lost, empty - cap - lost, false);
            line.glyph(x0 + full - cap, art.ends()[cap - 1]);
            if (w >= HudArt.SkinParts.EDGE_L && empty >= HudArt.SkinParts.EDGE_R + HudArt.BossSkin.CAP) {
                int swing = drain.heat() > .6 ? 2 : drain.heat() > .15 ? 1 : 0;
                int wave = Math.floorMod(swing > 0 ? flow : flow / 2, HudArt.SkinParts.WAVES);
                line.glyph(x0 + w - HudArt.SkinParts.EDGE_L, (lost > 0 ? art.rim() : art.edge())[swing][wave]);
            }
            if (drain.sprayFrame() < HudArt.SkinParts.SPRAY && empty > HudArt.SkinParts.SPRAY_W + 2) {
                line.glyph(x0 + w, art.spray()[drain.sprayFrame()]);
            }
        }
        if (b.invulnerable()) {
            art.shield().draw(line, x0, w, false);
        } else if (b.shieldFraction() > 0) {
            int ws = BottomRenderer.shieldPx(w, b.shieldFraction(), full);
            art.shield().draw(line, x0 + BottomRenderer.shieldStart(w, ws, full), ws, false);
        }
        marks(b, x0, full, art.tick(), art.tickSpent());
        letters(b, skin, art.numbers(), x0 + full);
        return line.build();
    }

    /** The part a hit took: it flares next to the surface and has lost its light at the far end; the flare dies with the heat. */
    private void veil(HudArt.SkinParts art, int x, int lost, double heat) {
        int last = HudArt.SkinParts.VEILS - 1, n = Math.min(HudArt.SkinParts.VEILS, Math.max(1, lost / 2));
        double base = (1 - heat) * 7;
        for (int i = 0; lost > 0 && i < n; i++) {
            int a = lost * i / n, b = lost * (i + 1) / n;
            int level = (int) Math.round(base + (double) i / n * (last - base * .5));
            art.veil()[Math.min(last, level)].draw(line, x + a, b - a, false);
        }
    }

    /** Name and level centred over the bar, the percent at its right end ({@code right}). */
    private void letters(BossView b, HudArt.BossSkin skin, HudArt.Lettering n, int right) {
        final int pad = HudArt.Lettering.PAD, digit = HudArt.Lettering.DIGIT, piece = HudArt.Lettering.PIECE;
        String level = Integer.toString(b.level()), percent = Integer.toString(b.percent());
        Glyphs.Glyph[] name = skin.name();
        int nameW = piece * (name.length - 1) + HudLine.pixelWidth(name[name.length - 1]) - 2 * pad + 1;
        int lvW = HudLine.pixelWidth(n.lv()) - 2 * pad + 1;
        int x = -Math.floorDiv(nameW + HudArt.Lettering.GAP + lvW + digit * level.length(), 2);
        for (int i = 0; i < name.length; i++) line.glyph(x - pad + i * piece, name[i]);
        x += nameW + HudArt.Lettering.GAP;
        line.glyph(x - pad, n.lv());
        digits(n, level, x + lvW);
        int px = right - (HudLine.pixelWidth(n.percent()) - 2 * pad + 1);
        digits(n, percent, px - digit * percent.length());
        line.glyph(px - pad, n.percent());
    }

    private void digits(HudArt.Lettering n, String s, int x) {
        for (int i = 0; i < s.length(); i++) {
            line.glyph(x - HudArt.Lettering.PAD + i * HudArt.Lettering.DIGIT, n.digits()[s.charAt(i) - '0']);
        }
    }

    private void marks(BossView b, int x0, int interior, Glyphs.Glyph ahead, Glyphs.Glyph spent) {
        double[] marks = b.phaseMarks();
        for (int i = 0; i < marks.length; i++) {
            Glyphs.Glyph g = b.phase() <= i ? ahead : spent;
            if (g == null) continue;
            int px = x0 + (int) Math.round(interior * Math.clamp(marks[i], 0, 1));
            line.glyph(px - HudLine.pixelWidth(g) / 2, g);
        }
    }

    // ------------------------------------------------------------------ notifications

    public Component toast(Toast t) {
        line.reset();
        ToastStrip.draw(line, art.toast, font, cfg, t);
        return line.build();
    }

    // ------------------------------------------------------------------ text fallback

    /** One-line top HUD for clients without the pack: wind, zone, nearest marker, time. */
    public Component textInfo(CompassFrame f, Component zone) {
        Component wind = Messages.get("hud.compass." + WINDS[f.wind()]);
        Component marker = Component.empty();
        int best = -1;
        for (int i = 0; i < f.markers; i++) {
            if (best < 0 || f.kind[i].ordinal() > f.kind[best].ordinal()
                    || (f.kind[i] == f.kind[best] && f.distance[i] < f.distance[best])) best = i;
        }
        if (best >= 0) {
            int rel = f.relative[best];
            String dir = Math.abs(rel) <= 15 ? "ahead" : rel < 0 ? "left" : "right";
            marker = Messages.get("hud.text.marker." + f.kind[best].id(), Text.ph("dir", Messages.get("hud.text.dir." + dir)),
                    Text.ph("distance", f.distance[best]));
        }
        Component time = f.phase == null ? Component.empty() : Messages.get("hud.time." + f.phase.id());
        return Messages.get("hud.text.info", Text.ph("wind", wind), Text.ph("zone", zone), Text.ph("marker", marker),
                Text.ph("time", time));
    }

    public Component textBoss(BossView b) {
        String key = b.invulnerable() ? "hud.text.boss_invulnerable" : b.enraged() ? "hud.text.boss_enraged" : "hud.text.boss";
        return Messages.get(key, Text.ph("name", b.name()), Text.ph("level", b.level()),
                Text.ph("percent", b.percent()), Text.ph("phase", b.phase() + 1), Text.ph("phases", b.phaseMarks().length + 1));
    }

    public Component textToast(Toast t) {
        return Messages.get("hud.text.toast." + t.kind().id(), Text.ph("text", t.text()));
    }

    static final String[] WINDS = {"n", "ne", "e", "se", "s", "sw", "w", "nw"};
}
