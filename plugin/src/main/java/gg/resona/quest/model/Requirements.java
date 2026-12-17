package gg.resona.quest.model;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Who can take a quest.
 *
 * @param level    minimum character level
 * @param maxLevel maximum character level (0 = none)
 * @param quests   quests that must have been turned in
 * @param flags    dialogue flag → minimum value
 * @param noFlags  dialogue flags that must be unset (0)
 * @param classes  class ids allowed (empty = all)
 */
public record Requirements(int level, int maxLevel, List<String> quests, Map<String, Integer> flags, List<String> noFlags,
                           Set<String> classes) {

    public static final Requirements NONE = new Requirements(1, 0, List.of(), Map.of(), List.of(), Set.of());

    public Requirements {
        quests = List.copyOf(quests);
        flags = Map.copyOf(flags);
        noFlags = List.copyOf(noFlags);
        classes = Set.copyOf(classes);
    }
}
