package gg.resona.social.friend;

import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.profile.PlayerSession;
import gg.resona.social.FriendService;
import gg.resona.social.Social;
import gg.resona.social.common.Icons;
import gg.resona.social.common.Lore;
import gg.resona.social.common.Names;
import gg.resona.ui.menu.Button;
import gg.resona.ui.menu.Menu;
import gg.resona.ui.menu.Paginator;
import gg.resona.ui.screen.Art;
import gg.resona.ui.screen.ChoiceScreen;
import gg.resona.ui.screen.ConfirmScreen;
import gg.resona.ui.screen.Screen;
import gg.resona.ui.screen.TextInputScreen;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Friends ({@code menu.bg.friends}, ART §14.2; falls back to {@code menu.bg.generic_6}): friends in the 7×4 well (10–16, 19–25,
 * 28–34, 37–43), online first; 45 back, 46 add, 47 blocked list, 48 / 50 page, 49 page, 51 social settings, 53 help.
 */
public final class FriendsMenu extends Menu {

    private static final int[] WELL = {10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25, 28, 29, 30, 31, 32, 33, 34,
            37, 38, 39, 40, 41, 42, 43};

    private final Social social;
    private final Runnable back;
    private final boolean blockedView;
    private int page;

    public FriendsMenu(Player viewer, Social social, Runnable back) {
        this(viewer, social, back, false);
    }

    private FriendsMenu(Player viewer, Social social, Runnable back, boolean blockedView) {
        super(viewer, 6);
        this.social = social;
        this.back = back;
        this.blockedView = blockedView;
    }

    private Runnable self() {
        return () -> {
            FriendsMenu m = new FriendsMenu(viewer, social, back, blockedView);
            m.page = page;
            m.open();
        };
    }

    @Override
    protected Component title() {
        return Menu.title(Icons.background("menu.bg.friends", "menu.bg.generic_6"),
                Messages.get(blockedView ? "social.friend.menu.title_blocked" : "social.friend.menu.title"));
    }

    @Override
    protected void render() {
        FriendService fs = social.friends();
        if (blockedView) renderBlocked(fs);
        else renderFriends(fs);
        set(45, Button.of(Icons.icon(back == null && !blockedView ? "gui/close" : "gui/back", Material.ARROW,
                Messages.item(back == null && !blockedView ? "social.common.close" : "social.common.back"), List.of()), c -> {
            if (blockedView) new FriendsMenu(viewer, social, back).open();
            else if (back != null) back.run();
            else viewer.closeInventory();
        }));
        if (!blockedView) {
            set(46, Button.of(Icons.icon("gui/feature/character", Material.WRITABLE_BOOK, Messages.item("social.friend.menu.add"),
                    List.of(Messages.item("social.friend.menu.add_lore"))), c -> addInput()));
            set(47, Button.of(Icons.icon("gui/slot_locked", Material.BARRIER, Messages.item("social.friend.menu.blocked"),
                    List.of(Messages.item("social.friend.menu.blocked_lore", Text.ph("count", fs.blocked(viewer).size())))),
                    c -> new FriendsMenu(viewer, social, back, true).open()));
            set(51, Button.of(Icons.icon("gui/feature/settings", Material.COMPARATOR, Messages.item("social.settings.title"),
                    List.of(Messages.item("social.friend.menu.settings_lore"))), c -> new SettingsMenu(viewer, social, self()).open()));
        }
        set(53, Button.display(Icons.icon("gui/info", Material.BOOK, Messages.item("social.friend.menu.help"), Lore.lines("social.friend.menu.help_lore"))));
    }

    private void nav(int pages) {
        if (page > 0) set(48, Button.of(Icons.icon("gui/arrow_prev", Material.ARROW, Messages.item("social.common.prev"), List.of()), c -> {
            page--;
            refresh();
        }));
        set(49, Button.display(Icons.icon("gui/page", Material.PAPER, Messages.item("social.common.page", Text.ph("page", page + 1),
                Text.ph("pages", Math.max(1, pages))), List.of())));
        if (page < pages - 1) set(50, Button.of(Icons.icon("gui/arrow_next", Material.ARROW, Messages.item("social.common.next"), List.of()), c -> {
            page++;
            refresh();
        }));
    }

    private void renderFriends(FriendService fs) {
        List<FriendService.Friend> all = fs.friends(viewer);
        Paginator<FriendService.Friend> p = new Paginator<>(all, WELL.length);
        p.setPage(page);
        page = p.page();
        List<FriendService.Friend> list = p.current();
        for (int i = 0; i < list.size(); i++) set(WELL[i], friend(list.get(i)));
        if (all.isEmpty()) set(22, Button.display(Icons.icon("gui/slot_member", Material.PAPER, Messages.item("social.friend.menu.empty"),
                List.of(Messages.item("social.friend.menu.empty_hint")))));
        long online = all.stream().filter(f -> f.online() != null).count();
        set(4, Button.display(Icons.icon("gui/achievement/friends", Material.PLAYER_HEAD, Messages.item("social.friend.menu.summary",
                Text.ph("online", online), Text.ph("count", all.size()), Text.ph("max", social.ctx().config().friends().max())), List.of())));
        nav(p.pages());
    }

