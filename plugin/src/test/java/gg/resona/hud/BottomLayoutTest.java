package gg.resona.hud;

import gg.resona.hud.art.HudArt;
import gg.resona.hud.layout.HudLine;
import gg.resona.hud.render.BottomRenderer;
import gg.resona.hud.render.BottomState;
import net.kyori.adventure.text.Component;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The bottom HUD line laid out with the real pack metrics: every position is relative to the screen centre, so the
 * same line is centred at any GUI scale. Expected numbers are the art kit's (ART.md §13.1, tools/pack/hud_preview.py).
 */
class BottomLayoutTest {

    private static final PackGlyphs PACK = PackGlyphs.INSTANCE;
    private static final HudConfig CFG = HudConfig.defaults();

    private static BottomState state() {
        BottomState s = new BottomState();
        s.visible = true;
        s.hp = 1250;
        s.hpMax = 1600;
        s.hpFrac = 1250 / 1600.0;
        s.hpTrailFrac = s.hpFrac;
        s.mp = 300;
        s.mpMax = 400;
        s.mpFrac = 0.75;
        s.mpTrailFrac = 0.75;
        return s;
    }

    private static PackGlyphs.Walk render(BottomState s, HudSettings.Scale scale) {
        BottomRenderer r = new BottomRenderer(new HudArt(PACK, CFG), CFG);
        Component c = r.glyph(s, scale);
        return PACK.walk(c);
    }

    @Test
    void lineHasZeroAdvanceSoItStaysCentred() {
        BottomState s = state();
        s.stance = true;
        for (int i = 0; i < BottomState.SLOTS; i++) s.slots[i].mode = BottomState.SlotMode.EMPTY;
        assertEquals(0, render(s, HudSettings.Scale.NORMAL).pen());
    }

    @Test
    void barsSitFlushWithTheHotbar() {
        PackGlyphs.Walk w = render(state(), HudSettings.Scale.NORMAL);
        PackGlyphs.Placed hp = w.first("hud.hp.frame");
        PackGlyphs.Placed mp = w.first("hud.mp.frame");
        assertEquals(-CFG.hotbarHalf, hp.x());
        // MP frame mirrors the HP frame: its last pixel column is the hotbar's last column
        assertEquals(CFG.hotbarHalf - 1, mp.right());
        assertEquals(-hp.x() - 1, mp.right());
    }

    @Test
    void hpFillStartsAtTheInsetAndMpFillGrowsFromTheRight() {
        BottomState s = state();
        PackGlyphs.Walk w = render(s, HudSettings.Scale.NORMAL);
        BottomRenderer r = new BottomRenderer(new HudArt(PACK, CFG), CFG);
        int span = r.barSpan();
        assertEquals(65, span);
        List<PackGlyphs.Placed> hp = w.prefixed("hud.hp.fill_");
        int left = hp.stream().mapToInt(PackGlyphs.Placed::x).min().orElseThrow();
        assertEquals(-CFG.hotbarHalf + CFG.barInsetOuter, left);
        int covered = hp.stream().mapToInt(p -> Integer.parseInt(p.name().substring("hud.hp.fill_".length()))).sum();
        assertEquals(BottomRenderer.fillPx(s.hpFrac, span), covered);
        List<PackGlyphs.Placed> mp = w.prefixed("hud.mp.fill_");
        int mpRight = mp.stream().mapToInt(p -> p.x() + Integer.parseInt(p.name().substring("hud.mp.fill_".length())) - 1).max().orElseThrow();
        PackGlyphs.Placed frame = w.first("hud.mp.frame");
        assertEquals(frame.x() + HudLine.pixelWidth(PACK.get("hud.mp.frame")) - 1 - CFG.barInsetOuter, mpRight);
    }

    @Test
    void numbersAreCentredInTheBarsAndSymmetric() {
        PackGlyphs.Walk w = render(state(), HudSettings.Scale.NORMAL);
        List<PackGlyphs.Placed> nums = w.placed().stream().filter(p -> p.name().endsWith("@bar")).toList();
        // "1,250/1,600" and "300/400" in the 4×5 font
        assertTrue(nums.stream().allMatch(p -> p.name().startsWith("hud.font.")), nums.toString());
        List<PackGlyphs.Placed> hpNums = nums.stream().filter(p -> p.x() < 0).toList();
        int hl = hpNums.getFirst().x();
        int hr = hpNums.getLast().right();
        // centre of the HP digits = centre of the 65 px fill interior (−78 … −14) → −46
        assertEquals(-46, (hl + hr) / 2.0, 1.0);
        List<PackGlyphs.Placed> mpNums = nums.stream().filter(p -> p.x() > 0).toList();
        int ml = mpNums.getFirst().x();
        int mr = mpNums.getLast().right();
        assertEquals(46, (ml + mr) / 2.0, 1.0);
    }

