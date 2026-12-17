package gg.resona.item.command;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.mojang.brigadier.tree.LiteralCommandNode;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.core.util.Formats;
import gg.resona.item.ItemService;
import gg.resona.item.RpgItemView;
import gg.resona.item.guard.AntiDupeScanner;
import gg.resona.item.loot.LootContext;
import gg.resona.item.loot.LootOutcome;
import gg.resona.item.model.ItemDef;
import gg.resona.item.model.Rarity;
import gg.resona.item.roll.RarityRoller;
import gg.resona.profile.SessionRegistry;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.command.brigadier.argument.ArgumentTypes;
import io.papermc.paper.command.brigadier.argument.resolvers.selector.PlayerSelectorArgumentResolver;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.SplittableRandom;
import java.util.concurrent.ThreadLocalRandom;

/**
 * {@code /rpgitem} (alias {@code ritem}), permission {@code resona.admin}:
 * give, generate, loot, simulate, inspect, locate.
 */
public final class ItemCommand {

    private static final List<String> CLASSES = List.of("vanguard", "seeker", "arcanist", "cantor", "lasher", "dancer");

    private final ItemService items;
    private final SessionRegistry sessions;
    private final AntiDupeScanner dupes;

    public ItemCommand(ItemService items, SessionRegistry sessions, AntiDupeScanner dupes) {
        this.items = items;
        this.sessions = sessions;
        this.dupes = dupes;
    }

    public LiteralCommandNode<CommandSourceStack> build() {
        SuggestionProvider<CommandSourceStack> itemIds = (ctx, b) -> {
            String rem = b.getRemainingLowerCase();
            items.defs().stream().map(ItemDef::id).filter(id -> id.contains(rem)).sorted().limit(200).forEach(b::suggest);
            return b.buildFuture();
        };
        SuggestionProvider<CommandSourceStack> tableIds = (ctx, b) -> {
            String rem = b.getRemainingLowerCase();
            items.lootTableIds().stream().filter(id -> id.contains(rem)).sorted().forEach(b::suggest);
            return b.buildFuture();
        };
        SuggestionProvider<CommandSourceStack> rarities = (ctx, b) -> {
            for (Rarity r : Rarity.VALUES) if (r.id().startsWith(b.getRemainingLowerCase())) b.suggest(r.id());
            return b.buildFuture();
        };
        SuggestionProvider<CommandSourceStack> classes = (ctx, b) -> {
            for (String c : CLASSES) if (c.startsWith(b.getRemainingLowerCase())) b.suggest(c);
            return b.buildFuture();
        };

        return Commands.literal("rpgitem")
                .requires(src -> src.getSender().hasPermission("resona.admin"))
                .then(Commands.literal("give")
                        .then(Commands.argument("player", ArgumentTypes.player())
                                .then(Commands.argument("id", StringArgumentType.word()).suggests(itemIds)
                                        .executes(ctx -> give(ctx, null, null))
                                        .then(Commands.argument("n", IntegerArgumentType.integer(1, 150))
                                                .executes(ctx -> give(ctx, IntegerArgumentType.getInteger(ctx, "n"), null))
                                                .then(Commands.argument("rarity", StringArgumentType.word()).suggests(rarities)
                                                        .executes(ctx -> give(ctx, IntegerArgumentType.getInteger(ctx, "n"),
                                                                StringArgumentType.getString(ctx, "rarity"))))))))
                .then(Commands.literal("generate")
                        .then(Commands.argument("player", ArgumentTypes.player())
                                .then(Commands.argument("ilvl", IntegerArgumentType.integer(1, ItemDef.MAX_ITEM_LEVEL))
                                        .executes(ctx -> generate(ctx, null, null))
                                        .then(Commands.argument("rarity", StringArgumentType.word()).suggests(rarities)
                                                .executes(ctx -> generate(ctx, StringArgumentType.getString(ctx, "rarity"), null))
                                                .then(Commands.argument("class", StringArgumentType.word()).suggests(classes)
                                                        .executes(ctx -> generate(ctx, StringArgumentType.getString(ctx, "rarity"),
                                                                StringArgumentType.getString(ctx, "class"))))))))
                .then(Commands.literal("loot")
                        .then(Commands.argument("player", ArgumentTypes.player())
                                .then(Commands.argument("table", StringArgumentType.word()).suggests(tableIds)
                                        .executes(ctx -> loot(ctx, null))
                                        .then(Commands.argument("level", IntegerArgumentType.integer(1, ItemDef.MAX_ITEM_LEVEL))
                                                .executes(ctx -> loot(ctx, IntegerArgumentType.getInteger(ctx, "level")))))))
                .then(Commands.literal("simulate")
                        .then(Commands.argument("table", StringArgumentType.word()).suggests(tableIds)
                                .then(Commands.argument("level", IntegerArgumentType.integer(1, ItemDef.MAX_ITEM_LEVEL))
                                        .executes(ctx -> simulate(ctx, 1000))
                                        .then(Commands.argument("count", IntegerArgumentType.integer(1, 100_000))
                                                .executes(ctx -> simulate(ctx, IntegerArgumentType.getInteger(ctx, "count")))))))
                .then(Commands.literal("verify").executes(this::verify))
                .then(Commands.literal("drop")
                        .then(Commands.argument("table", StringArgumentType.word()).suggests(tableIds)
                                .then(Commands.argument("level", IntegerArgumentType.integer(1, ItemDef.MAX_ITEM_LEVEL))
                                        .executes(this::dropAt))))
                .then(Commands.literal("inspect").executes(this::inspect))
                .then(Commands.literal("locate")
                        .then(Commands.argument("uid", StringArgumentType.word()).executes(this::locate)))
                .then(Commands.literal("equipment")
                        .then(Commands.argument("player", ArgumentTypes.player()).executes(ctx -> {
                            Player p = player(ctx);
                            items.openEquipment(p);
                            return 1;
                        })))
                .build();
    }

