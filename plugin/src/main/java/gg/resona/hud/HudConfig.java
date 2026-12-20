package gg.resona.hud;

import org.bukkit.configuration.ConfigurationSection;

import java.util.Locale;
import java.util.function.Consumer;

/**
 * {@code modules/hud.yml}. Every value is range-checked; out-of-range or malformed values fall back to the
 * default with a warning. Layout values are the art kit's insets (ART.md §13); positions are derived from glyph
 * widths at runtime, so only the art's inner margins live here.
 */
public final class HudConfig {

    public enum RenderMode { AUTO, GLYPH, TEXT }

    /** Where notifications go in the glyph HUD. */
    public enum ToastPosition {
        /** Action bar, stacked above the skill bar (needs the {@code @toast<r>} art rows; else falls back to TOP). */
        BOTTOM,
        /** Top title lines under the compass and zone plate. */
        TOP
    }

    /** Default line-font tops of the action-bar notification rows (row 0 lowest), docs/modules/hud.md §2. */
    public static final int[] DEFAULT_BOTTOM_TOAST_TOPS = {-15, -32, -49};

    // render
    public final RenderMode mode;
    public final boolean assumePackLoaded;
    public final boolean spacesInGlyphFonts;
    // timing
    public final int frameTicks;
    public final long keepaliveMs;
    public final long toastMs;
    public final long lowPulseMs;
    public final long readyFlashMs;
    public final long trailHoldMs;
    public final long trailDecayMs;
    public final long compactPlateMs;
    public final long statusFlashMs;
    public final int skillPollTicks;
    // thresholds
    public final double lowHealth;
    public final double lowMana;
    // toasts
    public final int toastsVisible;
    public final int toastsVisibleCompact;
    public final int toastsQueued;
    public final long toastQueueAgeMs;
    public final int toastTextWidth;
    public final long lootMergeMs;
    public final boolean lootToasts;
    public final boolean currencyToasts;
    public final boolean skillFeedbackToasts;
    public final ToastPosition toastPosition;
    /** Line-font top of each action-bar notification row (row 0 lowest). */
    public final int[] bottomToastTops;
    // compass
    public final double pxPerDegree;
    public final int tickStep;
    public final int compassInset;
    public final double verticalThreshold;
    public final int maxMarkers;
    public final boolean showTime;
    // text font (screen framework line font)
    public final String textFace;
    public final int textTop;
    // tracker
    public final int trackerLines;
    public final int trackerWidth;
    public final int teamSyncTicks;
    // layout
    public final int hotbarHalf;
    public final int barInsetOuter;
    public final int barInsetInner;
    public final int skillGap;
    public final int skillIconOffset;
    public final int statusGap;
    public final int statusGroupGap;
    public final int statusIconOffset;
    public final int statusMax;
    public final int bossInset;
    public final int plateMargin;
    public final int toastMargin;
    public final int numberKern;
    public final boolean spacedSlash;
    public final boolean xpBar;

    private HudConfig(ConfigurationSection c, Consumer<String> warn) {
        Reader r = new Reader(c, warn);
        mode = r.mode("render.mode", RenderMode.AUTO);
        assumePackLoaded = r.bool("render.assume-pack-loaded", true);
        spacesInGlyphFonts = r.bool("render.spaces-in-glyph-fonts", false);
        frameTicks = r.integer("timing.frame-ticks", 2, 1, 20);
        keepaliveMs = r.integer("timing.keepalive-ms", 1500, 250, 2500);
        toastMs = r.integer("timing.toast-ms", 3000, 500, 30_000);
        lowPulseMs = r.integer("timing.low-pulse-ms", 500, 100, 5000);
        readyFlashMs = r.integer("timing.ready-flash-ms", 500, 0, 5000);
        trailHoldMs = r.integer("timing.trail-hold-ms", 350, 0, 5000);
        trailDecayMs = r.integer("timing.trail-decay-ms", 550, 50, 5000);
        compactPlateMs = r.integer("timing.compact-plate-ms", 6000, 1000, 60_000);
        statusFlashMs = r.integer("timing.status-flash-ms", 3000, 0, 60_000);
        skillPollTicks = r.integer("timing.skill-poll-ticks", 10, 1, 100);
        lowHealth = r.decimal("thresholds.low-health", 0.25, 0, 1);
        lowMana = r.decimal("thresholds.low-mana", 0.15, 0, 1);
        toastsVisible = r.integer("toasts.max-visible", 3, 1, 4);
        toastsVisibleCompact = r.integer("toasts.max-visible-compact", 2, 1, 4);
        toastsQueued = r.integer("toasts.max-queued", 12, 0, 64);
        toastQueueAgeMs = r.integer("toasts.max-queue-age-ms", 8000, 0, 120_000);
        toastTextWidth = r.integer("toasts.max-text-width", 220, 40, 400);
        lootMergeMs = r.integer("toasts.loot-merge-ms", 4000, 0, 60_000);
        lootToasts = r.bool("toasts.loot", true);
        currencyToasts = r.bool("toasts.currency", true);
        skillFeedbackToasts = r.bool("toasts.skill-feedback", true);
        toastPosition = r.position("toasts.position", ToastPosition.BOTTOM);
        bottomToastTops = r.ints("toasts.bottom-text-tops", DEFAULT_BOTTOM_TOAST_TOPS, -256, 256);
        pxPerDegree = r.decimal("compass.px-per-degree", 0.75, 0.25, 4);
        tickStep = r.integer("compass.tick-step", 15, 5, 90);
        compassInset = r.integer("compass.inset", 11, 0, 60);
        verticalThreshold = r.decimal("compass.vertical-threshold", 6, 1, 256);
        maxMarkers = r.integer("compass.max-markers", 8, 1, 32);
        showTime = r.bool("compass.time-of-day", true);
        textFace = r.string("text-font.face", "body");
        textTop = r.integer("text-font.top", 6, -64, 256);
        trackerLines = r.integer("tracker.max-lines", 5, 1, 14);
        trackerWidth = r.integer("tracker.max-width", 188, 80, 320);
        teamSyncTicks = r.integer("tracker.team-sync-ticks", 20, 1, 200);
        hotbarHalf = r.integer("layout.hotbar-half-width", 91, 40, 200);
        barInsetOuter = r.integer("layout.bar-inset-outer", 13, 0, 60);
        barInsetInner = r.integer("layout.bar-inset-inner", 3, 0, 60);
        skillGap = r.integer("layout.skill-gap", 2, 0, 20);
        skillIconOffset = r.integer("layout.skill-icon-offset", 2, 0, 10);
        statusGap = r.integer("layout.status-gap", 1, 0, 10);
        statusGroupGap = r.integer("layout.status-group-gap", 3, 0, 20);
        statusIconOffset = r.integer("layout.status-icon-offset", 1, 0, 10);
        statusMax = r.integer("layout.status-max", 10, 1, 16);
        bossInset = r.integer("layout.boss-inset", 15, 0, 60);
        plateMargin = r.integer("layout.plate-text-margin", 4, 0, 20);
        toastMargin = r.integer("layout.toast-text-margin", 3, 0, 20);
        numberKern = r.integer("layout.number-kern", -2, -4, 2);
        spacedSlash = r.bool("layout.spaced-slash", false);
        xpBar = r.bool("xp-bar.drive", true);
    }

