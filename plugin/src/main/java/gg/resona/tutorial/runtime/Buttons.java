package gg.resona.tutorial.runtime;

import gg.resona.core.text.Messages;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;

/** Clickable chat buttons ("[다시 보기]") that run a player command. */
public final class Buttons {

    /** Root of the player command, used in click events. */
    public static final String COMMAND = "/튜토리얼";

    private Buttons() {
    }

    public static Component of(String labelKey, String hoverKey, String command) {
        return Messages.get(labelKey).clickEvent(ClickEvent.runCommand(command)).hoverEvent(HoverEvent.showText(Messages.get(hoverKey)));
    }

    public static String sub(String sub) {
        return COMMAND + " " + sub;
    }
}