    private Player player(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        return ctx.getArgument("player", PlayerSelectorArgumentResolver.class).resolve(ctx.getSource()).getFirst();
    }

    private static void send(CommandSender to, String key, net.kyori.adventure.text.minimessage.tag.resolver.TagResolver... r) {
        to.sendMessage(Messages.get(key, r));
    }

    private int give(CommandContext<CommandSourceStack> ctx, Integer n, String rarityRaw) throws CommandSyntaxException {
        CommandSender sender = ctx.getSource().getSender();
        Player target = player(ctx);
        String id = StringArgumentType.getString(ctx, "id");
        Optional<ItemDef> def = items.def(id);
        if (def.isEmpty()) {
            send(sender, "item.cmd.unknown_item", Text.ph("id", id));
            return 0;
        }
        Rarity rarity = null;
        if (rarityRaw != null) {
            rarity = Rarity.parseOrNull(rarityRaw);
            if (rarity == null) {
                send(sender, "item.cmd.unknown_rarity", Text.ph("rarity", rarityRaw));
                return 0;
            }
        }
        ItemStack stack;
        if (def.get().isGear()) {
            int ilvl = n == null ? def.get().itemLevelMin() : n;
            stack = items.generate(id, ilvl, rarity, ThreadLocalRandom.current());
        } else {
            stack = items.create(id, n == null ? 1 : n);
        }
        items.give(target, stack);
        send(sender, "item.cmd.given", Text.ph("player", target.getName()), Text.ph("item", def.get().name()),
                Text.ph("amount", stack.getAmount()));
        return 1;
    }

    private int generate(CommandContext<CommandSourceStack> ctx, String rarityRaw, String cls) throws CommandSyntaxException {
        CommandSender sender = ctx.getSource().getSender();
        Player target = player(ctx);
        int ilvl = IntegerArgumentType.getInteger(ctx, "ilvl");
        Rarity rarity = null;
        if (rarityRaw != null) {
            rarity = Rarity.parseOrNull(rarityRaw);
            if (rarity == null) {
                send(sender, "item.cmd.unknown_rarity", Text.ph("rarity", rarityRaw));
                return 0;
            }
        }
        if (cls != null && !CLASSES.contains(cls.toLowerCase(Locale.ROOT))) {
            send(sender, "item.cmd.unknown_class", Text.ph("class", cls));
            return 0;
        }
        String filter = cls == null ? null : cls.toLowerCase(Locale.ROOT);
        Optional<ItemStack> stack = rarity == null
                ? items.generateRandomGear(ilvl, 0, filter, ThreadLocalRandom.current())
                : items.generateRandomGear(ilvl, rarity, filter, ThreadLocalRandom.current());
        if (stack.isEmpty()) {
            send(sender, "item.cmd.no_base", Text.ph("ilvl", ilvl));
            return 0;
        }
        items.give(target, stack.get());
        send(sender, "item.cmd.generated", Text.ph("player", target.getName()),
                Text.ph("item", items.read(stack.get()).map(v -> v.def().name()).orElse("?")), Text.ph("ilvl", ilvl));
        return 1;
    }

