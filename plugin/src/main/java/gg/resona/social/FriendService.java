package gg.resona.social;

import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.hud.Toast;
import gg.resona.profile.DataKey;
import gg.resona.profile.PlayerSession;
import gg.resona.social.common.Buttons;
import gg.resona.social.common.FriendData;
import gg.resona.social.common.InviteBook;
import gg.resona.social.common.Names;
import gg.resona.social.common.SerialWriter;
import gg.resona.social.common.SocialContext;
import gg.resona.social.common.SocialPrefs;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

/**
 * Friends (mutual, by account) and blocks. Requests need both players online; removing an offline friend is queued in
 * {@code resona_social_friend_ops} and applied when they next log in. Blocked players cannot whisper, invite, request
 * trades or friendship, and their chat is hidden. Main thread, except {@link #blocks} and {@link #isFriend}, which read
 * concurrent indexes.
 */
public final class FriendService {

    public static final DataKey<FriendData> DATA = DataKey.account("social.friends", FriendData.class, FriendData::new);

    public record Friend(UUID uuid, String name, long since, Player online) {
    }

    private final SocialContext ctx;
    private final SerialWriter db;
    private final InviteBook<UUID, Boolean> requests = new InviteBook<>();
    private final Map<UUID, Set<UUID>> friendIndex = new ConcurrentHashMap<>();
    private final Map<UUID, Set<UUID>> blockIndex = new ConcurrentHashMap<>();
    private Social social;

    public FriendService(SocialContext ctx, SerialWriter db) {
        this.ctx = ctx;
        this.db = db;
    }

    void bind(Social social) {
        this.social = social;
    }

    // ------------------------------------------------------------------ queries

    public boolean isFriend(UUID a, UUID b) {
        Set<UUID> s = friendIndex.get(a);
        return s != null && s.contains(b);
    }

    /** Whether {@code viewer} blocked {@code other}. Thread-safe. */
    public boolean blocks(UUID viewer, UUID other) {
        Set<UUID> s = blockIndex.get(viewer);
        return s != null && s.contains(other);
    }

    public Set<UUID> blockedSnapshot(Player p) {
        Set<UUID> s = blockIndex.get(p.getUniqueId());
        return s == null ? Set.of() : Set.copyOf(s);
    }

    private FriendData data(Player p) {
        PlayerSession s = ctx.session(p);
        return s == null ? null : s.account().get(DATA);
    }

    /** Friends, online first, then by name. */
    public List<Friend> friends(Player p) {
        FriendData d = data(p);
        List<Friend> out = new ArrayList<>();
        if (d == null) return out;
        for (Map.Entry<String, FriendData.Entry> e : d.friends.entrySet()) {
            UUID u = uuid(e.getKey());
            if (u == null) continue;
            Player o = Bukkit.getPlayer(u);
            if (o != null && !p.canSee(o)) o = null;
            out.add(new Friend(u, o != null ? o.getName() : e.getValue().name, e.getValue().since, o));
        }
        out.sort((x, y) -> {
            if ((x.online() != null) != (y.online() != null)) return x.online() != null ? -1 : 1;
            return String.CASE_INSENSITIVE_ORDER.compare(x.name(), y.name());
        });
        return out;
    }

    public Map<UUID, String> blocked(Player p) {
        FriendData d = data(p);
        Map<UUID, String> out = new java.util.LinkedHashMap<>();
        if (d == null) return out;
        for (Map.Entry<String, String> e : d.blocked.entrySet()) {
            UUID u = uuid(e.getKey());
            if (u != null) out.put(u, e.getValue());
        }
        return out;
    }

    // ------------------------------------------------------------------ requests

    public void request(Player from, Player to) {
        if (to == null || !to.isOnline()) {
            fail(from, "social.friend.err.not_online");
            return;
        }
        if (to.equals(from)) {
            fail(from, "social.friend.err.self");
            return;
        }
        FriendData mine = data(from);
        FriendData theirs = data(to);
        if (mine == null || theirs == null) return;
        if (isFriend(from.getUniqueId(), to.getUniqueId())) {
            fail(from, "social.friend.err.already", Text.ph("player", to.getName()));
            return;
        }
        if (blocks(from.getUniqueId(), to.getUniqueId())) {
            fail(from, "social.common.err.you_blocked", Text.ph("player", to.getName()));
            return;
        }
        if (blocks(to.getUniqueId(), from.getUniqueId())) {
            fail(from, "social.friend.err.refused", Text.ph("player", to.getName()));
            return;
        }
        int max = ctx.config().friends().max();
        if (mine.friends.size() >= max) {
            fail(from, "social.friend.err.full", Text.ph("max", max));
            return;
        }
        long now = ctx.now();
        if (requests.peek(to.getUniqueId(), from.getUniqueId(), now) != null) {
            accept(from, to);
            return;
        }
        long ttl = ctx.config().friends().requestMs();
        if (!requests.put(from.getUniqueId(), to.getUniqueId(), Boolean.TRUE, now, ttl)) {
            fail(from, "social.friend.err.already_requested", Text.ph("player", to.getName()));
            return;
        }
        SocialContext.send(from, "social.friend.request_sent", Text.ph("player", to.getName()));
        to.sendMessage(Messages.get("social.friend.request_received", Text.ph("player", from.getName()),
                Text.ph("accept", Buttons.accept("/friend accept " + from.getName())),
                Text.ph("decline", Buttons.decline("/friend decline " + from.getName()))));
        SocialContext.ping(to);
        ctx.toast(to, Toast.Kind.INFO, "friend_request", "social.friend.toast.request", Text.ph("player", from.getName()));
    }

