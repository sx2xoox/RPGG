package gg.resona.clazz.build;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.mojang.brigadier.tree.LiteralCommandNode;
import gg.resona.ResonaPlugin;
import gg.resona.clazz.SkillService;
import gg.resona.clazz.skill.SkillDef;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.profile.PlayerSession;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.command.brigadier.argument.ArgumentTypes;
import io.papermc.paper.command.brigadier.argument.resolvers.selector.PlayerSelectorArgumentResolver;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Map;

/**
 * {@code /rpgbuild} (alias {@code rbuild}), permission {@code resona.admin}: unlock/lock engravings, wear one for
 * free, set the crossed skill, grant mastery, list a player's build, open the screens for a player.
 */
public final class BuildCommand {

    private final ResonaPlugin plugin;
    private final SkillService skills;
    private final EngravingService builds;

    public BuildCommand(ResonaPlugin plugin, SkillService skills, EngravingService builds) {
        this.plugin = plugin;
        this.skills = skills;
        this.builds = builds;
    }

    public LiteralCommandNode<CommandSourceStack> admin() {
        SuggestionProvider<CommandSourceStack> engravingIds = (ctx, b) -> {
            String rest = b.getRemainingLowerCase();
            if ("all".startsWith(rest)) b.suggest("all");
            if ("none".startsWith(rest)) b.suggest("none");
            for (EngravingDef e : builds.all()) if (!e.hidden() && e.id().startsWith(rest)) b.suggest(e.id());
            return b.buildFuture();
        };
        SuggestionProvider<CommandSourceStack> skillIds = (ctx, b) -> {
            String rest = b.getRemainingLowerCase();
            if ("none".startsWith(rest)) b.suggest("none");
            for (SkillDef d : skills.all()) if (d.id().startsWith(rest)) b.suggest(d.id());
            return b.buildFuture();
        };
        return Commands.literal("rpgbuild")
                .requires(src -> src.getSender().hasPermission("resona.admin"))
                .then(Commands.literal("unlock").then(Commands.argument("player", ArgumentTypes.player())
                        .then(Commands.argument("engraving", StringArgumentType.word()).suggests(engravingIds).executes(c -> unlock(c, true)))))
                .then(Commands.literal("lock").then(Commands.argument("player", ArgumentTypes.player())
                        .then(Commands.argument("engraving", StringArgumentType.word()).suggests(engravingIds).executes(c -> unlock(c, false)))))
                .then(Commands.literal("wear").then(Commands.argument("player", ArgumentTypes.player())
                        .then(Commands.argument("skill", StringArgumentType.word()).suggests(skillIds)
                                .then(Commands.argument("engraving", StringArgumentType.word()).suggests(engravingIds).executes(this::wear)))))
                .then(Commands.literal("cross").then(Commands.argument("player", ArgumentTypes.player())
                        .then(Commands.argument("skill", StringArgumentType.word()).suggests(skillIds).executes(this::cross))))
                .then(Commands.literal("mastery").then(Commands.argument("player", ArgumentTypes.player())
                        .then(Commands.argument("skill", StringArgumentType.word()).suggests(skillIds)
                                .then(Commands.argument("amount", IntegerArgumentType.integer(-100000, 100000)).executes(this::mastery)))))
                .then(Commands.literal("info").then(Commands.argument("player", ArgumentTypes.player()).executes(this::info)))
                .then(Commands.literal("menu").then(Commands.argument("player", ArgumentTypes.player())
                        .then(Commands.argument("skill", StringArgumentType.word()).suggests(skillIds).executes(this::menu))))
                .then(Commands.literal("crossmenu").then(Commands.argument("player", ArgumentTypes.player()).executes(this::crossMenu)))
                .then(Commands.literal("attribute").then(Commands.argument("player", ArgumentTypes.player())
                        .then(Commands.argument("element", StringArgumentType.word()).suggests((c, b) -> {
                            for (gg.resona.combat.Element e : gg.resona.combat.Element.values()) if (e.isMagic()) b.suggest(e.id());
                            return b.suggest("none").buildFuture();
                        }).executes(c -> {
                            PlayerSession s = session(c.getSource().getSender(), player(c));
                            if (s == null) return 0;
                            String id = StringArgumentType.getString(c, "element");
                            gg.resona.combat.Element el = Attribute.parse(id);
                            if (el == null && !id.equals("none")) {
                                Messages.send(c.getSource().getSender(), "clazz.attribute.unknown", Text.ph("id", id));
                                return 0;
                            }
                            EngravingService.ChangeResult r = builds.setAttribute(s, el, true);
                            Messages.send(c.getSource().getSender(), "clazz.engrave.cmd.result", Text.ph("result", r.name()));
                            return r == EngravingService.ChangeResult.OK ? 1 : 0;
                        }))))
                .then(Commands.literal("attributemenu").then(Commands.argument("player", ArgumentTypes.player()).executes(c -> {
                    Player p = player(c);
                    PlayerSession s = session(c.getSource().getSender(), p);
                    if (s == null) return 0;
                    new AttributeMenu(p, s, builds, null).open();
                    return 1;
                })))
                .build();
    }

    /** {@code /속성} (alias {@code /resonance}; {@code /attribute} is vanilla's): opens the resonance attribute screen. */
    public LiteralCommandNode<CommandSourceStack> attributeCommand() {
        return Commands.literal("속성").requires(src -> src.getSender() instanceof Player).executes(c -> {
            Player p = (Player) c.getSource().getSender();
            PlayerSession s = plugin.sessions().active(p);
            if (s == null) {
                Messages.send(p, "clazz.cmd.no_character_self");
                return 0;
            }
            new AttributeMenu(p, s, builds, null).open();
            return 1;
        }).build();
    }

