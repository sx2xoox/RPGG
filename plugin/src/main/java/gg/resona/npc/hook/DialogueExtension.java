package gg.resona.npc.hook;

import gg.resona.profile.PlayerSession;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.Consumer;

/**
 * Adds choices to NPC conversations from another module, e.g. the quest module listing the quests an NPC can
 * give or take back. Only nodes marked {@code extensions: true} (the greeting hub of an NPC) receive them.
 * When the node has no room left, all extra choices are folded into one "다른 용건" list.
 */
@FunctionalInterface
public interface DialogueExtension {

    /** Extra choice: label (one line, ≤ 13 Hangul), tooltip, optional icon (null = bullet), click handler. */
    record Choice(Component label, List<Component> tooltip, @Nullable ItemStack icon, Consumer<Player> onPick) {
        public Choice {
            tooltip = tooltip == null ? List.of() : List.copyOf(tooltip);
        }
    }

    List<Choice> choices(PlayerSession session, NpcContext context);
}
