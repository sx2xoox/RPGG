package gg.resona.social.common;

import gg.resona.core.text.Messages;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;

/**
 * Clickable chat buttons. Commands use the English literals ({@code /party accept <name>}) so they work whatever the
 * client language; names are validated Minecraft names, never free text.
 */
public final class Buttons {

    private Buttons() {
    }

    public static Component run(String labelKey, String hoverKey, String command) {
        return Messages.get(labelKey).clickEvent(ClickEvent.runCommand(command)).hoverEvent(HoverEvent.showText(Messages.get(hoverKey)));
    }

    public static Component suggest(Component label, Component hover, String command) {
        return label.clickEvent(ClickEvent.suggestCommand(command)).hoverEvent(HoverEvent.showText(hover));
    }

    public static Component accept(String command) {
        return run("social.button.accept", "social.button.accept_hover", command);
    }

    public static Component decline(String command) {
        return run("social.button.decline", "social.button.decline_hover", command);
    }
}
