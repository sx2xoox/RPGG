package gg.resona.npc.model;

import java.util.List;

/**
 * A response the player can pick.
 *
 * @param text       label (MiniMessage, one line)
 * @param tooltip    extra tooltip lines (MiniMessage), may be empty
 * @param condition  visible/enabled only when true
 * @param showLocked when the condition fails: show the choice disabled with the unmet requirements instead of hiding it
 * @param actions    run in order when picked
 * @param next       node to go to, or null to end the conversation (also after a leaving action)
 */
public record Choice(String text, List<String> tooltip, Condition condition, boolean showLocked, List<Action> actions,
                     String next) {

    public Choice {
        tooltip = List.copyOf(tooltip);
        actions = List.copyOf(actions);
    }

    public boolean leaves() {
        return actions.stream().anyMatch(Action::leaves);
    }
}
