package gg.resona.social;

import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.hud.Toast;
import gg.resona.profile.PlayerSession;
import gg.resona.social.common.Buttons;
import gg.resona.social.common.InviteBook;
import gg.resona.social.common.SocialContext;
import gg.resona.social.common.SocialPrefs;
import gg.resona.social.party.Party;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Parties of up to {@code party.max-size} players (runtime only). Invites and join requests expire; the leader may
 * kick, hand over leadership, list the party on the finder board and disband. A member who disconnects keeps the slot
 * for {@code party.offline-grace-seconds}; when the leader stays away that long the party disbands. Main thread.
 *
 * <p>Other modules read membership through {@link #party(UUID)}, {@link #sameParty(UUID, UUID)} and
 * {@link #onlineMembers(Player)}; the social module itself wires XP sharing, quest credit, loot release, friendly fire
 * and the party HUD.
 */
public final class PartyService {

    /** Membership change notifications (HUD, chat directory). */
    public interface Events {
        default void changed(Party party) {
        }

        default void removed(UUID player, Party party) {
        }

        default void disbanded(Party party, Collection<UUID> members) {
        }
    }

    private final SocialContext ctx;
    private final Map<Long, Party> parties = new HashMap<>();
    private final Map<UUID, Party> byMember = new HashMap<>();
    /** inviter → invitee; payload = party id (0 = the inviter has no party yet). */
    private final InviteBook<UUID, Long> invites = new InviteBook<>();
    /** requester → leader; payload = party id. */
    private final InviteBook<UUID, Long> requests = new InviteBook<>();
    private final List<Events> listeners = new CopyOnWriteArrayList<>();
    private long nextId = 1;

    public PartyService(SocialContext ctx) {
        this.ctx = ctx;
    }

    public void listen(Events e) {
        listeners.add(e);
    }

    // ------------------------------------------------------------------ queries

    public Optional<Party> party(UUID player) {
        return Optional.ofNullable(byMember.get(player));
    }

    public Optional<Party> party(Player p) {
        return party(p.getUniqueId());
    }

    public Optional<Party> byId(long id) {
        return Optional.ofNullable(parties.get(id));
    }

    public boolean sameParty(UUID a, UUID b) {
        if (a == null || b == null || a.equals(b)) return false;
        Party p = byMember.get(a);
        return p != null && p.contains(b);
    }

    /** Online party members of the player including the player; just the player when not in a party. */
    public List<Player> onlineMembers(Player player) {
        Party p = byMember.get(player.getUniqueId());
        if (p == null) return List.of(player);
        List<Player> out = new ArrayList<>(p.size());
        for (UUID u : p.onlineMembers()) {
            Player m = Bukkit.getPlayer(u);
            if (m != null && m.isOnline()) out.add(m);
        }
        return out;
    }

    public Collection<Party> all() {
        return List.copyOf(parties.values());
    }

    /** Listed parties with room, newest listing first. */
    public List<Party> board() {
        int max = ctx.config().party().maxSize();
        List<Party> out = new ArrayList<>();
        for (Party p : parties.values()) if (p.listed() && p.size() < max && p.online(p.leader())) out.add(p);
        out.sort(Comparator.comparingLong(Party::listedAt).reversed());
        return out;
    }

    public int maxSize() {
        return ctx.config().party().maxSize();
    }

    // ------------------------------------------------------------------ invites

    public void invite(Player from, Player to) {
        long now = ctx.now();
        if (!ready(from)) return;
        if (to == null || !to.isOnline()) {
            fail(from, "social.party.err.not_online");
            return;
        }
        if (to.equals(from)) {
            fail(from, "social.party.err.self");
            return;
        }
        if (ctx.active(to) == null) {
            fail(from, "social.party.err.target_no_character", Text.ph("player", to.getName()));
            return;
        }
        Party party = byMember.get(from.getUniqueId());
        if (party != null && !party.isLeader(from.getUniqueId())) {
            fail(from, "social.party.err.not_leader");
            return;
        }
        if (party != null && party.size() >= maxSize()) {
            fail(from, "social.party.err.full", Text.ph("max", maxSize()));
            return;
        }
        if (byMember.containsKey(to.getUniqueId()) && !solo(to.getUniqueId())) {
            fail(from, "social.party.err.target_in_party", Text.ph("player", to.getName()));
            return;
        }
        SocialPrefs tp = ctx.prefs(to);
        if (ctx.blocks(to.getUniqueId(), from.getUniqueId()) || (tp != null && !tp.partyInvites)) {
            fail(from, "social.party.err.invites_off", Text.ph("player", to.getName()));
            return;
        }
        if (ctx.blocks(from.getUniqueId(), to.getUniqueId())) {
            fail(from, "social.common.err.you_blocked", Text.ph("player", to.getName()));
            return;
        }
        boolean fresh = invites.put(from.getUniqueId(), to.getUniqueId(), party == null ? 0L : party.id(), now, ctx.config().party().inviteMs());
        if (!fresh) {
            fail(from, "social.party.err.already_invited", Text.ph("player", to.getName()));
            return;
        }
        SocialContext.send(from, "social.party.invite_sent", Text.ph("player", to.getName()),
                Text.ph("seconds", ctx.config().party().inviteMs() / 1000));
        to.sendMessage(Messages.get("social.party.invite_received", Text.ph("player", from.getName()),
                Text.ph("accept", Buttons.accept("/party accept " + from.getName())),
                Text.ph("decline", Buttons.decline("/party decline " + from.getName()))));
        SocialContext.ping(to);
        ctx.toast(to, Toast.Kind.INFO, "party_invite", "social.party.toast.invite", Text.ph("player", from.getName()));
    }

    /** Accepts the invite from {@code from}, or the only pending invite when {@code from} is null. */
    public void accept(Player to, Player from) {
        long now = ctx.now();
        if (!ready(to)) return;
        InviteBook.Invite<UUID, Long> inv = pick(invites, to, from, now);
        if (inv == null) return;
        invites.take(inv.from(), inv.to(), now);
        if (byMember.containsKey(to.getUniqueId()) && !solo(to.getUniqueId())) {
            fail(to, "social.party.err.already_in_party");
            return;
        }
        Player inviter = Bukkit.getPlayer(inv.from());
        Party party;
        if (inv.payload() == 0L) {
            if (inviter == null || !inviter.isOnline() || ctx.active(inviter) == null) {
                fail(to, "social.party.err.invite_gone");
                return;
            }
            if (byMember.containsKey(inviter.getUniqueId())) {
                party = byMember.get(inviter.getUniqueId());
                if (!party.isLeader(inviter.getUniqueId())) {
                    fail(to, "social.party.err.invite_gone");
                    return;
                }
            } else {
                party = create(inviter, now);
            }
        } else {
            party = parties.get(inv.payload());
            if (party == null || !party.contains(inv.from())) {
                fail(to, "social.party.err.invite_gone");
                return;
            }
        }
        if (party.size() >= maxSize()) {
            fail(to, "social.party.err.full", Text.ph("max", maxSize()));
            return;
        }
        if (party.contains(to.getUniqueId())) return;
        dissolveSolo(to.getUniqueId());
        join(party, to);
    }

    public void decline(Player to, Player from) {
        long now = ctx.now();
        InviteBook.Invite<UUID, Long> inv = pick(invites, to, from, now);
        if (inv == null) return;
        invites.take(inv.from(), inv.to(), now);
        SocialContext.send(to, "social.party.declined_self");
        Player inviter = Bukkit.getPlayer(inv.from());
        if (inviter != null) SocialContext.send(inviter, "social.party.declined", Text.ph("player", to.getName()));
    }

    private InviteBook.Invite<UUID, Long> pick(InviteBook<UUID, Long> book, Player to, Player from, long now) {
        InviteBook.Invite<UUID, Long> inv;
        if (from != null) {
            inv = book.peek(from.getUniqueId(), to.getUniqueId(), now);
        } else {
            List<InviteBook.Invite<UUID, Long>> all = book.to(to.getUniqueId(), now);
            if (all.size() > 1) {
                fail(to, "social.party.err.which_invite");
                return null;
            }
            inv = all.isEmpty() ? null : all.getFirst();
        }
        if (inv == null) fail(to, "social.party.err.no_invite");
        return inv;
    }

    // ------------------------------------------------------------------ finder

    /**
     * Lists the leader's party on the finder board ({@code goal} null = take the listing down). A player without a
     * party can list too: a party of one is created for the listing, and taking that listing down while still alone
     * dissolves it again.
     */
    public void listOnBoard(Player leader, String goal) {
        if (goal != null && !ctx.config().party().goals().contains(goal)) {
            fail(leader, "social.party.err.unknown_goal");
            return;
        }
        if (goal != null && !byMember.containsKey(leader.getUniqueId())) {
            if (!ready(leader)) return;
            create(leader, ctx.now());
        }
        Party p = leaderParty(leader);
        if (p == null) return;
        p.list(goal, ctx.now());
        if (goal == null) broadcast(p, "social.party.unlisted");
        else broadcast(p, "social.party.listed", Text.ph("goal", Messages.get("social.party.goal." + goal)));
        if (goal == null && p.size() <= 1) {
            disband(p, null);
            return;
        }
        fire(p);
    }

    /** A party of one (a solo finder listing) gives way when its member joins another party. */
    private boolean solo(UUID u) {
        Party p = byMember.get(u);
        return p != null && p.size() <= 1;
    }

    private void dissolveSolo(UUID u) {
        Party p = byMember.get(u);
        if (p != null && p.size() <= 1) disband(p, null);
    }

    public void requestJoin(Player requester, long partyId) {
        long now = ctx.now();
        if (!ready(requester)) return;
        if (byMember.containsKey(requester.getUniqueId()) && !solo(requester.getUniqueId())) {
            fail(requester, "social.party.err.already_in_party");
            return;
        }
        Party p = parties.get(partyId);
        if (p != null && p.contains(requester.getUniqueId())) return;
        if (p == null || !p.listed()) {
            fail(requester, "social.party.err.listing_gone");
            return;
        }
        if (p.size() >= maxSize()) {
            fail(requester, "social.party.err.full", Text.ph("max", maxSize()));
            return;
        }
        Player leader = Bukkit.getPlayer(p.leader());
        if (leader == null || !p.online(p.leader())) {
            fail(requester, "social.party.err.leader_offline");
            return;
        }
        if (ctx.blocks(leader.getUniqueId(), requester.getUniqueId())) {
            fail(requester, "social.party.err.request_refused");
            return;
        }
        if (!requests.put(requester.getUniqueId(), leader.getUniqueId(), p.id(), now, ctx.config().party().requestMs())) {
            fail(requester, "social.party.err.already_requested");
            return;
        }
        PlayerSession rs = ctx.active(requester);
        SocialContext.send(requester, "social.party.request_sent", Text.ph("player", leader.getName()));
        leader.sendMessage(Messages.get("social.party.request_received", Text.ph("player", requester.getName()),
                Text.ph("level", rs == null ? 1 : rs.level()), Text.ph("class", ctx.className(rs == null ? null : rs.classId())),
                Text.ph("accept", Buttons.accept("/party approve " + requester.getName())),
                Text.ph("decline", Buttons.decline("/party deny " + requester.getName()))));
        SocialContext.ping(leader);
    }

    public void approve(Player leader, Player requester) {
        long now = ctx.now();
        Party p = leaderParty(leader);
        if (p == null) return;
        if (requester == null) {
            fail(leader, "social.party.err.not_online");
            return;
        }
        InviteBook.Invite<UUID, Long> req = requests.take(requester.getUniqueId(), leader.getUniqueId(), now);
        if (req == null || req.payload() != p.id()) {
            fail(leader, "social.party.err.no_request");
            return;
        }
        if ((byMember.containsKey(requester.getUniqueId()) && !solo(requester.getUniqueId())) || ctx.active(requester) == null) {
            fail(leader, "social.party.err.request_gone");
            return;
        }
        if (p.size() >= maxSize()) {
            fail(leader, "social.party.err.full", Text.ph("max", maxSize()));
            return;
        }
        dissolveSolo(requester.getUniqueId());
        join(p, requester);
    }

    public void deny(Player leader, Player requester) {
        if (requester == null) {
            fail(leader, "social.party.err.not_online");
            return;
        }
        InviteBook.Invite<UUID, Long> req = requests.take(requester.getUniqueId(), leader.getUniqueId(), ctx.now());
        if (req == null) {
            fail(leader, "social.party.err.no_request");
            return;
        }
        SocialContext.send(leader, "social.party.request_denied_self", Text.ph("player", requester.getName()));
        SocialContext.send(requester, "social.party.request_denied");
    }

    // ------------------------------------------------------------------ membership

    public void leave(Player p) {
        Party party = byMember.get(p.getUniqueId());
        if (party == null) {
            fail(p, "social.party.err.no_party");
            return;
        }
        SocialContext.send(p, "social.party.left_self");
        removeMember(party, p.getUniqueId(), "social.party.left");
    }

    public void kick(Player leader, UUID target) {
        Party p = leaderParty(leader);
        if (p == null) return;
        if (target == null || !p.contains(target)) {
            fail(leader, "social.party.err.not_member");
            return;
        }
        if (target.equals(leader.getUniqueId())) {
            fail(leader, "social.party.err.self");
            return;
        }
        String name = p.name(target);
        Player t = Bukkit.getPlayer(target);
        if (t != null) SocialContext.send(t, "social.party.kicked_self");
        removeMember(p, target, "social.party.kicked");
        if (!parties.containsKey(p.id())) SocialContext.send(leader, "social.party.kicked", Text.ph("player", name));
    }

    public void promote(Player leader, UUID target) {
        Party p = leaderParty(leader);
        if (p == null) return;
        if (target == null || !p.contains(target) || target.equals(leader.getUniqueId())) {
            fail(leader, "social.party.err.not_member");
            return;
        }
        if (!p.online(target)) {
            fail(leader, "social.party.err.target_offline");
            return;
        }
        p.leader(target);
        broadcast(p, "social.party.new_leader", Text.ph("player", p.name(target)));
        fire(p);
    }

    public void disband(Player leader) {
        Party p = leaderParty(leader);
        if (p == null) return;
        disband(p, "social.party.disbanded");
    }

    public Optional<UUID> memberByName(Party p, String name) {
        for (UUID u : p.members()) if (p.name(u).equalsIgnoreCase(name)) return Optional.of(u);
        return Optional.empty();
    }

    // ------------------------------------------------------------------ lifecycle

    public void onQuit(Player p) {
        UUID u = p.getUniqueId();
        invites.forget(u);
        requests.forget(u);
        Party party = byMember.get(u);
        if (party == null) return;
        long grace = ctx.config().party().offlineGraceMs();
        if (grace <= 0) {
            removeMember(party, u, "social.party.left");
            return;
        }
        party.offline(u, ctx.now());
        if (party.onlineMembers().isEmpty()) {
            fire(party);
            return;
        }
        String key = party.isLeader(u) ? "social.party.leader_offline" : "social.party.member_offline";
        broadcast(party, key, Text.ph("player", p.getName()), Text.ph("minutes", Math.max(1, grace / 60_000)));
        fire(party);
    }

    public void onJoin(Player p) {
        Party party = byMember.get(p.getUniqueId());
        if (party == null) return;
        party.online(p.getUniqueId(), p.getName());
        broadcast(party, "social.party.member_back", Text.ph("player", p.getName()));
        fire(party);
    }

    /** Once a second: expire invites, end grace periods. */
    public void tick() {
        long now = ctx.now();
        invites.purge(now);
        requests.purge(now);
        long grace = ctx.config().party().offlineGraceMs();
        for (Party p : List.copyOf(parties.values())) {
            for (UUID u : p.expired(now, grace)) {
                if (!parties.containsKey(p.id())) break;
                if (p.isLeader(u)) disband(p, "social.party.disbanded_leader_gone");
                else removeMember(p, u, "social.party.removed_offline");
            }
        }
    }

    /** Re-announces a party to listeners (HUD frames after a preference change). */
    public void refresh(Party p) {
        if (parties.containsKey(p.id())) fire(p);
    }

    public void shutdown() {
        for (Party p : List.copyOf(parties.values())) disband(p, null);
    }

    // ------------------------------------------------------------------ internals

    private Party create(Player leader, long now) {
        Party p = new Party(nextId++, leader.getUniqueId(), leader.getName(), now);
        parties.put(p.id(), p);
        byMember.put(leader.getUniqueId(), p);
        SocialContext.send(leader, "social.party.created");
        return p;
    }

    private void join(Party p, Player who) {
        invites.forget(who.getUniqueId());
        requests.forget(who.getUniqueId());
        p.add(who.getUniqueId(), who.getName());
        byMember.put(who.getUniqueId(), p);
        broadcast(p, "social.party.joined", Text.ph("player", who.getName()), Text.ph("count", p.size()), Text.ph("max", maxSize()));
        SocialContext.success(who);
        if (p.size() >= maxSize() && p.listed()) p.list(null, ctx.now());
        fire(p);
    }

    private void removeMember(Party p, UUID u, String broadcastKey) {
        String name = p.name(u);
        boolean wasLeader = p.isLeader(u);
        p.remove(u);
        byMember.remove(u);
        for (Events e : listeners) e.removed(u, p);
        if (p.size() <= 1) {
            disband(p, "social.party.disbanded_empty");
            return;
        }
        if (broadcastKey != null) broadcast(p, broadcastKey, Text.ph("player", name));
        if (wasLeader) {
            UUID next = p.firstOnlineExcept(u);
            if (next == null) next = p.members().getFirst();
            p.leader(next);
            broadcast(p, "social.party.new_leader", Text.ph("player", p.name(next)));
        }
        fire(p);
    }

    private void disband(Party p, String key) {
        if (parties.remove(p.id()) == null) return;
        List<UUID> members = p.members();
        if (key != null) broadcast(p, key);
        for (UUID u : members) byMember.remove(u, p);
        invites.forgetPayload(p.id());
        requests.forgetPayload(p.id());
        for (Events e : listeners) e.disbanded(p, members);
    }

    private void fire(Party p) {
        for (Events e : listeners) e.changed(p);
    }

    private Party leaderParty(Player leader) {
        Party p = byMember.get(leader.getUniqueId());
        if (p == null) {
            fail(leader, "social.party.err.no_party");
            return null;
        }
        if (!p.isLeader(leader.getUniqueId())) {
            fail(leader, "social.party.err.not_leader");
            return null;
        }
        return p;
    }

    private boolean ready(Player p) {
        if (ctx.active(p) == null) {
            fail(p, "social.common.err.no_character");
            return false;
        }
        return true;
    }

    public void broadcast(Party p, String key, TagResolver... r) {
        Component c = Messages.get(key, r);
        for (UUID u : p.onlineMembers()) {
            Player m = Bukkit.getPlayer(u);
            if (m != null) m.sendMessage(c);
        }
    }

    private static void fail(Player p, String key, TagResolver... r) {
        SocialContext.send(p, key, r);
        SocialContext.deny(p);
    }
}