    private int loot(CommandContext<CommandSourceStack> ctx, Integer level) throws CommandSyntaxException {
        CommandSender sender = ctx.getSource().getSender();
        Player target = player(ctx);
        String table = StringArgumentType.getString(ctx, "table");
        if (!items.hasLootTable(table)) {
            send(sender, "item.cmd.unknown_table", Text.ph("table", table));
            return 0;
        }
        var s = sessions.active(target);
        int lvl = level != null ? level : (s == null ? 1 : s.level());
        int n = items.rollAndDrop(table, target, target.getLocation(), lvl).size();
        send(sender, "item.cmd.looted", Text.ph("table", table), Text.ph("level", lvl), Text.ph("count", n));
        return 1;
    }

    private int simulate(CommandContext<CommandSourceStack> ctx, int count) {
        CommandSender sender = ctx.getSource().getSender();
        String table = StringArgumentType.getString(ctx, "table");
        if (!items.hasLootTable(table)) {
            send(sender, "item.cmd.unknown_table", Text.ph("table", table));
            return 0;
        }
        int level = IntegerArgumentType.getInteger(ctx, "level");
        SplittableRandom rng = new SplittableRandom();
        LootContext lc = new LootContext(level, 0, null, rng);
        Map<String, Long> itemCounts = new HashMap<>();
        Map<String, Long> currency = new HashMap<>();
        Map<Rarity, Long> gear = new EnumMap<>(Rarity.class);
        long gearTotal = 0;
        for (int i = 0; i < count; i++) {
            for (LootOutcome o : items.rollOutcomes(table, lc)) {
                switch (o) {
                    case LootOutcome.ItemOutcome io -> itemCounts.merge(io.itemId(), (long) io.amount(), Long::sum);
                    case LootOutcome.CurrencyOutcome c -> currency.merge(c.currency().id(), c.amount(), Long::sum);
                    case LootOutcome.GearOutcome g -> {
                        gear.merge(RarityRoller.roll(g.rarityBias(), 0, g.minRarity(), null, g.itemLevel(), rng), 1L, Long::sum);
                        gearTotal++;
                    }
                }
            }
        }
        send(sender, "item.cmd.sim_header", Text.ph("table", table), Text.ph("level", level), Text.ph("count", count));
        for (Map.Entry<String, Long> e : currency.entrySet()) {
            send(sender, "item.cmd.sim_currency", Text.ph("currency", Messages.get("currency." + e.getKey())),
                    Text.ph("avg", Formats.decimal((double) e.getValue() / count)));
        }
        StringBuilder rar = new StringBuilder();
        for (Rarity r : Rarity.VALUES) {
            long c = gear.getOrDefault(r, 0L);
            if (c == 0) continue;
            if (!rar.isEmpty()) rar.append(", ");
            rar.append(Text.plain(Messages.get(r.langKey()))).append(' ').append(c);
        }
        send(sender, "item.cmd.sim_gear", Text.ph("per", Formats.decimal2((double) gearTotal / count)),
                Text.ph("breakdown", rar.isEmpty() ? "-" : rar.toString()));
        itemCounts.entrySet().stream().sorted(Map.Entry.<String, Long>comparingByValue().reversed()).limit(12).forEach(e ->
                send(sender, "item.cmd.sim_item", Text.ph("item", items.def(e.getKey()).map(ItemDef::name).orElse(e.getKey())),
                        Text.ph("per", Formats.decimal2((double) e.getValue() / count))));
        return 1;
    }

    /** Rolls a table and spawns unowned ground drops at the executor's location (world spawn from console). */
    private int dropAt(CommandContext<CommandSourceStack> ctx) {
        CommandSender sender = ctx.getSource().getSender();
        String table = StringArgumentType.getString(ctx, "table");
        if (!items.hasLootTable(table)) {
            send(sender, "item.cmd.unknown_table", Text.ph("table", table));
            return 0;
        }
        int level = IntegerArgumentType.getInteger(ctx, "level");
        org.bukkit.Location at = ctx.getSource().getLocation();
        if (!(ctx.getSource().getExecutor() instanceof Player)) {
            org.bukkit.World w = org.bukkit.Bukkit.getWorlds().getFirst();
            at = w.getSpawnLocation().add(0.5, 1, 0.5);
        }
        at.getChunk().load();
        var result = items.roll(table, new gg.resona.item.loot.LootContext(level, 0, null,
                java.util.concurrent.ThreadLocalRandom.current()));
        items.dropLoot(null, at, result);
        send(sender, "item.cmd.dropped", Text.ph("table", table), Text.ph("level", level), Text.ph("count", result.size()));
        return 1;
    }

