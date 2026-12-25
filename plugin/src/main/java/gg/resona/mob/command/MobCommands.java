package gg.resona.mob.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.mojang.brigadier.tree.LiteralCommandNode;
import gg.resona.core.balance.Balance.MobRank;
import gg.resona.core.service.CommandRegistry;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.core.util.Formats;
import gg.resona.mob.MobConfig;
import gg.resona.mob.SpawnOptions;
import gg.resona.mob.model.AbilityDef;
import gg.resona.mob.model.MobDef;
import gg.resona.mob.runtime.ActiveMob;
import gg.resona.mob.runtime.MobEngine;
import gg.resona.mob.runtime.MobRuntime;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.util.RayTraceResult;

import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * Admin command {@code /rpgmob} (alias {@code /rmob}):
 * <pre>
 * spawn &lt;id&gt; [level] [rank]   spawn a custom mob where you look (console: world spawn)
 * killall [radius]             despawn custom mobs (no rewards); console or no radius: all
 * info                         details of the mob you look at (32 blocks)
 * boss start &lt;id&gt;             spawn a scheduled world boss now (or any boss at your position)
 * stats                        runtime counters
 * </pre>
 */
public final class MobCommands {

    private final MobEngine engine;
    private final MobRuntime rt;

    public MobCommands(MobEngine engine) {
        this.engine = engine;
        this.rt = engine.rt;
    }

    public void register(CommandRegistry registry) {
        SuggestionProvider<CommandSourceStack> mobIds = (ctx, b) -> {
            String rem = b.getRemainingLowerCase();
            for (String id : rt.mobs.asMap().keySet()) if (id.startsWith(rem)) b.suggest(id);
            return b.buildFuture();
        };
        SuggestionProvider<CommandSourceStack> bossIds = (ctx, b) -> {
            String rem = b.getRemainingLowerCase();
            for (MobDef d : rt.mobs.all()) if (d.isBoss() && d.id().startsWith(rem)) b.suggest(d.id());
            return b.buildFuture();
        };
        SuggestionProvider<CommandSourceStack> ranks = (ctx, b) -> {
            String rem = b.getRemainingLowerCase();
            for (MobRank r : MobRank.values()) {
                String n = r.name().toLowerCase(Locale.ROOT);
                if (n.startsWith(rem)) b.suggest(n);
            }
            return b.buildFuture();
        };
        LiteralCommandNode<CommandSourceStack> node = Commands.literal("rpgmob")
                .requires(src -> src.getSender().hasPermission("resona.admin"))
                .then(Commands.literal("spawn")
                        .then(Commands.argument("id", StringArgumentType.word()).suggests(mobIds)
                                .executes(ctx -> spawn(ctx, -1, null))
                                .then(Commands.argument("level", IntegerArgumentType.integer(1, 200))
                                        .executes(ctx -> spawn(ctx, IntegerArgumentType.getInteger(ctx, "level"), null))
                                        .then(Commands.argument("rank", StringArgumentType.word()).suggests(ranks)
                                                .executes(ctx -> spawn(ctx, IntegerArgumentType.getInteger(ctx, "level"),
                                                        StringArgumentType.getString(ctx, "rank")))))))
                .then(Commands.literal("killall")
                        .executes(ctx -> killAll(ctx, 0))
                        .then(Commands.argument("radius", DoubleArgumentType.doubleArg(1, 1024))
                                .executes(ctx -> killAll(ctx, DoubleArgumentType.getDouble(ctx, "radius")))))
                .then(Commands.literal("slay").executes(this::slay))
                .then(Commands.literal("info").executes(this::info))
                .then(Commands.literal("boss")
                        .then(Commands.literal("start")
                                .then(Commands.argument("id", StringArgumentType.word()).suggests(bossIds)
                                        .executes(this::bossStart))))
                .then(Commands.literal("stats").executes(this::stats))
                .build();
        registry.register(node, "RESONA 몬스터 관리 명령", "rmob");
    }

    private Location target(CommandSourceStack src) {
        if (src.getExecutor() instanceof Player p) {
            RayTraceResult r = p.getWorld().rayTraceBlocks(p.getEyeLocation(), p.getEyeLocation().getDirection(), 24,
                    FluidCollisionMode.NEVER, true);
            if (r != null && r.getHitBlock() != null) {
                Location l = r.getHitBlock().getLocation().add(0.5, 1, 0.5);
                if (r.getHitBlockFace() != null && r.getHitBlockFace() != org.bukkit.block.BlockFace.UP) {
                    l = r.getHitPosition().toLocation(p.getWorld()).add(r.getHitBlockFace().getDirection().multiply(0.6));
                }
                l.setYaw(p.getYaw() + 180);
                return l;
            }
            return p.getLocation().add(p.getLocation().getDirection().setY(0).normalize().multiply(3));
        }
        // Console: the world spawn. Nothing keeps that chunk loaded without players, so load it for this spawn.
        Location spawn = rt.plugin.spawnLocation();
        spawn.getChunk().load();
        return spawn;
    }

