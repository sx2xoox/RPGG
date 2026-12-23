package gg.resona.hud.render;

import gg.resona.core.text.Glyphs;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.hud.HudConfig;
import gg.resona.hud.HudSettings;
import gg.resona.hud.art.HudArt;
import gg.resona.hud.layout.FillSet;
import gg.resona.hud.layout.HudLine;
import gg.resona.hud.layout.HudText;
import gg.resona.hud.layout.NumberText;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;

import java.util.ArrayList;
import java.util.List;

/**
 * Builds the bottom HUD line (action bar): status row, skill bar, HP bar (left of the hotbar) and mana bar
 * (right of the hotbar), at the heights the art kit's font ascents give (ART.md §13.1). Horizontal positions
 * come from glyph widths: the bars sit flush with the hotbar edges, the skill bar is centred, the status row is
 * left-aligned with the skill bar. Parts whose art is missing are left out of the glyph line; when the whole
 * bar set is missing the caller uses {@link #text}.
 */
public final class BottomRenderer {

    private final HudLine line;
    private HudArt art;
    private HudConfig cfg;
    private final TextFont[] toastFonts = new TextFont[HudArt.BOTTOM_TOAST_ROWS];
    private int toastRows;

    public BottomRenderer(HudArt art, HudConfig cfg) {
        this(art, cfg, null);
    }

    /** @param font notification text font (any top; the rows use the same face at {@code toasts.bottom-text-tops}) */
    public BottomRenderer(HudArt art, HudConfig cfg, TextFont font) {
        this.line = new HudLine(cfg.spacesInGlyphFonts);
        configure(art, cfg, font);
    }

    public void configure(HudArt art, HudConfig cfg, TextFont font) {
        this.art = art;
        this.cfg = cfg;
        int rows = 0;
        for (int r = 0; r < HudArt.BOTTOM_TOAST_ROWS; r++) {
            TextFont f = font == null || r >= cfg.bottomToastTops.length ? null : font.at(cfg.bottomToastTops[r]);
            toastFonts[r] = f;
            if (rows == r && f != null && art.bottomToasts[r] != null) rows++;
        }
        toastRows = cfg.toastPosition == HudConfig.ToastPosition.BOTTOM && art.barsReady ? rows : 0;
    }

    /**
     * Notification rows available in the action bar (0 = notifications stay on the top lines): the art variant and
     * the line font must both exist for every row from the lowest up.
     */
    public int toastRows() {
        return toastRows;
    }

    /** Fill width of the HP/MP bars in pixels. */
    public int barSpan() {
        if (art.hpFrame == null) return 65;
        return Math.max(1, HudLine.pixelWidth(art.hpFrame) - cfg.barInsetOuter - cfg.barInsetInner);
    }

    /** True when the glyph line can show the resource bars (the HUD's minimum). */
    public boolean glyphReady() {
        return art.barsReady;
    }

    /** Left x of the skill bar (also the status row). */
    public int skillLeft() {
        int slotPx = HudLine.pixelWidth(art.slot != null ? art.slot : null);
        if (slotPx == 0) slotPx = 20;
        int total = BottomState.SLOTS * slotPx + (BottomState.SLOTS - 1) * cfg.skillGap;
        return -Math.floorDiv(total, 2);
    }

    public Component glyph(BottomState s, HudSettings.Scale scale) {
        line.reset();
        if (!s.visible) return Component.empty();
        if (art.statusReady) status(s);
        if (s.stance && art.skillsReady) skills(s, scale);
        bars(s, scale);
        toasts(s);
        return line.build();
    }

    // ------------------------------------------------------------------ notifications (above the status row)

    private void toasts(BottomState s) {
        int n = Math.min(s.toastCount, toastRows);
        for (int r = 0; r < n; r++) {
            if (s.toasts[r] != null) ToastStrip.draw(line, art.bottomToasts[r], toastFonts[r], cfg, s.toasts[r]);
        }
    }

    // ------------------------------------------------------------------ status row

    private void status(BottomState s) {
        int n = Math.min(s.statusCount, cfg.statusMax);
        if (n == 0) return;
        int framePx = HudLine.pixelWidth(art.buff);
        int pitch = framePx + cfg.statusGap;
        HudText stacks = art.numerals(HudText.Family.SMALL, "stack");
        int x = skillLeft();
        boolean prevHarmful = false;
        for (int i = 0; i < n; i++) {
            BottomState.Status st = s.status[i];
            if (i > 0 && st.harmful && !prevHarmful) x += cfg.statusGroupGap;
            Glyphs.Glyph frame = st.harmful
                    ? (st.flash && art.debuffFlash != null ? art.debuffFlash : art.debuff)
                    : (st.flash && art.buffFlash != null ? art.buffFlash : art.buff);
            line.glyph(x, frame);
            line.glyph(x + cfg.statusIconOffset, art.statusIcon(st.icon));
            if (st.stacks > 1) {
                String label = Integer.toString(Math.min(99, st.stacks));
                if (stacks.supports(label)) stacks.drawRight(line, x + framePx, label);
            }
            x += pitch;
            prevHarmful = st.harmful;
        }
    }

