package gg.resona.social.guild.menu;

import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.core.util.Formats;
import gg.resona.social.GuildService;
import gg.resona.social.Social;
import gg.resona.social.common.Icons;
import gg.resona.social.common.Lore;
import gg.resona.social.common.SocialContext;
import gg.resona.social.guild.Guild;
import gg.resona.social.guild.GuildMember;
import gg.resona.social.guild.GuildPermission;
import gg.resona.social.guild.GuildRank;
import gg.resona.ui.menu.Button;
import gg.resona.ui.menu.Menu;
import gg.resona.ui.menu.Paginator;
import gg.resona.ui.screen.Art;
import gg.resona.ui.screen.ChoiceScreen;
import gg.resona.ui.screen.ConfirmScreen;
import gg.resona.ui.screen.Screen;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

/**
 * Guild window ({@code menu.bg.guild}): 4 crest (name, level, members, treasury, notice), members 10–16 · 19–25 ·
 * 28–34 by rank, function seats 37 bank · 38 goals and perks · 39 treasury · 41 ranks · 42 log · 43 management;
 * NAV6.
 */
public final class GuildMenu extends Menu {

    private static final int[] WELL = {10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25, 28, 29, 30, 31, 32, 33, 34};

    private final Social social;
    private final Runnable back;
    private Paginator<GuildMember> pages;

    public GuildMenu(Player viewer, Social social, Runnable back) {
        super(viewer, 6);
        this.social = social;
        this.back = back;
    }

    private Runnable self() {
        return () -> new GuildMenu(viewer, social, back).open();
    }

    @Override
    protected Component title() {
        Guild g = social.guilds().guild(viewer).orElse(null);
        return Menu.title(Icons.background("menu.bg.guild", "menu.bg.generic_6"),
                g == null ? Messages.get("social.guild.menu.title_none") : Messages.get("social.guild.menu.title", Text.ph("guild", g.name())));
    }

    @Override
    protected void render() {
        GuildService gs = social.guilds();
        Guild g = gs.guild(viewer).orElse(null);
        GuildMember me = gs.member(viewer).orElse(null);
        if (g == null || me == null) {
            set(22, Button.of(Icons.icon("gui/feature/guild", Material.WHITE_BANNER, Messages.item("social.guild.menu.gone"), List.of()),
                    c -> GuildUi.open(viewer, social, back)));
            set(45, GuildUi.back(back, viewer));
            return;
        }
        crest(g);
        int page = pages == null ? 0 : pages.page();
        pages = new Paginator<>(g.roster(), WELL.length);
        pages.setPage(page);
        List<GuildMember> list = pages.current();
        for (int i = 0; i < list.size(); i++) set(WELL[i], member(g, me, list.get(i)));

        boolean bank = g.has(me, GuildPermission.BANK_VIEW);
        set(37, Button.of(Icons.icon("gui/feature/bank", Material.CHEST, Messages.item("social.guild.menu.bank"),
                List.of(Messages.item(bank ? "social.guild.menu.bank_lore" : "social.guild.menu.no_perm"),
                        Messages.item("social.guild.menu.bank_tabs", Text.ph("tabs", gs.bankTabs(g))))), c -> {
            if (bank) gs.withBank(viewer, b -> new GuildBankMenu(viewer, social, 0, self()).open());
            else SocialContext.deny(viewer);
        }));
        set(38, Button.of(Icons.icon("gui/feature/achievements", Material.TARGET, Messages.item("social.guild.menu.progress"),
                List.of(Messages.item("social.guild.menu.progress_lore", Text.ph("done", g.goals().stream().filter(Guild.Goal::completed).count()),
                        Text.ph("total", g.goals().size())))), c -> new GuildProgressMenu(viewer, social, self()).open()));
        set(39, Button.of(Icons.icon("gui/feature/market", Material.GOLD_BLOCK, Messages.item("social.guild.menu.treasury"),
                List.of(Messages.item("social.guild.menu.treasury_balance", Text.ph("amount", Formats.integer(g.treasury()))),
                        Messages.item("social.guild.menu.treasury_lore"))), c -> treasury(g, me)));
        set(41, Button.of(Icons.icon("gui/feature/settings", Material.COMPARATOR, Messages.item("social.guild.menu.ranks"),
                List.of(Messages.item(me.rank() == GuildRank.MASTER ? "social.guild.menu.ranks_edit" : "social.guild.menu.ranks_view"))),
                c -> new GuildRanksMenu(viewer, social, self()).open()));
        boolean logs = g.has(me, GuildPermission.VIEW_LOGS);
        set(42, Button.of(Icons.icon("gui/feature/journal", Material.WRITABLE_BOOK, Messages.item("social.guild.menu.logs"),
                List.of(Messages.item(logs ? "social.guild.menu.logs_lore" : "social.guild.menu.no_perm"))), c -> {
            if (logs) gs.logs(viewer, rows -> new GuildLogMenu(viewer, social, rows, self()).open());
            else SocialContext.deny(viewer);
        }));
        set(43, Button.of(Icons.icon("gui/feature/guild", Material.WHITE_BANNER, Messages.item("social.guild.menu.manage"),
                List.of(Messages.item("social.guild.menu.manage_lore"))), c -> manage(g, me)));

        set(45, GuildUi.back(back, viewer));
        if (pages.hasPrev()) set(48, Button.of(Icons.icon("gui/arrow_prev", Material.ARROW, Messages.item("social.common.prev"), List.of()), c -> {
            pages.prev();
            refresh();
        }));
        set(49, Button.display(Icons.icon("gui/sort", Material.PAPER, Messages.item("social.common.page", Text.ph("page", pages.page() + 1),
                Text.ph("pages", Math.max(1, pages.pages()))), List.of(Messages.item("social.guild.menu.online_count",
                Text.ph("online", gs.onlineCount(g)), Text.ph("count", g.size()), Text.ph("max", gs.memberSlots(g)))))));
        if (pages.hasNext()) set(50, Button.of(Icons.icon("gui/arrow_next", Material.ARROW, Messages.item("social.common.next"), List.of()), c -> {
            pages.next();
            refresh();
        }));
        set(53, Button.display(Icons.icon("gui/info", Material.BOOK, Messages.item("social.guild.menu.help"), Lore.lines("social.guild.menu.help_lore"))));
    }

