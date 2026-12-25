package gg.resona.hud.art;

import gg.resona.core.text.Glyphs;
import gg.resona.hud.HudConfig;
import gg.resona.hud.MarkerKind;
import gg.resona.hud.Toast;
import gg.resona.hud.layout.DayPhase;
import gg.resona.hud.layout.FillSet;
import gg.resona.hud.layout.GlyphSource;
import gg.resona.hud.layout.HudText;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeSet;

/**
 * Every HUD glyph resolved once from the pack ({@code glyphs.json}), grouped by HUD part (ART.md §13). Rebuilt on
 * reload. Each part has a readiness flag: a part whose required glyphs are missing is drawn with the text fallback
 * instead of half-drawn art. Per-id icons (skills, status effects) are resolved lazily and cached.
 */
public final class HudArt {

    static final int[] RUNS = {1, 2, 4, 8, 16, 32, 64};
    /** Action-bar notification rows the HUD can use (glyph variants {@code @toast0..2}). */
    public static final int BOTTOM_TOAST_ROWS = 3;

    /**
     * Glyph variant of the toast strip (and its inline icons) for action-bar notification row r. Text uses the
     * screen line font at the matching top ({@code toasts.bottom-text-tops}).
     */
    public static String bottomToastVariant(int row) {
        return "toast" + row;
    }

    /** One complete set of toast strip glyphs (base for the title lines, or one action-bar row variant). */
    public static final class ToastArt {
        public final String variant;
        public final Map<Toast.Kind, Glyphs.Glyph> left = new EnumMap<>(Toast.Kind.class);
        public final Glyphs.Glyph right;
        public final FillSet mid;
        public final boolean ready;
        private final GlyphSource src;
        private final Map<String, Glyphs.Glyph> icons = new HashMap<>();

        ToastArt(GlyphSource src, String variant) {
            this.src = src;
            this.variant = variant;
            String sfx = variant == null ? "" : "@" + variant;
            boolean ok = true;
            for (Toast.Kind k : Toast.Kind.values()) {
                Glyphs.Glyph g = src.find("hud.toast.left_" + k.id() + sfx);
                if (g != null) left.put(k, g);
                else ok = false;
            }
            right = src.find("hud.toast.right" + sfx);
            mid = FillSet.resolve(src, "hud.toast.mid_", RUNS_128, null, variant);
            ready = ok && right != null && mid != null;
        }

        /** Left cap for a kind (INFO when the kind's cap is missing). */
        public Glyphs.Glyph cap(Toast.Kind k) {
            Glyphs.Glyph g = left.get(k);
            return g != null ? g : left.get(Toast.Kind.INFO);
        }

        /** Inline icon at this strip's height ({@code <name>@<variant>} for a row variant), or null. */
        public Glyphs.Glyph icon(String name) {
            if (name == null) return null;
            if (variant == null) return src.find(name);
            return icons.computeIfAbsent(name, n -> src.find(n + "@" + variant));
        }
    }
    /**
     * A boss's own health bar: the frames of its flowing fluid and a hairline frame, each in a left and a right half
     * (tools/pack/gen/boss_bars.py). The fluid is always drawn whole; what is not filled is covered from the right.
     */
    public record BossSkin(Glyphs.Glyph[] left, Glyphs.Glyph[] right, Glyphs.Glyph frameLeft, Glyphs.Glyph frameRight,
                           Glyphs.Glyph[] name) {
        public static final int INTERIOR = 200, HALF = INTERIOR / 2, FLOW = 40, CAP = 3;
    }

