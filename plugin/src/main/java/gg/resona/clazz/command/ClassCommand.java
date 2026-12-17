package gg.resona.clazz.command;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.mojang.brigadier.tree.LiteralCommandNode;
import gg.resona.ResonaPlugin;
import gg.resona.clazz.ClassService;
import gg.resona.clazz.SkillService;
import gg.resona.clazz.model.ClassDef;
import gg.resona.clazz.skill.SkillDef;
import gg.resona.core.balance.Balance;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.profile.PlayerSession;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.command.brigadier.argument.ArgumentTypes;
import io.papermc.paper.command.brigadier.argument.resolvers.selector.PlayerSelectorArgumentResolver;
import net.kyori.adventure.text.Component;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.List;

/**
 * {@code /rpgclass} (alias {@code rclass}), permission {@code resona.admin}: setclass, setlevel,
 * resetskills, givepoints, cooldowns, info. Plus the player command {@code /skills}.
 */
public final class ClassCommand {

    private final ResonaPlugin plugin;
    private final ClassService classes;
    private final SkillService skills;

    public ClassCommand(ResonaPlugin plugin, ClassService classes, SkillService skills) {
        this.plugin = plugin;
        this.classes = classes;
        this.skills = skills;
    }

    public LiteralCommandNode<CommandSourceStack> admin() {
        SuggestionProvider<CommandSourceStack> classIds = (ctx, b) -> {
            for (ClassDef c : classes.playable()) if (c.id().startsWith(b.getRemainingLowerCase())) b.suggest(c.id());
            return b.buildFuture();
        };
        return Commands.literal("rpgclass")
                .requires(src -> src.getSender().hasPermission("resona.admin"))
                .then(Commands.literal("setclass")
                        .then(Commands.argument("player", ArgumentTypes.player())
                                .then(Commands.argument("class", StringArgumentType.word()).suggests(classIds)
                                        .executes(this::setClass))))
                .then(Commands.literal("setlevel")
                        .then(Commands.argument("player", ArgumentTypes.player())
                                .then(Commands.argument("level", IntegerArgumentType.integer(1, Balance.MAX_LEVEL))
                                        .executes(this::setLevel))))
                .then(Commands.literal("resetskills")
                        .then(Commands.argument("player", ArgumentTypes.player()).executes(this::resetSkills)))
                .then(Commands.literal("givepoints")
                        .then(Commands.argument("player", ArgumentTypes.player())
                                .then(Commands.argument("amount", IntegerArgumentType.integer(-1000, 1000))
                                        .executes(this::givePoints))))
                .then(Commands.literal("cooldowns")
                        .then(Commands.argument("player", ArgumentTypes.player()).executes(this::cooldowns)))
                .then(Commands.literal("info")
                        .then(Commands.argument("player", ArgumentTypes.player()).executes(this::info)))
                .build();
    }

    /** {@code /스킬} (alias {@code /skills}): opens the skill menu. */
    public LiteralCommandNode<CommandSourceStack> skillsCommand() {
        return Commands.literal("스킬")
                .requires(src -> src.getSender() instanceof Player)
                .executes(ctx -> {
                    Player p = (Player) ctx.getSource().getSender();
                    if (plugin.sessions().active(p) == null) {
                        Messages.send(p, "clazz.cmd.no_character_self");
                        return 0;
                    }
                    skills.openSkillMenu(p, null);
                    return 1;
                })
                .build();
    }

    // ------------------------------------------------------------------ handlers

    private Player player(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        return ctx.getArgument("player", PlayerSelectorArgumentResolver.class).resolve(ctx.getSource()).getFirst();
    }

    private PlayerSession session(CommandSender to, Player p) {
        PlayerSession s = plugin.sessions().active(p);
        if (s == null) Messages.send(to, "clazz.cmd.no_character", Text.ph("player", p.getName()));
        return s;
    }

