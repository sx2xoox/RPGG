package gg.resona.social.party;

import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.profile.PlayerSession;
import gg.resona.social.Social;
import gg.resona.social.chat.ChatChannel;
import gg.resona.social.common.Icons;
import gg.resona.social.common.Lore;
import gg.resona.social.common.Names;
import gg.resona.social.common.SocialContext;
import gg.resona.social.common.SocialPrefs;
import gg.resona.ui.menu.Button;
import gg.resona.ui.menu.IconState;
import gg.resona.ui.menu.ClickContext;
import gg.resona.ui.menu.Menu;
import gg.resona.ui.screen.Art;
import gg.resona.ui.screen.ChoiceScreen;
import gg.resona.ui.screen.ConfirmScreen;
import gg.resona.ui.screen.Screen;
import gg.resona.ui.screen.TextInputScreen;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Party window ({@code menu.bg.party}): members 9, 11, 13, 15, 17 (9 = leader) with their class below (18…26),
 * actions 29 invite · 31 finder listing · 33 finder board · 38 party chat · 40 frames toggle · 42 leave / disband,
 * 45 back, 53 help.
 */
public final class PartyMenu extends Menu {

    private static final int[] MEMBER = {9, 11, 13, 15, 17};
    private static final int[] CLASS = {18, 20, 22, 24, 26};

    private final Social social;
    private final Runnable back;

    public PartyMenu(Player viewer, Social social, Runnable back) {
        super(viewer, 6);
        this.social = social;
        this.back = back;
    }

    @Override
    protected Component title() {
        return Menu.title(Icons.background("menu.bg.party", "menu.bg.generic_6"), Messages.get("social.party.menu.title"));
    }