    public void accept(Player to, Player from) {
        long now = ctx.now();
        InviteBook.Invite<UUID, Boolean> req = pick(to, from, now);
        if (req == null) return;
        requests.take(req.from(), req.to(), now);
        Player requester = Bukkit.getPlayer(req.from());
        if (requester == null) {
            fail(to, "social.friend.err.not_online");
            return;
        }
        FriendData a = data(requester);
        FriendData b = data(to);
        if (a == null || b == null) return;
        int max = ctx.config().friends().max();
        if (a.friends.size() >= max || b.friends.size() >= max) {
            fail(to, "social.friend.err.full", Text.ph("max", max));
            return;
        }
        a.friends.put(to.getUniqueId().toString(), new FriendData.Entry(to.getName(), now));
        b.friends.put(requester.getUniqueId().toString(), new FriendData.Entry(requester.getName(), now));
        index(requester);
        index(to);
        SocialContext.send(to, "social.friend.added", Text.ph("player", requester.getName()));
        SocialContext.send(requester, "social.friend.added", Text.ph("player", to.getName()));
        SocialContext.success(to);
        SocialContext.success(requester);
    }

    public void decline(Player to, Player from) {
        long now = ctx.now();
        InviteBook.Invite<UUID, Boolean> req = pick(to, from, now);
        if (req == null) return;
        requests.take(req.from(), req.to(), now);
        SocialContext.send(to, "social.friend.declined_self");
        Player r = Bukkit.getPlayer(req.from());
        if (r != null) SocialContext.send(r, "social.friend.declined", Text.ph("player", to.getName()));
    }

    private InviteBook.Invite<UUID, Boolean> pick(Player to, Player from, long now) {
        InviteBook.Invite<UUID, Boolean> inv;
        if (from != null) {
            inv = requests.peek(from.getUniqueId(), to.getUniqueId(), now);
        } else {
            List<InviteBook.Invite<UUID, Boolean>> all = requests.to(to.getUniqueId(), now);
            if (all.size() > 1) {
                fail(to, "social.friend.err.which_request");
                return null;
            }
            inv = all.isEmpty() ? null : all.getFirst();
        }
        if (inv == null) fail(to, "social.friend.err.no_request");
        return inv;
    }

    // ------------------------------------------------------------------ removal, blocks

    public void remove(Player p, String name) {
        FriendData d = data(p);
        if (d == null) return;
        UUID target = null;
        String shown = name;
        for (Map.Entry<String, FriendData.Entry> e : d.friends.entrySet()) {
            if (e.getValue().name.equalsIgnoreCase(name)) {
                target = uuid(e.getKey());
                shown = e.getValue().name;
            }
        }
        Player online = Names.online(name, null);
        if (target == null && online != null && d.friends.containsKey(online.getUniqueId().toString())) target = online.getUniqueId();
        if (target == null) {
            fail(p, "social.friend.err.not_friend", Text.ph("player", name));
            return;
        }
        unfriend(p, target);
        SocialContext.send(p, "social.friend.removed", Text.ph("player", shown));
    }

    /** Removes the friendship on both sides (offline side queued). */
    private void unfriend(Player p, UUID target) {
        FriendData d = data(p);
        if (d != null) d.friends.remove(target.toString());
        index(p);
        Player o = Bukkit.getPlayer(target);
        FriendData od = o == null ? null : data(o);
        if (od != null) {
            od.friends.remove(p.getUniqueId().toString());
            index(o);
            return;
        }
        UUID source = p.getUniqueId();
        long now = ctx.now();
        db.transaction(c -> {
            try (PreparedStatement ps = c.prepareStatement("INSERT INTO resona_social_friend_ops (target, source, kind, at) VALUES (?, ?, 'remove', ?)")) {
                ps.setString(1, target.toString());
                ps.setString(2, source.toString());
                ps.setLong(3, now);
                ps.executeUpdate();
            }
            return null;
        }).whenComplete((x, err) -> {
            if (err != null) ctx.plugin().getLogger().log(Level.WARNING, "[social] queuing a friend removal failed", err);
        });
    }

