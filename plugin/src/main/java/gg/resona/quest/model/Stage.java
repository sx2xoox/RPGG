package gg.resona.quest.model;

import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * A step of a quest. All objectives must be done to move on; with {@code ordered} only the first unfinished one
 * takes progress. {@code journal} is the step description shown in the journal and as the tracker's first line.
 * {@code when} (nullable) makes the stage conditional on dialogue flags (see {@link StageCondition}).
 */
public record Stage(String id, List<Objective> objectives, boolean ordered, String journal,
                    @Nullable DialogueRef startDialogue, @Nullable DialogueRef endDialogue, @Nullable Target marker,
                    @Nullable StageCondition when) {

    public Stage {
        objectives = List.copyOf(objectives);
        if (when != null && when.isEmpty()) when = null;
    }

    public Stage(String id, List<Objective> objectives, boolean ordered, String journal,
                 @Nullable DialogueRef startDialogue, @Nullable DialogueRef endDialogue, @Nullable Target marker) {
        this(id, objectives, ordered, journal, startDialogue, endDialogue, marker, null);
    }
}
