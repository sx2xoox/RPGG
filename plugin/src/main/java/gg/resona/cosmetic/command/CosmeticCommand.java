package gg.resona.cosmetic.command;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.mojang.brigadier.tree.LiteralCommandNode;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.cosmetic.CosmeticService;
import gg.resona.cosmetic.Kind;
import gg.resona.cosmetic.companion.MountController;
import gg.resona.cosmetic.companion.PetController;
import gg.resona.cosmetic.model.CosmeticDef;
import gg.resona.cosmetic.wardrobe.Appearance;
import gg.resona.cosmetic.ui.Screens;
import gg.resona.profile.PlayerSession;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.command.brigadier.argument.ArgumentTypes;
import io.papermc.paper.command.brigadier.argument.resolvers.selector.PlayerSelectorArgumentResolver;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;

/**
 * Player commands {@code /수집 /옷장 /펫 /탈것} and the admin command {@code /rpgcosmetic} ({@code rcos},
 * permission {@code resona.admin}).
 */
public final class CosmeticCommand {

    private final CosmeticService svc;
    private final PetController pets;
    private final MountController mounts;
    private final Screens screens;

    public CosmeticCommand(CosmeticService svc, PetController pets, MountController mounts, Screens screens) {
        this.svc = svc;
        this.pets = pets;
        this.mounts = mounts;
        this.screens = screens;
    }

    private static void send(CommandSender to, String key, TagResolver... r) {
        to.sendMessage(Messages.get(key, r));
    }

    private static SuggestionProvider<CommandSourceStack> suggest(Supplier<Collection<String>> ids) {
        return (ctx, b) -> {
            String rem = b.getRemainingLowerCase();
            for (String id : ids.get()) if (id.toLowerCase(Locale.ROOT).startsWith(rem)) b.suggest(id);
            return b.buildFuture();
        };
    }

    private Collection<String> ids(Kind k) {
        if (k == Kind.APPEARANCE) {
            List<String> out = new ArrayList<>();
            for (Appearance a : svc.appearances().all()) out.addAll(a.items());
            return out;
        }
        return svc.defs(k).stream().map(CosmeticDef::id).toList();
    }

    // ------------------------------------------------------------------ player

    private PlayerSession self(CommandContext<CommandSourceStack> ctx) {
        Player p = (Player) ctx.getSource().getSender();
        PlayerSession s = svc.session(p);
        if (s == null) send(p, "cosmetic.cmd.no_character");
        return s;
    }

    public LiteralCommandNode<CommandSourceStack> open(String literal, String what) {
        return Commands.literal(literal)
                .requires(src -> src.getSender() instanceof Player)
                .executes(ctx -> {
                    if (self(ctx) == null) return 0;
                    return screens.open((Player) ctx.getSource().getSender(), what, null) ? 1 : 0;
                }).build();
    }

    public LiteralCommandNode<CommandSourceStack> pet(String literal) {
        return Commands.literal(literal)
                .requires(src -> src.getSender() instanceof Player)
                .executes(ctx -> self(ctx) == null ? 0 : screens.pets((Player) ctx.getSource().getSender(), null) ? 1 : 0)
                .then(Commands.literal("넣기").executes(ctx -> {
                    PlayerSession s = self(ctx);
                    if (s == null) return 0;
                    Player p = s.player();
                    var out = pets.active(p);
                    pets.dismiss(p, s, true);
                    if (out != null) send(p, "cosmetic.pet.dismissed", Text.ph("name", out.name()));
                    return 1;
                }))
                .then(Commands.argument("pet", StringArgumentType.word()).suggests(suggest(() -> ids(Kind.PET))).executes(ctx -> {
                    PlayerSession s = self(ctx);
                    if (s == null) return 0;
                    String id = StringArgumentType.getString(ctx, "pet");
                    PetController.Result r = pets.summon(s, id, true);
                    if (r == PetController.Result.OK) send(s.player(), "cosmetic.pet.summoned", Text.ph("name", svc.pet(id).name()));
                    else send(s.player(), "cosmetic.pet.refuse." + r.name().toLowerCase(Locale.ROOT));
                    return r == PetController.Result.OK ? 1 : 0;
                }))
                .build();
    }