    private int spawn(CommandContext<CommandSourceStack> ctx, int level, String rankName) {
        CommandSender sender = ctx.getSource().getSender();
        String id = StringArgumentType.getString(ctx, "id").toLowerCase(Locale.ROOT);
        MobDef def = rt.mobs.find(id).orElse(null);
        if (def == null) {
            Messages.send(sender, "mob.cmd.unknown", Text.ph("id", id));
            return 0;
        }
        MobRank rank = null;
        if (rankName != null) {
            try {
                rank = MobRank.valueOf(rankName.toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException ex) {
                Messages.send(sender, "mob.cmd.bad_rank", Text.ph("rank", rankName));
                return 0;
            }
        }
        int lvl = level > 0 ? level : def.level().max();
        Location at = target(ctx.getSource());
        ActiveMob m = engine.spawn(def, at, lvl, SpawnOptions.builder().rank(rank).build());
        if (m == null) {
            Messages.send(sender, "mob.cmd.spawn_failed", Text.ph("id", id));
            return 0;
        }
        Messages.send(sender, "mob.cmd.spawned", Text.ph("name", m.displayName()), Text.ph("level", m.level),
                Text.ph("rank", Messages.get("mob.rank." + m.rank.name().toLowerCase(Locale.ROOT))),
                Text.ph("hp", Formats.integer(m.maxHealth())));
        return Command.SINGLE_SUCCESS;
    }

    private int killAll(CommandContext<CommandSourceStack> ctx, double radius) {
        CommandSender sender = ctx.getSource().getSender();
        Entity exec = ctx.getSource().getExecutor();
        Location center = exec != null && radius > 0 ? exec.getLocation() : null;
        int n = engine.killAll(center, center == null ? 0 : radius);
        Messages.send(sender, "mob.cmd.killed", Text.ph("count", n));
        return Command.SINGLE_SUCCESS;
    }

    private int info(CommandContext<CommandSourceStack> ctx) {
        CommandSender sender = ctx.getSource().getSender();
        if (!(ctx.getSource().getExecutor() instanceof Player p)) {
            Messages.send(sender, "mob.cmd.players_only");
            return 0;
        }
        RayTraceResult r = p.getWorld().rayTraceEntities(p.getEyeLocation(), p.getEyeLocation().getDirection(), 32, 0.4,
                e -> e != p && rt.registry.get(e.getUniqueId()) != null);
        ActiveMob m = r == null || r.getHitEntity() == null ? null : rt.registry.get(r.getHitEntity().getUniqueId());
        if (m == null) {
            Messages.send(sender, "mob.cmd.no_target");
            return 0;
        }
        long now = MobRuntime.now();
        Messages.send(sender, "mob.cmd.info_head", Text.ph("name", m.displayName()), Text.ph("id", m.def.id()),
                Text.ph("level", m.level), Text.ph("rank", Messages.get("mob.rank." + m.rank.name().toLowerCase(Locale.ROOT))));
        Messages.send(sender, "mob.cmd.info_health", Text.ph("hp", Formats.integer(m.health())),
                Text.ph("max", Formats.integer(m.maxHealth())), Text.ph("percent", Formats.percent(m.hpFraction())));
        Messages.send(sender, "mob.cmd.info_where", Text.ph("group", m.group == null ? "-" : m.group),
                Text.ph("zone", m.zone == null ? "-" : m.zone),
                Text.ph("state", Messages.get(m.evading ? "mob.cmd.state_evading" : m.target != null ? "mob.cmd.state_engaged" : "mob.cmd.state_idle")));
        if (!m.affixes.isEmpty()) {
            Messages.send(sender, "mob.cmd.info_affixes", Text.ph("affixes", String.join(", ", m.affixIds())));
        }
        if (m.boss != null) {
            Messages.send(sender, "mob.cmd.info_boss", Text.ph("phase", m.boss.phase() + 1),
                    Text.ph("phases", Math.max(1, m.boss.spec.phases().size())),
                    Text.ph("enraged", Messages.get(m.boss.hardEnraged ? "mob.cmd.flag_yes" : "mob.cmd.flag_no")));
        }
        for (int i = 0; i < m.abilities.size(); i++) {
            AbilityDef a = m.abilities.get(i);
            Messages.send(sender, "mob.cmd.info_ability", Text.ph("id", a.id()),
                    Text.ph("type", a.type().name().toLowerCase(Locale.ROOT)),
                    Text.ph("ready", Formats.decimal(m.cooldowns.remaining(i, now) / 20.0)));
        }
        return Command.SINGLE_SUCCESS;
    }

    /** Kills the nearest beast the executor is fighting as their own blow would: loot, experience and all that follows. */
    private int slay(CommandContext<CommandSourceStack> ctx) {
        if (!(ctx.getSource().getExecutor() instanceof Player p)) {
            Messages.send(ctx.getSource().getSender(), "mob.cmd.players_only");
            return 0;
        }
        ActiveMob near = null;
        double best = 32 * 32;
        for (ActiveMob m : rt.registry.all()) {
            if (m.removed || m.entity.getWorld() != p.getWorld()) continue;
            double d = m.entity.getLocation().distanceSquared(p.getLocation()) - (m.boss != null ? 1e6 : 0);   // a boss before its brood
            if (d + (m.boss != null ? 1e6 : 0) > 32 * 32 || near != null && d >= best) continue;
            best = d;
            near = m;
        }
        if (near == null) {
            Messages.send(p, "mob.cmd.no_target");
            return 0;
        }
        rt.combat.tracker().record(near.uuid, p.getUniqueId(), near.maxHealth(), System.currentTimeMillis());
        rt.combat.kill(rt.combat.resolve(near.entity), rt.combat.player(p));
        return Command.SINGLE_SUCCESS;
    }

    private int bossStart(CommandContext<CommandSourceStack> ctx) {
        CommandSender sender = ctx.getSource().getSender();
        String id = StringArgumentType.getString(ctx, "id").toLowerCase(Locale.ROOT);
        MobDef def = rt.mobs.find(id).orElse(null);
        if (def == null || !def.isBoss()) {
            Messages.send(sender, "mob.cmd.not_boss", Text.ph("id", id));
            return 0;
        }
        boolean scheduled = false;
        for (MobConfig.WorldBossEntry e : rt.config.worldBoss().bosses()) scheduled |= e.mob().equals(id);
        if (scheduled) {
            if (!engine.worldBosses.start(id)) {
                Messages.send(sender, "mob.cmd.boss_busy", Text.ph("id", id));
                return 0;
            }
            Messages.send(sender, "mob.cmd.boss_started", Text.ph("id", id));
            return Command.SINGLE_SUCCESS;
        }
        engine.regionBosses.back(id);                                      // a den's own boss is home again too
        Location at = target(ctx.getSource());
        ActiveMob m = engine.spawn(def, at, def.level().max(), SpawnOptions.DEFAULT);
        if (m == null) {
            Messages.send(sender, "mob.cmd.spawn_failed", Text.ph("id", id));
            return 0;
        }
        Messages.send(sender, "mob.cmd.boss_started", Text.ph("id", id));
        return Command.SINGLE_SUCCESS;
    }

    private int stats(CommandContext<CommandSourceStack> ctx) {
        CommandSender sender = ctx.getSource().getSender();
        Messages.send(sender, "mob.cmd.stats", Text.ph("alive", rt.registry.size()),
                Text.ph("awake", engine.brain.awake().size()), Text.ph("engaged", engine.abilities.engagedCount()),
                Text.ph("bosses", engine.bosses.all().size()), Text.ph("orbs", engine.projectiles.orbCount()),
                Text.ph("hazards", engine.hazards.size()), Text.ph("defs", rt.mobs.size()),
                Text.ph("groups", rt.groups.size()), Text.ph("affixes", rt.affixes.size()));
        Map<String, Integer> counts = new TreeMap<>(rt.registry.groupCounts());
        for (Map.Entry<String, Integer> e : counts.entrySet()) {
            int max = rt.groups.find(e.getKey()).map(g -> g.maxAlive()).orElse(0);
            Messages.send(sender, "mob.cmd.stats_group", Text.ph("group", e.getKey()), Text.ph("alive", e.getValue()),
                    Text.ph("max", max));
        }
        engine.worldBosses.schedule().forEach((id, when) -> Messages.send(sender, "mob.cmd.stats_worldboss",
                Text.ph("id", id), Text.ph("time", when.toLocalDateTime().toString().replace('T', ' '))));
        return Command.SINGLE_SUCCESS;
    }
}
