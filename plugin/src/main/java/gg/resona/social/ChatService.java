package gg.resona.social;

import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.core.util.Formats;
import gg.resona.profile.PlayerSession;
import gg.resona.social.chat.ChatChannel;
import gg.resona.social.chat.ChatGuard;
import gg.resona.social.chat.ChatProfile;
import gg.resona.social.common.SerialWriter;
import gg.resona.social.common.SocialContext;
import gg.resona.social.common.SocialPrefs;
import gg.resona.social.guild.Guild;
import gg.resona.social.guild.GuildMember;
import gg.resona.social.guild.GuildPermission;
import gg.resona.social.party.Party;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.logging.Level;

/**
 * Chat channels (global, local, party, guild, trade), whispers, mutes and spam protection.
 *
 * <p>Thread model: chat arrives on async threads. Everything the chat path needs about a player lives in a
 * {@link ChatProfile} snapshot (concurrent map) rebuilt on the main thread; mutes and spam guards are concurrent. The
 * chat path never touches sessions, parties or guilds directly.
 */
public final class ChatService {

    /** A line ready to send: the component and who sees it. */
    public record Delivery(Component line, List<Player> viewers) {
    }

    public record Mute(long until, String reason, String by) {
    }

    private final SocialContext ctx;
    private final SerialWriter db;
    private final Map<UUID, ChatProfile> profiles = new ConcurrentHashMap<>();
    private final Map<UUID, ChatGuard> guards = new ConcurrentHashMap<>();
    /** account → mute. */
    private final Map<UUID, Mute> mutes = new ConcurrentHashMap<>();
    /** whisper reply target. */
    private final Map<UUID, UUID> lastWhisper = new ConcurrentHashMap<>();
    private volatile Function<Player, Component> titles = p -> Component.empty();
    private Social social;

    public ChatService(SocialContext ctx, SerialWriter db) {
        this.ctx = ctx;
        this.db = db;
    }

    void bind(Social social) {
        this.social = social;
    }

    /** Title shown before the name (progression module); evaluated on the main thread when snapshots refresh. */
    public void setTitleSource(Function<Player, Component> source) {
        this.titles = source == null ? p -> Component.empty() : source;
        refreshAll();
    }

    // ------------------------------------------------------------------ snapshots (main thread)

    public void refreshAll() {
        Set<UUID> seen = new HashSet<>();
        for (Player p : Bukkit.getOnlinePlayers()) {
            refresh(p);
            seen.add(p.getUniqueId());
        }
        profiles.keySet().retainAll(seen);
    }

    public void refresh(Player p) {
        if (!p.isOnline()) {
            profiles.remove(p.getUniqueId());
            return;
        }
        PlayerSession s = ctx.session(p);
        PlayerSession active = ctx.active(p);
        SocialPrefs prefs = ctx.prefs(p);
        Guild g = social.guilds().guild(p).orElse(null);
        GuildMember gm = g == null ? null : social.guilds().member(p).orElse(null);
        Party party = social.parties().party(p).orElse(null);
        ChatChannel ch = prefs == null ? null : ChatChannel.parse(prefs.channel);
        if (ch == null) ch = ctx.config().chat().defaultChannel();
        if (ch == ChatChannel.PARTY && party == null) ch = ctx.config().chat().defaultChannel();
        if (ch == ChatChannel.GUILD && gm == null) ch = ctx.config().chat().defaultChannel();
        Set<ChatChannel> hidden = EnumSet.noneOf(ChatChannel.class);
        if (prefs != null) for (String h : prefs.hidden) {
            ChatChannel c = ChatChannel.parse(h);
            if (c != null && c.hideable()) hidden.add(c);
        }
        Set<UUID> blocked = social.friends().blockedSnapshot(p);
        Location l = p.getLocation();
        Component title;
        try {
            title = active == null ? Component.empty() : titles.apply(p);
        } catch (RuntimeException e) {
            title = Component.empty();
        }
        String classId = active == null ? null : active.classId();
        profiles.put(p.getUniqueId(), new ChatProfile(p.getUniqueId(), s == null ? p.getUniqueId() : s.account().uuid(), p.getName(), active != null,
                active == null ? 0 : active.level(), classId, ctx.className(classId), SocialContext.emblem(classId),
                title == null ? Component.empty() : title,
                g == null ? 0 : g.id(), g == null ? "" : g.name(), g == null ? "" : g.tag(),
                gm == null ? Component.empty() : GuildService.rankName(gm.rank()),
                g != null && gm != null && g.has(gm, GuildPermission.GUILD_CHAT),
                party == null ? 0 : party.id(), party != null && party.isLeader(p.getUniqueId()),
                l.getWorld().getUID(), l.getX(), l.getZ(), ch, Set.copyOf(hidden), Set.copyOf(blocked)));
    }