    public static HudConfig load(ConfigurationSection c, Consumer<String> warn) {
        return new HudConfig(c, warn);
    }

    /** Defaults only (tests). */
    public static HudConfig defaults() {
        return new HudConfig(null, s -> {
        });
    }

    private record Reader(ConfigurationSection c, Consumer<String> warn) {
        boolean present(String path) {
            return c != null && c.contains(path, true);
        }

        int integer(String path, int def, int min, int max) {
            if (!present(path)) return def;
            Object o = c.get(path);
            if (!(o instanceof Number n) || n.doubleValue() != Math.rint(n.doubleValue())) {
                warn.accept(path + ": expected a whole number, using " + def);
                return def;
            }
            long v = n.longValue();
            if (v < min || v > max) {
                warn.accept(path + ": " + v + " outside " + min + ".." + max + ", using " + def);
                return def;
            }
            return (int) v;
        }

        double decimal(String path, double def, double min, double max) {
            if (!present(path)) return def;
            Object o = c.get(path);
            if (!(o instanceof Number n) || !Double.isFinite(n.doubleValue())) {
                warn.accept(path + ": expected a number, using " + def);
                return def;
            }
            double v = n.doubleValue();
            if (v < min || v > max) {
                warn.accept(path + ": " + v + " outside " + min + ".." + max + ", using " + def);
                return def;
            }
            return v;
        }

        boolean bool(String path, boolean def) {
            if (!present(path)) return def;
            Object o = c.get(path);
            if (!(o instanceof Boolean b)) {
                warn.accept(path + ": expected true/false, using " + def);
                return def;
            }
            return b;
        }

        String string(String path, String def) {
            if (!present(path)) return def;
            String s = c.getString(path);
            if (s == null || s.isBlank()) {
                warn.accept(path + ": empty, using " + def);
                return def;
            }
            return s.trim();
        }

        ToastPosition position(String path, ToastPosition def) {
            if (!present(path)) return def;
            String s = c.getString(path, "");
            try {
                return ToastPosition.valueOf(s.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException ex) {
                warn.accept(path + ": unknown position '" + s + "' (bottom, top), using " + def.name().toLowerCase(Locale.ROOT));
                return def;
            }
        }

        int[] ints(String path, int[] def, int min, int max) {
            if (!present(path)) return def.clone();
            java.util.List<?> list = c.getList(path);
            if (list == null || list.isEmpty()) {
                warn.accept(path + ": expected a list of whole numbers, using " + java.util.Arrays.toString(def));
                return def.clone();
            }
            int[] out = new int[list.size()];
            for (int i = 0; i < out.length; i++) {
                Object o = list.get(i);
                if (!(o instanceof Number n) || n.doubleValue() != Math.rint(n.doubleValue())
                        || n.longValue() < min || n.longValue() > max) {
                    warn.accept(path + ": entry " + o + " is not a whole number in " + min + ".." + max + ", using "
                            + java.util.Arrays.toString(def));
                    return def.clone();
                }
                out[i] = n.intValue();
            }
            return out;
        }

        RenderMode mode(String path, RenderMode def) {
            if (!present(path)) return def;
            String s = c.getString(path, "");
            try {
                return RenderMode.valueOf(s.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException ex) {
                warn.accept(path + ": unknown mode '" + s + "' (auto, glyph, text), using " + def.name().toLowerCase(Locale.ROOT));
                return def;
            }
        }
    }
}