    private Player player(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        return ctx.getArgument("player", PlayerSelectorArgumentResolver.class).resolve(ctx.getSource()).getFirst();
    }

    private PlayerSession session(CommandSender to, Player p) {
        PlayerSession s = plugin.sessions().active(p);
        if (s == null) Messages.send(to, "clazz.cmd.no_character", Text.ph("player", p.getName()));
        return s;
    }

    private int unlock(CommandContext<CommandSourceStack> ctx, boolean unlock) throws CommandSyntaxException {
        CommandSender to = ctx.getSource().getSender();
        Player p = player(ctx);
        PlayerSession s = session(to, p);
        if (s == null) return 0;
        String id = StringArgumentType.getString(ctx, "engraving");
        List<EngravingDef> targets;
        if (id.equals("all")) targets = builds.all().stream().filter(e -> !e.hidden()).toList();
        else if (id.startsWith("class:")) {
            String cls = id.substring(6);
            targets = builds.all().stream().filter(e -> !e.hidden() && skills.skill(e.skill()).map(d -> d.classId().equals(cls)).orElse(false)).toList();
        } else targets = builds.def(id).map(List::of).orElse(List.of());
        if (targets.isEmpty()) {
            Messages.send(to, "clazz.engrave.cmd.unknown", Text.ph("id", id));
            return 0;
        }
        int n = 0;
        for (EngravingDef e : targets) {
            if (unlock ? builds.unlock(s, e, true) == EngravingService.UnlockResult.OK : builds.lock(s, e)) n++;
        }
        Messages.send(to, unlock ? "clazz.engrave.cmd.unlocked" : "clazz.engrave.cmd.locked", Text.ph("player", p.getName()), Text.ph("count", n));
        return n;
    }

    private int wear(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        CommandSender to = ctx.getSource().getSender();
        Player p = player(ctx);
        PlayerSession s = session(to, p);
        if (s == null) return 0;
        String skill = StringArgumentType.getString(ctx, "skill");
        String id = StringArgumentType.getString(ctx, "engraving");
        EngravingDef e = id.equals("none") ? null : builds.def(id).orElse(null);
        if (e == null && !id.equals("none")) {
            Messages.send(to, "clazz.engrave.cmd.unknown", Text.ph("id", id));
            return 0;
        }
        if (e != null) builds.unlock(s, e, true);
        EngravingService.ChangeResult r = builds.wear(s, skill, e, true);
        Messages.send(to, "clazz.engrave.cmd.result", Text.ph("result", r.name()));
        return r == EngravingService.ChangeResult.OK ? 1 : 0;
    }

    private int cross(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        CommandSender to = ctx.getSource().getSender();
        Player p = player(ctx);
        PlayerSession s = session(to, p);
        if (s == null) return 0;
        String skill = StringArgumentType.getString(ctx, "skill");
        EngravingService.ChangeResult r = builds.setCross(s, skill.equals("none") ? null : skill, true);
        if (r == EngravingService.ChangeResult.OK) skills.ensureValid(s);
        String why = skill.equals("none") ? null : builds.crossRejection(skill);
        Messages.send(to, "clazz.engrave.cmd.result", Text.ph("result", r.name() + (why == null ? "" : " (" + why + ")")));
        return r == EngravingService.ChangeResult.OK ? 1 : 0;
    }

    private int mastery(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        CommandSender to = ctx.getSource().getSender();
        Player p = player(ctx);
        PlayerSession s = session(to, p);
        if (s == null) return 0;
        String skill = StringArgumentType.getString(ctx, "skill");
        builds.addMastery(s, skill, IntegerArgumentType.getInteger(ctx, "amount"));
        Messages.send(to, "clazz.engrave.cmd.mastery", Text.ph("skill", skill),
                Text.ph("count", EngravingService.unlocks(s).mastery(skill)));
        return 1;
    }

    private int info(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        CommandSender to = ctx.getSource().getSender();
        Player p = player(ctx);
        PlayerSession s = session(to, p);
        if (s == null) return 0;
        BuildData.Chosen c = EngravingService.chosen(s);
        BuildData.Unlocks u = EngravingService.unlocks(s);
        Messages.send(to, "clazz.engrave.cmd.info_head", Text.ph("player", p.getName()), Text.ph("unlocked", u.unlocked.size()),
                Text.ph("cross", c.cross == null ? "-" : c.cross), Text.ph("active", builds.crossSkill(s) == null ? "-" : builds.crossSkill(s)));
        for (Map.Entry<String, String> e : c.engraved.entrySet()) {
            Messages.send(to, "clazz.engrave.cmd.info_line", Text.ph("skill", e.getKey()), Text.ph("engraving", e.getValue()),
                    Text.ph("mastery", u.mastery(e.getKey())));
        }
        return 1;
    }

    private int menu(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        Player p = player(ctx);
        PlayerSession s = session(ctx.getSource().getSender(), p);
        if (s == null) return 0;
        SkillDef d = skills.skill(StringArgumentType.getString(ctx, "skill")).orElse(null);
        if (d == null) return 0;
        new EngravingMenu(p, s, skills, builds, d, null).open();
        return 1;
    }

    private int crossMenu(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        Player p = player(ctx);
        PlayerSession s = session(ctx.getSource().getSender(), p);
        if (s == null) return 0;
        new CrossMenu(p, s, skills, builds, null).open();
        return 1;
    }
}
