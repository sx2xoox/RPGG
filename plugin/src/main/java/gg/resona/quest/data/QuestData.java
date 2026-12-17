package gg.resona.quest.data;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Character data {@code quest.progress}. */
public final class QuestData {
    public int version = 1;
    /** Accepted quests in accept order. */
    public LinkedHashMap<String, ActiveQuest> active = new LinkedHashMap<>();
    public Map<String, CompletedQuest> completed = new HashMap<>();
    /** Quests shown on the HUD tracker, most recent first. */
    public List<String> tracked = new ArrayList<>();
    public BountyBoard daily = new BountyBoard();
    public BountyBoard weekly = new BountyBoard();
    /** Quest flags while the NPC module is not running (otherwise its dialogue flags are used). */
    public Map<String, Integer> flags = new HashMap<>();
    /** Reputation earned while no reputation hook was registered; paid once one registers. */
    public Map<String, Integer> pendingReputation = new HashMap<>();
    /** Titles earned while no title hook was registered. */
    public List<String> pendingTitles = new ArrayList<>();
    /** Times a quest failed (time limit) or was abandoned, for the journal. */
    public Map<String, Integer> failed = new HashMap<>();
}
