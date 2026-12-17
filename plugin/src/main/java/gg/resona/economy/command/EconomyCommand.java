package gg.resona.economy.command;

import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.mojang.brigadier.tree.LiteralCommandNode;
import gg.resona.ResonaPlugin;
import gg.resona.core.economy.Currency;
import gg.resona.core.economy.WalletService;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.economy.BankService;
import gg.resona.economy.MailService;
import gg.resona.economy.MarketService;
import gg.resona.economy.ShopService;
import gg.resona.economy.common.Ui;
import gg.resona.economy.mail.MailRepository;
import gg.resona.economy.shop.ShopDef;
import gg.resona.profile.PlayerSession;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.command.brigadier.argument.ArgumentTypes;
import io.papermc.paper.command.brigadier.argument.resolvers.selector.PlayerSelectorArgumentResolver;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * {@code /rpgeco} (alias {@code reco}, permission {@code resona.admin}): give / take / set currency, mail the held
 * item, purge the market, open a shop. Player commands {@code /은행} ({@code bank}), {@code /우편} ({@code mail}),
 * {@code /거래소} ({@code market}).
 */
public final class EconomyCommand {

    /** Where a player may open a service by command (town check). */
    public interface Access {
        boolean allowed(Player player);
    }

    private final ResonaPlugin plugin;
    private final WalletService wallet;
    private final ShopService shops;
    private final BankService bank;
    private final MailService mail;
    private final MarketService market;

    public EconomyCommand(ResonaPlugin plugin, WalletService wallet, ShopService shops, BankService bank, MailService mail, MarketService market) {
        this.plugin = plugin;
        this.wallet = wallet;
        this.shops = shops;
        this.bank = bank;
        this.mail = mail;
        this.market = market;
    }

    private static void send(CommandSender to, String key, net.kyori.adventure.text.minimessage.tag.resolver.TagResolver... r) {
        to.sendMessage(Messages.get(key, r));
    }

    private static Player player(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        return ctx.getArgument("player", PlayerSelectorArgumentResolver.class).resolve(ctx.getSource()).getFirst();
    }

    public LiteralCommandNode<CommandSourceStack> admin() {
        SuggestionProvider<CommandSourceStack> currencies = (ctx, b) -> {
            for (Currency c : Currency.values()) if (c.id().startsWith(b.getRemainingLowerCase())) b.suggest(c.id());
            return b.buildFuture();
        };
        SuggestionProvider<CommandSourceStack> shopIds = (ctx, b) -> {
            String rem = b.getRemainingLowerCase();
            shops.shops().stream().map(ShopDef::id).filter(id -> id.contains(rem)).sorted().forEach(b::suggest);
            return b.buildFuture();
        };
        return Commands.literal("rpgeco")
                .requires(src -> src.getSender().hasPermission("resona.admin"))
                .then(money("give", currencies))
                .then(money("take", currencies))
                .then(money("set", currencies))
                .then(Commands.literal("mail")
                        .then(Commands.literal("send")
                                .then(Commands.argument("name", StringArgumentType.word())
                                        .executes(this::mailHeld))))
                .then(Commands.literal("market")
                        .then(Commands.literal("purge").executes(ctx -> {
                            CommandSender sender = ctx.getSource().getSender();
                            market.purge(n -> send(sender, "economy.admin.market_purged", Text.ph("count", n)));
                            return 1;
                        }))
                        .then(Commands.literal("info").executes(ctx -> {
                            send(ctx.getSource().getSender(), "economy.admin.market_info", Text.ph("count", market.totalActive()));
                            return 1;
                        })))
                .then(Commands.literal("shop")
                        .then(Commands.argument("shop", StringArgumentType.word()).suggests(shopIds)
                                .executes(ctx -> openShop(ctx, null))
                                .then(Commands.argument("player", ArgumentTypes.player())
                                        .executes(ctx -> openShop(ctx, player(ctx))))))
                .build();
    }

    private com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> money(String op, SuggestionProvider<CommandSourceStack> cur) {
        return Commands.literal(op)
                .then(Commands.argument("player", ArgumentTypes.player())
                        .then(Commands.argument("currency", StringArgumentType.word()).suggests(cur)
                                .then(Commands.argument("amount", LongArgumentType.longArg(0, WalletService.MAX_BALANCE))
                                        .executes(ctx -> money(ctx, op)))));
    }