    private int setClass(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        CommandSender to = ctx.getSource().getSender();
        Player p = player(ctx);
        PlayerSession s = session(to, p);
        if (s == null) return 0;
        String id = StringArgumentType.getString(ctx, "class").toLowerCase(java.util.Locale.ROOT);
        ClassDef c = classes.find(id).orElse(null);
        if (c == null) {
            Messages.send(to, "clazz.cmd.unknown_class", Text.ph("class", id));
            return 0;
        }
        classes.setClass(s, c.id());
        Component name = Text.mm(c.name()).color(Text.color(c.color()));
        Messages.send(to, "clazz.cmd.setclass_done", Text.ph("player", p.getName()), Text.ph("class", name));
        if (to != p) Messages.send(p, "clazz.cmd.setclass_notice", Text.ph("class", name));
        return 1;
    }

    private int setLevel(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        CommandSender to = ctx.getSource().getSender();
        Player p = player(ctx);
        PlayerSession s = session(to, p);
        if (s == null) return 0;
        int level = IntegerArgumentType.getInteger(ctx, "level");
        plugin.levels().setLevel(s, level);
        skills.ensureValid(s);
        Messages.send(to, "clazz.cmd.setlevel_done", Text.ph("player", p.getName()), Text.ph("level", s.level()));
        return 1;
    }

    private int resetSkills(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        CommandSender to = ctx.getSource().getSender();
        Player p = player(ctx);
        PlayerSession s = session(to, p);
        if (s == null) return 0;
        SkillService.ResetResult r = skills.reset(s, false);
        Messages.send(to, r == SkillService.ResetResult.OK ? "clazz.cmd.reset_done" : "clazz.cmd.reset_nothing",
                Text.ph("player", p.getName()), Text.ph("points", skills.availablePoints(s)));
        return 1;
    }

    private int givePoints(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        CommandSender to = ctx.getSource().getSender();
        Player p = player(ctx);
        PlayerSession s = session(to, p);
        if (s == null) return 0;
        int amount = IntegerArgumentType.getInteger(ctx, "amount");
        skills.grantPoints(s, amount);
        Messages.send(to, "clazz.cmd.points_done", Text.ph("player", p.getName()), Text.ph("amount", amount),
                Text.ph("points", skills.availablePoints(s)));
        return 1;
    }

    private int cooldowns(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        CommandSender to = ctx.getSource().getSender();
        Player p = player(ctx);
        PlayerSession s = session(to, p);
        if (s == null) return 0;
        skills.resetCooldowns(s);
        Messages.send(to, "clazz.cmd.cooldowns_done", Text.ph("player", p.getName()));
        return 1;
    }

    private int info(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        CommandSender to = ctx.getSource().getSender();
        Player p = player(ctx);
        PlayerSession s = session(to, p);
        if (s == null) return 0;
        ClassDef c = classes.classOf(s).orElse(null);
        Component cls = c == null ? Component.text(s.classId()) : Text.mm(c.name()).color(Text.color(c.color()));
        String spec = classes.specialization(s);
        Messages.send(to, "clazz.cmd.info_head", Text.ph("player", p.getName()), Text.ph("class", cls), Text.ph("level", s.level()),
                Text.ph("weapon", classes.chosenWeapon(s) == null ? "-" : Text.plain(Messages.get(classes.chosenWeapon(s).langKey()))),
                Text.ph("spec", spec == null ? "-" : spec),
                Text.ph("points", skills.availablePoints(s)), Text.ph("earned", skills.earnedPoints(s)));
        List<String> bar = skills.loadout(s);
        for (SkillDef d : skills.learnable(s)) {
            int rank = skills.rank(s, d.id());
            int slot = bar.indexOf(d.id());
            Messages.send(to, "clazz.cmd.info_skill", Text.ph("name", Text.mm(d.name())), Text.ph("id", d.id()), Text.ph("rank", rank),
                    Text.ph("slot", slot < 0 ? "-" : Integer.toString(slot + 1)));
        }
        return 1;
    }
}