    @Override
    protected void render() {
        SocialContext ctx = social.ctx();
        Party party = social.parties().party(viewer).orElse(null);
        boolean leader = party == null || party.isLeader(viewer.getUniqueId());
        List<UUID> order = new ArrayList<>();
        if (party == null) {
            order.add(viewer.getUniqueId());
        } else {
            order.add(party.leader());
            for (UUID u : party.members()) if (!u.equals(party.leader())) order.add(u);
        }
        int max = social.parties().maxSize();
        for (int i = 0; i < MEMBER.length; i++) {
            if (i >= max) break;
            if (i < order.size()) memberSlot(i, order.get(i), party, leader);
            else set(MEMBER[i], Button.display(Icons.icon("gui/slot_member", Material.GRAY_STAINED_GLASS_PANE,
                    Messages.item("social.party.menu.empty_slot"), List.of(Messages.item("social.party.menu.empty_slot_hint")))));
        }

        // 29 invite
        boolean canInvite = leader && (party == null || party.size() < max);
        set(29, Button.of(Icons.icon("gui/feature/party", Material.WRITABLE_BOOK, Messages.item("social.party.menu.invite"),
                List.of(Messages.item(canInvite ? "social.party.menu.invite_lore" : "social.party.menu.invite_locked"))), c -> {
            if (canInvite) inviteInput();
        }));
        // 31 listing
        if (leader) {
            // without a party, listing creates a party of one (PartyService.listOnBoard)
            boolean listed = party != null && party.listed();
            Component state = listed ? Messages.item("social.party.menu.listing_on", Text.ph("goal", goalName(party.goal())))
                    : Messages.item(party == null ? "social.party.menu.listing_solo" : "social.party.menu.listing_off");
            set(31, Button.of(Icons.icon("gui/market/my_listings", Material.OAK_SIGN, Messages.item("social.party.menu.listing"),
                    List.of(state, Messages.item("social.party.menu.listing_lore")), listed), c -> listingChoice(party)));
        } else {
            set(31, Button.display(Icons.icon("gui/market/my_listings", Material.OAK_SIGN, Messages.item("social.party.menu.listing"),
                    List.of(Messages.item("social.party.menu.listing_leader_only")))));
        }
        // 33 board
        set(33, Button.of(Icons.icon("gui/feature/journal", Material.MAP, Messages.item("social.party.menu.board"),
                List.of(Messages.item("social.party.menu.board_lore", Text.ph("count", social.parties().board().size())))),
                c -> new PartyFinderMenu(viewer, social, () -> new PartyMenu(viewer, social, back).open()).open()));
        // 38 party chat
        ChatChannel cur = social.chat().channel(viewer);
        boolean inParty = party != null;
        set(38, Button.of(Icons.icon("gui/achievement/talk", Material.PAPER, Messages.item("social.party.menu.chat"),
                List.of(Messages.item(cur == ChatChannel.PARTY ? "social.party.menu.chat_on" : "social.party.menu.chat_off"),
                        Messages.item("social.party.menu.chat_lore")), cur == ChatChannel.PARTY), c -> {
            if (!inParty) {
                SocialContext.deny(viewer);
                return;
            }
            social.chat().setChannel(viewer, cur == ChatChannel.PARTY ? null : ChatChannel.PARTY);
            refresh();
        }));
        // 40 frames toggle
        SocialPrefs prefs = ctx.prefs(viewer);
        boolean frames = prefs == null || prefs.partyFrames;
        set(40, Button.of(Icons.icon(frames ? "gui/toggle_on" : "gui/toggle_off", frames ? Material.LIME_DYE : Material.GRAY_DYE,
                Messages.item("social.party.menu.frames"), List.of(Messages.item(frames ? "social.common.on" : "social.common.off"),
                        Messages.item("social.party.menu.frames_lore"))), c -> {
            if (prefs != null) {
                prefs.partyFrames = !prefs.partyFrames;
                PlayerSession acc = ctx.session(viewer);
                if (acc != null) acc.account().data().markDirty();
                social.parties().party(viewer).ifPresent(p -> social.parties().refresh(p));
            }
            refresh();
        }));
        // 42 leave / disband
        if (party != null) {
            boolean lead = party.isLeader(viewer.getUniqueId());
            set(42, Button.of(Icons.icon("gui/cancel", Material.BARRIER,
                    Messages.item(lead ? "social.party.menu.disband" : "social.party.menu.leave"),
                    List.of(Messages.item(lead ? "social.party.menu.disband_lore" : "social.party.menu.leave_lore"))), c -> leaveConfirm(lead)));
        } else {
            // the seat stays explained: grey "leave" with the reason (ART §17.1, §17.3)
            set(42, Button.display(IconState.dim(Icons.icon("gui/cancel", Material.BARRIER, Messages.item("social.party.menu.leave_none"),
                    List.of(Messages.item("social.party.menu.leave_none_lore"))))));
        }
        set(45, Button.of(Icons.icon(back == null ? "gui/close" : "gui/back", Material.ARROW,
                Messages.item(back == null ? "social.common.close" : "social.common.back"), List.of()), c -> {
            if (back != null) back.run();
            else viewer.closeInventory();
        }));
        set(53, Button.display(Icons.icon("gui/info", Material.BOOK, Messages.item("social.party.menu.help"),
                Lore.lines("social.party.menu.help_lore", Text.ph("max", max),
                        Text.ph("radius", (int) ctx.config().party().xpRadius()),
                        Text.ph("bonus", Math.round(ctx.config().party().bonusPerMember() * 100)),
                        Text.ph("minutes", Math.max(1, ctx.config().party().offlineGraceMs() / 60_000))))));
    }