    // ------------------------------------------------------------------ skill bar

    private void skills(BottomState s, HudSettings.Scale scale) {
        int slotPx = HudLine.pixelWidth(art.slot);
        int left = skillLeft();
        HudText seconds = numeralsFor(HudText.Family.FONT, "skill", scale);
        HudText small = art.numerals(HudText.Family.SMALL, "skill");
        for (int i = 0; i < BottomState.SLOTS; i++) {
            BottomState.Slot sl = s.slots[i];
            int x = left + i * (slotPx + cfg.skillGap);
            Glyphs.Glyph frame = switch (sl.mode) {
                case EMPTY -> or(art.slotEmpty, art.slot);
                case ACTIVE -> or(art.slotActive, art.slot);
                case READY_FLASH -> or(art.slotReady, art.slot);
                default -> art.slot;
            };
            line.glyph(x, frame);
            if (sl.mode != BottomState.SlotMode.EMPTY) {
                line.glyph(x + cfg.skillIconOffset, art.skillIcon(sl.skillId));
                switch (sl.mode) {
                    case ACTIVE, COOLDOWN -> {
                        if (sl.step > 0) line.glyph(x, art.cooldown[Math.clamp(sl.step, 1, 8)]);
                    }
                    case NO_MANA -> line.glyph(x, art.noMana);
                    case LOCKED -> line.glyph(x, or(art.silenced, art.noMana));
                    case READY_FLASH -> line.glyph(x, art.glowReady);
                    default -> {
                    }
                }
                if (sl.silenced && sl.mode != BottomState.SlotMode.LOCKED) line.glyph(x, or(art.silenced, art.noMana));
                if (!sl.label.isEmpty()) {
                    HudText t = seconds.supports(sl.label) && seconds.width(sl.label) <= slotPx - 4 ? seconds : small;
                    if (t.supports(sl.label)) t.drawCentered(line, x + slotPx / 2, sl.label);
                }
            }
            line.glyph(x, art.key(sl.key, sl.keyName));
        }
    }

    private HudText numeralsFor(HudText.Family preferred, String variant, HudSettings.Scale scale) {
        HudText.Family f = scale == HudSettings.Scale.COMPACT ? HudText.Family.SMALL : preferred;
        HudText t = art.numerals(f, variant);
        return t.complete() ? t : art.numerals(HudText.Family.SMALL, variant);
    }

    private static Glyphs.Glyph or(Glyphs.Glyph a, Glyphs.Glyph b) {
        return a != null ? a : b;
    }

    // ------------------------------------------------------------------ resource bars

    /** Fill pixels for a fraction: never 0 for a non-empty pool, never full for a pool that is not full. */
    public static int fillPx(double frac, int span) {
        if (!(frac > 0)) return 0;
        int w = (int) Math.round(Math.min(1, frac) * span);
        if (w == 0) w = 1;
        if (frac < 1 && w >= span) w = span - 1;
        return Math.min(span, w);
    }

    /** Shield segment width: at least 1 px for any shield, at most the whole bar. */
    public static int shieldPx(int hpPx, double shieldFrac, int span) {
        if (!(shieldFrac > 0)) return 0;
        return Math.clamp((int) Math.round(Math.min(1, shieldFrac) * span), 1, span);
    }

    /**
     * Start of the shield segment (relative to the fill start): it continues the HP fill, and where HP + shield would
     * overflow the bar it slides left over the end of the HP fill, so a shield on a (nearly) full bar stays visible.
     */
    public static int shieldStart(int hpPx, int shieldPx, int span) {
        return Math.max(0, Math.min(hpPx, span - shieldPx));
    }