    @Test
    void compactScaleUsesTheSmallNumerals() {
        PackGlyphs.Walk w = render(state(), HudSettings.Scale.COMPACT);
        assertTrue(w.placed().stream().filter(p -> p.name().endsWith("@bar")).allMatch(p -> p.name().startsWith("hud.small.")));
    }

    @Test
    void largePoolsFallBackToCompactNumbers() {
        BottomState s = state();
        s.hp = 1_234_567;
        s.hpMax = 2_000_000;
        s.hpFrac = 0.6;
        PackGlyphs.Walk w = render(s, HudSettings.Scale.NORMAL);
        assertTrue(w.has("hud.font.m@bar") || w.has("hud.small.m@bar"), w.names().toString());
    }

    @Test
    void skillBarIsCentredWithFixedPitch() {
        BottomState s = state();
        s.stance = true;
        for (int i = 0; i < BottomState.SLOTS; i++) {
            s.slots[i].skillId = "test_" + i;
            s.slots[i].mode = BottomState.SlotMode.IDLE;
        }
        PackGlyphs.Walk w = render(s, HudSettings.Scale.NORMAL);
        List<PackGlyphs.Placed> slots = w.all("hud.skill.slot");
        assertEquals(5, slots.size());
        int slotPx = HudLine.pixelWidth(PACK.get("hud.skill.slot"));
        assertEquals(20, slotPx);
        for (int i = 0; i < 5; i++) assertEquals(-54 + i * (slotPx + CFG.skillGap), slots.get(i).x());
        // left edge and right edge mirror each other around the centre column
        assertEquals(-slots.getFirst().x() - 1, slots.getLast().right());
        for (int i = 1; i <= 5; i++) assertEquals(slots.get(i - 1).x(), w.first("hud.skill.key_" + i).x());
    }

    @Test
    void cooldownShowsSweepStepAndSeconds() {
        BottomState s = state();
        s.stance = true;
        BottomState.Slot sl = s.slots[0];
        sl.skillId = "x";
        sl.mode = BottomState.SlotMode.COOLDOWN;
        sl.step = 3;
        sl.label = "12";
        PackGlyphs.Walk w = render(s, HudSettings.Scale.NORMAL);
        assertEquals(-54, w.first("hud.skill.cooldown_3").x());
        List<PackGlyphs.Placed> digits = w.placed().stream().filter(p -> p.name().endsWith("@skill")).toList();
        assertEquals(2, digits.size());
        int l = digits.getFirst().x(), r = digits.getLast().right();
        // centred on the slot (x + 10)
        assertEquals(-54 + 10, (l + r) / 2.0, 1.0);
    }

    @Test
    void outOfManaAndReadyOverlays() {
        BottomState s = state();
        s.stance = true;
        s.slots[0].skillId = "a";
        s.slots[0].mode = BottomState.SlotMode.NO_MANA;
        s.slots[1].skillId = "b";
        s.slots[1].mode = BottomState.SlotMode.READY_FLASH;
        PackGlyphs.Walk w = render(s, HudSettings.Scale.NORMAL);
        assertEquals(-54, w.first("hud.skill.no_mana").x());
        assertEquals(-54 + 22, w.first("hud.skill.glow_ready").x());
        assertEquals(-54 + 22, w.first("hud.skill.slot_ready").x());
    }