    private void memberSlot(int i, UUID member, Party party, boolean viewerLeads) {
        Player p = Bukkit.getPlayer(member);
        PlayerSession s = p == null ? null : social.ctx().active(p);
        String name = party == null ? viewer.getName() : party.name(member);
        boolean online = party == null || party.online(member);
        List<Component> lore = new ArrayList<>();
        if (party != null && party.isLeader(member)) lore.add(Messages.item("social.party.menu.leader"));
        if (s != null && online) {
            lore.add(Messages.item("social.party.menu.member_level", Text.ph("level", s.level()), Text.ph("class", social.ctx().className(s.classId()))));
            lore.add(Messages.item("social.party.menu.member_hp", Text.ph("hp", (int) Math.round(100 * Math.clamp(s.health() / s.maxHealth(), 0, 1)))));
            var zones = social.ctx().plugin().services().find(gg.resona.zone.ZoneService.class).orElse(null);
            var zone = zones == null ? null : zones.currentZone(p);
            if (zone != null) lore.add(Messages.item("social.party.menu.member_zone", Text.ph("zone", zones.displayName(zone))));
        } else {
            lore.add(Messages.item("social.party.menu.member_offline"));
        }
        boolean self = member.equals(viewer.getUniqueId());
        if (party != null && !self) {
            lore.add(Component.empty());
            lore.add(Messages.item(viewerLeads ? "social.party.menu.member_actions_leader" : "social.party.menu.member_actions"));
        }
        Component title = Messages.item(online ? "social.party.menu.member_name" : "social.party.menu.member_name_offline", Text.ph("player", name));
        set(MEMBER[i], Button.of(Icons.head(online ? p : null, title, lore), c -> {
            if (party != null && !self) memberActions(party, member, name, viewerLeads);
        }));
        String cls = s == null ? null : s.classId();
        set(CLASS[i], Button.display(Icons.icon(cls == null ? "" : "gui/class/" + cls, Material.LIGHT_GRAY_STAINED_GLASS_PANE,
                social.ctx().className(cls), s == null ? List.of() : List.of(Messages.item("social.party.menu.member_level_short",
                        Text.ph("level", s.level()))))));
    }

    private void memberActions(Party party, UUID member, String name, boolean leads) {
        List<ChoiceScreen.Option> opts = new ArrayList<>();
        Player target = Bukkit.getPlayer(member);
        if (leads) {
            opts.add(new ChoiceScreen.Option(Art.icon("gui/feature/party", Messages.item("social.party.action.promote"), List.of()),
                    Messages.get("social.party.action.promote"), Component.empty(), List.of(Messages.item("social.party.action.promote_lore")),
                    p -> {
                        social.parties().promote(p, member);
                        new PartyMenu(p, social, back).open();
                    }));
            opts.add(new ChoiceScreen.Option(Art.icon("gui/cancel", Messages.item("social.party.action.kick"), List.of()),
                    Messages.get("social.party.action.kick"), Component.empty(), List.of(Messages.item("social.party.action.kick_lore")),
                    p -> ConfirmScreen.builder(p).frame(Screen.Frame.INVENTORY).title(Messages.get("social.party.action.kick"))
                            .heading(Messages.get("social.party.confirm.kick_heading", Text.ph("player", name)))
                            .body(Messages.get("social.party.confirm.kick_body"))
                            .confirm(Messages.get("social.party.action.kick"), Art.Style.DANGER, q -> {
                                social.parties().kick(q, member);
                                new PartyMenu(q, social, back).open();
                            })
                            .cancel(Messages.get("social.common.cancel"), q -> new PartyMenu(q, social, back).open())
                            .build().show()));
        }
        if (target != null && party.online(member)) {
            opts.add(new ChoiceScreen.Option(Art.icon("gui/feature/market", Messages.item("social.party.action.trade"), List.of()),
                    Messages.get("social.party.action.trade"), Component.empty(), List.of(Messages.item("social.party.action.trade_lore")),
                    p -> {
                        p.closeInventory();
                        social.trades().request(p, target);
                    }));
            opts.add(new ChoiceScreen.Option(Art.icon("gui/feature/mail", Messages.item("social.party.action.whisper"), List.of()),
                    Messages.get("social.party.action.whisper"), Component.empty(), List.of(Messages.item("social.party.action.whisper_lore")),
                    p -> {
                        p.closeInventory();
                        social.chat().whisperPrompt(p, name);
                    }));
        }
        if (!social.friends().isFriend(viewer.getUniqueId(), member)) {
            opts.add(new ChoiceScreen.Option(Art.icon("gui/feature/character", Messages.item("social.party.action.friend"), List.of()),
                    Messages.get("social.party.action.friend"), Component.empty(), List.of(Messages.item("social.party.action.friend_lore")),
                    p -> {
                        p.closeInventory();
                        if (target != null) social.friends().request(p, target);
                        else SocialContext.send(p, "social.party.err.target_offline");
                    }));
        }
        if (opts.isEmpty()) return;
        new ChoiceScreen(viewer, Screen.Frame.INVENTORY, Messages.get("social.party.action.title", Text.ph("player", name)),
                Messages.get("social.party.action.intro"), opts, p -> new PartyMenu(p, social, back).open()).page(0).show();
    }

