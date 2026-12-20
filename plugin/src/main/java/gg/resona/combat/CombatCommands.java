package gg.resona.combat;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.tree.LiteralCommandNode;
import gg.resona.combat.dummy.TrainingDummies;
import gg.resona.combat.status.StatusEffectEngine;
import gg.resona.core.service.CommandRegistry;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.core.util.Formats;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.command.brigadier.argument.ArgumentTypes;
import io.papermc.paper.command.brigadier.argument.resolvers.selector.PlayerSelectorArgumentResolver;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Locale;

/**
 * Admin command {@code /rpgcombat} (alias {@code /rcombat}):
 * <pre>
 * dummy spawn [level]            spawn a training dummy at your position
 * dummy remove                   remove the nearest dummy within 5 blocks
 * effect apply &lt;player&gt; &lt;effect&gt; &lt;seconds&gt; [stacks]
 * effect clear &lt;player&gt;
 * heal &lt;player&gt;                  full health and mana, clears harmful effects
 * log &lt;player&gt;                   toggle the server-log line per outgoing hit (every damage term);
 *                                  turning it off prints the per-component damage distribution
 * log &lt;player&gt; summary           print that distribution without toggling
 * </pre>
 */
final class CombatCommands {

    private final CombatService service;
    private final TrainingDummies dummies;

    CombatCommands(CombatService service, TrainingDummies dummies) {
        this.service = service;
        this.dummies = dummies;
    }

    void register(CommandRegistry registry) {
        LiteralCommandNode<CommandSourceStack> node = Commands.literal("rpgcombat")
                .requires(src -> src.getSender().hasPermission("resona.admin"))
                .then(Commands.literal("dummy")
                        .then(Commands.literal("spawn")
                                .executes(ctx -> spawnDummy(ctx, service.config().dummyDefaultLevel()))
                                .then(Commands.argument("level", IntegerArgumentType.integer(1, 200))
                                        .executes(ctx -> spawnDummy(ctx, IntegerArgumentType.getInteger(ctx, "level")))))
                        .then(Commands.literal("remove").executes(this::removeDummy)))
                .then(Commands.literal("effect")
                        .then(Commands.literal("apply")
                                .then(Commands.argument("player", ArgumentTypes.player())
                                        .then(Commands.argument("effect", StringArgumentType.word())
                                                .suggests((ctx, b) -> {
                                                    String rem = b.getRemainingLowerCase();
                                                    for (String id : service.effects().registry().asMap().keySet()) {
                                                        if (id.startsWith(rem)) b.suggest(id);
                                                    }
                                                    return b.buildFuture();
                                                })
                                                .then(Commands.argument("seconds", DoubleArgumentType.doubleArg(0.05, 3600))
                                                        .executes(ctx -> applyEffect(ctx, 1))
                                                        .then(Commands.argument("stacks", IntegerArgumentType.integer(1, 100))
                                                                .executes(ctx -> applyEffect(ctx, IntegerArgumentType.getInteger(ctx, "stacks"))))))))
                        .then(Commands.literal("clear")
                                .then(Commands.argument("player", ArgumentTypes.player()).executes(this::clearEffects))))
                .then(Commands.literal("heal")
                        .then(Commands.argument("player", ArgumentTypes.player()).executes(this::heal)))
                .then(Commands.literal("log")
                        .then(Commands.argument("player", ArgumentTypes.player()).executes(this::toggleLog)
                                .then(Commands.literal("summary").executes(this::logSummary))))
                .build();
        registry.register(node, "RESONA 전투 관리 명령", "rcombat");
    }

    private static Player player(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        List<Player> list = ctx.getArgument("player", PlayerSelectorArgumentResolver.class).resolve(ctx.getSource());
        return list.getFirst();
    }

    private int spawnDummy(CommandContext<CommandSourceStack> ctx, int level) {
        CommandSender sender = ctx.getSource().getSender();
        Entity exec = ctx.getSource().getExecutor();
        if (!(exec instanceof Player p)) {
            Messages.send(sender, "combat.cmd.players_only");
            return 0;
        }
        dummies.spawn(p.getLocation(), level);
        Messages.send(sender, "combat.cmd.dummy_spawned", Text.ph("level", level));
        return Command.SINGLE_SUCCESS;
    }

