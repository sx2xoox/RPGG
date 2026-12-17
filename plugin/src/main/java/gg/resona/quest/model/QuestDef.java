package gg.resona.quest.model;

import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * A quest definition ({@code content/quests}) or a compiled bounty ({@code content/bounties}).
 *
 * @param chapter     main story chapter (0 = none)
 * @param order       sort order inside the chapter / zone
 * @param title       MiniMessage title
 * @param summary     one-line summary (journal list)
 * @param description journal lore paragraphs
 * @param giver       NPC that offers it (null = only granted by {@code auto_accept} or commands)
 * @param turnIn      NPC that takes it back (null = completes by itself when the objectives are done)
 * @param level       quest level: reward scaling, gear item level, the journal's "권장 레벨"
 * @param zone        zone it belongs to (journal grouping, bounty pools)
 * @param timeLimit   seconds to finish after accepting (0 = none)
 * @param autoAccept  accepted as soon as the requirements are met (tutorial hand-offs, story follow-ups)
 * @param offer       what the giver says when offering it
 * @param progress    what the giver / turn-in NPC says while it is not done
 * @param complete    what the turn-in NPC says when it is handed in
 * @param bounty      board data for bounties, null for quests
 */
public record QuestDef(String id, QuestType type, int chapter, int order, String title, String summary,
                       List<String> description, @Nullable String giver, @Nullable String turnIn, int level, @Nullable String zone,
                       Requirements requires, List<Stage> stages, Rewards rewards, Repeat repeat, boolean abandonable,
                       int timeLimit, boolean autoAccept, Scene offer, Scene progress, Scene complete,
                       @Nullable BountyInfo bounty) {

    public QuestDef {
        description = List.copyOf(description);
        stages = List.copyOf(stages);
    }

    public boolean repeatable() {
        return repeat != Repeat.NONE;
    }

    public Stage stage(int index) {
        return stages.get(Math.clamp(index, 0, stages.size() - 1));
    }
}
