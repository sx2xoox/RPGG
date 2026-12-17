package gg.resona.npc.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.mojang.brigadier.tree.LiteralCommandNode;
import gg.resona.ResonaPlugin;
import gg.resona.core.service.CommandRegistry;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.npc.DialogueService;
import gg.resona.npc.NpcService;
import gg.resona.npc.data.NpcCharacterData;
import gg.resona.npc.logic.Flags;
import gg.resona.npc.logic.LookMath;
import gg.resona.npc.model.NpcDef;
import gg.resona.npc.runtime.NpcRuntime;
import gg.resona.profile.PlayerSession;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.command.brigadier.argument.ArgumentTypes;
import io.papermc.paper.command.brigadier.argument.resolvers.selector.PlayerSelectorArgumentResolver;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Location;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerTeleportEvent;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.IntSupplier;

/**
 * Admin command {@code /rpgnpc} (alias {@code /rnpc}), permission {@code resona.admin}:
 * <pre>
 * list                           every NPC with its placement state
 * tp &lt;npc&gt;                       teleport in front of an NPC
 * respawn [npc]                  despawn and respawn one or all NPCs (placements resolved again)
 * reload-skins                   re-read the pack's NPC skin textures and re-apply profiles
 * talk &lt;npc&gt; [player]            open an NPC's dialogue (no distance check)
 * flags &lt;player&gt;                 dialogue flags and met NPCs of a player's character
 * setflag &lt;player&gt; &lt;key&gt; &lt;value&gt;  set a flag (0 clears it)
 * </pre>
 */
public final class NpcCommands {

    private final ResonaPlugin plugin;
    private final NpcService npcs;
    private final DialogueService dialogues;
    private final NpcRuntime runtime;
    private final IntSupplier reloadSkins;

    public NpcCommands(ResonaPlugin plugin, NpcService npcs, DialogueService dialogues, NpcRuntime runtime, IntSupplier reloadSkins) {
        this.plugin = plugin;
        this.npcs = npcs;
        this.dialogues = dialogues;
        this.runtime = runtime;
        this.reloadSkins = reloadSkins;
    }

    public void register(CommandRegistry registry) {
        SuggestionProvider<CommandSourceStack> ids = (ctx, b) -> {
            String rem = b.getRemainingLowerCase();
            for (NpcDef d : npcs.npcs()) if (d.id().startsWith(rem)) b.suggest(d.id());
            return b.buildFuture();
        };
        LiteralCommandNode<CommandSourceStack> node = Commands.literal("rpgnpc")
                .requires(src -> src.getSender().hasPermission("resona.admin"))
                .then(Commands.literal("list").executes(this::list))
                .then(Commands.literal("tp")
                        .then(Commands.argument("npc", StringArgumentType.word()).suggests(ids).executes(this::tp)))
                .then(Commands.literal("respawn")
                        .executes(ctx -> respawn(ctx, null))
                        .then(Commands.argument("npc", StringArgumentType.word()).suggests(ids)
                                .executes(ctx -> respawn(ctx, StringArgumentType.getString(ctx, "npc")))))
                .then(Commands.literal("reload-skins").executes(this::reloadSkins))
                .then(Commands.literal("talk")
                        .then(Commands.argument("npc", StringArgumentType.word()).suggests(ids)
                                .executes(ctx -> talk(ctx, false))
                                .then(Commands.argument("player", ArgumentTypes.player()).executes(ctx -> talk(ctx, true)))))
                .then(Commands.literal("flags")
                        .then(Commands.argument("player", ArgumentTypes.player()).executes(this::flags)))
                .then(Commands.literal("setflag")
                        .then(Commands.argument("player", ArgumentTypes.player())
                                .then(Commands.argument("key", StringArgumentType.word())
                                        .then(Commands.argument("value", IntegerArgumentType.integer(0, Flags.MAX))
                                                .executes(this::setFlag)))))
                .build();
        registry.register(node, "RESONA NPC 관리 명령", "rnpc");
    }

    private static void send(CommandSender to, String key, TagResolver... r) {
        to.sendMessage(Messages.get(key, r));
    }

    private static Player self(CommandContext<CommandSourceStack> ctx) {
        CommandSender s = ctx.getSource().getSender();
        if (s instanceof Player p) return p;
        send(s, "npc.cmd.players_only");
        return null;
    }

    private static Player player(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        List<Player> list = ctx.getArgument("player", PlayerSelectorArgumentResolver.class).resolve(ctx.getSource());
        return list.isEmpty() ? null : list.getFirst();
    }

    private NpcDef npc(CommandContext<CommandSourceStack> ctx) {
        String id = StringArgumentType.getString(ctx, "npc");
        NpcDef d = npcs.npc(id).orElse(null);
        if (d == null) send(ctx.getSource().getSender(), "npc.cmd.unknown", Text.ph("id", id));
        return d;
    }

