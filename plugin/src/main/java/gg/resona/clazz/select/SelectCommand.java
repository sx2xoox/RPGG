package gg.resona.clazz.select;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.tree.LiteralCommandNode;
import gg.resona.clazz.ClassService;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.command.brigadier.argument.ArgumentTypes;
import io.papermc.paper.command.brigadier.argument.resolvers.selector.PlayerSelectorArgumentResolver;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/**
 * {@code /rpgselect [player]} (permission {@code resona.admin}): saves the active character and returns the
 * player to character selection. Admin / QA entry point until the main menu offers "캐릭터 선택".
 */
final class SelectCommand {

    private SelectCommand() {
    }

    static LiteralCommandNode<CommandSourceStack> node(ClassService classes) {
        return Commands.literal("rpgselect")
                .requires(src -> src.getSender().hasPermission("resona.admin"))
                .executes(ctx -> run(ctx, classes, null))
                .then(Commands.argument("player", ArgumentTypes.player())
                        .executes(ctx -> run(ctx, classes, ctx.getArgument("player", PlayerSelectorArgumentResolver.class)
                                .resolve(ctx.getSource()).getFirst())))
                .build();
    }

    private static int run(CommandContext<CommandSourceStack> ctx, ClassService classes, Player target) {
        CommandSender sender = ctx.getSource().getSender();
        Player p = target != null ? target : sender instanceof Player self ? self : null;
        if (p == null) {
            sender.sendMessage(Messages.get("clazz.select.cmd.need_player"));
            return 0;
        }
        if (classes.inCharacterSelect(p)) {
            sender.sendMessage(Messages.get("clazz.select.cmd.already", Text.ph("player", p.getName())));
            return 0;
        }
        boolean ok = classes.returnToCharacterSelect(p);
        sender.sendMessage(Messages.get(ok ? "clazz.select.cmd.done" : "clazz.select.cmd.failed", Text.ph("player", p.getName())));
        return ok ? 1 : 0;
    }
}
