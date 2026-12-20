package gg.resona.hud.dialogue;

import gg.resona.profile.DataKey;

/**
 * Per-account dialogue preferences ({@code hud.dialogue}, stored next to {@code hud.settings}). Plain Gson POJO: add
 * fields, never change a field's type.
 */
public final class DialogueSettings {

    public static final DataKey<DialogueSettings> KEY = DataKey.account("hud.dialogue", DialogueSettings.class, DialogueSettings::new);

    /** Typewriter speed. */
    public enum Speed { SLOW, NORMAL, FAST, INSTANT }

    /** How NPC conversations are shown. */
    public enum Mode {
        /** HUD box over the game view (chat lines without the resource pack). */
        HUD,
        /** Chat lines with clickable answers. */
        CHAT,
        /** The chest dialogue screen. */
        SCREEN
    }

    public Speed textSpeed = Speed.NORMAL;
    public Mode mode = Mode.HUD;
    /** Holds chat (the talker's own line included) while talking and shows it when the conversation ends. */
    public boolean holdChat = true;
    /** Mouse chips next to the F chip in the hint row. */
    public boolean mouseHints = false;
    /** Soft tick while text types out. */
    public boolean tickSound = true;

    public Speed speed() {
        return textSpeed == null ? Speed.NORMAL : textSpeed;
    }

    public Mode modeOrDefault() {
        return mode == null ? Mode.HUD : mode;
    }

    public DialogueSettings copy() {
        DialogueSettings s = new DialogueSettings();
        s.textSpeed = speed();
        s.mode = modeOrDefault();
        s.holdChat = holdChat;
        s.mouseHints = mouseHints;
        s.tickSound = tickSound;
        return s;
    }
}
