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
import gg.resona.clazz.balance.DpsSimulator;
import gg.resona.clazz.balance.TalentPlanner;
import gg.resona.clazz.model.SpecDef;
import gg.resona.clazz.model.WeaponFamily;
import gg.resona.clazz.talent.TalentService;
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
import java.util.Locale;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.function.Supplier;

/**
 * {@code /rpgclass} (alias {@code rclass}), permission {@code resona.admin}: setclass, setlevel,
 * resetskills, givepoints, cooldowns, info, setspec, resettalents, givetalentpoints, simulate. Plus the
 * player commands {@code /스킬} (skills), {@code /특성} (talents) and {@code /전직} (spec).
 */
public final class ClassCommand {

    private final ResonaPlugin plugin;
    private final ClassService classes;
    private final SkillService skills;
    private final TalentService talents;
    private final Supplier<DpsSimulator> simulator;
    private final BiFunction<ClassDef, Integer, DpsSimulator.Gear> gear;

    public ClassCommand(ResonaPlugin plugin, ClassService classes, SkillService skills, TalentService talents,
                        Supplier<DpsSimulator> simulator, BiFunction<ClassDef, Integer, DpsSimulator.Gear> gear) {
        this.plugin = plugin;
        this.classes = classes;
        this.skills = skills;
        this.talents = talents;
        this.simulator = simulator;
        this.gear = gear;
    }