    /** The parts every {@link BossSkin} shares. */
    public record SkinParts(FillSet empty, Glyphs.Glyph[] ends, FillSet[] veil, Glyphs.Glyph[][] edge, Glyphs.Glyph[][] rim,
                            Glyphs.Glyph[] spray, FillSet shield,
                            Glyphs.Glyph tick, Glyphs.Glyph tickSpent, Glyphs.Glyph rageLeft, Glyphs.Glyph rageRight, Lettering numbers) {
        /** Steps of the lost part from flare to trough; swings of the surface (calm, moved, struck) and their pictures. */
        public static final int VEILS = 14, SWINGS = 3, WAVES = 10, EDGE_L = 8, EDGE_R = 4, SPRAY = 7, SPRAY_W = 30;
    }

    /**
     * Smooth lettering of the boss bars. A picture has {@link #PAD} px of halo on both sides; a name is cut into pieces
     * of {@link #PIECE} px; digits stand in cells of {@link #DIGIT} px.
     */
    public record Lettering(Glyphs.Glyph[] digits, Glyphs.Glyph lv, Glyphs.Glyph percent) {
        public static final int PAD = 2, PIECE = 60, DIGIT = 6, GAP = 5;
    }

    static final int[] RUNS_128 = {1, 2, 4, 8, 16, 32, 64, 128};

    private final GlyphSource src;
    private final List<String> missing = new ArrayList<>();
    private final List<String> missingRequired = new ArrayList<>();

    // bars
    public final Glyphs.Glyph hpFrame, hpFrameLow, mpFrame, mpFrameLow;
    public final FillSet hpFill, hpLow, hpShield, mpFill, barTrail;
    // skill bar
    public final Glyphs.Glyph slot, slotActive, slotReady, slotEmpty, glowReady, noMana, silenced;
    public final Glyphs.Glyph[] cooldown = new Glyphs.Glyph[9];
    public final Glyphs.Glyph[] keys = new Glyphs.Glyph[7];
    private final java.util.Map<String, Glyphs.Glyph> modKeys = new java.util.HashMap<>();
    private Glyphs.Glyph keyOther;

    /** Key tab of a skill slot: the client mod's key when it has one, else the stance number. */
    public Glyphs.Glyph key(int number, String name) {
        Glyphs.Glyph g = name == null ? null : modKeys.getOrDefault(name, keyOther);
        return g != null ? g : keys[Math.clamp(number, 1, 6)];
    }
    // status
    public final Glyphs.Glyph buff, buffFlash, debuff, debuffFlash;
    // compass
    public final Glyphs.Glyph compassFrame, north, east, south, west, tick, tickMajor, needle, above, below, edgeLeft, edgeRight;
    public final Map<MarkerKind, Glyphs.Glyph> markers = new EnumMap<>(MarkerKind.class);
    public final Map<DayPhase, Glyphs.Glyph> time = new EnumMap<>(DayPhase.class);
    // plates
    public final Glyphs.Glyph plateLeft, plateRight, hostileLeft, hostileRight;
    public final FillSet plateMid, hostileMid;
    // bosses with their own bar
    public final SkinParts skin;
    private final Map<String, Optional<BossSkin>> bossSkins = new java.util.concurrent.ConcurrentHashMap<>();
    // toasts
    public final Map<Toast.Kind, Glyphs.Glyph> toastLeft;
    public final Glyphs.Glyph toastRight;
    public final FillSet toastMid;
    /** Toast strip on a top title line (base glyphs). */
    public final ToastArt toast;
    /**
     * Toast strips in the action bar above the skill bar, row 0 lowest ({@code hud.toast.*@toast<r>}, docs/modules/hud.md
     * §11). Entries are null where the pack has no such variant.
     */
    public final ToastArt[] bottomToasts = new ToastArt[BOTTOM_TOAST_ROWS];
    // boss
    public final Glyphs.Glyph bossFrame, bossFrameEnrage, pip, pipSpent;
    public final FillSet bossFill, bossEnrage, bossTrail, bossShield;
    // tracker
    public final Glyphs.Glyph trackerIcon;
    // numerals: [family][variant]
    private final Map<String, HudText> numerals = new HashMap<>();

