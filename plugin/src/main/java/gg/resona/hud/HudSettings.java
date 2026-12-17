package gg.resona.hud;

/**
 * Per-account HUD preferences ({@code hud.settings}). Plain Gson POJO: add fields, never change a field's type.
 * Read and change through {@link HudService#settings} / {@link HudService#saveSettings} (the settings menu of the
 * ui module and the {@code /화면설정} command); changes apply on the next HUD frame.
 */
public final class HudSettings {

    /** Numeral size used in the HUD. */
    public enum Scale {
        /** 4×5 bold numerals ({@code hud.font.*}); falls back to the small set where a value would not fit. */
        NORMAL,
        /** 3×5 numerals ({@code hud.small.*}) everywhere. */
        COMPACT
    }

    /**
     * Minimal top HUD: the zone plate only appears for a few seconds after entering a zone, the time-of-day icon is
     * hidden and at most two notifications are stacked.
     */
    public boolean compact = false;

    /** Hides the quest tracker sidebar. */
    public boolean hideTracker = false;

    /** Numeral size preset. */
    public Scale scale = Scale.NORMAL;

    /** Always use the text HUD (accessibility, or a client without the resource pack). */
    public boolean textMode = false;

    public HudSettings copy() {
        HudSettings s = new HudSettings();
        s.compact = compact;
        s.hideTracker = hideTracker;
        s.scale = scale == null ? Scale.NORMAL : scale;
        s.textMode = textMode;
        return s;
    }

    /** Null-safe scale (older documents may lack the field). */
    public Scale scaleOrDefault() {
        return scale == null ? Scale.NORMAL : scale;
    }
}