    public LiteralCommandNode<CommandSourceStack> admin() {
        SuggestionProvider<CommandSourceStack> classIds = (ctx, b) -> {
            for (ClassDef c : classes.playable()) if (c.id().startsWith(b.getRemainingLowerCase())) b.suggest(c.id());
            return b.buildFuture();
        };
        SuggestionProvider<CommandSourceStack> specIds = (ctx, b) -> {
            String rest = b.getRemainingLowerCase();
            if ("none".startsWith(rest)) b.suggest("none");
            for (ClassDef c : classes.playable()) {
                for (String id : c.specs().keySet()) if (id.startsWith(rest)) b.suggest(id);
            }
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
                .then(Commands.literal("setspec")
                        .then(Commands.argument("player", ArgumentTypes.player())
                                .then(Commands.argument("spec", StringArgumentType.word()).suggests(specIds)
                                        .executes(this::setSpec))))
                .then(Commands.literal("resettalents")
                        .then(Commands.argument("player", ArgumentTypes.player()).executes(this::resetTalents)))
                .then(Commands.literal("givetalentpoints")
                        .then(Commands.argument("player", ArgumentTypes.player())
                                .then(Commands.argument("amount", IntegerArgumentType.integer(-1000, 1000))
                                        .executes(this::giveTalentPoints))))
                .then(Commands.literal("simulate")
                        .then(Commands.argument("class", StringArgumentType.word()).suggests(classIds)
                                .then(Commands.argument("spec", StringArgumentType.word()).suggests(specIds)
                                        .then(Commands.argument("level", IntegerArgumentType.integer(1, Balance.MAX_LEVEL))
                                                .executes(this::simulate)))))
                .then(Commands.literal("castskill")
                        .then(Commands.argument("player", ArgumentTypes.player())
                                .then(Commands.argument("skill", StringArgumentType.word())
                                        .executes(this::castSkill))))
                .build();
    }

    /** {@code /특성} (alias {@code /talents}): opens the talent tree. */
    public LiteralCommandNode<CommandSourceStack> talentsCommand() {
        return Commands.literal("특성")
                .requires(src -> src.getSender() instanceof Player)
                .executes(ctx -> {
                    Player p = (Player) ctx.getSource().getSender();
                    if (plugin.sessions().active(p) == null) {
                        Messages.send(p, "clazz.cmd.no_character_self");
                        return 0;
                    }
                    return classes.openTalentMenu(p, null) ? 1 : 0;
                })
                .build();
    }

    /** {@code /전직} (alias {@code /spec}): first specialization choice (changes happen at a class trainer). */
    public LiteralCommandNode<CommandSourceStack> specCommand() {
        return Commands.literal("전직")
                .requires(src -> src.getSender() instanceof Player)
                .executes(ctx -> {
                    Player p = (Player) ctx.getSource().getSender();
                    if (plugin.sessions().active(p) == null) {
                        Messages.send(p, "clazz.cmd.no_character_self");
                        return 0;
                    }
                    return classes.openSpecSelect(p) ? 1 : 0;
                })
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
        if (level < ClassDef.SPEC_LEVEL && classes.specialization(s) != null) classes.setSpecialization(s, null);
        skills.ensureValid(s);
        talents.ensureValid(s);
        plugin.stats().markDirty(s);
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

    /**
     * QA: learns the skill at rank 1 if unknown (no points), puts it in bar slot 1, refills mana, clears
     * cooldowns and casts it through the normal cast pipeline (the player's own aim).
     */
    private int castSkill(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        CommandSender to = ctx.getSource().getSender();
        Player p = player(ctx);
        PlayerSession s = session(to, p);
        if (s == null) return 0;
        String id = StringArgumentType.getString(ctx, "skill").toLowerCase(Locale.ROOT);
        var def = skills.skill(id).orElse(null);
        if (def == null || !def.classId().equals(s.classId())) {
            Messages.send(to, "clazz.cmd.cast_unknown", Text.ph("skill", id));
            return 0;
        }
        var data = gg.resona.clazz.engine.SkillEngine.data(s);
        if (data.rank(id) < 1) data.ranks.put(id, 1);
        skills.equip(s, 0, id);
        skills.resetCooldowns(s);
        s.setMana(s.maxMana());
        boolean ok = skills.cast(s, 0);
        // mana right after the cast (refilled first): shows refunds such as a self-targeted mana restore
        Messages.send(to, ok ? "clazz.cmd.cast_ok" : "clazz.cmd.cast_failed", Text.ph("player", p.getName()), Text.ph("skill", id),
                Text.ph("mana", (int) Math.round(s.mana())), Text.ph("max", (int) Math.round(s.maxMana())));
        return ok ? 1 : 0;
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

    private int setSpec(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        CommandSender to = ctx.getSource().getSender();
        Player p = player(ctx);
        PlayerSession s = session(to, p);
        if (s == null) return 0;
        String id = StringArgumentType.getString(ctx, "spec").toLowerCase(Locale.ROOT);
        ClassDef c = classes.classOf(s).orElse(null);
        if (id.equals("none")) {
            classes.setSpecialization(s, null);
            Messages.send(to, "clazz.cmd.setspec_cleared", Text.ph("player", p.getName()));
            return 1;
        }
        SpecDef sp = c == null ? null : c.specs().get(id);
        if (sp == null) {
            Messages.send(to, "clazz.cmd.unknown_spec", Text.ph("spec", id));
            return 0;
        }
        if (s.level() < ClassDef.SPEC_LEVEL) {
            Messages.send(to, "clazz.cmd.setspec_level", Text.ph("level", ClassDef.SPEC_LEVEL));
            return 0;
        }
        classes.setSpecialization(s, sp.id());
        Messages.send(to, "clazz.cmd.setspec_done", Text.ph("player", p.getName()), Text.ph("spec", Text.mm(sp.name())));
        return 1;
    }

    private int resetTalents(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        CommandSender to = ctx.getSource().getSender();
        Player p = player(ctx);
        PlayerSession s = session(to, p);
        if (s == null) return 0;
        TalentService.ResetResult r = talents.reset(s, false);
        Messages.send(to, r == TalentService.ResetResult.OK ? "clazz.cmd.talents_reset_done" : "clazz.cmd.talents_reset_nothing",
                Text.ph("player", p.getName()), Text.ph("points", talents.available(s)));
        return 1;
    }

    private int giveTalentPoints(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        CommandSender to = ctx.getSource().getSender();
        Player p = player(ctx);
        PlayerSession s = session(to, p);
        if (s == null) return 0;
        int amount = IntegerArgumentType.getInteger(ctx, "amount");
        talents.grantPoints(s, amount);
        Messages.send(to, "clazz.cmd.talent_points_done", Text.ph("player", p.getName()), Text.ph("amount", amount),
                Text.ph("points", talents.available(s)));
        return 1;
    }

    /** One simulation at a time: it runs off the main thread and takes several seconds. */
    private final java.util.concurrent.atomic.AtomicBoolean simulating = new java.util.concurrent.atomic.AtomicBoolean();

    /**
     * Runs the balance simulation for one build (planned talents, automatic skill bar, level-appropriate rare
     * gear) against 1 and 5 same-level monsters and prints the damage per second and the top sources. The
     * talent planner runs hundreds of trial fights, so the work happens on an async thread (the simulator and
     * planner are pure) and only the replies come back to the main thread.
     */
    private int simulate(CommandContext<CommandSourceStack> ctx) {
        CommandSender to = ctx.getSource().getSender();
        String cid = StringArgumentType.getString(ctx, "class").toLowerCase(Locale.ROOT);
        String specArg = StringArgumentType.getString(ctx, "spec").toLowerCase(Locale.ROOT);
        int level = IntegerArgumentType.getInteger(ctx, "level");
        ClassDef c = classes.find(cid).orElse(null);
        if (c == null) {
            Messages.send(to, "clazz.cmd.unknown_class", Text.ph("class", cid));
            return 0;
        }
        String spec = specArg.equals("none") ? null : specArg;
        if (spec != null && !c.specs().containsKey(spec)) {
            Messages.send(to, "clazz.cmd.unknown_spec", Text.ph("spec", spec));
            return 0;
        }
        if (!simulating.compareAndSet(false, true)) {
            Messages.send(to, "clazz.cmd.simulate_busy");
            return 0;
        }
        DpsSimulator sim = simulator.get();
        WeaponFamily w = c.defaultWeapon();
        DpsSimulator.Gear g = gear.apply(c, level);
        List<gg.resona.clazz.talent.TalentNode> nodes = List.copyOf(talents.all());
        var rules = talents.rules();
        Messages.send(to, "clazz.cmd.simulate_running");
        org.bukkit.Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            List<DpsSimulator.Result> results = new java.util.ArrayList<>();
            try {
                for (DpsSimulator.Scenario sc : List.of(DpsSimulator.Scenario.SINGLE, DpsSimulator.Scenario.AREA)) {
                    Map<String, Integer> ranks = TalentPlanner.plan(sim, c, w, spec, level, g, nodes, rules, sc);
                    results.add(sim.run(new DpsSimulator.Build(c, w, spec, level, g, ranks, null), sc));
                }
            } catch (RuntimeException e) {
                plugin.getLogger().log(java.util.logging.Level.WARNING, "rpgclass simulate failed", e);
            } finally {
                simulating.set(false);
            }
            org.bukkit.Bukkit.getScheduler().runTask(plugin, () -> {
                List<DpsSimulator.Scenario> order = List.of(DpsSimulator.Scenario.SINGLE, DpsSimulator.Scenario.AREA);
                for (int i = 0; i < results.size(); i++) {
                    DpsSimulator.Result r = results.get(i);
                    Messages.send(to, "clazz.cmd.simulate_head", Text.ph("class", c.id()), Text.ph("spec", spec == null ? "-" : spec),
                            Text.ph("level", level), Text.ph("targets", order.get(i).targets()), Text.ph("dps", Math.round(r.dps())));
                    r.bySource().entrySet().stream().sorted(Map.Entry.<String, Double>comparingByValue().reversed()).limit(6)
                            .forEach(e -> Messages.send(to, "clazz.cmd.simulate_line", Text.ph("source", e.getKey()),
                                    Text.ph("share", Math.round(e.getValue() / Math.max(1e-9, r.dps() * r.seconds()) * 100))));
                }
            });
        });
        return 1;
    }
}