    /**
     * Builds every definition (gear: every rarity at both ends of its item-level range), reads it back and
     * re-renders it, reporting any definition that fails. Exercises the real data-component pipeline.
     */
    private int verify(CommandContext<CommandSourceStack> ctx) {
        CommandSender sender = ctx.getSource().getSender();
        java.util.SplittableRandom rng = new java.util.SplittableRandom(1);
        int built = 0;
        java.util.List<String> failures = new java.util.ArrayList<>();
        for (ItemDef def : items.defs()) {
            try {
                if (def.isGear()) {
                    for (Rarity r : Rarity.VALUES) {
                        for (int lvl : new int[]{def.itemLevelMin(), def.itemLevelMax()}) {
                            ItemStack s = items.generate(def.id(), lvl, r, rng);
                            String err = check(def, s, lvl, def.rarity() != null ? def.rarity() : r);
                            if (err != null) throw new IllegalStateException(err);
                            built++;
                        }
                    }
                } else {
                    ItemStack s = items.create(def.id(), def.stackSize());
                    String err = check(def, s, -1, def.rarity());
                    if (err != null) throw new IllegalStateException(err);
                    built++;
                }
            } catch (RuntimeException e) {
                failures.add(def.id() + ": " + e.getMessage());
            }
        }
        send(sender, failures.isEmpty() ? "item.cmd.verify_ok" : "item.cmd.verify_fail",
                Text.ph("defs", items.defs().size()), Text.ph("built", built), Text.ph("failed", failures.size()));
        failures.stream().limit(20).forEach(f -> send(sender, "item.cmd.verify_entry", Text.ph("entry", f)));
        return failures.isEmpty() ? 1 : 0;
    }

    private String check(ItemDef def, ItemStack s, int ilvl, Rarity rarity) {
        Optional<RpgItemView> v = items.read(s);
        if (v.isEmpty()) return "unreadable";
        RpgItemView view = v.get();
        if (!view.defId().equals(def.id())) return "def mismatch";
        if (def.isGear()) {
            if (view.uid().isEmpty()) return "missing uid";
            if (view.itemLevel() != ilvl) return "item level " + view.itemLevel() + " != " + ilvl;
            if (view.rarity() != rarity) return "rarity " + view.rarity() + " != " + rarity;
        }
        if (s.getData(io.papermc.paper.datacomponent.DataComponentTypes.ITEM_NAME) == null) return "no name";
        var lore = s.getData(io.papermc.paper.datacomponent.DataComponentTypes.LORE);
        if (lore == null || lore.lines().isEmpty()) return "no tooltip";
        String missing = Messages.missing().stream().filter(k -> k.startsWith("item.") || k.startsWith("stat."))
                .findFirst().orElse(null);
        if (missing != null) return "missing lang key " + missing;
        if (items.render(s, gg.resona.item.render.TooltipContext.GENERIC, false)) return "render not stable";
        return null;
    }

    private int inspect(CommandContext<CommandSourceStack> ctx) {
        CommandSender sender = ctx.getSource().getSender();
        if (!(ctx.getSource().getExecutor() instanceof Player p)) {
            send(sender, "item.cmd.player_only");
            return 0;
        }
        ItemStack hand = p.getInventory().getItemInMainHand();
        Optional<RpgItemView> v = items.read(hand);
        if (v.isEmpty()) {
            send(sender, "item.cmd.not_custom");
            return 0;
        }
        RpgItemView view = v.get();
        send(sender, "item.cmd.inspect_header", Text.ph("item", view.def().name()), Text.ph("id", view.defId()));
        if (view.isGear()) {
            send(sender, "item.cmd.inspect_gear", Text.ph("uid", view.uid().orElse("-")), Text.ph("ilvl", view.itemLevel()),
                    Text.ph("rarity", Messages.get(view.rarity().langKey())), Text.ph("enhance", view.enhance()),
                    Text.ph("sockets", view.sockets()), Text.ph("bound", view.boundTo().map(Object::toString).orElse("-")));
        }
        for (Map.Entry<String, String> e : items.debugData(hand).entrySet()) {
            send(sender, "item.cmd.inspect_raw", Text.ph("key", e.getKey()), Text.ph("value", e.getValue()));
        }
        return 1;
    }

    private int locate(CommandContext<CommandSourceStack> ctx) {
        CommandSender sender = ctx.getSource().getSender();
        String uid = StringArgumentType.getString(ctx, "uid");
        List<AntiDupeScanner.Place> places = dupes.locate(uid);
        if (places.isEmpty()) {
            send(sender, "item.cmd.locate_none", Text.ph("uid", uid));
            return 0;
        }
        for (AntiDupeScanner.Place pl : places) send(sender, "item.cmd.locate_entry", Text.ph("place", pl.describe()));
        return 1;
    }
}