    private void crest(Guild g) {
        GuildService gs = social.guilds();
        List<Component> lore = new ArrayList<>();
        int max = gs.levels().maxLevel();
        if (g.level() >= max) {
            lore.add(Messages.item("social.guild.menu.level_max", Text.ph("level", g.level())));
        } else {
            lore.add(Messages.item("social.guild.menu.level", Text.ph("level", g.level()), Text.ph("xp", Formats.integer(g.xp())),
                    Text.ph("next", Formats.integer(gs.levels().toNext(g.level()))),
                    Text.ph("percent", Formats.percent(gs.levels().fraction(g.level(), g.xp())))));
        }
        lore.add(Messages.item("social.guild.menu.members", Text.ph("count", g.size()), Text.ph("max", gs.memberSlots(g))));
        lore.add(Messages.item("social.guild.menu.treasury_balance", Text.ph("amount", Formats.integer(g.treasury()))));
        GuildMember master = g.master();
        if (master != null) lore.add(Messages.item("social.guild.menu.master", Text.ph("player", master.name())));
        lore.add(Messages.item("social.guild.menu.founded", Text.ph("date", GuildUi.stamp(social, g.createdAt()))));
        if (!g.motd().isEmpty()) {
            lore.add(Component.empty());
            lore.add(Messages.item("social.guild.menu.motd", Text.ph("motd", Text.escape(g.motd()))));
        }
        set(4, Button.display(Icons.icon("gui/feature/guild", Material.WHITE_BANNER, GuildUi.guildLine(g), lore, true)));
    }

    private Button member(Guild g, GuildMember me, GuildMember m) {
        GuildService gs = social.guilds();
        int week = gs.week();
        List<Component> lore = new ArrayList<>();
        lore.add(Messages.item("social.guild.menu.member_rank", Text.ph("rank", GuildService.rankName(m.rank()))));
        lore.add(Messages.item("social.guild.menu.member_level", Text.ph("level", m.level()), Text.ph("class", social.ctx().className(m.classId()))));
        lore.add(Messages.item("social.guild.menu.member_contribution", Text.ph("total", Formats.integer(m.contribution())),
                Text.ph("week", Formats.integer(m.weekContribution(week)))));
        lore.add(GuildUi.seen(social, m.charId(), m.lastSeen()));
        lore.add(Messages.item("social.guild.menu.member_joined", Text.ph("date", GuildUi.stamp(social, m.joinedAt()))));
        boolean self = m == me;
        if (!self && !actions(g, me, m).isEmpty()) {
            lore.add(Component.empty());
            lore.add(Messages.item("social.guild.menu.member_click"));
        }
        Player online = gs.onlinePlayer(m.charId());
        Component name = Messages.item(online != null ? "social.guild.menu.member_name" : "social.guild.menu.member_name_offline",
                Text.ph("player", m.name()), Text.ph("rank", GuildService.rankName(m.rank())));
        return Button.of(Icons.head(online, name, lore), c -> {
            if (self) return;
            List<ChoiceScreen.Option> opts = actions(g, me, m);
            if (opts.isEmpty()) return;
            new ChoiceScreen(viewer, Screen.Frame.INVENTORY, Messages.get("social.guild.action.title", Text.ph("player", m.name())),
                    Messages.get("social.guild.action.intro", Text.ph("rank", GuildService.rankName(m.rank()))), opts, q -> self().run()).page(0).show();
        });
    }

