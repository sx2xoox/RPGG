package gg.resona.social.guild.menu;

import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.core.util.Formats;
import gg.resona.social.GuildService;
import gg.resona.social.Social;
import gg.resona.social.common.Icons;
import gg.resona.social.common.Lore;
import gg.resona.social.common.Names;
import gg.resona.social.guild.Guild;
import gg.resona.ui.menu.Button;
import gg.resona.ui.screen.ConfirmScreen;
import gg.resona.ui.screen.Screen;
import gg.resona.ui.screen.TextInputScreen;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.time.Instant;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.function.Consumer;

/** Shared pieces of the guild windows: navigation buttons, inputs, the founding flow, time formatting. */
public final class GuildUi {

    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("MM-dd HH:mm");

    private GuildUi() {
    }

    static Button back(Runnable back, Player viewer) {
        return Button.of(Icons.icon(back == null ? "gui/close" : "gui/back", Material.ARROW,
                Messages.item(back == null ? "social.common.close" : "social.common.back"), List.of()), c -> {
            if (back != null) back.run();
            else viewer.closeInventory();
        });
    }

    public static String stamp(Social social, long at) {
        return STAMP.format(ZonedDateTime.ofInstant(Instant.ofEpochMilli(at), social.ctx().config().clock().zone()));
    }

    /** "3시간 전" style age, or "접속 중". */
    static Component seen(Social social, long charId, long lastSeen) {
        if (social.guilds().isOnline(charId)) return Messages.item("social.guild.menu.online");
        long s = Math.max(60, (social.ctx().now() - lastSeen) / 1000);
        return Messages.item("social.guild.menu.last_seen", Text.ph("ago", Formats.duration(s)));
    }

    /** Opens the guild window, or the founding intro when the player has no guild. */
    public static void open(Player p, Social social, Runnable back) {
        if (social.guilds().guild(p).isPresent()) new GuildMenu(p, social, back).open();
        else foundIntro(p, social, back);
    }

    /** Founding: requirements → name → tag → confirmation. */
    public static void foundIntro(Player p, Social social, Runnable back) {
        GuildService gs = social.guilds();
        String why = gs.createRefusal(p);
        ConfirmScreen.Builder b = ConfirmScreen.builder(p).frame(Screen.Frame.INVENTORY)
                .title(Messages.get("social.guild.found.title"))
                .icon(Icons.icon("gui/feature/guild", Material.WHITE_BANNER, Messages.item("social.guild.found.title"), List.of()))
                .heading(Messages.get("social.guild.found.heading"))
                .body(Messages.get("social.guild.found.body", gs.refusalArgs()))
                .note(why == null ? Messages.get("social.guild.found.ready") : Lore.bare(why, gs.refusalArgs()))
                .cancel(Messages.get(back == null ? "social.common.close" : "social.common.back"), q -> {
                    if (back != null) back.run();
                    else q.closeInventory();
                });
        if (why == null) {
            b.confirm(Messages.get("social.guild.found.start"), gg.resona.ui.screen.Art.Style.PRIMARY, q -> nameInput(q, social, back, ""));
        } else {
            b.confirm(Messages.get("social.guild.found.start"), gg.resona.ui.screen.Art.Style.DISABLED, gg.resona.social.common.SocialContext::deny)
                    .confirmTooltip(List.of(Lore.bareItem(why, gs.refusalArgs())));
        }
        b.build().show();
    }

    private static void nameInput(Player p, Social social, Runnable back, String initial) {
        GuildService gs = social.guilds();
        TextInputScreen.builder(p)
                .title(Messages.get("social.guild.found.name_title"))
                .label(Messages.get("social.guild.found.name_label", gs.refusalArgs()))
                .prompt(Messages.get("social.guild.found.name_prompt", gs.refusalArgs()))
                .initial(initial)
                .validator(s -> {
                    String why = gs.nameProblem(s.strip().replaceAll("\\s+", " "));
                    return why == null ? null : Lore.bare(why, gs.refusalArgs());
                })
                .confirmLabel(Messages.get("social.common.next"))
                .cancelLabel(Messages.get("social.common.back"))
                .onSubmit((q, name) -> tagInput(q, social, back, name.strip().replaceAll("\\s+", " "), ""))
                .onCancel(q -> foundIntro(q, social, back))
                .build().show();
    }