    public final boolean barsReady, skillsReady, statusReady, compassReady, plateReady, toastReady, bossReady;
    /** Number of consecutive action-bar toast rows from row 0 whose art exists (0 = notifications stay on top). */
    public final int bottomToastRows;

    private final Map<String, Glyphs.Glyph> skillIcons = new HashMap<>();
    private final Map<String, Glyphs.Glyph> statusIcons = new HashMap<>();
    private final TreeSet<String> missingIcons = new TreeSet<>();

    public HudArt(GlyphSource src, HudConfig cfg) {
        this.src = src;
        hpFrame = req("hud.hp.frame");
        hpFrameLow = opt("hud.hp.frame_low");
        mpFrame = req("hud.mp.frame");
        mpFrameLow = opt("hud.mp.frame_low");
        hpFill = fill("hud.hp.fill_", RUNS, "hud.hp.edge", true);
        hpLow = fill("hud.hp.low_", RUNS, "hud.hp.edge", false);
        hpShield = fill("hud.hp.shield_", RUNS, "hud.hp.shield_edge", false);
        mpFill = fill("hud.mp.fill_", RUNS, "hud.mp.edge", true);
        barTrail = fill("hud.bar.trail_", RUNS, null, false);

        slot = req("hud.skill.slot");
        slotActive = opt("hud.skill.slot_active");
        slotReady = opt("hud.skill.slot_ready");
        slotEmpty = opt("hud.skill.slot_empty");
        glowReady = opt("hud.skill.glow_ready");
        noMana = opt("hud.skill.no_mana");
        silenced = opt("hud.skill.silenced");
        boolean cdOk = true;
        for (int i = 1; i <= 8; i++) {
            cooldown[i] = req("hud.skill.cooldown_" + i);
            cdOk &= cooldown[i] != null;
        }
        for (int i = 1; i <= 6; i++) keys[i] = opt("hud.skill.key_" + i);
        keyOther = opt("hud.skill.key_other");
        for (String k : gg.resona.client.ClientLinks.LABELS) {
            Glyphs.Glyph g = opt("hud.skill.key_" + k.toLowerCase(java.util.Locale.ROOT));
            if (g != null) modKeys.put(k, g);
        }

        buff = req("hud.status.frame_buff");
        buffFlash = opt("hud.status.frame_buff_flash");
        debuff = req("hud.status.frame_debuff");
        debuffFlash = opt("hud.status.frame_debuff_flash");

        compassFrame = req("hud.compass.frame");
        north = req("hud.compass.n");
        east = req("hud.compass.e");
        south = req("hud.compass.s");
        west = req("hud.compass.w");
        tick = req("hud.compass.tick");
        tickMajor = req("hud.compass.tick_major");
        needle = req("hud.compass.needle");
        above = opt("hud.compass.above");
        below = opt("hud.compass.below");
        edgeLeft = opt("hud.compass.edge_left");
        edgeRight = opt("hud.compass.edge_right");
        for (MarkerKind k : MarkerKind.values()) {
            Glyphs.Glyph g = opt("hud.compass." + k.id());
            if (g != null) markers.put(k, g);
        }
        for (DayPhase p : DayPhase.values()) {
            Glyphs.Glyph g = opt("hud.time." + p.id());
            if (g != null) time.put(p, g);
        }

        plateLeft = req("hud.plate.left");
        plateRight = req("hud.plate.right");
        plateMid = fill("hud.plate.mid_", RUNS_128, null, true);
        hostileLeft = opt("hud.plate_hostile.left");
        hostileRight = opt("hud.plate_hostile.right");
        hostileMid = fill("hud.plate_hostile.mid_", RUNS_128, null, false);

        boolean toastsOk = true;
        for (Toast.Kind k : Toast.Kind.values()) toastsOk &= req("hud.toast.left_" + k.id()) != null;
        req("hud.toast.right");
        fill("hud.toast.mid_", RUNS_128, null, true);
        toast = new ToastArt(src, null);
        toastLeft = toast.left;
        toastRight = toast.right;
        toastMid = toast.mid;
        for (int r = 0; r < BOTTOM_TOAST_ROWS; r++) {
            ToastArt row = new ToastArt(src, bottomToastVariant(r));
            if (row.ready) {
                bottomToasts[r] = row;
            } else {
                missing.add("hud.toast.*@" + bottomToastVariant(r));
            }
        }

        bossFrame = req("hud.boss.frame");
        bossFrameEnrage = opt("hud.boss.frame_enrage");
        pip = opt("hud.boss.pip");
        pipSpent = opt("hud.boss.pip_spent");
        bossFill = fill("hud.boss.fill_", RUNS_128, "hud.boss.edge", true);
        bossEnrage = fill("hud.boss.enrage_", RUNS_128, "hud.boss.enrage_edge", false);
        bossTrail = fill("hud.boss.trail_", RUNS_128, null, false);
        bossShield = fill("hud.boss.shield_", RUNS_128, null, false);

        skin = skinParts();

        trackerIcon = opt("icon.ui.quest_in_progress");

        int kern = cfg.numberKern;
        for (HudText.Family f : HudText.Family.values()) {
            for (String v : new String[]{"bar", "skill", "stack", "boss"}) {
                numerals.put(f.name() + "@" + v, new HudText(src, f, v, kern));
            }
        }

        barsReady = hpFrame != null && mpFrame != null && hpFill != null && mpFill != null
                && numerals(HudText.Family.SMALL, "bar").complete();
        skillsReady = slot != null && cdOk;
        statusReady = buff != null && debuff != null;
        compassReady = compassFrame != null && north != null && east != null && south != null && west != null
                && tick != null && tickMajor != null && needle != null;
        plateReady = plateLeft != null && plateRight != null && plateMid != null;
        toastReady = toastsOk && toast.ready;
        int rows = 0;
        while (rows < BOTTOM_TOAST_ROWS && bottomToasts[rows] != null) rows++;
        bottomToastRows = rows;
        bossReady = bossFrame != null && bossFill != null && plateReady;
    }

