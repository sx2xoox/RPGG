package gg.resona.quest.model;

import org.jetbrains.annotations.Nullable;

import java.util.Locale;
import java.util.Set;

/**
 * One objective of a stage.
 *
 * @param keys    activity keys that count (mob ids, item ids, NPC id, zone id or {@code poi:<id>}, interact ids,
 *                recipe, node, dungeon, skill ids). Empty = any key.
 * @param ranks   KILL: mob ranks that count (normal, elite, champion, boss, world_boss); empty = any
 * @param zones   KILL: zones the kill must happen in; empty = anywhere
 * @param tags    KILL: spawn tags that count; empty = any
 * @param sources COLLECT (picked mode): pickup sources that count (loot, npc, salvage, gem_combine); empty = any
 * @param count   how many times / how many items
 * @param level   LEVEL_UP: level to reach; ENHANCE: minimum enhancement level; DUNGEON_CLEAR: minimum tier
 * @param chance  KILL: chance that a matching kill counts (searching bodies for a page ...), 1 = always
 * @param text    objective line (MiniMessage, system style) shown as "{text} 3/8"
 * @param marker  compass target; null = derived (TALK: the NPC)
 * @param scene   TALK: conversation that completes the objective (null = any conversation with the NPC)
 * @param shared  KILL: party members nearby share the kill (default true)
 */
public record Objective(String id, ObjectiveType type, Set<String> keys, Set<String> ranks, Set<String> zones,
                        Set<String> tags, Set<String> sources, int count, int level, CollectMode mode, boolean consume,
                        double chance, String text, @Nullable Target marker, @Nullable Scene scene, boolean shared) {

    public enum CollectMode {
        /** Progress = matching items in the inventory (recounted); turned in items are taken when {@code consume}. */
        INVENTORY,
        /** Progress = matching items picked up after accepting. */
        PICKED;

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public Objective {
        keys = Set.copyOf(keys);
        ranks = Set.copyOf(ranks);
        zones = Set.copyOf(zones);
        tags = Set.copyOf(tags);
        sources = Set.copyOf(sources);
        count = Math.max(1, count);
    }

    /** The single NPC of a TALK objective (first key), null when it has none. */
    public @Nullable String npc() {
        return type == ObjectiveType.TALK && !keys.isEmpty() ? keys.iterator().next() : null;
    }

    public boolean inventoryCount() {
        return type == ObjectiveType.COLLECT && mode == CollectMode.INVENTORY;
    }
}
