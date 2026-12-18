package gg.resona.ui.data;

/**
 * Account data {@code ui.settings}: preferences owned by the ui module (shared by all characters). Plain Gson POJO:
 * add fields, never change a field's type.
 */
public final class UiSettings {

    /** Volume of UI cues (menu clicks, open/close, denied) in percent, 0..100 in steps of {@link #VOLUME_STEP}. */
    public int uiVolume = 100;
    /** Welcome-back panel in chat when the account logs in. */
    public boolean welcome = true;
    /** Shift + F (swap hands) opens the main menu when no class weapon is held. */
    public boolean menuKey = true;
    /** Join and leave notices of other players in chat. */
    public boolean joinNotices = true;

    public static final int VOLUME_STEP = 25;

    /** Volume as a 0..1 factor (invalid stored values are clamped). */
    public double volumeFactor() {
        return Math.clamp(uiVolume, 0, 100) / 100.0;
    }

    /** Next volume step when cycling up (100 wraps to 0). */
    public static int nextVolume(int current) {
        int c = Math.clamp(current, 0, 100);
        int snapped = c / VOLUME_STEP * VOLUME_STEP;
        return snapped >= 100 ? 0 : snapped + VOLUME_STEP;
    }

    /** Previous volume step when cycling down (0 wraps to 100). */
    public static int previousVolume(int current) {
        int c = Math.clamp(current, 0, 100);
        int snapped = (c + VOLUME_STEP - 1) / VOLUME_STEP * VOLUME_STEP;
        return snapped <= 0 ? 100 : snapped - VOLUME_STEP;
    }
}