    /** A part without which its HUD group falls back to text. */
    private Glyphs.Glyph req(String name) {
        Glyphs.Glyph g = src.find(name);
        if (g == null) {
            missing.add(name);
            missingRequired.add(name);
        }
        return g;
    }

    /** A part whose absence only drops one detail (a state frame, an overlay). */
    private Glyphs.Glyph opt(String name) {
        Glyphs.Glyph g = src.find(name);
        if (g == null) missing.add(name);
        return g;
    }

    private FillSet fill(String prefix, int[] sizes, String edge, boolean required) {
        FillSet f = FillSet.resolve(src, prefix, sizes, edge);
        if (f == null) {
            String name = prefix + "<" + sizes[0] + ".." + sizes[sizes.length - 1] + ">";
            missing.add(name);
            if (required) missingRequired.add(name);
        } else if (edge != null && !src.has(edge)) {
            missing.add(edge);
        }
        return f;
    }

    /** Numeral renderer for a family and variant ({@code bar}, {@code skill}, {@code stack}, {@code boss}). */
    public HudText numerals(HudText.Family family, String variant) {
        return numerals.get(family.name() + "@" + variant);
    }

    /** The own health bar of a boss, or null when it has none (the common bar is drawn then). */
    public BossSkin bossSkin(String mob) {
        if (mob == null || skin == null) return null;
        return bossSkins.computeIfAbsent(mob, id -> {
            String p = "hud.bossbar." + id + ".";
            Glyphs.Glyph fl = src.find(p + "frame_l"), fr = src.find(p + "frame_r");
            if (fl == null || fr == null) return Optional.empty();
            Glyphs.Glyph[] l = new Glyphs.Glyph[BossSkin.FLOW], r = new Glyphs.Glyph[BossSkin.FLOW];
            for (int k = 0; k < l.length; k++) {
                l[k] = src.find(p + "f" + k + "l");
                r[k] = src.find(p + "f" + k + "r");
                if (l[k] == null || r[k] == null) return Optional.empty();
            }
            List<Glyphs.Glyph> name = new ArrayList<>();
            for (Glyphs.Glyph g; (g = src.find(p + "name_" + name.size())) != null; ) name.add(g);
            return name.isEmpty() ? Optional.empty() : Optional.of(new BossSkin(l, r, fl, fr, name.toArray(Glyphs.Glyph[]::new)));
        }).orElse(null);
    }