    private List<ChoiceScreen.Option> actions(Guild g, GuildMember me, GuildMember m) {
        GuildService gs = social.guilds();
        List<ChoiceScreen.Option> out = new ArrayList<>();
        if (m == me) return out;
        var ranks = g.ranks();
        if (g.has(me, GuildPermission.PROMOTE) && ranks.canPromote(me.rank(), m.rank())) {
            out.add(option("gui/arrow_up", "social.guild.action.promote", Text.ph("rank", GuildService.rankName(m.rank().up())), q -> {
                gs.promote(q, m.charId());
                self().run();
            }));
        }
        if (g.has(me, GuildPermission.DEMOTE) && ranks.canDemote(me.rank(), m.rank())) {
            out.add(option("gui/arrow_down", "social.guild.action.demote", Text.ph("rank", GuildService.rankName(m.rank().down())), q -> {
                gs.demote(q, m.charId());
                self().run();
            }));
        }
        if (ranks.canTransfer(me.rank())) {
            out.add(option("gui/feature/guild", "social.guild.action.transfer", Text.ph("player", m.name()), q ->
                    ConfirmScreen.builder(q).frame(Screen.Frame.INVENTORY).title(Messages.get("social.guild.action.transfer"))
                            .heading(Messages.get("social.guild.confirm.transfer_heading", Text.ph("player", m.name())))
                            .body(Messages.get("social.guild.confirm.transfer_body"))
                            .confirm(Messages.get("social.guild.confirm.transfer"), Art.Style.DANGER, r -> {
                                gs.transfer(r, m.charId());
                                self().run();
                            })
                            .cancel(Messages.get("social.common.cancel"), r -> self().run()).build().show()));
        }
        if (g.has(me, GuildPermission.KICK) && ranks.canKick(me.rank(), m.rank())) {
            out.add(option("gui/cancel", "social.guild.action.kick", Text.ph("player", m.name()), q ->
                    ConfirmScreen.builder(q).frame(Screen.Frame.INVENTORY).title(Messages.get("social.guild.action.kick"))
                            .heading(Messages.get("social.guild.confirm.kick_heading", Text.ph("player", m.name())))
                            .body(Messages.get("social.guild.confirm.kick_body"))
                            .confirm(Messages.get("social.guild.action.kick"), Art.Style.DANGER, r -> {
                                gs.kick(r, m.charId());
                                self().run();
                            })
                            .cancel(Messages.get("social.common.cancel"), r -> self().run()).build().show()));
        }
        Player online = gs.onlinePlayer(m.charId());
        if (online != null) {
            out.add(option("gui/feature/mail", "social.guild.action.whisper", Text.ph("player", m.name()), q -> {
                q.closeInventory();
                social.chat().whisperPrompt(q, m.name());
            }));
            out.add(option("gui/feature/party", "social.guild.action.party", Text.ph("player", m.name()), q -> {
                q.closeInventory();
                social.parties().invite(q, online);
            }));
        }
        return out;
    }

    private static ChoiceScreen.Option option(String model, String key, net.kyori.adventure.text.minimessage.tag.resolver.TagResolver r,
                                              java.util.function.Consumer<Player> pick) {
        return new ChoiceScreen.Option(Art.icon(model, Messages.item(key), List.of()), Messages.get(key), Component.empty(),
                List.of(Messages.item(key + "_lore", r)), pick);
    }