    @Test
    void statusRowStartsAtTheSkillBarAndSeparatesDebuffs() {
        BottomState s = state();
        String[][] fx = {{"haste", "false"}, {"shield", "false"}, {"burn", "true"}};
        for (int i = 0; i < fx.length; i++) {
            BottomState.Status st = s.status[i];
            st.id = fx[i][0];
            st.icon = "icon.status." + fx[i][0];
            st.harmful = Boolean.parseBoolean(fx[i][1]);
            st.stacks = i == 2 ? 3 : 1;
        }
        s.statusCount = 3;
        PackGlyphs.Walk w = render(s, HudSettings.Scale.NORMAL);
        List<PackGlyphs.Placed> buffs = w.all("hud.status.frame_buff");
        PackGlyphs.Placed debuff = w.first("hud.status.frame_debuff");
        assertEquals(-54, buffs.get(0).x());
        assertEquals(-54 + 11, buffs.get(1).x());
        assertEquals(-54 + 22 + CFG.statusGroupGap, debuff.x());
        assertEquals(debuff.x() + 1, w.first("icon.status.burn@hud").x());
        PackGlyphs.Placed stack = w.first("hud.small.3@stack");
        assertEquals(debuff.x() + 10, stack.right());
    }

    @Test
    void lowHealthPulsesTheFrame() {
        BottomState s = state();
        s.lowHp = true;
        s.pulse = true;
        assertTrue(render(s, HudSettings.Scale.NORMAL).has("hud.hp.frame_low"));
        s.pulse = false;
        assertFalse(render(s, HudSettings.Scale.NORMAL).has("hud.hp.frame_low"));
    }

    @Test
    void shieldFollowsTheHealthFill() {
        BottomState s = state();
        s.hpFrac = 0.5;
        s.shieldFrac = 0.2;
        PackGlyphs.Walk w = render(s, HudSettings.Scale.NORMAL);
        int fillEnd = -CFG.hotbarHalf + CFG.barInsetOuter + BottomRenderer.fillPx(0.5, 65);
        int shieldLeft = w.prefixed("hud.hp.shield_").stream().mapToInt(PackGlyphs.Placed::x).min().orElseThrow();
        assertEquals(fillEnd, shieldLeft);
    }

    @Test
    void shieldOnAFullBarOverlaysTheEndOfTheHealthFill() {
        BottomState s = state();
        s.hp = s.hpMax;
        s.hpFrac = 1;
        s.hpTrailFrac = 1;
        s.shieldFrac = 0.2;
        PackGlyphs.Walk w = render(s, HudSettings.Scale.NORMAL);
        int fillStart = -CFG.hotbarHalf + CFG.barInsetOuter;
        List<PackGlyphs.Placed> runs = w.prefixed("hud.hp.shield_");
        assertFalse(runs.isEmpty(), "a shield on a full bar must stay visible");
        int shieldLeft = runs.stream().mapToInt(PackGlyphs.Placed::x).min().orElseThrow();
        assertEquals(fillStart + 65 - 13, shieldLeft, "13 px (20 % of 65) ending at the bar's last column");
        // pure math: continues the fill while it fits, slides left when it would overflow, never past the start
        assertEquals(30, BottomRenderer.shieldStart(30, 10, 65));
        assertEquals(55, BottomRenderer.shieldStart(60, 10, 65));
        assertEquals(0, BottomRenderer.shieldStart(20, 65, 65));
        assertEquals(1, BottomRenderer.shieldPx(0, 0.001, 65));
        assertEquals(65, BottomRenderer.shieldPx(0, 3, 65));
        assertEquals(0, BottomRenderer.shieldPx(10, 0, 65));
    }

    @Test
    void hiddenStateIsEmpty() {
        BottomState s = new BottomState();
        BottomRenderer r = new BottomRenderer(new HudArt(PACK, CFG), CFG);
        assertEquals(Component.empty(), r.glyph(s, HudSettings.Scale.NORMAL));
    }

    @Test
    void missingBarArtDisablesTheGlyphLine() {
        BottomRenderer r = new BottomRenderer(new HudArt(PACK.without("hud.hp.frame"), CFG), CFG);
        assertFalse(r.glyphReady());
        assertTrue(new BottomRenderer(new HudArt(PACK, CFG), CFG).glyphReady());
    }

    @Test
    void fillPixelsNeverLie() {
        assertEquals(0, BottomRenderer.fillPx(0, 65));
        assertEquals(1, BottomRenderer.fillPx(0.0001, 65));
        assertEquals(64, BottomRenderer.fillPx(0.999, 65));
        assertEquals(65, BottomRenderer.fillPx(1, 65));
        assertEquals(33, BottomRenderer.fillPx(0.5, 65));
    }
}
