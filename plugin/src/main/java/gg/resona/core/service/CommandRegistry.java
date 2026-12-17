package gg.resona.core.service;

import com.mojang.brigadier.tree.LiteralCommandNode;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import org.bukkit.plugin.Plugin;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * Collects Brigadier commands from modules during enable and registers them in the Paper
 * COMMANDS lifecycle event (which also re-runs on {@code /minecraft:reload}).
 *
 * <p>Build nodes with {@code Commands.literal(...)}. Player-facing commands should have a Korean
 * literal and an English alias (e.g. "메뉴" + "menu").
 */
public final class CommandRegistry {

    private record Entry(LiteralCommandNode<CommandSourceStack> node, String description, Collection<String> aliases) {
    }

    private final List<Entry> entries = new ArrayList<>();

    public void register(LiteralCommandNode<CommandSourceStack> node, String description, String... aliases) {
        entries.add(new Entry(node, description, List.of(aliases)));
    }

    public void install(Plugin plugin) {
        plugin.getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event -> {
            Commands commands = event.registrar();
            for (Entry e : entries) commands.register(e.node(), e.description(), e.aliases());
        });
    }
}