    private void treasury(Guild g, GuildMember me) {
        GuildService gs = social.guilds();
        List<ChoiceScreen.Option> opts = new ArrayList<>();
        if (g.has(me, GuildPermission.TREASURY_DEPOSIT)) {
            opts.add(option("gui/arrow_down", "social.guild.treasury.deposit", Text.ph("amount", Formats.integer(g.treasury())), q -> {
                var s = social.ctx().active(q);
                long bal = s == null ? 0 : gg.resona.social.common.Funds.balance(s);
                long room = Math.max(0, social.ctx().config().guild().treasuryMax() - g.treasury());
                GuildUi.amountInput(q, Messages.get("social.guild.treasury.deposit"), Messages.get("social.guild.treasury.deposit_label",
                        Text.ph("balance", Formats.integer(bal))), 1, Math.min(bal, room), v -> gs.treasuryDeposit(q, v, self()), r -> self().run());
            }));
        }
        if (g.has(me, GuildPermission.TREASURY_WITHDRAW)) {
            long left = gs.treasuryLeft(g, me);
            Component leftText = left == Long.MAX_VALUE ? Messages.get("social.guild.treasury.unlimited") : Text.mm(Formats.integer(left));
            opts.add(option("gui/arrow_up", "social.guild.treasury.withdraw", Text.ph("left", leftText), q -> {
                long max = Math.min(g.treasury(), left);
                GuildUi.amountInput(q, Messages.get("social.guild.treasury.withdraw"), Messages.get("social.guild.treasury.withdraw_label",
                        Text.ph("left", leftText)), 1, max, v -> gs.treasuryWithdraw(q, v, self()), r -> self().run());
            }));
        }
        if (opts.isEmpty()) {
            SocialContext.send(viewer, "social.guild.err.no_perm", Text.ph("perm", Messages.get("social.guild.perm.treasury_deposit")));
            SocialContext.deny(viewer);
            return;
        }
        new ChoiceScreen(viewer, Screen.Frame.INVENTORY, Messages.get("social.guild.menu.treasury"),
                Messages.get("social.guild.treasury.intro", Text.ph("amount", Formats.integer(g.treasury()))), opts, q -> self().run()).page(0).show();
    }

    private void manage(Guild g, GuildMember me) {
        GuildService gs = social.guilds();
        List<ChoiceScreen.Option> opts = new ArrayList<>();
        if (g.has(me, GuildPermission.INVITE)) {
            opts.add(option("gui/feature/party", "social.guild.manage.invite", Text.ph("count", g.size()), q ->
                    GuildUi.playerInput(q, Messages.get("social.guild.manage.invite"), Messages.get("social.guild.manage.invite_label"), t -> {
                        gs.invite(q, t);
                        self().run();
                    }, r -> self().run())));
        }
        if (g.has(me, GuildPermission.EDIT_MOTD)) {
            opts.add(option("gui/feature/journal", "social.guild.manage.motd", Text.ph("max", social.ctx().config().guild().motdMax()), q ->
                    gg.resona.ui.screen.TextInputScreen.builder(q)
                            .title(Messages.get("social.guild.manage.motd"))
                            .label(Messages.get("social.guild.manage.motd_label"))
                            .prompt(Messages.get("social.guild.manage.motd_prompt"))
                            .initial(g.motd())
                            .confirmLabel(Messages.get("social.common.confirm"))
                            .cancelLabel(Messages.get("social.common.back"))
                            .onSubmit((r, text) -> {
                                gs.setMotd(r, text);
                                self().run();
                            })
                            .onCancel(r -> self().run())
                            .build().show()));
        }
        if (me.rank() != GuildRank.MASTER) {
            opts.add(option("gui/cancel", "social.guild.manage.leave", Text.ph("guild", g.name()), q ->
                    ConfirmScreen.builder(q).frame(Screen.Frame.INVENTORY).title(Messages.get("social.guild.manage.leave"))
                            .heading(Messages.get("social.guild.confirm.leave_heading", Text.ph("guild", g.name())))
                            .body(Messages.get("social.guild.confirm.leave_body"))
                            .confirm(Messages.get("social.guild.manage.leave"), Art.Style.DANGER, r -> {
                                gs.leave(r);
                                r.closeInventory();
                            })
                            .cancel(Messages.get("social.common.cancel"), r -> self().run()).build().show()));
        } else {
            opts.add(option("gui/cancel", "social.guild.manage.disband", Text.ph("guild", g.name()), q ->
                    ConfirmScreen.builder(q).frame(Screen.Frame.INVENTORY).title(Messages.get("social.guild.manage.disband"))
                            .heading(Messages.get("social.guild.confirm.disband_heading", Text.ph("guild", g.name())))
                            .body(Messages.get("social.guild.confirm.disband_body", Text.ph("amount", Formats.integer(g.treasury()))))
                            .confirm(Messages.get("social.guild.manage.disband"), Art.Style.DANGER, r -> {
                                r.closeInventory();
                                gs.disband(r, null);
                            })
                            .cancel(Messages.get("social.common.cancel"), r -> self().run()).build().show()));
        }
        new ChoiceScreen(viewer, Screen.Frame.INVENTORY, Messages.get("social.guild.menu.manage"),
                Messages.get("social.guild.manage.intro"), opts, q -> self().run()).page(0).show();
    }
}
