package gg.resona.quest.model;

import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * A step of a quest. All objectives must be done to move on; with {@code ordered} only the first unfinished one
 * takes progress. {@code journal} is the step description shown in the journal and as the tracker's first line.
 */
public record Stage(String id, List<Objective> objectives, boolean ordered, String journal,
                    @Nullable DialogueRef startDialogue, @Nullable DialogueRef endDialogue, @Nullable Target marker) {

    public Stage {
        objectives = List.copyOf(objectives);
    }
}