    private int money(CommandContext<CommandSourceStack> ctx, String op) throws CommandSyntaxException {
        CommandSender sender = ctx.getSource().getSender();
        Player target = player(ctx);
        Currency c;
        try {
            c = Currency.parse(StringArgumentType.getString(ctx, "currency"));
        } catch (IllegalArgumentException e) {
            send(sender, "economy.admin.unknown_currency", Text.ph("id", StringArgumentType.getString(ctx, "currency")));
            return 0;
        }
        long amount = LongArgumentType.getLong(ctx, "amount");
        PlayerSession s = plugin.sessions().active(target);
        if (s == null) {
            send(sender, "economy.admin.no_character", Text.ph("player", target.getName()));
            return 0;
        }
        String reason = "admin:" + sender.getName();
        long before = wallet.balance(s, c);
        switch (op) {
            case "give" -> wallet.deposit(s, c, amount, reason);
            case "take" -> {
                if (!wallet.withdraw(s, c, Math.min(amount, before), reason)) {
                    send(sender, "economy.admin.failed");
                    return 0;
                }
            }
            default -> {
                if (amount > before) wallet.deposit(s, c, amount - before, reason);
                else if (amount < before) wallet.withdraw(s, c, before - amount, reason);
            }
        }
        long after = wallet.balance(s, c);
        plugin.profiles().saveNow(s);
        plugin.getLogger().info("[audit] rpgeco " + op + " " + target.getName() + " " + c.id() + " " + amount + " by " + sender.getName()
                + " (" + before + " -> " + after + ")");
        send(sender, "economy.admin.balance", Text.ph("player", target.getName()), Text.ph("amount", Ui.amount(c, after)),
                Text.ph("before", Ui.amount(c, before)));
        return 1;
    }

    private int mailHeld(CommandContext<CommandSourceStack> ctx) {
        CommandSender sender = ctx.getSource().getSender();
        if (!(sender instanceof Player admin)) {
            send(sender, "economy.admin.player_only");
            return 0;
        }
        ItemStack held = admin.getInventory().getItemInMainHand();
        if (held.isEmpty()) {
            send(sender, "economy.admin.no_item");
            return 0;
        }
        String name = StringArgumentType.getString(ctx, "name");
        ItemStack snapshot = held.clone();
        int slot = admin.getInventory().getHeldItemSlot();
        mail.findRecipient(name, r -> {
            if (r == null) {
                send(sender, "economy.admin.unknown_player", Text.ph("player", Text.escape(name)));
                return;
            }
            ItemStack cur = admin.getInventory().getItem(slot);
            if (cur == null || !cur.isSimilar(snapshot) || cur.getAmount() != snapshot.getAmount()) {
                send(sender, "economy.admin.item_changed");
                return;
            }
            admin.getInventory().setItem(slot, null);
            mail.items().inventoryChanged(admin);
            UUID to = UUID.fromString(r[0]);
            mail.send(to, MailRepository.Kind.ADMIN, Messages.get("economy.mail.sender.admin"), Messages.get("economy.mail.admin.subject"),
                    Messages.get("economy.mail.admin.body"), List.of(snapshot), null, 0).whenComplete((id, err) -> plugin.sync(() -> {
                if (err != null) {
                    if (admin.isOnline()) mail.items().give(admin, snapshot);
                    send(sender, "economy.admin.failed");
                    return;
                }
                plugin.getLogger().info("[audit] rpgeco mail send " + r[1] + " " + mail.items().defId(snapshot).orElse(snapshot.getType().name())
                        + " x" + snapshot.getAmount() + " by " + sender.getName());
                send(sender, "economy.admin.mailed", Text.ph("player", Text.escape(r[1])), Text.ph("item", Ui.name(snapshot)));
            }));
        });
        return 1;
    }

    private int openShop(CommandContext<CommandSourceStack> ctx, Player target) {
        CommandSender sender = ctx.getSource().getSender();
        Player p = target;
        if (p == null) {
            if (!(sender instanceof Player self)) {
                send(sender, "economy.admin.player_only");
                return 0;
            }
            p = self;
        }
        String id = StringArgumentType.getString(ctx, "shop").toLowerCase(Locale.ROOT);
        if (!shops.open(p, id)) {
            send(sender, "economy.admin.unknown_shop", Text.ph("id", Text.escape(id)));
            return 0;
        }
        return 1;
    }

    // ------------------------------------------------------------------ player commands

    /** {@code /<name>} opening a service for the executing player, gated by {@code access}. */
    public LiteralCommandNode<CommandSourceStack> open(String name, Access access, Predicate<Player> action) {
        return Commands.literal(name)
                .requires(src -> src.getExecutor() instanceof Player)
                .executes(ctx -> {
                    if (!(ctx.getSource().getExecutor() instanceof Player p)) return 0;
                    if (plugin.sessions().active(p) == null) {
                        send(p, "economy.access.no_character");
                        return 0;
                    }
                    if (!access.allowed(p)) {
                        send(p, "economy.access.town_only");
                        return 0;
                    }
                    return action.test(p) ? 1 : 0;
                })
                .build();
    }
}