    public void forget(Player p) {
        profiles.remove(p.getUniqueId());
        guards.remove(p.getUniqueId());
        lastWhisper.remove(p.getUniqueId());
    }

    public ChatProfile profile(UUID u) {
        return profiles.get(u);
    }

    // ------------------------------------------------------------------ channel selection (main thread)

    public ChatChannel channel(Player p) {
        ChatProfile pr = profiles.get(p.getUniqueId());
        return pr == null ? ctx.config().chat().defaultChannel() : pr.channel();
    }

    /** Sets the default channel ({@code null} = the configured default). */
    public void setChannel(Player p, ChatChannel ch) {
        SocialPrefs prefs = ctx.prefs(p);
        if (prefs == null) {
            fail(p, "social.common.err.no_character");
            return;
        }
        if (ch != null && !canUse(p, ch, true)) return;
        prefs.channel = ch == null ? "" : ch.id();
        markAccountDirty(p);
        refresh(p);
        SocialContext.send(p, "social.chat.channel_set", Text.ph("channel", channelName(ch == null ? ctx.config().chat().defaultChannel() : ch)));
    }

    public void toggleChannel(Player p, ChatChannel ch) {
        setChannel(p, channel(p) == ch ? null : ch);
    }

    public void setHidden(Player p, ChatChannel ch, boolean hidden) {
        SocialPrefs prefs = ctx.prefs(p);
        if (prefs == null || !ch.hideable()) return;
        if (hidden) prefs.hidden.add(ch.id());
        else prefs.hidden.remove(ch.id());
        markAccountDirty(p);
        refresh(p);
    }

    private boolean canUse(Player p, ChatChannel ch, boolean tell) {
        ChatProfile pr = profiles.get(p.getUniqueId());
        if (ch == ChatChannel.PARTY && (pr == null || pr.partyId() == 0)) {
            if (tell) fail(p, "social.chat.err.no_party");
            return false;
        }
        if (ch == ChatChannel.GUILD && (pr == null || pr.guildId() == 0)) {
            if (tell) fail(p, "social.chat.err.no_guild");
            return false;
        }
        if (ch == ChatChannel.GUILD && !pr.canGuildChat()) {
            if (tell) fail(p, "social.chat.err.guild_muted");
            return false;
        }
        return true;
    }

    public static Component channelName(ChatChannel ch) {
        return Messages.get("social.chat.channel." + ch.id());
    }

    // ------------------------------------------------------------------ messages (any thread)

    /** Channel from a shortcut prefix ({@code !hello} → global), or null. */
    public ChatChannel shortcut(String text) {
        for (Map.Entry<ChatChannel, String> e : ctx.config().chat().shortcuts().entrySet()) {
            if (text.startsWith(e.getValue()) && text.length() > e.getValue().length()) return e.getKey();
        }
        return null;
    }

    public String stripShortcut(String text, ChatChannel ch) {
        String s = ctx.config().chat().shortcuts().get(ch);
        return s != null && text.startsWith(s) ? text.substring(s.length()).stripLeading() : text;
    }

