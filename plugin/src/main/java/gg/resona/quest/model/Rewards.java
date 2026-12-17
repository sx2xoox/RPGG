package gg.resona.quest.model;

import java.util.List;
import java.util.Map;

/**
 * What a quest pays on turn-in.
 *
 * @param xp           flat experience
 * @param xpShare      experience as a share of the XP needed for the next level at the quest level (bounties: the
 *                     player's level)
 * @param gold         flat gold
 * @param goldPerLevel extra gold per level (quest level, bounties: the player's level)
 * @param tokens       bounty tokens
 * @param items        always given
 * @param choice       pick one (only items the character's class can use are offered)
 * @param reputation   faction id → amount (sent to the reputation hook)
 * @param flags        dialogue flags set (always {@code quest.*})
 * @param titles       title ids (sent to the title hook)
 */
public record Rewards(long xp, double xpShare, long gold, long goldPerLevel, long tokens, List<RewardItem> items,
                      List<RewardItem> choice, Map<String, Integer> reputation, Map<String, Integer> flags,
                      List<String> titles) {

    public static final Rewards NONE = new Rewards(0, 0, 0, 0, 0, List.of(), List.of(), Map.of(), Map.of(), List.of());

    public Rewards {
        items = List.copyOf(items);
        choice = List.copyOf(choice);
        reputation = Map.copyOf(reputation);
        flags = Map.copyOf(flags);
        titles = List.copyOf(titles);
    }

    /** Gold paid at a level. */
    public long gold(int level) {
        return Math.max(0, gold + goldPerLevel * Math.max(1, level));
    }

    public boolean isEmpty() {
        return xp <= 0 && xpShare <= 0 && gold <= 0 && goldPerLevel <= 0 && tokens <= 0 && items.isEmpty()
                && choice.isEmpty() && reputation.isEmpty() && flags.isEmpty() && titles.isEmpty();
    }
}
