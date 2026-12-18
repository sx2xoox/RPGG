package gg.resona.npc.model;

import java.util.List;

/**
 * One step of a conversation: what the NPC says and what the player can answer.
 *
 * @param speaker    NPC id whose name and portrait are shown, null = the dialogue's NPC
 * @param text       spoken text (MiniMessage; {@code <newline>} = paragraph). Paged automatically.
 * @param onEnter    actions run when the node is shown
 * @param choices    responses (at most four)
 * @param next       node shown by the single "continue" response when there are no choices, or null
 * @param extensions accepts extra choices from other modules ({@link gg.resona.npc.hook.DialogueExtension})
 * @param branch     router node: no text; after its actions the first branch whose condition holds is entered
 *                   (the last branch is unconditional). Lets one choice lead to class-, level- or flag-specific lines.
 * @param mood       speaker's expression on this node ({@link #MOODS}), null = the default face. Picks the portrait
 *                   glyph {@code screen.portrait.<portrait>.<mood>} (docs/modules/npc_presentation.md §6.2).
 */
public record DialogueNode(String id, String speaker, String text, List<Action> onEnter, List<Choice> choices, String next,
                           boolean extensions, List<DialogueDef.Entry> branch, String mood) {

    /** Portrait expressions a node may ask for (§6.2): glad, worried, angry, surprised. */
    public static final List<String> MOODS = List.of("smile", "worry", "angry", "surprise");

    public DialogueNode {
        onEnter = List.copyOf(onEnter);
        choices = List.copyOf(choices);
        branch = List.copyOf(branch);
    }

    public DialogueNode(String id, String speaker, String text, List<Action> onEnter, List<Choice> choices, String next,
                        boolean extensions, List<DialogueDef.Entry> branch) {
        this(id, speaker, text, onEnter, choices, next, extensions, branch, null);
    }

    public DialogueNode(String id, String speaker, String text, List<Action> onEnter, List<Choice> choices, String next,
                        boolean extensions) {
        this(id, speaker, text, onEnter, choices, next, extensions, List.of(), null);
    }

    public boolean router() {
        return !branch.isEmpty();
    }

    public boolean terminal() {
        return choices.isEmpty() && next == null;
    }
}