    /**
     * Checks and formats a message. Returns null when it must not be sent (the sender was told why). Safe on the chat
     * thread.
     */
    public Delivery prepare(Player sender, ChatChannel ch, String raw, Collection<? extends Player> candidates, boolean log) {
        ChatProfile me = profiles.get(sender.getUniqueId());
        if (me == null || !me.hasCharacter()) {
            SocialContext.send(sender, "social.common.err.no_character");
            return null;
        }
        String text = clean(raw);
        if (text.isEmpty()) return null;
        Mute m = mute(me.account());
        if (m != null) {
            SocialContext.send(sender, "social.chat.err.muted", Text.ph("time", Formats.duration(Math.max(1, (m.until() - ctx.now()) / 1000))),
                    Text.ph("reason", m.reason() == null || m.reason().isEmpty() ? Messages.get("social.chat.mute_no_reason") : Text.mm(Text.escape(m.reason()))));
            return null;
        }
        if (ch == ChatChannel.PARTY && me.partyId() == 0) {
            SocialContext.send(sender, "social.chat.err.no_party");
            return null;
        }
        if (ch == ChatChannel.GUILD && (me.guildId() == 0 || !me.canGuildChat())) {
            SocialContext.send(sender, me.guildId() == 0 ? "social.chat.err.no_guild" : "social.chat.err.guild_muted");
            return null;
        }
        if (me.hidden().contains(ch)) {
            SocialContext.send(sender, "social.chat.err.channel_hidden", Text.ph("channel", channelName(ch)));
            return null;
        }
        if (!guard(sender, me, ch, text)) return null;
        double radius = ctx.config().chat().localRadius();
        List<Player> viewers = new ArrayList<>();
        for (Player v : candidates) {
            ChatProfile vp = profiles.get(v.getUniqueId());
            if (vp == null) continue;
            if (!v.getUniqueId().equals(sender.getUniqueId())) {
                if (vp.blocked().contains(me.uuid()) || me.blocked().contains(vp.uuid())) continue;
                if (vp.hidden().contains(ch)) continue;
                boolean ok = switch (ch) {
                    case GLOBAL, TRADE -> vp.hasCharacter();
                    case LOCAL -> vp.near(me, radius);
                    case PARTY -> vp.partyId() == me.partyId();
                    case GUILD -> vp.guildId() == me.guildId();
                };
                if (!ok) continue;
            }
            viewers.add(v);
        }
        Component line = line(me, ch, Component.text(text));
        if (ch == ChatChannel.LOCAL && viewers.size() <= 1) SocialContext.send(sender, "social.chat.nobody_near");
        if (log && ctx.config().chat().consoleLog()) Bukkit.getConsoleSender().sendMessage(line);
        return new Delivery(line, viewers);
    }

    /** Spam checks; on an auto-mute the mute is stored. */
    private boolean guard(Player sender, ChatProfile me, ChatChannel ch, String text) {
        ChatGuard g = guards.computeIfAbsent(sender.getUniqueId(), k -> new ChatGuard(ctx.config().chat().guard()));
        ChatGuard.Check c = g.check(ch, text, ctx.now());
        switch (c.verdict()) {
            case OK -> {
                return true;
            }
            case TOO_FAST, COOLDOWN -> SocialContext.send(sender, "social.chat.err.too_fast",
                    Text.ph("seconds", String.format(Locale.ROOT, "%.1f", Math.max(0.1, c.waitMs() / 1000.0))));
            case REPEAT -> SocialContext.send(sender, "social.chat.err.repeat");
            case AUTO_MUTE -> {
                long ms = ctx.config().chat().autoMuteMs();
                if (ms > 0) {
                    mute(me.account(), me.name(), ms, Messages.raw("social.chat.auto_mute_reason"), "system");
                    SocialContext.send(sender, "social.chat.auto_muted", Text.ph("time", Formats.duration(ms / 1000)));
                } else {
                    SocialContext.send(sender, "social.chat.err.too_fast", Text.ph("seconds", "1.0"));
                }
            }
        }
        return false;
    }

    private String clean(String raw) {
        if (raw == null) return "";
        StringBuilder sb = new StringBuilder();
        raw.codePoints().forEach(cp -> {
            if (cp == '\n' || cp == '\r' || cp == '\t') sb.append(' ');
            else if (!Character.isISOControl(cp) && Character.getType(cp) != Character.FORMAT && Character.getType(cp) != Character.PRIVATE_USE) {
                sb.appendCodePoint(cp);
            }
        });
        String s = sb.toString().strip().replaceAll(" {2,}", " ");
        int max = ctx.config().chat().maxLength();
        if (s.codePointCount(0, s.length()) > max) s = s.substring(0, s.offsetByCodePoints(0, max));
        return s;
    }

    /** {@code [channel] Lv.30 <emblem> <title> [TAG] Name: message}; the name carries the character card. */
    public Component line(ChatProfile me, ChatChannel ch, Component message) {
        Component name = Messages.get(me.partyLeader() && ch == ChatChannel.PARTY ? "social.chat.name_leader" : "social.chat.name",
                Text.ph("player", me.name()))
                .hoverEvent(HoverEvent.showText(card(me)))
                .clickEvent(ClickEvent.suggestCommand("/w " + me.name() + " "));
        Component tag = me.guildTag().isEmpty() || ch == ChatChannel.GUILD ? Component.empty()
                : Messages.get("social.chat.guild_tag", Text.ph("tag", me.guildTag()));
        Component title = Component.empty().equals(me.title()) ? Component.empty() : me.title().append(Component.space());
        Component rank = ch == ChatChannel.GUILD ? Messages.get("social.chat.guild_rank", Text.ph("rank", me.guildRank())) : Component.empty();
        return Messages.get("social.chat.line." + ch.id(),
                Text.ph("level", Messages.get("social.chat.level", Text.ph("level", me.level()))),
                Text.ph("emblem", me.emblem()),
                Text.ph("title", title),
                Text.ph("tag", tag),
                Text.ph("rank", rank),
                Text.ph("name", name),
                Text.ph("message", message));
    }

