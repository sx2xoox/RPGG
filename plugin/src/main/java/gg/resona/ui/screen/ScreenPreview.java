package gg.resona.ui.screen;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.mojang.brigadier.tree.LiteralCommandNode;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.command.brigadier.argument.ArgumentTypes;
import io.papermc.paper.command.brigadier.argument.resolvers.selector.PlayerSelectorArgumentResolver;
import net.kyori.adventure.text.Component;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

/**
 * Admin preview of every screen type with sample content ({@code /rpgscreen <kind> [player]}, permission
 * {@code resona.admin}). Used by art and QA (tools/client/scripts/screen_*.yml) to check layouts in the
 * real client without game content. The samples chain into each other so screen-to-screen transitions,
 * Escape and stale clicks can be exercised: long dialogue → (1) short dialogue, (2) list, (3) text input,
 * (4) leave; list → confirmation → back to the list.
 */
public final class ScreenPreview {

    static final List<String> KINDS = List.of("dialogue", "dialogue_short", "dialogue_end", "choice", "confirm", "danger",
            "input", "input_full");

    private ScreenPreview() {
    }

    public static LiteralCommandNode<CommandSourceStack> command() {
        SuggestionProvider<CommandSourceStack> kinds = (ctx, b) -> {
            String rem = b.getRemainingLowerCase();
            for (String k : KINDS) if (k.startsWith(rem)) b.suggest(k);
            return b.buildFuture();
        };
        return Commands.literal("rpgscreen")
                .requires(src -> src.getSender().hasPermission("resona.admin"))
                .then(Commands.argument("kind", StringArgumentType.word()).suggests(kinds)
                        .executes(ctx -> run(ctx, null))
                        .then(Commands.argument("player", ArgumentTypes.player())
                                .executes(ctx -> run(ctx, ctx.getArgument("player", PlayerSelectorArgumentResolver.class)
                                        .resolve(ctx.getSource()).getFirst()))))
                .build();
    }

    private static int run(CommandContext<CommandSourceStack> ctx, Player target) {
        CommandSender sender = ctx.getSource().getSender();
        Player p = target != null ? target : sender instanceof Player self ? self : null;
        if (p == null) {
            sender.sendMessage(Messages.get("ui.screen.preview.need_player"));
            return 0;
        }
        String kind = StringArgumentType.getString(ctx, "kind");
        if (!open(p, kind)) {
            sender.sendMessage(Messages.get("ui.screen.preview.unknown", Text.ph("kind", kind),
                    Text.ph("kinds", String.join(", ", KINDS))));
            return 0;
        }
        return 1;
    }

    /** Opens a sample screen; false for an unknown kind. */
    public static boolean open(Player p, String kind) {
        switch (kind) {
            case "dialogue" -> dialogue(p);
            case "dialogue_short" -> dialogueShort(p);
            case "dialogue_end" -> dialogueEnd(p);
            case "choice" -> choice(p, 0);
            case "confirm" -> confirm(p, false);
            case "danger" -> confirm(p, true);
            case "input" -> input(p, false);
            case "input_full" -> input(p, true);
            default -> {
                return false;
            }
        }
        return true;
    }

    private static Component t(String key) {
        return Messages.get("ui.screen.preview." + key);
    }

    private static void picked(Player p, String what) {
        Messages.send(p, "ui.screen.preview.picked", Text.ph("what", t(what)));
    }

    private static void dialogue(Player p) {
        DialogueScreen.builder(p)
                .speaker(t("bron.name"))
                .role(t("bron.role"))
                .portrait("bron")
                .text(t("bron.text"))
                .response(new DialogueScreen.Response(t("bron.r1"), List.of(t("bron.r1_tip")), null, pl -> dialogueShort(pl)))
                .response(DialogueScreen.Response.of(t("bron.r2"), pl -> choice(pl, 0)))
                .response(DialogueScreen.Response.of(t("bron.r3"), pl -> input(pl, false)))
                .response(DialogueScreen.Response.of(t("bron.r4"), pl -> picked(pl, "bron.r4")))
                .onClose(pl -> picked(pl, "closed"))
                .build().show();
    }