    private SkinParts skinParts() {
        String p = "hud.bossbar.";
        Glyphs.Glyph[] ends = new Glyphs.Glyph[BossSkin.CAP];
        for (int i = 0; i < ends.length; i++) ends[i] = opt(p + "end_" + (i + 1));
        Glyphs.Glyph[] digits = new Glyphs.Glyph[10];
        for (int i = 0; i < 10; i++) digits[i] = opt(p + "num." + i);
        FillSet[] veil = new FillSet[SkinParts.VEILS];
        for (int i = 0; i < veil.length; i++) veil[i] = fill(p + "veil" + i + "_", RUNS_128, null, false);
        Glyphs.Glyph[][] edge = new Glyphs.Glyph[SkinParts.SWINGS][SkinParts.WAVES], rim = new Glyphs.Glyph[SkinParts.SWINGS][SkinParts.WAVES];
        for (int i = 0; i < SkinParts.SWINGS; i++) {
            for (int k = 0; k < SkinParts.WAVES; k++) {
                edge[i][k] = opt(p + "edge" + i + "_" + k);
                rim[i][k] = opt(p + "rim" + i + "_" + k);
            }
        }
        Glyphs.Glyph[] spray = new Glyphs.Glyph[SkinParts.SPRAY];
        for (int k = 0; k < spray.length; k++) spray[k] = opt(p + "spray_" + k);
        SkinParts s = new SkinParts(fill(p + "empty_", RUNS_128, null, false), ends, veil, edge, rim, spray,
                fill(p + "shield_", RUNS_128, null, false), opt(p + "tick"), opt(p + "tick_spent"),
                opt(p + "rage_l"), opt(p + "rage_r"),
                new Lettering(digits, opt(p + "num.lv"), opt(p + "num.percent")));
        boolean whole = s.empty != null && !java.util.Arrays.asList(veil).contains(null) && s.shield != null && ends[0] != null && ends[1] != null && ends[2] != null;
        return whole ? s : null;
    }

    /** HUD skill icon {@code icon.skill.<id>} (16×16, ART.md §13.1), or null. */
    public Glyphs.Glyph skillIcon(String skillId) {
        if (skillId == null) return null;
        return skillIcons.computeIfAbsent(skillId, id -> {
            Glyphs.Glyph g = src.find("icon.skill." + id);
            if (g == null) missingIcons.add("icon.skill." + id);
            return g;
        });
    }

    /** Status icon on the HUD row: {@code <icon>@hud}, or null. */
    public Glyphs.Glyph statusIcon(String icon) {
        if (icon == null) return null;
        return statusIcons.computeIfAbsent(icon, n -> {
            Glyphs.Glyph g = src.find(n + "@hud");
            if (g == null) missingIcons.add(n + "@hud");
            return g;
        });
    }

    public Glyphs.Glyph glyph(String name) {
        return src.find(name);
    }

    /** Names the HUD looked for and did not find (static parts). */
    public List<String> missing() {
        return Collections.unmodifiableList(missing);
    }

    /** Missing parts that disable a whole HUD group (subset of {@link #missing}). */
    public List<String> missingRequired() {
        return Collections.unmodifiableList(missingRequired);
    }

    /** Per-id icons requested so far that do not exist. */
    public List<String> missingIcons() {
        return List.copyOf(missingIcons);
    }
}