    private int list(CommandContext<CommandSourceStack> ctx) {
        CommandSender s = ctx.getSource().getSender();
        int placed = 0;
        int spawned = 0;
        for (NpcDef d : npcs.npcs()) {
            Location at = npcs.location(d.id());
            boolean live = npcs.entity(d.id()) != null;
            if (at != null) placed++;
            if (live) spawned++;
        }
        send(s, "npc.cmd.list.header", Text.ph("count", npcs.npcs().size()), Text.ph("placed", placed), Text.ph("spawned", spawned));
        for (NpcDef d : npcs.npcs()) {
            Location at = npcs.location(d.id());
            String state = npcs.entity(d.id()) != null ? "spawned" : at != null ? "unloaded" : "unresolved";
            send(s, "npc.cmd.list.entry", Text.ph("id", d.id()), Text.ph("name", Text.mm(d.name())),
                    Text.ph("state", Messages.get("npc.cmd.state." + state)),
                    Text.ph("where", at == null ? "-" : at.getWorld().getName() + " " + at.getBlockX() + " " + at.getBlockY() + " " + at.getBlockZ()));
        }
        return Command.SINGLE_SUCCESS;
    }

    private int tp(CommandContext<CommandSourceStack> ctx) {
        Player p = self(ctx);
        if (p == null) return 0;
        NpcDef d = npc(ctx);
        if (d == null) return 0;
        Location at = npcs.location(d.id());
        if (at == null) {
            send(p, "npc.cmd.unresolved", Text.ph("id", d.id()));
            return 0;
        }
        // two blocks in front, facing the NPC
        Location dest = at.clone().add(at.getDirection().setY(0).normalize().multiply(2.0));
        dest.setYaw(at.getYaw() + 180f);
        // aim at the NPC's face (small NPCs such as children stand below a player's eye line)
        double npcEye = at.getY() + d.scale() * 1.62;
        dest.setPitch(Math.clamp(LookMath.pitchTo(dest.getY() + 1.62, npcEye, 2.0), -30f, 30f));
        p.teleportAsync(dest, PlayerTeleportEvent.TeleportCause.COMMAND);
        send(p, "npc.cmd.tp", Text.ph("name", Text.mm(d.name())));
        return Command.SINGLE_SUCCESS;
    }

    private int respawn(CommandContext<CommandSourceStack> ctx, String id) {
        CommandSender s = ctx.getSource().getSender();
        if (id != null && npcs.npc(id).isEmpty()) {
            send(s, "npc.cmd.unknown", Text.ph("id", id));
            return 0;
        }
        int n = runtime.respawn(id);
        send(s, "npc.cmd.respawn", Text.ph("count", n));
        return Command.SINGLE_SUCCESS;
    }

    private int reloadSkins(CommandContext<CommandSourceStack> ctx) {
        int textures = reloadSkins.getAsInt();
        int n = runtime.refreshSkins();
        send(ctx.getSource().getSender(), "npc.cmd.skins", Text.ph("textures", textures), Text.ph("count", n));
        return Command.SINGLE_SUCCESS;
    }

    private int talk(CommandContext<CommandSourceStack> ctx, boolean other) throws CommandSyntaxException {
        CommandSender s = ctx.getSource().getSender();
        NpcDef d = npc(ctx);
        if (d == null) return 0;
        Player target = other ? player(ctx) : self(ctx);
        if (target == null) return 0;
        if (!dialogues.open(target, d.id())) {
            send(s, "npc.cmd.talk_failed", Text.ph("id", d.id()), Text.ph("player", target.getName()));
            return 0;
        }
        return Command.SINGLE_SUCCESS;
    }

    private int flags(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        CommandSender s = ctx.getSource().getSender();
        Player target = player(ctx);
        PlayerSession ses = target == null ? null : plugin.sessions().active(target);
        if (ses == null) {
            send(s, "npc.cmd.no_character");
            return 0;
        }
        NpcCharacterData data = ses.character().peek(DialogueService.DATA);
        send(s, "npc.cmd.flags.header", Text.ph("player", target.getName()), Text.ph("count", data.flags.size()),
                Text.ph("met", data.met.size()));
        for (Map.Entry<String, Integer> e : new TreeMap<>(data.flags).entrySet()) {
            send(s, "npc.cmd.flags.entry", Text.ph("key", e.getKey()), Text.ph("value", e.getValue()));
        }
        if (!data.met.isEmpty()) send(s, "npc.cmd.flags.met", Text.ph("npcs", String.join(", ", new java.util.TreeSet<>(data.met))));
        return Command.SINGLE_SUCCESS;
    }

    private int setFlag(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        CommandSender s = ctx.getSource().getSender();
        Player target = player(ctx);
        PlayerSession ses = target == null ? null : plugin.sessions().active(target);
        if (ses == null) {
            send(s, "npc.cmd.no_character");
            return 0;
        }
        String key = StringArgumentType.getString(ctx, "key");
        if (!gg.resona.core.content.ContentManager.ID_PATTERN.matcher(key).matches()) {
            send(s, "npc.cmd.bad_key", Text.ph("key", key));
            return 0;
        }
        int value = IntegerArgumentType.getInteger(ctx, "value");
        dialogues.setFlag(ses, key, value);
        npcs.refreshMarkers(target);
        send(s, "npc.cmd.setflag", Text.ph("player", target.getName()), Text.ph("key", key), Text.ph("value", value));
        return Command.SINGLE_SUCCESS;
    }
}
