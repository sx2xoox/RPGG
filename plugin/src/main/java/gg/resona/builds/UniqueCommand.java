package gg.resona.builds;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.tree.LiteralCommandNode;
import gg.resona.ResonaPlugin;
import gg.resona.builds.model.UniqueEffectDef;
import gg.resona.core.content.ContentRegistry;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.profile.PlayerSession;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.command.brigadier.argument.ArgumentTypes;
import io.papermc.paper.command.brigadier.argument.resolvers.selector.PlayerSelectorArgumentResolver;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.Map;
import java.util.TreeMap;

/** {@code /rpgunique} (alias {@code runique}), permission {@code resona.admin}: info, axes. */
final class UniqueCommand {

    private final ResonaPlugin plugin;
    private final ContentRegistry<UniqueEffectDef> registry;
    private final UniqueEngine engine;
    private final SummonController summons;

    UniqueCommand(ResonaPlugin plugin, ContentRegistry<UniqueEffectDef> registry, UniqueEngine engine, SummonController summons) {
        this.plugin = plugin;
        this.registry = registry;
        this.engine = engine;
        this.summons = summons;
    }

    LiteralCommandNode<CommandSourceStack> admin() {
        return Commands.literal("rpgunique")
                .requires(src -> src.getSender().hasPermission("resona.admin"))
                .then(Commands.literal("info").then(Commands.argument("player", ArgumentTypes.player()).executes(this::info)))
                .then(Commands.literal("axes").executes(this::axes))
                .build();
    }

    private int info(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        CommandSender to = ctx.getSource().getSender();
        Player p = ctx.getArgument("player", PlayerSelectorArgumentResolver.class).resolve(ctx.getSource()).getFirst();
        PlayerSession s = plugin.sessions().active(p);
        if (s == null) return 0;
        var list = engine.active(s);
        Messages.send(to, "builds.cmd.info_head", Text.ph("player", p.getName()), Text.ph("count", list.size()),
                Text.ph("summons", summons.count(p.getUniqueId())), Text.ph("total", summons.count()));
        for (UniqueEffectDef d : list) Messages.send(to, "builds.cmd.info_line", Text.ph("id", d.id()), Text.ph("name", Text.mm(d.name())));
        return list.size();
    }

    private int axes(CommandContext<CommandSourceStack> ctx) {
        Map<String, Integer> count = new TreeMap<>();
        for (UniqueEffectDef d : registry.all()) for (String a : d.axes()) count.merge(a, 1, Integer::sum);
        for (Map.Entry<String, Integer> e : count.entrySet())
            Messages.send(ctx.getSource().getSender(), "builds.cmd.axis_line", Text.ph("axis", Messages.get("builds.axis." + e.getKey())),
                    Text.ph("count", e.getValue()));
        return count.size();
    }
}