    private int removeDummy(CommandContext<CommandSourceStack> ctx) {
        CommandSender sender = ctx.getSource().getSender();
        Entity exec = ctx.getSource().getExecutor();
        if (!(exec instanceof Player p)) {
            Messages.send(sender, "combat.cmd.players_only");
            return 0;
        }
        if (!dummies.removeNearest(p.getLocation(), 5)) {
            Messages.send(sender, "combat.cmd.dummy_none");
            return 0;
        }
        Messages.send(sender, "combat.cmd.dummy_removed");
        return Command.SINGLE_SUCCESS;
    }

    private int applyEffect(CommandContext<CommandSourceStack> ctx, int stacks) throws CommandSyntaxException {
        CommandSender sender = ctx.getSource().getSender();
        Player target = player(ctx);
        String id = StringArgumentType.getString(ctx, "effect").toLowerCase(Locale.ROOT);
        double seconds = DoubleArgumentType.getDouble(ctx, "seconds");
        if (service.player(target) == null) {
            Messages.send(sender, "combat.cmd.no_character", Text.ph("player", target.getName()));
            return 0;
        }
        StatusEffectEngine.ApplyResult r = service.applyEffect(target, id, null, (int) Math.max(1, Math.round(seconds * 20)), stacks, 0, null);
        switch (r) {
            case APPLIED, REFRESHED, CONVERTED -> {
                Messages.send(sender, "combat.cmd.effect_applied", Text.ph("player", target.getName()),
                        Text.ph("effect", Messages.get("combat.effect." + id + ".name")), Text.ph("seconds", Formats.decimal(seconds)));
                return Command.SINGLE_SUCCESS;
            }
            case UNKNOWN_EFFECT -> Messages.send(sender, "combat.cmd.effect_unknown", Text.ph("effect", id));
            case IMMUNE -> Messages.send(sender, "combat.cmd.effect_immune", Text.ph("player", target.getName()));
            default -> Messages.send(sender, "combat.cmd.effect_failed", Text.ph("player", target.getName()));
        }
        return 0;
    }

    private int clearEffects(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        Player target = player(ctx);
        service.effects().clear(target);
        Messages.send(ctx.getSource().getSender(), "combat.cmd.effect_cleared", Text.ph("player", target.getName()));
        return Command.SINGLE_SUCCESS;
    }

    private int toggleLog(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        Player target = player(ctx);
        boolean on = service.toggleDamageLog(target.getUniqueId());
        Messages.send(ctx.getSource().getSender(), on ? "combat.cmd.log_on" : "combat.cmd.log_off", Text.ph("player", target.getName()));
        if (!on) printLogSummary(ctx.getSource().getSender(), target);
        return Command.SINGLE_SUCCESS;
    }

    private int logSummary(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        printLogSummary(ctx.getSource().getSender(), player(ctx));
        return Command.SINGLE_SUCCESS;
    }

    /** Distribution lines to the sender and the server log, so a controlled cast series is quotable. */
    private void printLogSummary(CommandSender sender, Player target) {
        var stats = service.damageLogStats(target.getUniqueId());
        if (stats == null || stats.isEmpty()) {
            Messages.send(sender, "combat.cmd.log_summary_empty", Text.ph("player", target.getName()));
            return;
        }
        Messages.send(sender, "combat.cmd.log_summary", Text.ph("player", target.getName()),
                Text.ph("count", stats.total()));
        for (String line : stats.summaryLines()) {
            sender.sendMessage(net.kyori.adventure.text.Component.text("  " + line));
            service.logger().info("[dmg-summary] " + target.getName() + " " + line);
        }
    }

    private int heal(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        CommandSender sender = ctx.getSource().getSender();
        Player target = player(ctx);
        Combatant c = service.player(target);
        if (c == null || target.isDead()) {
            Messages.send(sender, "combat.cmd.no_character", Text.ph("player", target.getName()));
            return 0;
        }
        var s = ((gg.resona.combat.engine.PlayerCombatant) c).session();
        s.setHealth(s.maxHealth());
        s.setMana(s.maxMana());
        service.effects().cleanse(target);
        target.setFireTicks(0);
        Messages.send(sender, "combat.cmd.healed", Text.ph("player", target.getName()));
        return Command.SINGLE_SUCCESS;
    }
}