    public LiteralCommandNode<CommandSourceStack> mount(String literal) {
        return Commands.literal(literal)
                .requires(src -> src.getSender() instanceof Player)
                .executes(ctx -> self(ctx) == null ? 0 : screens.mounts((Player) ctx.getSource().getSender(), null) ? 1 : 0)
                .then(Commands.literal("타기").executes(ctx -> {
                    PlayerSession s = self(ctx);
                    if (s == null) return 0;
                    String fav = s.character().peek(CosmeticService.COMPANION).mount;
                    if (fav == null) {
                        for (CosmeticDef d : svc.defs(Kind.MOUNT)) if (svc.owns(s, Kind.MOUNT, d.id())) fav = d.id();
                    }
                    if (fav == null) {
                        send(s.player(), "cosmetic.mount.refuse.none");
                        return 0;
                    }
                    return ride(s, fav);
                }))
                .then(Commands.literal("내리기").executes(ctx -> {
                    PlayerSession s = self(ctx);
                    if (s == null) return 0;
                    mounts.dismount(s.player(), MountController.Reason.VOLUNTARY);
                    return 1;
                }))
                .then(Commands.argument("mount", StringArgumentType.word()).suggests(suggest(() -> ids(Kind.MOUNT))).executes(ctx -> {
                    PlayerSession s = self(ctx);
                    return s == null ? 0 : ride(s, StringArgumentType.getString(ctx, "mount"));
                }))
                .build();
    }

    private int ride(PlayerSession s, String id) {
        MountController.Refusal r = mounts.summon(s, id);
        if (r != MountController.Refusal.NONE) {
            send(s.player(), "cosmetic.mount.refuse." + r.name().toLowerCase(Locale.ROOT), Text.ph("seconds", mounts.cooldownSeconds(s.player())));
            return 0;
        }
        return 1;
    }

    // ------------------------------------------------------------------ admin

    private RequiredArgumentBuilder<CommandSourceStack, PlayerSelectorArgumentResolver> target() {
        return Commands.argument("player", ArgumentTypes.player());
    }

    private PlayerSession session(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        Player target = ctx.getArgument("player", PlayerSelectorArgumentResolver.class).resolve(ctx.getSource()).getFirst();
        PlayerSession s = svc.session(target);
        if (s == null) send(ctx.getSource().getSender(), "cosmetic.admin.no_character", Text.ph("player", target.getName()));
        return s;
    }

    private RequiredArgumentBuilder<CommandSourceStack, String> kindArg() {
        return Commands.argument("kind", StringArgumentType.word())
                .suggests(suggest(() -> List.of("appearance", "dye", "pet", "mount")));
    }

    private RequiredArgumentBuilder<CommandSourceStack, String> idArg() {
        return Commands.argument("id", StringArgumentType.word()).suggests((ctx, b) -> {
            Kind k;
            try {
                k = Kind.parse(StringArgumentType.getString(ctx, "kind"));
            } catch (IllegalArgumentException e) {
                k = null;
            }
            String rem = b.getRemainingLowerCase();
            if ("all".startsWith(rem)) b.suggest("all");
            if (k != null) for (String id : ids(k)) if (id.startsWith(rem)) b.suggest(id);
            return b.buildFuture();
        });
    }