    private static void tagInput(Player p, Social social, Runnable back, String name, String initial) {
        GuildService gs = social.guilds();
        TextInputScreen.builder(p)
                .title(Messages.get("social.guild.found.tag_title"))
                .label(Messages.get("social.guild.found.tag_label", gs.refusalArgs()))
                .prompt(Messages.get("social.guild.found.tag_prompt", gs.refusalArgs()))
                .initial(initial)
                .validator(s -> {
                    String why = gs.tagProblem(s.strip());
                    return why == null ? null : Lore.bare(why, gs.refusalArgs());
                })
                .confirmLabel(Messages.get("social.common.next"))
                .cancelLabel(Messages.get("social.common.back"))
                .onSubmit((q, tag) -> confirmFound(q, social, back, name, tag.strip()))
                .onCancel(q -> nameInput(q, social, back, name))
                .build().show();
    }

    private static void confirmFound(Player p, Social social, Runnable back, String name, String tag) {
        GuildService gs = social.guilds();
        ConfirmScreen.builder(p).frame(Screen.Frame.INVENTORY)
                .title(Messages.get("social.guild.found.title"))
                .heading(Messages.get("social.guild.found.confirm_heading", Text.ph("guild", name), Text.ph("tag", tag)))
                .body(Messages.get("social.guild.found.confirm_body", gs.refusalArgs()))
                .confirm(Messages.get("social.guild.found.confirm"), gg.resona.ui.screen.Art.Style.PRIMARY, q -> {
                    q.closeInventory();
                    gs.create(q, name, tag, g -> new GuildMenu(q, social, back).open());
                })
                .cancel(Messages.get("social.common.back"), q -> tagInput(q, social, back, name, tag))
                .build().show();
    }

    /** Name input for an online player (invite). */
    static void playerInput(Player p, Component title, Component prompt, Consumer<Player> picked, Consumer<Player> cancel) {
        TextInputScreen.builder(p)
                .title(title)
                .label(prompt)
                .prompt(Messages.get("social.common.input.player_prompt"))
                .validator(s -> {
                    if (s.isBlank()) return Messages.get("social.common.input.empty");
                    if (!Names.VALID.matcher(s.strip()).matches()) return Messages.get("social.common.input.bad_name");
                    return Names.online(s.strip(), p) == null ? Messages.get("social.common.input.not_online") : null;
                })
                .confirmLabel(Messages.get("social.common.confirm"))
                .cancelLabel(Messages.get("social.common.back"))
                .onSubmit((q, s) -> {
                    Player t = Names.online(s.strip(), q);
                    if (t != null) picked.accept(t);
                    else cancel.accept(q);
                })
                .onCancel(cancel)
                .build().show();
    }

    /** Gold amount input. */
    static void amountInput(Player p, Component title, Component label, long min, long max, Consumer<Long> picked, Consumer<Player> cancel) {
        TextInputScreen.builder(p)
                .title(title)
                .label(label)
                .prompt(Messages.get("social.common.input.amount_prompt", Text.ph("max", Formats.integer(max))))
                .validator(s -> {
                    long v = parse(s);
                    if (v < min) return Messages.get("social.common.input.amount_invalid");
                    if (v > max) return Messages.get("social.common.input.amount_max", Text.ph("max", Formats.integer(max)));
                    return null;
                })
                .confirmLabel(Messages.get("social.common.confirm"))
                .cancelLabel(Messages.get("social.common.back"))
                .onSubmit((q, s) -> picked.accept(parse(s)))
                .onCancel(cancel)
                .build().show();
    }

    static long parse(String raw) {
        String s = raw == null ? "" : raw.strip().replace(",", "").replace("_", "");
        if (!s.matches("\\d{1,13}")) return -1;
        return Long.parseLong(s);
    }

    static Component guildLine(Guild g) {
        return Messages.item("social.guild.menu.crest_name", Text.ph("guild", g.name()), Text.ph("tag", g.tag()));
    }
}