    /** Hover card of the name. */
    public Component card(ChatProfile p) {
        List<TagResolver> r = new ArrayList<>(List.of(Text.ph("player", p.name()), Text.ph("level", p.level()), Text.ph("class", p.className())));
        Component c = Messages.get("social.chat.card.head", r.toArray(TagResolver[]::new));
        if (p.guildId() != 0) {
            c = c.appendNewline().append(Messages.get("social.chat.card.guild", Text.ph("guild", p.guildName()), Text.ph("tag", p.guildTag()),
                    Text.ph("rank", p.guildRank())));
        }
        if (p.partyId() != 0) c = c.appendNewline().append(Messages.get(p.partyLeader() ? "social.chat.card.party_leader" : "social.chat.card.party"));
        return c.appendNewline().append(Messages.get("social.chat.card.click"));
    }

    // ------------------------------------------------------------------ main-thread sending (commands)

    /** Sends one message to a channel without changing the default channel. */
    public void sendAs(Player p, ChatChannel ch, String text) {
        refresh(p);
        if (!canUse(p, ch, true)) return;
        Delivery d = prepare(p, ch, text, Bukkit.getOnlinePlayers(), true);
        if (d == null) return;
        for (Player v : d.viewers()) v.sendMessage(d.line());
    }

    // ------------------------------------------------------------------ whispers (main thread)

    public void whisper(Player from, String targetName, String text) {
        Player to = gg.resona.social.common.Names.online(targetName, from);
        if (to == null) {
            fail(from, "social.chat.err.not_online", Text.ph("player", targetName));
            return;
        }
        whisper(from, to, text);
    }

    public void whisper(Player from, Player to, String raw) {
        if (from.equals(to)) {
            fail(from, "social.chat.err.whisper_self");
            return;
        }
        refresh(from);
        ChatProfile me = profiles.get(from.getUniqueId());
        if (me == null) return;
        String text = clean(raw);
        if (text.isEmpty()) return;
        Mute m = mute(me.account());
        if (m != null) {
            fail(from, "social.chat.err.muted", Text.ph("time", Formats.duration(Math.max(1, (m.until() - ctx.now()) / 1000))),
                    Text.ph("reason", m.reason() == null || m.reason().isEmpty() ? Messages.get("social.chat.mute_no_reason") : Text.mm(Text.escape(m.reason()))));
            return;
        }
        SocialPrefs tp = ctx.prefs(to);
        boolean friend = social.friends().isFriend(to.getUniqueId(), from.getUniqueId());
        boolean refused = ctx.blocks(to.getUniqueId(), from.getUniqueId()) || (tp != null && (tp.whispers == SocialPrefs.Whispers.NONE
                || (tp.whispers == SocialPrefs.Whispers.FRIENDS && !friend)));
        if (refused && !from.hasPermission("resona.admin")) {
            fail(from, "social.chat.err.whispers_off", Text.ph("player", to.getName()));
            return;
        }
        if (ctx.blocks(from.getUniqueId(), to.getUniqueId())) {
            fail(from, "social.common.err.you_blocked", Text.ph("player", to.getName()));
            return;
        }
        ChatGuard g = guards.computeIfAbsent(from.getUniqueId(), k -> new ChatGuard(ctx.config().chat().guard()));
        ChatGuard.Check c = g.check(ChatChannel.LOCAL, "w:" + to.getUniqueId() + ":" + text, ctx.now());
        if (!c.ok()) {
            fail(from, c.verdict() == ChatGuard.Verdict.REPEAT ? "social.chat.err.repeat" : "social.chat.err.too_fast",
                    Text.ph("seconds", String.format(Locale.ROOT, "%.1f", Math.max(0.1, c.waitMs() / 1000.0))));
            return;
        }
        ChatProfile them = profiles.get(to.getUniqueId());
        Component msg = Component.text(text);
        Component nameTo = Messages.get("social.chat.name", Text.ph("player", to.getName()))
                .hoverEvent(them == null ? null : HoverEvent.showText(card(them)))
                .clickEvent(ClickEvent.suggestCommand("/w " + to.getName() + " "));
        Component nameFrom = Messages.get("social.chat.name", Text.ph("player", from.getName()))
                .hoverEvent(HoverEvent.showText(card(me)))
                .clickEvent(ClickEvent.suggestCommand("/r "));
        from.sendMessage(Messages.get("social.chat.whisper_out", Text.ph("name", nameTo), Text.ph("message", msg)));
        to.sendMessage(Messages.get("social.chat.whisper_in", Text.ph("name", nameFrom), Text.ph("message", msg)));
        SocialContext.ping(to);
        lastWhisper.put(to.getUniqueId(), from.getUniqueId());
        lastWhisper.put(from.getUniqueId(), to.getUniqueId());
        if (ctx.config().chat().consoleLog()) ctx.plugin().getLogger().info("[whisper] " + from.getName() + " -> " + to.getName() + ": " + text);
    }