    private Button friend(FriendService.Friend f) {
        List<Component> lore = new ArrayList<>();
        Player o = f.online();
        PlayerSession s = o == null ? null : social.ctx().active(o);
        if (o != null) {
            lore.add(Messages.item("social.friend.menu.online"));
            if (s != null) {
                lore.add(Messages.item("social.friend.menu.level", Text.ph("level", s.level()), Text.ph("class", social.ctx().className(s.classId()))));
                var zones = social.ctx().plugin().services().find(gg.resona.zone.ZoneService.class).orElse(null);
                var zone = zones == null ? null : zones.currentZone(o);
                if (zone != null) lore.add(Messages.item("social.friend.menu.zone", Text.ph("zone", zones.displayName(zone))));
            } else {
                lore.add(Messages.item("social.friend.menu.selecting"));
            }
            social.guilds().guild(o).ifPresent(g -> lore.add(Messages.item("social.friend.menu.guild", Text.ph("guild", g.name()))));
        } else {
            lore.add(Messages.item("social.friend.menu.offline"));
        }
        lore.add(Messages.item("social.friend.menu.since", Text.ph("date", gg.resona.social.guild.menu.GuildUi.stamp(social, f.since()))));
        lore.add(Component.empty());
        lore.add(Messages.item("social.friend.menu.click"));
        Component name = Messages.item(o != null ? "social.friend.menu.name_online" : "social.friend.menu.name_offline", Text.ph("player", f.name()));
        return Button.of(Icons.head(o, name, lore), c -> actions(f));
    }

    private void actions(FriendService.Friend f) {
        List<ChoiceScreen.Option> opts = new ArrayList<>();
        Player o = f.online();
        if (o != null) {
            opts.add(option("gui/feature/mail", "social.friend.action.whisper", q -> {
                q.closeInventory();
                social.chat().whisperPrompt(q, f.name());
            }));
            opts.add(option("gui/feature/party", "social.friend.action.party", q -> {
                q.closeInventory();
                social.parties().invite(q, o);
            }));
            opts.add(option("gui/feature/market", "social.friend.action.trade", q -> {
                q.closeInventory();
                social.trades().request(q, o);
            }));
            if (social.guilds().guild(viewer).isPresent()) {
                opts.add(option("gui/feature/guild", "social.friend.action.guild", q -> {
                    q.closeInventory();
                    social.guilds().invite(q, o);
                }));
            }
        }
        opts.add(option("gui/cancel", "social.friend.action.remove", q -> ConfirmScreen.builder(q).frame(Screen.Frame.INVENTORY)
                .title(Messages.get("social.friend.action.remove"))
                .heading(Messages.get("social.friend.confirm.remove_heading", Text.ph("player", f.name())))
                .body(Messages.get("social.friend.confirm.remove_body"))
                .confirm(Messages.get("social.friend.action.remove"), Art.Style.DANGER, r -> {
                    social.friends().remove(r, f.name());
                    self().run();
                })
                .cancel(Messages.get("social.common.cancel"), r -> self().run()).build().show()));
        opts.add(option("gui/slot_locked", "social.friend.action.block", q -> {
            social.friends().block(q, f.name());
            self().run();
        }));
        new ChoiceScreen(viewer, Screen.Frame.INVENTORY, Messages.get("social.friend.action.title", Text.ph("player", f.name())),
                Messages.get(o != null ? "social.friend.action.intro_online" : "social.friend.action.intro_offline"), opts, q -> self().run()).page(0).show();
    }

    private void renderBlocked(FriendService fs) {
        List<Map.Entry<UUID, String>> all = new ArrayList<>(fs.blocked(viewer).entrySet());
        Paginator<Map.Entry<UUID, String>> p = new Paginator<>(all, WELL.length);
        p.setPage(page);
        page = p.page();
        List<Map.Entry<UUID, String>> list = p.current();
        for (int i = 0; i < list.size(); i++) {
            Map.Entry<UUID, String> e = list.get(i);
            set(WELL[i], Button.of(Icons.icon("gui/slot_locked", Material.SKELETON_SKULL, Messages.item("social.friend.menu.blocked_name",
                    Text.ph("player", e.getValue())), List.of(Messages.item("social.friend.menu.unblock_click"))), c -> {
                social.friends().unblock(viewer, e.getKey());
                refresh();
            }));
        }
        if (all.isEmpty()) set(22, Button.display(Icons.icon("gui/slot_empty", Material.PAPER, Messages.item("social.friend.menu.blocked_empty"), List.of())));
        set(46, Button.of(Icons.icon("gui/cancel", Material.BARRIER, Messages.item("social.friend.menu.block_add"),
                List.of(Messages.item("social.friend.menu.block_add_lore"))), c -> nameInput(Messages.get("social.friend.menu.block_add"), name -> {
            social.friends().block(viewer, name);
            self().run();
        })));
        nav(p.pages());
    }

    private void addInput() {
        nameInput(Messages.get("social.friend.menu.add"), name -> {
            Player t = Names.online(name, viewer);
            if (t == null) gg.resona.social.common.SocialContext.send(viewer, "social.friend.err.not_online");
            else social.friends().request(viewer, t);
            self().run();
        });
    }

    private void nameInput(Component title, Consumer<String> picked) {
        TextInputScreen.builder(viewer)
                .title(title)
                .label(Messages.get("social.friend.menu.name_label"))
                .prompt(Messages.get("social.common.input.player_prompt"))
                .validator(s -> s.isBlank() ? Messages.get("social.common.input.empty")
                        : Names.VALID.matcher(s.strip()).matches() ? null : Messages.get("social.common.input.bad_name"))
                .confirmLabel(Messages.get("social.common.confirm"))
                .cancelLabel(Messages.get("social.common.back"))
                .onSubmit((q, s) -> picked.accept(s.strip()))
                .onCancel(q -> self().run())
                .build().show();
    }

    private static ChoiceScreen.Option option(String model, String key, Consumer<Player> pick) {
        return new ChoiceScreen.Option(Art.icon(model, Messages.item(key), List.of()), Messages.get(key), Component.empty(),
                List.of(Messages.item(key + "_lore")), pick);
    }
}
