package gg.resona.finale;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.tree.LiteralCommandNode;
import gg.resona.ResonaPlugin;
import gg.resona.core.content.ContentIssues;
import gg.resona.core.content.ContentRegistry;
import gg.resona.core.module.RpgModule;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.finale.content.EndingParser;
import gg.resona.finale.content.EndingValidator;
import gg.resona.finale.model.EndingDef;
import gg.resona.finale.runtime.EndingDirector;
import gg.resona.finale.runtime.VelkarEncounter;
import gg.resona.npc.DialogueService;
import gg.resona.npc.NpcService;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.command.brigadier.argument.ArgumentTypes;
import io.papermc.paper.command.brigadier.argument.resolvers.selector.PlayerSelectorArgumentResolver;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;

import java.util.List;
import java.util.function.BiConsumer;

/**
 * The end of the main story (docs/modules/velkar.md): the fight against Velkar on the spire
 * ({@link VelkarEncounter}) and the ending told afterwards ({@link EndingDirector}). Content:
 * {@code content/endings}. Admin command {@code /rpgfinale} (permission {@code resona.admin}):
 * <pre>
 * status                    fight state, phase, toll, queue
 * stop                      end the running fight without a winner
 * start &lt;player&gt;           start the fight for the player (skips the quest check)
 * ending &lt;player&gt;          play the ending now
 * reset &lt;player&gt;           clear the ending flags (it plays again with its rewards)
 * </pre>
 */
public final class FinaleModule implements RpgModule {

    private ResonaPlugin plugin;
    private ContentRegistry<EndingDef> endings;
    private VelkarEncounter encounter;
    private EndingDirector director;

    @Override
    public String id() {
        return "finale";
    }

    @Override
    public void enable(ResonaPlugin plugin) {
        this.plugin = plugin;
        endings = plugin.content().register("endings", new EndingParser());
        encounter = new VelkarEncounter(plugin);
        director = new EndingDirector(plugin, endings::asMap);
        plugin.getServer().getPluginManager().registerEvents(encounter, plugin);
        plugin.getServer().getPluginManager().registerEvents(director, plugin);
        plugin.services().find(DialogueService.class).ifPresent(d -> d.addExtension(director));
        plugin.content().validator(this::validate);
        encounter.start();
        director.start();
        commands();
    }

    private void validate(ContentIssues issues) {
        NpcService npcs = plugin.services().find(NpcService.class).orElse(null);
        EndingValidator.validate(endings.all(), id -> npcs == null || npcs.npc(id).isPresent(), EndingDirector.ENDING, issues);
    }

    private void commands() {
        LiteralCommandNode<CommandSourceStack> node = Commands.literal("rpgfinale")
                .requires(src -> src.getSender().hasPermission("resona.admin"))
                .then(Commands.literal("status").executes(ctx -> {
                    ctx.getSource().getSender().sendMessage(encounter.status());
                    return 1;
                }))
                .then(Commands.literal("stop").executes(ctx -> {
                    Messages.send(ctx.getSource().getSender(), encounter.abort() ? "finale.cmd.stopped" : "finale.cmd.no_fight");
                    return 1;
                }))
                .then(Commands.literal("start").then(target((ctx, p) -> {
                    if (encounter.begin(p, true)) Messages.send(ctx.getSource().getSender(), "finale.cmd.started", Text.ph("player", p.getName()));
                })))
                .then(Commands.literal("ending").then(target((ctx, p) -> {
                    director.play(p, false);
                    Messages.send(ctx.getSource().getSender(), "finale.cmd.ending", Text.ph("player", p.getName()));
                })))
                .then(Commands.literal("reset").then(target((ctx, p) -> {
                    director.reset(p);
                    Messages.send(ctx.getSource().getSender(), "finale.cmd.reset", Text.ph("player", p.getName()));
                })))
                .build();
        plugin.commands().register(node, "RESONA 최종장 관리", "rfin");
    }

    private com.mojang.brigadier.builder.RequiredArgumentBuilder<CommandSourceStack, ?> target(
            BiConsumer<CommandContext<CommandSourceStack>, Player> action) {
        return Commands.argument("player", ArgumentTypes.player()).executes(ctx -> {
            List<Player> ps;
            try {
                ps = ctx.getArgument("player", PlayerSelectorArgumentResolver.class).resolve(ctx.getSource());
            } catch (CommandSyntaxException ex) {
                return 0;
            }
            for (Player p : ps) action.accept(ctx, p);
            return ps.size();
        });
    }

    @Override
    public void reload(ResonaPlugin plugin) {
    }

    @Override
    public void disable(ResonaPlugin plugin) {
        if (encounter != null) {
            encounter.stop();
            HandlerList.unregisterAll(encounter);
        }
        if (director != null) {
            director.stop();
            HandlerList.unregisterAll(director);
            plugin.services().find(DialogueService.class).ifPresent(d -> d.removeExtension(director));
        }
        encounter = null;
        director = null;
    }
}