    private void bars(BottomState s, HudSettings.Scale scale) {
        if (!art.barsReady) return;
        int span = barSpan();
        int half = cfg.hotbarHalf;
        // ---- HP: socket on the left, grows to the right
        int hpX = -half;
        int fx = hpX + cfg.barInsetOuter;
        boolean pulseLow = s.lowHp && s.pulse;
        line.glyph(hpX, pulseLow && art.hpFrameLow != null ? art.hpFrameLow : art.hpFrame);
        int w = fillPx(s.hpFrac, span);
        int wt = fillPx(s.hpTrailFrac, span);
        if (art.barTrail != null && wt > w) art.barTrail.draw(line, fx, wt, false);
        FillSet hpSet = pulseLow && art.hpLow != null ? art.hpLow : art.hpFill;
        hpSet.draw(line, fx, w, false);
        if (art.hpShield != null && s.shieldFrac > 0) {
            int ws = shieldPx(w, s.shieldFrac, span);
            art.hpShield.draw(line, fx + shieldStart(w, ws, span), ws, false);
        }
        number(fx + span / 2, s.hp, s.hpMax, span, scale);
        // ---- MP: socket on the right, grows to the left
        int mpPx = HudLine.pixelWidth(art.mpFrame);
        int mpX = half - mpPx;
        int mx1 = mpX + mpPx - 1 - cfg.barInsetOuter;
        line.glyph(mpX, s.lowMp && art.mpFrameLow != null ? art.mpFrameLow : art.mpFrame);
        if (s.mpMax > 0) {
            int m = fillPx(s.mpFrac, span);
            int mt = fillPx(s.mpTrailFrac, span);
            if (art.barTrail != null && mt > m) art.barTrail.draw(line, mx1 - mt + 1, mt, false);
            art.mpFill.draw(line, mx1 - m + 1, m, true);
            number(mx1 - span / 2 + 1, s.mp, s.mpMax, span, scale);
        }
    }

    private void number(int centerX, long cur, long max, int span, HudSettings.Scale scale) {
        String text = NumberText.pair(cur, max, cfg.spacedSlash);
        HudText big = art.numerals(HudText.Family.FONT, "bar");
        HudText small = art.numerals(HudText.Family.SMALL, "bar");
        int room = span - 4;
        HudText t = scale == HudSettings.Scale.NORMAL && big.complete() && big.supports(text) && big.width(text) <= room ? big : small;
        if (t == small && small.width(text) > room) {
            String compact = NumberText.compact(cur) + "/" + NumberText.compact(max);
            if (small.width(compact) <= span) text = compact;
        }
        if (t.supports(text)) t.drawCentered(line, centerX, text);
    }

    // ------------------------------------------------------------------ text fallback

    /** Readable one-line version for clients without the resource pack. */
    public Component text(BottomState s) {
        if (!s.visible) return Component.empty();
        List<Component> parts = new ArrayList<>(4);
        Component shield = s.shield > 0
                ? Messages.get("hud.text.shield", Text.ph("value", NumberText.grouped(s.shield)))
                : Component.empty();
        parts.add(Messages.get(s.lowHp ? "hud.text.hp_low" : "hud.text.hp",
                Text.ph("value", NumberText.pair(s.hp, s.hpMax, false)), Text.ph("shield", shield)));
        if (s.mpMax > 0) parts.add(Messages.get("hud.text.mp", Text.ph("value", NumberText.pair(s.mp, s.mpMax, false))));
        if (s.stance) {
            List<Component> slots = new ArrayList<>(BottomState.SLOTS);
            for (int i = 0; i < BottomState.SLOTS; i++) {
                BottomState.Slot sl = s.slots[i];
                String key = switch (sl.mode) {
                    case EMPTY -> "hud.text.slot.empty";
                    case ACTIVE -> "hud.text.slot.active";
                    case COOLDOWN -> sl.label.isEmpty() ? "hud.text.slot.gcd" : "hud.text.slot.cooldown";
                    case NO_MANA -> "hud.text.slot.no_mana";
                    case LOCKED -> "hud.text.slot.locked";
                    default -> sl.silenced ? "hud.text.slot.locked" : "hud.text.slot.ready";
                };
                if (sl.silenced && sl.mode != BottomState.SlotMode.EMPTY) key = "hud.text.slot.locked";
                slots.add(Messages.get(key, Text.ph("key", sl.keyName == null ? Integer.toString(sl.key) : sl.keyName), Text.ph("name", shortName(sl.name)),
                        Text.ph("time", sl.label)));
            }
            parts.add(Component.join(JoinConfiguration.separator(Messages.get("hud.text.slot_separator")), slots));
        }
        if (s.statusCount > 0) {
            List<Component> st = new ArrayList<>(s.statusCount);
            for (int i = 0; i < Math.min(s.statusCount, cfg.statusMax); i++) {
                BottomState.Status e = s.status[i];
                Component name = Messages.has(e.nameKey) ? Messages.get(e.nameKey) : Component.text(e.id);
                st.add(Messages.get(e.harmful ? "hud.text.debuff" : "hud.text.buff", Text.ph("name", name),
                        Text.ph("stacks", e.stacks > 1 ? "×" + e.stacks : "")));
            }
            parts.add(Component.join(JoinConfiguration.separator(Component.space()), st));
        }
        return Component.join(JoinConfiguration.separator(Messages.get("hud.text.separator")), parts);
    }

    static String shortName(String name) {
        if (name == null) return "";
        return name.length() <= 5 ? name : name.substring(0, 4) + "…";
    }
}