    private void inviteInput() {
        TextInputScreen.builder(viewer)
                .title(Messages.get("social.party.invite_input.title"))
                .label(Messages.get("social.party.invite_input.label"))
                .prompt(Messages.get("social.party.invite_input.prompt"))
                .validator(s -> {
                    if (s.isBlank()) return Messages.get("social.common.input.empty");
                    if (!Names.VALID.matcher(s.trim()).matches()) return Messages.get("social.common.input.bad_name");
                    return Names.online(s.trim(), viewer) == null ? Messages.get("social.common.input.not_online") : null;
                })
                .confirmLabel(Messages.get("social.party.invite_input.confirm"))
                .cancelLabel(Messages.get("social.common.cancel"))
                .onSubmit((p, text) -> {
                    social.parties().invite(p, Names.online(text.trim(), p));
                    new PartyMenu(p, social, back).open();
                })
                .onCancel(p -> new PartyMenu(p, social, back).open())
                .build().show();
    }

    private void listingChoice(Party party) {
        List<ChoiceScreen.Option> opts = new ArrayList<>();
        for (String g : social.ctx().config().party().goals()) {
            boolean cur = party != null && g.equals(party.goal());
            opts.add(new ChoiceScreen.Option(null, Messages.get("social.party.goal." + g),
                    cur ? Messages.get("social.party.menu.listing_current") : Component.empty(),
                    List.of(Messages.item("social.party.goal_desc." + g)), p -> {
                social.parties().listOnBoard(p, g);
                new PartyMenu(p, social, back).open();
            }));
        }
        if (party != null && party.listed()) {
            opts.add(new ChoiceScreen.Option(Art.icon("gui/cancel", Messages.item("social.party.menu.unlist"), List.of()),
                    Messages.get("social.party.menu.unlist"), Component.empty(), List.of(), p -> {
                social.parties().listOnBoard(p, null);
                new PartyMenu(p, social, back).open();
            }));
        }
        new ChoiceScreen(viewer, Screen.Frame.INVENTORY, Messages.get("social.party.menu.listing"),
                Messages.get("social.party.menu.listing_intro"), opts, p -> new PartyMenu(p, social, back).open()).page(0).show();
    }

    private void leaveConfirm(boolean disband) {
        ConfirmScreen.builder(viewer).frame(Screen.Frame.INVENTORY)
                .title(Messages.get(disband ? "social.party.menu.disband" : "social.party.menu.leave"))
                .heading(Messages.get(disband ? "social.party.confirm.disband_heading" : "social.party.confirm.leave_heading"))
                .body(Messages.get(disband ? "social.party.confirm.disband_body" : "social.party.confirm.leave_body"))
                .confirm(Messages.get(disband ? "social.party.menu.disband" : "social.party.menu.leave"), Art.Style.DANGER, p -> {
                    if (disband) social.parties().disband(p);
                    else social.parties().leave(p);
                    new PartyMenu(p, social, back).open();
                })
                .cancel(Messages.get("social.common.cancel"), p -> new PartyMenu(p, social, back).open())
                .build().show();
    }

    private static Component goalName(String goal) {
        return goal == null ? Component.empty() : Messages.get("social.party.goal." + goal);
    }


}
