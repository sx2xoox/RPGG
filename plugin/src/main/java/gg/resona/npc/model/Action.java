package gg.resona.npc.model;

import java.util.Map;

/**
 * One dialogue action ({@code actions:} on a node or a choice). Pure data, run by the dialogue runner in order.
 */
public sealed interface Action {

    /** True for actions that leave the conversation (open another screen or move the player). */
    default boolean leaves() {
        return false;
    }

    /** {@code set_flag}: flag = value. */
    record SetFlag(String key, int value) implements Action {
    }

    /** {@code add_flag}: flag += by (clamped at 0). */
    record AddFlag(String key, int by) implements Action {
    }

    /** {@code clear_flag}. */
    record ClearFlag(String key) implements Action {
    }

    /** {@code give_item}: once per character, guarded by the {@code once} flag. */
    record GiveItem(String item, int amount, String once) implements Action {
    }

    /** {@code open}: built-in menu or a feature hook ({@code shop}, {@code bank} ...) with arguments. */
    record Open(String target, Map<String, String> args) implements Action {
        public Open {
            args = Map.copyOf(args);
        }

        @Override
        public boolean leaves() {
            return true;
        }
    }

    /** {@code quest_accept}. */
    record QuestAccept(String quest) implements Action {
    }

    /** {@code quest_turnin}. */
    record QuestTurnIn(String quest) implements Action {
    }

    /** {@code teleport}: to a hub anchor or a waystone arrival point. */
    record Teleport(String anchor, String waystone) implements Action {
        @Override
        public boolean leaves() {
            return true;
        }
    }

    /** {@code command}: console command; must match {@code modules/npc.yml commands.whitelist}. */
    record Command(String command) implements Action {
    }

    /** {@code sound}: plays to the player. */
    record Sound(String key, float pitch) implements Action {
    }
}