    public LiteralCommandNode<CommandSourceStack> admin() {
        return Commands.literal("rpgcosmetic")
                .requires(src -> src.getSender().hasPermission("resona.admin"))
                .then(Commands.literal("info").then(target().executes(this::info)))
                .then(Commands.literal("grant").then(target().then(kindArg().then(idArg().executes(ctx -> change(ctx, true))))))
                .then(Commands.literal("revoke").then(target().then(kindArg().then(idArg().executes(ctx -> change(ctx, false))))))
                .then(Commands.literal("reset").then(target().executes(ctx -> {
                    PlayerSession s = session(ctx);
                    if (s == null) return 0;
                    pets.dismiss(s.player(), s, true);
                    mounts.dismount(s.player(), MountController.Reason.ADMIN);
                    svc.reset(s);
                    send(ctx.getSource().getSender(), "cosmetic.admin.done");
                    return 1;
                })))
                .then(Commands.literal("pet").then(target().then(Commands.argument("id", StringArgumentType.word())
                        .suggests(suggest(() -> ids(Kind.PET))).executes(ctx -> {
                            PlayerSession s = session(ctx);
                            if (s == null) return 0;
                            String id = StringArgumentType.getString(ctx, "id");
                            svc.grant(s, Kind.PET, id, false);
                            PetController.Result r = pets.summon(s, id, true);
                            send(ctx.getSource().getSender(), r == PetController.Result.OK ? "cosmetic.admin.done" : "cosmetic.admin.failed",
                                    Text.ph("reason", r.name()));
                            return r == PetController.Result.OK ? 1 : 0;
                        }))))
                .then(Commands.literal("mount").then(target().then(Commands.argument("id", StringArgumentType.word())
                        .suggests(suggest(() -> ids(Kind.MOUNT))).executes(ctx -> {
                            PlayerSession s = session(ctx);
                            if (s == null) return 0;
                            String id = StringArgumentType.getString(ctx, "id");
                            svc.grant(s, Kind.MOUNT, id, false);
                            MountController.Refusal r = mounts.summon(s, id);
                            send(ctx.getSource().getSender(), r == MountController.Refusal.NONE ? "cosmetic.admin.done" : "cosmetic.admin.failed",
                                    Text.ph("reason", r.name()));
                            return r == MountController.Refusal.NONE ? 1 : 0;
                        }))))
                .then(Commands.literal("open").then(target().then(Commands.argument("screen", StringArgumentType.word())
                        .suggests(suggest(() -> List.of("collection", "wardrobe", "dyes", "pets", "mounts", "exchange"))).executes(ctx -> {
                            PlayerSession s = session(ctx);
                            if (s == null) return 0;
                            boolean ok = screens.open(s.player(), StringArgumentType.getString(ctx, "screen"), null);
                            send(ctx.getSource().getSender(), ok ? "cosmetic.admin.done" : "cosmetic.admin.failed", Text.ph("reason", "screen"));
                            return ok ? 1 : 0;
                        }))))
                .build();
    }

    private int change(CommandContext<CommandSourceStack> ctx, boolean grant) throws CommandSyntaxException {
        PlayerSession s = session(ctx);
        if (s == null) return 0;
        CommandSender to = ctx.getSource().getSender();
        Kind k = Kind.parse(StringArgumentType.getString(ctx, "kind"));
        String id = StringArgumentType.getString(ctx, "id");
        if (k == null) {
            send(to, "cosmetic.admin.unknown", Text.ph("id", StringArgumentType.getString(ctx, "kind")));
            return 0;
        }
        List<String> targets = id.equals("all") ? new ArrayList<>(ids(k)) : List.of(id);
        int n = 0;
        for (String t : targets) if (grant ? svc.grant(s, k, t, targets.size() == 1) : svc.revoke(s, k, t)) n++;
        if (n == 0 && targets.size() == 1) {
            send(to, "cosmetic.admin.nothing", Text.ph("id", id));
            return 0;
        }
        send(to, grant ? "cosmetic.admin.granted" : "cosmetic.admin.revoked", Text.ph("count", n), Text.ph("player", s.player().getName()));
        return 1;
    }

    private int info(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        PlayerSession s = session(ctx);
        if (s == null) return 0;
        CommandSender to = ctx.getSource().getSender();
        send(to, "cosmetic.admin.info.head", Text.ph("player", s.player().getName()));
        for (Kind k : Kind.values()) {
            send(to, "cosmetic.admin.info.line", Text.ph("kind", Messages.get("cosmetic.kind." + k.id())),
                    Text.ph("have", svc.count(s, k)), Text.ph("total", svc.total(k)));
        }
        var pet = pets.active(s.player());
        var mount = mounts.riding(s.player());
        send(to, "cosmetic.admin.info.companions", Text.ph("pet", pet == null ? "-" : pet.id()),
                Text.ph("mount", mount == null ? "-" : mount.id()),
                Text.ph("looks", svc.wardrobe(s).looks.size()), Text.ph("dyes", svc.wardrobe(s).dyes.size()));
        return 1;
    }
}