    public void reply(Player from, String text) {
        UUID last = lastWhisper.get(from.getUniqueId());
        Player to = last == null ? null : Bukkit.getPlayer(last);
        if (to == null) {
            fail(from, "social.chat.err.no_reply");
            return;
        }
        whisper(from, to, text);
    }

    /** Chat line with a click that pre-fills a whisper to {@code name}. */
    public void whisperPrompt(Player p, String name) {
        p.sendMessage(Messages.get("social.chat.whisper_prompt", Text.ph("player", name))
                .clickEvent(ClickEvent.suggestCommand("/w " + name + " "))
                .hoverEvent(HoverEvent.showText(Messages.get("social.chat.whisper_prompt_hover"))));
    }

    // ------------------------------------------------------------------ mutes

    public void loadMutes(gg.resona.data.Database database) throws java.sql.SQLException {
        long now = ctx.now();
        Map<UUID, Mute> loaded = database.runSync(c -> {
            Map<UUID, Mute> out = new java.util.HashMap<>();
            try (PreparedStatement ps = c.prepareStatement("SELECT account, until_at, reason, by_name FROM resona_social_mutes WHERE until_at > ?")) {
                ps.setLong(1, now);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        try {
                            out.put(UUID.fromString(rs.getString(1)), new Mute(rs.getLong(2), rs.getString(3), rs.getString(4)));
                        } catch (IllegalArgumentException ignored) {
                            // malformed account id: skip
                        }
                    }
                }
            }
            return out;
        });
        mutes.putAll(loaded);
    }

    public Mute mute(UUID account) {
        Mute m = mutes.get(account);
        if (m == null) return null;
        if (m.until() <= ctx.now()) {
            mutes.remove(account, m);
            return null;
        }
        return m;
    }

    public void mute(UUID account, String name, long millis, String reason, String by) {
        long now = ctx.now();
        Mute m = new Mute(now + millis, reason == null ? "" : reason, by);
        mutes.put(account, m);
        db.transaction(c -> {
            try (PreparedStatement del = c.prepareStatement("DELETE FROM resona_social_mutes WHERE account = ?")) {
                del.setString(1, account.toString());
                del.executeUpdate();
            }
            try (PreparedStatement ps = c.prepareStatement("INSERT INTO resona_social_mutes (account, until_at, reason, by_name, at) VALUES (?, ?, ?, ?, ?)")) {
                ps.setString(1, account.toString());
                ps.setLong(2, m.until());
                ps.setString(3, m.reason().length() > 256 ? m.reason().substring(0, 256) : m.reason());
                ps.setString(4, by);
                ps.setLong(5, now);
                ps.executeUpdate();
            }
            return null;
        }).whenComplete((x, err) -> {
            if (err != null) ctx.plugin().getLogger().log(Level.WARNING, "[social] storing the mute of " + name + " failed", err);
        });
        ctx.plugin().getLogger().info("[chat] " + name + " muted for " + (millis / 1000) + "s by " + by + (reason == null || reason.isEmpty() ? "" : ": " + reason));
    }

    public boolean unmute(UUID account) {
        Mute m = mutes.remove(account);
        db.transaction(c -> {
            try (PreparedStatement del = c.prepareStatement("DELETE FROM resona_social_mutes WHERE account = ?")) {
                del.setString(1, account.toString());
                del.executeUpdate();
            }
            return null;
        });
        return m != null;
    }

    private void markAccountDirty(Player p) {
        PlayerSession s = ctx.session(p);
        if (s != null) s.account().data().markDirty();
    }

    private static void fail(Player p, String key, TagResolver... r) {
        SocialContext.send(p, key, r);
        SocialContext.deny(p);
    }
}