    public void block(Player p, String name) {
        FriendData d = data(p);
        if (d == null) return;
        Player online = Names.online(name, null);
        UUID target;
        String shown;
        if (online != null) {
            target = online.getUniqueId();
            shown = online.getName();
        } else {
            OfflinePlayer op = Names.VALID.matcher(name).matches() ? Bukkit.getOfflinePlayerIfCached(name) : null;
            if (op == null) {
                fail(p, "social.friend.err.unknown", Text.ph("player", name));
                return;
            }
            target = op.getUniqueId();
            shown = op.getName() == null ? name : op.getName();
        }
        if (target.equals(p.getUniqueId())) {
            fail(p, "social.friend.err.self");
            return;
        }
        if (d.blocked.containsKey(target.toString())) {
            fail(p, "social.friend.err.already_blocked", Text.ph("player", shown));
            return;
        }
        if (d.blocked.size() >= 200) {
            fail(p, "social.friend.err.block_full", Text.ph("max", 200));
            return;
        }
        if (d.friends.containsKey(target.toString())) unfriend(p, target);
        d.blocked.put(target.toString(), shown);
        requests.forget(target);
        index(p);
        SocialContext.send(p, "social.friend.blocked", Text.ph("player", shown));
        social.chat().refresh(p);
    }

    public void unblock(Player p, String name) {
        FriendData d = data(p);
        if (d == null) return;
        String key = null;
        String shown = name;
        for (Map.Entry<String, String> e : d.blocked.entrySet()) {
            if (e.getValue().equalsIgnoreCase(name)) {
                key = e.getKey();
                shown = e.getValue();
            }
        }
        if (key == null) {
            fail(p, "social.friend.err.not_blocked", Text.ph("player", name));
            return;
        }
        d.blocked.remove(key);
        index(p);
        SocialContext.send(p, "social.friend.unblocked", Text.ph("player", shown));
        social.chat().refresh(p);
    }

    public void unblock(Player p, UUID target) {
        FriendData d = data(p);
        if (d == null) return;
        String shown = d.blocked.remove(target.toString());
        if (shown == null) return;
        index(p);
        SocialContext.send(p, "social.friend.unblocked", Text.ph("player", shown));
        social.chat().refresh(p);
    }

    // ------------------------------------------------------------------ lifecycle

    /** Account loaded: index, apply queued removals, announce to friends. */
    public void joined(Player p) {
        FriendData d = data(p);
        if (d == null) return;
        index(p);
        for (UUID u : friendIndex.getOrDefault(p.getUniqueId(), Set.of())) {
            Player o = Bukkit.getPlayer(u);
            FriendData od = o == null ? null : data(o);
            FriendData.Entry e = od == null ? null : od.friends.get(p.getUniqueId().toString());
            if (e != null) e.name = p.getName();
        }
        announce(p, true);
        UUID me = p.getUniqueId();
        db.transaction(c -> {
            List<String> sources = new ArrayList<>();
            try (PreparedStatement ps = c.prepareStatement("SELECT source FROM resona_social_friend_ops WHERE target = ? AND kind = 'remove'")) {
                ps.setString(1, me.toString());
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) sources.add(rs.getString(1));
                }
            }
            if (!sources.isEmpty()) {
                try (PreparedStatement del = c.prepareStatement("DELETE FROM resona_social_friend_ops WHERE target = ?")) {
                    del.setString(1, me.toString());
                    del.executeUpdate();
                }
            }
            return sources;
        }).whenComplete((sources, err) -> ctx.plugin().sync(() -> {
            if (err != null) {
                ctx.plugin().getLogger().log(Level.WARNING, "[social] loading queued friend removals failed", err);
                return;
            }
            if (sources.isEmpty() || !p.isOnline()) return;
            FriendData cur = data(p);
            if (cur == null) return;
            for (String s : sources) cur.friends.remove(s);
            index(p);
        }));
    }

    public void quit(Player p) {
        announce(p, false);
        requests.forget(p.getUniqueId());
        friendIndex.remove(p.getUniqueId());
        blockIndex.remove(p.getUniqueId());
    }

    private void announce(Player p, boolean online) {
        Set<UUID> mine = friendIndex.getOrDefault(p.getUniqueId(), Set.of());
        for (UUID u : mine) {
            Player o = Bukkit.getPlayer(u);
            if (o == null || !o.canSee(p) || !isFriend(u, p.getUniqueId())) continue;
            SocialPrefs prefs = ctx.prefs(o);
            if (prefs != null && !prefs.friendNotify) continue;
            SocialContext.send(o, online ? "social.friend.online" : "social.friend.offline", Text.ph("player", p.getName()));
        }
    }

    private void index(Player p) {
        FriendData d = data(p);
        if (d == null) return;
        Set<UUID> f = new HashSet<>();
        for (String k : d.friends.keySet()) {
            UUID u = uuid(k);
            if (u != null) f.add(u);
        }
        Set<UUID> b = new HashSet<>();
        for (String k : d.blocked.keySet()) {
            UUID u = uuid(k);
            if (u != null) b.add(u);
        }
        friendIndex.put(p.getUniqueId(), Set.copyOf(f));
        blockIndex.put(p.getUniqueId(), Set.copyOf(b));
        PlayerSession s = ctx.session(p);
        if (s != null) s.account().data().markDirty();
    }

    public void tick() {
        requests.purge(ctx.now());
    }

    private static UUID uuid(String s) {
        try {
            return UUID.fromString(s);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static void fail(Player p, String key, TagResolver... r) {
        SocialContext.send(p, key, r);
        SocialContext.deny(p);
    }
}