    private static void dialogueShort(Player p) {
        DialogueScreen.builder(p)
                .speaker(t("mira.name"))
                .role(t("mira.role"))
                .portrait("mira")
                .text(t("mira.text"))
                .response(DialogueScreen.Response.of(t("mira.r1"), pl -> picked(pl, "mira.r1")))
                .response(DialogueScreen.Response.of(t("mira.r2"), pl -> picked(pl, "mira.r2")))
                .response(DialogueScreen.Response.of(t("mira.r3"), pl -> picked(pl, "mira.r3")))
                .build().show();
    }

    private static void dialogueEnd(Player p) {
        DialogueScreen.builder(p)
                .speaker(t("hagel.name"))
                .text(t("hagel.text"))
                .onClose(pl -> picked(pl, "closed"))
                .build().show();
    }

    private static final String[] PLACES = {"port", "forest", "plain", "village", "camp", "oasis", "tundra"};
    private static final int[] FARES = {20, 55, 90, 125, 160, 240, 310};

    private static void choice(Player p, int page) {
        List<ChoiceScreen.Option> opts = new ArrayList<>();
        for (int i = 0; i < PLACES.length; i++) {
            Component name = t("place." + PLACES[i]);
            int fare = FARES[i];
            int pg = i / ChoiceScreen.PER_PAGE;
            opts.add(new ChoiceScreen.Option(null, name, Messages.get("ui.screen.preview.fare", Text.ph("gold", fare)),
                    List.of(Messages.get("ui.screen.preview.fare_tip", Text.ph("gold", fare))),
                    pl -> travel(pl, name, fare, pg)));
        }
        new ChoiceScreen(p, Screen.Frame.INVENTORY, t("choice.title"), t("choice.intro"), opts, null).page(page).show();
    }

    private static void travel(Player p, Component place, int fare, int page) {
        ConfirmScreen.builder(p)
                .frame(Screen.Frame.INVENTORY)
                .title(t("travel.title"))
                .heading(Messages.get("ui.screen.preview.travel.heading", Text.ph("place", place),
                        Text.ph("ro", gg.resona.ui.screen.text.Josa.direction(Text.plain(place)))))
                .body(Messages.get("ui.screen.preview.travel.body", Text.ph("gold", fare)))
                .confirm(t("travel.go"), Art.Style.PRIMARY, pl -> picked(pl, "travel.go"))
                .cancel(t("travel.back"), pl -> choice(pl, page))
                .build().show();
    }

    private static void confirm(Player p, boolean danger) {
        String k = danger ? "danger." : "confirm.";
        ConfirmScreen.builder(p)
                .frame(Screen.Frame.INVENTORY)
                .title(t(k + "title"))
                .heading(t(k + "heading"))
                .body(t(k + "body"))
                .note(t(k + "note"))
                .confirm(t(k + "ok"), danger ? Art.Style.DANGER : Art.Style.PRIMARY, pl -> picked(pl, k + "ok"))
                .cancel(t(k + "cancel"), pl -> picked(pl, k + "cancel"))
                .build().show();
    }

    private static void input(Player p, boolean full) {
        TextInputScreen.builder(p)
                .coverInventory(full)
                .title(t("input.title"))
                .label(t("input.label"))
                .prompt(t("input.prompt"))
                .validator(s -> {
                    if (s.isEmpty()) return t("input.empty");
                    int n = s.codePointCount(0, s.length());
                    if (n < 2 || n > 8) return t("input.length");
                    if (!s.codePoints().allMatch(c -> c >= 0xAC00 && c <= 0xD7A3)) return t("input.hangul");
                    return null;
                })
                .onSubmit((pl, s) -> Messages.send(pl, "ui.screen.preview.named", Text.ph("name", s)))
                .onCancel(pl -> picked(pl, "closed"))
                .build().show();
    }
}
