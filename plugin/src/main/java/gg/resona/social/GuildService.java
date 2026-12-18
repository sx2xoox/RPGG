package gg.resona.social;

import gg.resona.core.content.ContentRegistry;
import gg.resona.core.economy.Currency;
import gg.resona.core.event.Activity;
import gg.resona.core.event.RpgActivityEvent;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.core.util.Formats;
import gg.resona.data.Database;
import gg.resona.economy.MailService;
import gg.resona.economy.common.ItemCodec;
import gg.resona.economy.common.OpGuard;
import gg.resona.economy.mail.MailRepository;
import gg.resona.hud.Toast;
import gg.resona.item.ItemService;
import gg.resona.profile.PlayerSession;
import gg.resona.social.common.Buttons;
import gg.resona.social.common.Funds;
import gg.resona.social.common.InviteBook;
import gg.resona.social.common.SerialWriter;
import gg.resona.social.common.SocialCharData;
import gg.resona.social.common.SocialContext;
import gg.resona.social.common.SocialPrefs;
import gg.resona.social.guild.GoalPicker;
import gg.resona.social.guild.Guild;
import gg.resona.social.guild.GuildBank;
import gg.resona.social.guild.GuildGoalDef;
import gg.resona.social.guild.GuildLevels;
import gg.resona.social.guild.GuildMember;
import gg.resona.social.guild.GuildNameRules;
import gg.resona.social.guild.GuildPerkDef;
import gg.resona.social.guild.GuildPermission;
import gg.resona.social.guild.GuildRank;
import gg.resona.social.guild.GuildRepository;
import gg.resona.social.guild.GuildXpRules;
import gg.resona.social.guild.RankSettings;
import gg.resona.stat.Stat;
import gg.resona.stat.StatAccumulator;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import java.util.logging.Level;

/**
 * Guilds: creation, membership by character, ranks with a permission matrix, message of the day, level 1–30 from
 * member activity, level perks, a shared bank with tabs and daily limits, a gold treasury and weekly goals.
 *
 * <p>State lives in memory (loaded at enable) and is written through {@link SerialWriter} in submission order.
 * Anything that moves items or gold is decided by a conditional database statement first (unique keys, row versions,
 * {@code treasury >= amount}); the memory copy follows the committed result, so a failure can at worst lose the item
 * in flight, never copy it. Main thread.
 */
public final class GuildService {

    /** Membership notifications (chat directory, HUD). */
    public interface Events {
        default void changed(Guild guild) {
        }

        default void left(Guild guild, long charId) {
        }
    }

    public record Actor(Guild guild, GuildMember member, PlayerSession session) {
    }

    private static final int LOG_PAGE = 135;

    private final SocialContext ctx;
    private final SerialWriter db;
    private final GuildRepository repo;
    private final ContentRegistry<GuildGoalDef> goalDefs;
    private final ContentRegistry<GuildPerkDef> perkDefs;
    private final Map<Long, Guild> guilds = new HashMap<>();
    private final Map<Long, Guild> byChar = new HashMap<>();
    private final Map<String, Guild> byName = new HashMap<>();
    private final Map<String, Guild> byTag = new HashMap<>();
    /** online player → guild id of their active character. */
    private final Map<UUID, Long> online = new java.util.concurrent.ConcurrentHashMap<>();
    /** character id → online player. */
    private final Map<Long, UUID> onlineChars = new HashMap<>();
    private final Map<Long, GuildBank> banks = new HashMap<>();
    private final Map<Long, List<Runnable>> bankLoading = new HashMap<>();
    private final Map<Long, GuildRepository.Withdrawn> withdrawn = new HashMap<>();
    private int withdrawnDay = Integer.MIN_VALUE;
    private final InviteBook<UUID, Long> invites = new InviteBook<>();
    private final OpGuard ops = new OpGuard(15_000);
    /** Characters with a creation in flight (no second guild meanwhile). */
    private final Set<Long> creating = new HashSet<>();
    private final Set<Long> dirtyGuilds = new HashSet<>();
    private final Set<Long> dirtyMembers = new HashSet<>();
    private final Set<Long> dirtyGoals = new HashSet<>();
    private final List<Events> listeners = new CopyOnWriteArrayList<>();
    private volatile boolean loaded;

    public GuildService(SocialContext ctx, Database database, SerialWriter db, ContentRegistry<GuildGoalDef> goals,
                        ContentRegistry<GuildPerkDef> perks) {
        this.ctx = ctx;
        this.db = db;
        this.repo = new GuildRepository(database.dialect());
        this.goalDefs = goals;
        this.perkDefs = perks;
    }

    public void listen(Events e) {
        listeners.add(e);
    }

    // ------------------------------------------------------------------ startup

    /** Loads every guild (blocking; enable only). */
    public void load(Database database) throws SQLException {
        long now = ctx.now();
        int week = ctx.config().clock().week(now);
        int day = ctx.config().clock().day(now);
        List<GuildRepository.Removed> pruned = database.runSync(c -> {
            boolean auto = c.getAutoCommit();
            c.setAutoCommit(false);
            try {
                List<GuildRepository.Removed> r = repo.pruneDeleted(c);
                c.commit();
                return r;
            } catch (SQLException e) {
                c.rollback();
                throw e;
            } finally {
                c.setAutoCommit(auto);
            }
        });
        List<GuildRepository.Loaded> all = database.runSync(c -> repo.loadAll(c, ctx.config().guild().defaultRanks(), week));
        Map<Long, GuildRepository.Withdrawn> w = database.runSync(c -> repo.withdrawnToday(c, day));
        for (GuildRepository.Loaded l : all) {
            Guild g = l.guild();
            index(g);
            for (GuildMember m : g.members()) byChar.put(m.charId(), g);
            restoreGoals(g, week, l.goals());
        }
        withdrawn.putAll(w);
        withdrawnDay = day;
        for (GuildRepository.Removed r : pruned) ctx.plugin().getLogger().info("[social] removed deleted character " + r.name()
                + " (" + r.charId() + ") from guild " + r.guildId());
        for (Guild g : List.copyOf(guilds.values())) repairMaster(g, "load");
        loaded = true;
    }

    private void index(Guild g) {
        guilds.put(g.id(), g);
        byName.put(GuildNameRules.key(g.name()), g);
        byTag.put(GuildNameRules.key(g.tag()), g);
    }

    private void unindex(Guild g) {
        guilds.remove(g.id());
        byName.remove(GuildNameRules.key(g.name()), g);
        byTag.remove(GuildNameRules.key(g.tag()), g);
        banks.remove(g.id());
        for (GuildMember m : g.members()) byChar.remove(m.charId(), g);
    }

    /** A guild whose master is gone (character deleted) gets the senior member of the highest rank as master. */
    private void repairMaster(Guild g, String why) {
        if (g.size() == 0) {
            db.transaction(c -> {
                repo.delete(c, g.id());
                return null;
            });
            unindex(g);
            ctx.plugin().getLogger().info("[social] guild " + g.name() + " had no members left (" + why + ") and was removed");
            return;
        }
        if (g.master() != null) return;
        GuildMember next = g.members().stream().max(Comparator.comparing((GuildMember m) -> m.rank())
                .thenComparing(Comparator.comparingLong(GuildMember::joinedAt).reversed())).orElseThrow();
        next.rank(GuildRank.MASTER);
        long now = ctx.now();
        db.transaction(c -> {
            repo.saveRankOf(c, next.charId(), GuildRank.MASTER);
            repo.log(c, g.id(), now, "transfer", "", next.name(), 0, "auto");
            return null;
        });
        ctx.plugin().getLogger().info("[social] guild " + g.name() + ": " + next.name() + " is master now (" + why + ")");
    }

    // ------------------------------------------------------------------ queries

    public boolean loaded() {
        return loaded;
    }

    public Collection<Guild> all() {
        return List.copyOf(guilds.values());
    }

    public Optional<Guild> byId(long id) {
        return Optional.ofNullable(guilds.get(id));
    }

    public Optional<Guild> byName(String name) {
        return Optional.ofNullable(byName.get(GuildNameRules.key(name)));
    }

    /** Guild of a character id. */
    public Optional<Guild> ofCharacter(long charId) {
        return Optional.ofNullable(byChar.get(charId));
    }

    /** Guild of the player's active character. */
    public Optional<Guild> guild(Player p) {
        Long id = online.get(p.getUniqueId());
        return id == null ? Optional.empty() : Optional.ofNullable(guilds.get(id));
    }

    public Optional<GuildMember> member(Player p) {
        PlayerSession s = ctx.active(p);
        if (s == null) return Optional.empty();
        Guild g = byChar.get(s.character().id());
        return g == null ? Optional.empty() : g.member(s.character().id());
    }

    /** Both players' active characters are in the same guild. */
    public boolean sameGuild(UUID a, UUID b) {
        if (a == null || b == null || a.equals(b)) return false;
        Long ga = online.get(a);
        return ga != null && ga.equals(online.get(b));
    }

    public boolean isOnline(long charId) {
        return onlineChars.containsKey(charId);
    }

    public Player onlinePlayer(long charId) {
        UUID u = onlineChars.get(charId);
        return u == null ? null : Bukkit.getPlayer(u);
    }

    public List<Player> onlineMembers(Guild g) {
        List<Player> out = new ArrayList<>();
        for (GuildMember m : g.members()) {
            Player p = onlinePlayer(m.charId());
            if (p != null) out.add(p);
        }
        return out;
    }

    public int onlineCount(Guild g) {
        int n = 0;
        for (GuildMember m : g.members()) if (onlineChars.containsKey(m.charId())) n++;
        return n;
    }

    public List<GuildPerkDef> perks() {
        List<GuildPerkDef> out = new ArrayList<>(perkDefs.all());
        out.sort(Comparator.comparingInt(GuildPerkDef::level).thenComparing(GuildPerkDef::id));
        return out;
    }

    public List<GuildPerkDef> unlockedPerks(Guild g) {
        List<GuildPerkDef> out = new ArrayList<>();
        for (GuildPerkDef p : perks()) if (p.level() <= g.level()) out.add(p);
        return out;
    }

    public int memberSlots(Guild g) {
        int n = ctx.config().guild().baseMembers();
        for (GuildPerkDef p : unlockedPerks(g)) n += p.memberSlots();
        return n;
    }

    public int bankTabs(Guild g) {
        int n = ctx.config().guild().baseBankTabs();
        for (GuildPerkDef p : unlockedPerks(g)) n += p.bankTabs();
        return Math.min(ctx.config().guild().maxBankTabs(), n);
    }

    public GuildLevels levels() {
        return ctx.config().guild().levels();
    }

    public int week() {
        return ctx.config().clock().week(ctx.now());
    }

    /** Today's withdrawals of a character in its guild. */
    public GuildRepository.Withdrawn withdrawnToday(long charId) {
        rollDay();
        return withdrawn.getOrDefault(charId, GuildRepository.Withdrawn.NONE);
    }

    /** Stats of unlocked perks for a member (registered as a StatProvider by the module). */
    public void contribute(PlayerSession s, StatAccumulator acc) {
        if (!s.hasCharacter()) return;
        Guild g = byChar.get(s.character().id());
        if (g == null) return;
        for (GuildPerkDef p : unlockedPerks(g)) for (Map.Entry<Stat, Double> e : p.stats().entrySet()) acc.add(e.getKey(), e.getValue());
    }

    /** Resolves the player's guild membership and checks a permission; tells the player why not. */
    public Actor actor(Player p, GuildPermission perm) {
        PlayerSession s = ctx.active(p);
        if (s == null) {
            fail(p, "social.common.err.no_character");
            return null;
        }
        Guild g = byChar.get(s.character().id());
        GuildMember m = g == null ? null : g.member(s.character().id()).orElse(null);
        if (m == null) {
            fail(p, "social.guild.err.no_guild");
            return null;
        }
        if (perm != null && !g.has(m, perm)) {
            fail(p, "social.guild.err.no_perm", Text.ph("perm", Messages.get("social.guild.perm." + perm.id())));
            return null;
        }
        return new Actor(g, m, s);
    }

    // ------------------------------------------------------------------ creation

    /** Why the player cannot found a guild right now (lang key), or null. */
    public String createRefusal(Player p) {
        PlayerSession s = ctx.active(p);
        if (s == null) return "social.common.err.no_character";
        long charId = s.character().id();
        if (byChar.containsKey(charId) || creating.contains(charId)) return "social.guild.err.already_in_guild";
        if (s.level() < ctx.config().guild().createMinLevel()) return "social.guild.err.level_low";
        if (Funds.balance(s) < ctx.config().guild().createCost()) return "social.guild.err.funds";
        return null;
    }

    /** Lang key of a name problem (null = valid and free). */
    public String nameProblem(String name) {
        GuildNameRules.Problem pr = ctx.config().guild().names().checkName(name);
        if (pr != null) return "social.guild.err.name." + pr.name().toLowerCase(java.util.Locale.ROOT);
        return byName.containsKey(GuildNameRules.key(name)) ? "social.guild.err.name_taken" : null;
    }

    public String tagProblem(String tag) {
        GuildNameRules.Problem pr = ctx.config().guild().names().checkTag(tag);
        if (pr != null) return "social.guild.err.tag." + pr.name().toLowerCase(java.util.Locale.ROOT);
        return byTag.containsKey(GuildNameRules.key(tag)) ? "social.guild.err.tag_taken" : null;
    }

    public TagResolver[] refusalArgs() {
        return new TagResolver[]{Text.ph("level", ctx.config().guild().createMinLevel()),
                Text.ph("cost", Formats.integer(ctx.config().guild().createCost())),
                Text.ph("min", ctx.config().guild().names().nameMin()), Text.ph("max", ctx.config().guild().names().nameMax()),
                Text.ph("tag_min", ctx.config().guild().names().tagMin()), Text.ph("tag_max", ctx.config().guild().names().tagMax())};
    }

    /** Founds a guild: the cost leaves the wallet first, the rows are written, a failure refunds. */
    public void create(Player p, String rawName, String rawTag, Consumer<Guild> after) {
        String name = rawName.strip().replaceAll("\\s+", " ");
        String tag = rawTag.strip();
        String why = createRefusal(p);
        if (why == null) why = nameProblem(name);
        if (why == null) why = tagProblem(tag);
        if (why != null) {
            fail(p, why, refusalArgs());
            return;
        }
        PlayerSession s = ctx.active(p);
        long cost = ctx.config().guild().createCost();
        long charId = s.character().id();
        if (!ops.begin(p.getUniqueId())) return;
        if (!Funds.take(s, cost)) {
            ops.end(p.getUniqueId());
            fail(p, "social.guild.err.funds", refusalArgs());
            return;
        }
        s.character().data().markDirty();
        creating.add(charId);
        long now = ctx.now();
        GuildMember master = new GuildMember(charId, s.account().uuid(), p.getName(), s.classId(), s.level(), GuildRank.MASTER, now, 0, 0, 0, now);
        Map<GuildRank, RankSettings> ranks = new EnumMap<>(ctx.config().guild().defaultRanks());
        ctx.plugin().profiles().saveNow(s).thenCompose(x -> db.transaction(c -> {
            long id = repo.create(c, name, tag, master, ranks, now);
            if (id > 0) repo.log(c, id, now, "create", p.getName(), name, cost, tag);
            return id;
        })).whenComplete((id, err) -> ctx.plugin().sync(() -> {
            ops.end(p.getUniqueId());
            creating.remove(charId);
            if (err != null || id == null || id <= 0) {
                if (err != null) ctx.plugin().getLogger().log(Level.WARNING, "[social] guild creation failed for " + p.getName(), err);
                refundGold(p, s.account().uuid(), charId, cost, "social.guild.mail.refund");
                if (p.isOnline()) fail(p, err != null ? "social.guild.err.failed" : "social.guild.err.name_taken");
                return;
            }
            Guild g = new Guild(id, name, tag, now, 1, 0, "", 0, new gg.resona.social.guild.RankTable(ranks));
            g.put(master);
            index(g);
            byChar.put(charId, g);
            PlayerSession cur = p.isOnline() ? ctx.active(p) : null;
            if (cur != null && cur.character().id() == charId) {
                online.put(p.getUniqueId(), id);
                onlineChars.put(charId, p.getUniqueId());
                remember(cur, g);
                RpgActivityEvent.fire(p, Activity.CURRENCY_SPEND, Currency.GOLD.id(), cost);
                SocialContext.success(p);
                SocialContext.send(p, "social.guild.created", Text.ph("guild", g.name()), Text.ph("tag", g.tag()));
                ctx.plugin().stats().markDirty(cur);
            }
            ensureGoals(g, week());
            Bukkit.broadcast(Messages.get("social.guild.founded_broadcast", Text.ph("guild", g.name()), Text.ph("player", p.getName())));
            fire(g);
            if (after != null && p.isOnline()) after.accept(g);
        }));
    }

    // ------------------------------------------------------------------ invites

    public void invite(Player from, Player to) {
        Actor a = actor(from, GuildPermission.INVITE);
        if (a == null) return;
        if (to == null || !to.isOnline()) {
            fail(from, "social.guild.err.not_online");
            return;
        }
        if (to.equals(from)) {
            fail(from, "social.guild.err.self");
            return;
        }
        PlayerSession ts = ctx.active(to);
        if (ts == null) {
            fail(from, "social.guild.err.target_no_character", Text.ph("player", to.getName()));
            return;
        }
        if (byChar.containsKey(ts.character().id())) {
            fail(from, "social.guild.err.target_in_guild", Text.ph("player", to.getName()));
            return;
        }
        if (a.guild().size() >= memberSlots(a.guild())) {
            fail(from, "social.guild.err.full", Text.ph("max", memberSlots(a.guild())));
            return;
        }
        SocialPrefs tp = ctx.prefs(to);
        if (ctx.blocks(to.getUniqueId(), from.getUniqueId()) || (tp != null && !tp.guildInvites)) {
            fail(from, "social.guild.err.invites_off", Text.ph("player", to.getName()));
            return;
        }
        long ttl = ctx.config().guild().inviteMs();
        if (!invites.put(from.getUniqueId(), to.getUniqueId(), a.guild().id(), ctx.now(), ttl)) {
            fail(from, "social.guild.err.already_invited", Text.ph("player", to.getName()));
            return;
        }
        SocialContext.send(from, "social.guild.invite_sent", Text.ph("player", to.getName()), Text.ph("seconds", ttl / 1000));
        Guild g = a.guild();
        to.sendMessage(Messages.get("social.guild.invite_received", Text.ph("player", from.getName()), Text.ph("guild", g.name()),
                Text.ph("tag", g.tag()), Text.ph("level", g.level()), Text.ph("count", g.size()),
                Text.ph("accept", Buttons.accept("/guild accept " + from.getName())),
                Text.ph("decline", Buttons.decline("/guild decline " + from.getName()))));
        SocialContext.ping(to);
        ctx.toast(to, Toast.Kind.INFO, "guild_invite", "social.guild.toast.invite", Text.ph("guild", g.name()));
    }

    public void accept(Player to, Player from) {
        long now = ctx.now();
        PlayerSession s = ctx.active(to);
        if (s == null) {
            fail(to, "social.common.err.no_character");
            return;
        }
        InviteBook.Invite<UUID, Long> inv = pick(to, from, now);
        if (inv == null) return;
        invites.take(inv.from(), inv.to(), now);
        long charId = s.character().id();
        if (byChar.containsKey(charId) || creating.contains(charId)) {
            fail(to, "social.guild.err.already_in_guild");
            return;
        }
        Guild g = guilds.get(inv.payload());
        Player inviter = Bukkit.getPlayer(inv.from());
        GuildMember im = inviter == null ? null : member(inviter).orElse(null);
        if (g == null || im == null || byChar.get(im.charId()) != g || !g.has(im, GuildPermission.INVITE)) {
            fail(to, "social.guild.err.invite_gone");
            return;
        }
        if (g.size() >= memberSlots(g)) {
            fail(to, "social.guild.err.full", Text.ph("max", memberSlots(g)));
            return;
        }
        if (!ops.begin(to.getUniqueId())) return;
        creating.add(charId);
        GuildMember m = new GuildMember(charId, s.account().uuid(), to.getName(), s.classId(), s.level(), GuildRank.RECRUIT, now, 0, 0, 0, now);
        String inviterName = inviter.getName();
        db.transaction(c -> {
            if (repo.guildOf(c, charId) != 0) return false;
            repo.insertMember(c, g.id(), m);
            repo.log(c, g.id(), now, "join", inviterName, to.getName(), 0, null);
            return true;
        }).whenComplete((ok, err) -> ctx.plugin().sync(() -> {
            ops.end(to.getUniqueId());
            creating.remove(charId);
            if (err != null || !Boolean.TRUE.equals(ok) || !guilds.containsKey(g.id())) {
                if (err != null) ctx.plugin().getLogger().log(Level.WARNING, "[social] guild join failed", err);
                if (Boolean.TRUE.equals(ok)) db.transaction(c -> repo.deleteMember(c, g.id(), charId));
                if (to.isOnline()) fail(to, "social.guild.err.failed");
                return;
            }
            g.put(m);
            byChar.put(charId, g);
            PlayerSession cur = to.isOnline() ? ctx.active(to) : null;
            if (cur != null && cur.character().id() == charId) {
                online.put(to.getUniqueId(), g.id());
                onlineChars.put(charId, to.getUniqueId());
                remember(cur, g);
                ctx.plugin().stats().markDirty(cur);
                SocialContext.success(to);
                SocialContext.send(to, "social.guild.joined", Text.ph("guild", g.name()));
                showMotd(to, g);
            }
            broadcast(g, "social.guild.member_joined", charId, Text.ph("player", to.getName()));
            fire(g);
        }));
    }

    public void decline(Player to, Player from) {
        long now = ctx.now();
        InviteBook.Invite<UUID, Long> inv = pick(to, from, now);
        if (inv == null) return;
        invites.take(inv.from(), inv.to(), now);
        SocialContext.send(to, "social.guild.declined_self");
        Player inviter = Bukkit.getPlayer(inv.from());
        if (inviter != null) SocialContext.send(inviter, "social.guild.declined", Text.ph("player", to.getName()));
    }

    private InviteBook.Invite<UUID, Long> pick(Player to, Player from, long now) {
        InviteBook.Invite<UUID, Long> inv;
        if (from != null) {
            inv = invites.peek(from.getUniqueId(), to.getUniqueId(), now);
        } else {
            List<InviteBook.Invite<UUID, Long>> all = invites.to(to.getUniqueId(), now);
            if (all.size() > 1) {
                fail(to, "social.guild.err.which_invite");
                return null;
            }
            inv = all.isEmpty() ? null : all.getFirst();
        }
        if (inv == null) fail(to, "social.guild.err.no_invite");
        return inv;
    }

    // ------------------------------------------------------------------ membership

    public void leave(Player p) {
        Actor a = actor(p, null);
        if (a == null) return;
        if (a.member().rank() == GuildRank.MASTER) {
            fail(p, a.guild().size() > 1 ? "social.guild.err.master_leave" : "social.guild.err.master_leave_alone");
            return;
        }
        removeMember(a.guild(), a.member(), p.getName(), "leave", "social.guild.member_left", "social.guild.left_self");
    }

    public void kick(Player p, long targetChar) {
        Actor a = actor(p, GuildPermission.KICK);
        if (a == null) return;
        GuildMember t = a.guild().member(targetChar).orElse(null);
        if (t == null || t == a.member()) {
            fail(p, "social.guild.err.not_member");
            return;
        }
        if (!a.guild().ranks().canKick(a.member().rank(), t.rank())) {
            fail(p, "social.guild.err.rank_too_high");
            return;
        }
        removeMember(a.guild(), t, p.getName(), "kick", "social.guild.member_kicked", "social.guild.kicked_self");
    }

    private void removeMember(Guild g, GuildMember m, String actor, String kind, String broadcastKey, String selfKey) {
        long now = ctx.now();
        long charId = m.charId();
        if (!ops.begin(m.account())) return;
        db.transaction(c -> {
            boolean ok = repo.deleteMember(c, g.id(), charId);
            if (ok) repo.log(c, g.id(), now, kind, actor, m.name(), 0, null);
            return ok;
        }).whenComplete((ok, err) -> ctx.plugin().sync(() -> {
            ops.end(m.account());
            if (err != null || !Boolean.TRUE.equals(ok)) {
                if (err != null) ctx.plugin().getLogger().log(Level.WARNING, "[social] guild member removal failed", err);
                Player ap = Bukkit.getPlayerExact(actor);
                if (ap != null) fail(ap, "social.guild.err.failed");
                return;
            }
            g.remove(charId);
            byChar.remove(charId, g);
            dirtyMembers.remove(charId);
            Player mp = onlinePlayer(charId);
            if (mp != null) {
                online.remove(mp.getUniqueId());
                PlayerSession ms = ctx.active(mp);
                if (ms != null) {
                    forget(ms);
                    ctx.plugin().stats().markDirty(ms);
                }
                SocialContext.send(mp, selfKey, Text.ph("guild", g.name()), Text.ph("actor", actor));
            }
            onlineChars.remove(charId);
            broadcast(g, broadcastKey, -1, Text.ph("player", m.name()), Text.ph("actor", actor));
            for (Events e : listeners) e.left(g, charId);
            fire(g);
        }));
    }

    public void promote(Player p, long targetChar) {
        changeRank(p, targetChar, true);
    }

    public void demote(Player p, long targetChar) {
        changeRank(p, targetChar, false);
    }

    private void changeRank(Player p, long targetChar, boolean up) {
        Actor a = actor(p, up ? GuildPermission.PROMOTE : GuildPermission.DEMOTE);
        if (a == null) return;
        GuildMember t = a.guild().member(targetChar).orElse(null);
        if (t == null || t == a.member()) {
            fail(p, "social.guild.err.not_member");
            return;
        }
        boolean allowed = up ? a.guild().ranks().canPromote(a.member().rank(), t.rank()) : a.guild().ranks().canDemote(a.member().rank(), t.rank());
        if (!allowed) {
            fail(p, up ? "social.guild.err.cannot_promote" : "social.guild.err.cannot_demote");
            return;
        }
        GuildRank next = up ? t.rank().up() : t.rank().down();
        GuildRank before = t.rank();
        t.rank(next);
        long now = ctx.now();
        Guild g = a.guild();
        db.transaction(c -> {
            repo.saveRankOf(c, t.charId(), next);
            repo.log(c, g.id(), now, up ? "promote" : "demote", p.getName(), t.name(), 0, before.id() + ">" + next.id());
            return null;
        });
        broadcast(g, up ? "social.guild.promoted" : "social.guild.demoted", -1, Text.ph("player", t.name()),
                Text.ph("rank", rankName(next)), Text.ph("actor", p.getName()));
        fire(g);
    }

    public void transfer(Player p, long targetChar) {
        Actor a = actor(p, GuildPermission.TRANSFER);
        if (a == null) return;
        GuildMember t = a.guild().member(targetChar).orElse(null);
        if (t == null || t == a.member()) {
            fail(p, "social.guild.err.not_member");
            return;
        }
        GuildMember me = a.member();
        Guild g = a.guild();
        me.rank(GuildRank.OFFICER);
        t.rank(GuildRank.MASTER);
        long now = ctx.now();
        db.transaction(c -> {
            repo.saveRankOf(c, t.charId(), GuildRank.MASTER);
            repo.saveRankOf(c, me.charId(), GuildRank.OFFICER);
            repo.log(c, g.id(), now, "transfer", p.getName(), t.name(), 0, null);
            return null;
        });
        broadcast(g, "social.guild.transferred", -1, Text.ph("player", t.name()), Text.ph("actor", p.getName()));
        fire(g);
    }

    public void setMotd(Player p, String raw) {
        Actor a = actor(p, GuildPermission.EDIT_MOTD);
        if (a == null) return;
        String motd = raw == null ? "" : raw.strip().replaceAll("\\s+", " ");
        int max = ctx.config().guild().motdMax();
        if (motd.codePointCount(0, motd.length()) > max) {
            fail(p, "social.guild.err.motd_long", Text.ph("max", max));
            return;
        }
        if (!motd.isEmpty() && !ctx.config().guild().names().clean(motd)) {
            fail(p, "social.guild.err.motd_profanity");
            return;
        }
        Guild g = a.guild();
        g.motd(motd);
        long now = ctx.now();
        db.transaction(c -> {
            repo.saveMotd(c, g.id(), motd);
            repo.log(c, g.id(), now, "motd", p.getName(), null, 0, motd);
            return null;
        });
        for (Player m : onlineMembers(g)) showMotd(m, g);
        fire(g);
    }

    public void showMotd(Player p, Guild g) {
        if (g.motd().isEmpty()) return;
        SocialContext.send(p, "social.guild.motd_show", Text.ph("guild", g.name()), Text.ph("motd", Text.escape(g.motd())));
    }

    /** Master: grant or revoke a permission of a rank. */
    public void setPermission(Player p, GuildRank rank, GuildPermission perm, boolean on) {
        Actor a = actor(p, GuildPermission.MANAGE_RANKS);
        if (a == null) return;
        if (!a.guild().ranks().set(rank, perm, on)) {
            fail(p, "social.guild.err.rank_fixed");
            return;
        }
        saveRank(p, a.guild(), rank, perm.id() + "=" + on);
    }

    public void setBankLimit(Player p, GuildRank rank, int perDay) {
        Actor a = actor(p, GuildPermission.MANAGE_RANKS);
        if (a == null) return;
        if (!a.guild().ranks().setBankItems(rank, perDay)) {
            fail(p, "social.guild.err.rank_fixed");
            return;
        }
        saveRank(p, a.guild(), rank, "bank_items=" + perDay);
    }

    public void setTreasuryLimit(Player p, GuildRank rank, long perDay) {
        Actor a = actor(p, GuildPermission.MANAGE_RANKS);
        if (a == null) return;
        if (!a.guild().ranks().setTreasury(rank, perDay)) {
            fail(p, "social.guild.err.rank_fixed");
            return;
        }
        saveRank(p, a.guild(), rank, "treasury=" + perDay);
    }

    private void saveRank(Player p, Guild g, GuildRank rank, String detail) {
        RankSettings s = g.ranks().get(rank);
        long now = ctx.now();
        db.transaction(c -> {
            repo.saveRank(c, g.id(), rank, s);
            repo.log(c, g.id(), now, "rank_edit", p.getName(), rank.id(), 0, detail);
            return null;
        });
        fire(g);
    }

    /** Master alone with an empty bank: the guild is deleted, the treasury goes to the master. */
    public void disband(Player p, Runnable after) {
        Actor a = actor(p, GuildPermission.DISBAND);
        if (a == null) return;
        Guild g = a.guild();
        if (g.size() > 1) {
            fail(p, "social.guild.err.disband_members");
            return;
        }
        GuildBank bank = banks.get(g.id());
        if (bank != null && bank.count() > 0) {
            fail(p, "social.guild.err.disband_bank");
            return;
        }
        if (!ops.begin(p.getUniqueId())) return;
        long charId = a.member().charId();
        UUID account = a.session().account().uuid();
        db.transaction(c -> {
            if (repo.bankCount(c, g.id()) > 0) return -1L;
            long t = repo.treasury(c, g.id());
            repo.delete(c, g.id());
            return Math.max(0, t);
        }).whenComplete((t, err) -> ctx.plugin().sync(() -> {
            ops.end(p.getUniqueId());
            if (err != null || t == null || t < 0) {
                if (err != null) ctx.plugin().getLogger().log(Level.WARNING, "[social] guild disband failed", err);
                if (p.isOnline()) fail(p, t != null && t < 0 ? "social.guild.err.disband_bank" : "social.guild.err.failed");
                return;
            }
            unindex(g);
            online.remove(p.getUniqueId());
            dirtyGuilds.remove(g.id());
            dirtyGoals.remove(g.id());
            dirtyMembers.remove(charId);
            invites.forgetPayload(g.id());
            PlayerSession cur = p.isOnline() ? ctx.active(p) : null;
            if (cur != null && cur.character().id() == charId) {
                forget(cur);
                ctx.plugin().stats().markDirty(cur);
            }
            onlineChars.remove(charId);
            if (t > 0) refundGold(p, account, charId, t, "social.guild.mail.treasury");
            if (p.isOnline()) SocialContext.send(p, "social.guild.disbanded", Text.ph("guild", g.name()), Text.ph("amount", Formats.integer(t)));
            for (Events e : listeners) e.left(g, charId);
            fire(g);
            if (after != null && p.isOnline()) after.run();
        }));
    }

    // ------------------------------------------------------------------ treasury

    public void treasuryDeposit(Player p, long amount, Runnable after) {
        Actor a = actor(p, GuildPermission.TREASURY_DEPOSIT);
        if (a == null) return;
        if (amount <= 0) {
            fail(p, "social.guild.err.amount_invalid");
            return;
        }
        Guild g = a.guild();
        long max = ctx.config().guild().treasuryMax();
        if (g.treasury() + amount > max) {
            fail(p, "social.guild.err.treasury_full", Text.ph("max", Formats.integer(max)));
            return;
        }
        PlayerSession s = a.session();
        if (!ops.begin(p.getUniqueId())) return;
        if (!Funds.take(s, amount)) {
            ops.end(p.getUniqueId());
            fail(p, "social.guild.err.wallet_funds");
            return;
        }
        s.character().data().markDirty();
        long charId = s.character().id();
        UUID account = s.account().uuid();
        long now = ctx.now();
        ctx.plugin().profiles().saveNow(s).thenCompose(x -> db.transaction(c -> {
            long bal = repo.treasuryAdd(c, g.id(), amount, max);
            if (bal >= 0) repo.log(c, g.id(), now, "gold_in", p.getName(), null, amount, null);
            return bal;
        })).whenComplete((bal, err) -> ctx.plugin().sync(() -> {
            ops.end(p.getUniqueId());
            if (err != null || bal == null || bal < 0) {
                if (err != null) ctx.plugin().getLogger().log(Level.WARNING, "[social] treasury deposit failed", err);
                refundGold(p, account, charId, amount, "social.guild.mail.refund");
                if (p.isOnline()) fail(p, err != null ? "social.guild.err.failed" : "social.guild.err.treasury_full", Text.ph("max", Formats.integer(max)));
                return;
            }
            g.treasury(bal);
            if (p.isOnline()) {
                SocialContext.success(p);
                SocialContext.send(p, "social.guild.treasury_in", Text.ph("amount", Formats.integer(amount)), Text.ph("balance", Formats.integer(bal)));
            }
            fire(g);
            if (after != null && p.isOnline()) after.run();
        }));
    }

    /** Gold the member may still take today (Long.MAX_VALUE = unlimited). */
    public long treasuryLeft(Guild g, GuildMember m) {
        if (!g.has(m, GuildPermission.TREASURY_WITHDRAW)) return 0;
        return g.ranks().treasuryLeft(m.rank(), withdrawnToday(m.charId()).gold());
    }

    public int bankItemsLeft(Guild g, GuildMember m) {
        if (!g.has(m, GuildPermission.BANK_WITHDRAW)) return 0;
        return g.ranks().bankItemsLeft(m.rank(), withdrawnToday(m.charId()).items());
    }

    public void treasuryWithdraw(Player p, long amount, Runnable after) {
        Actor a = actor(p, GuildPermission.TREASURY_WITHDRAW);
        if (a == null) return;
        if (amount <= 0) {
            fail(p, "social.guild.err.amount_invalid");
            return;
        }
        Guild g = a.guild();
        GuildMember m = a.member();
        long left = treasuryLeft(g, m);
        if (amount > left) {
            fail(p, "social.guild.err.treasury_limit", Text.ph("left", Formats.integer(left)));
            return;
        }
        if (amount > g.treasury()) {
            fail(p, "social.guild.err.treasury_funds");
            return;
        }
        PlayerSession s = a.session();
        if (Funds.room(s) < amount) {
            fail(p, "social.guild.err.wallet_full");
            return;
        }
        if (!ops.begin(p.getUniqueId())) return;
        long limit = g.ranks().get(m.rank()).treasuryPerDay();
        int day = ctx.config().clock().day(ctx.now());
        long charId = m.charId();
        UUID account = s.account().uuid();
        long now = ctx.now();
        db.transaction(c -> {
            if (limit >= 0 && repo.withdrawn(c, g.id(), charId, day).gold() + amount > limit) return -2L;
            long bal = repo.treasuryTake(c, g.id(), amount);
            if (bal < 0) return -1L;
            repo.addWithdrawn(c, g.id(), charId, day, 0, amount);
            repo.log(c, g.id(), now, "gold_out", p.getName(), null, amount, null);
            return bal;
        }).whenComplete((bal, err) -> ctx.plugin().sync(() -> {
            ops.end(p.getUniqueId());
            if (err != null || bal == null || bal < 0) {
                if (err != null) ctx.plugin().getLogger().log(Level.WARNING, "[social] treasury withdrawal failed", err);
                if (p.isOnline()) fail(p, err != null ? "social.guild.err.failed"
                        : bal == -2L ? "social.guild.err.treasury_limit" : "social.guild.err.treasury_funds", Text.ph("left", Formats.integer(0)));
                return;
            }
            g.treasury(bal);
            noteWithdrawn(charId, day, 0, amount);
            refundGold(p, account, charId, amount, "social.guild.mail.treasury_out");
            if (p.isOnline()) {
                SocialContext.success(p);
                SocialContext.send(p, "social.guild.treasury_out", Text.ph("amount", Formats.integer(amount)), Text.ph("balance", Formats.integer(bal)));
            }
            fire(g);
            if (after != null && p.isOnline()) after.run();
        }));
    }

    /**
     * Gold to a character without income events: into the wallet when that character is active (overflow and
     * absence go to the account mailbox).
     */
    private void refundGold(Player p, UUID account, long charId, long amount, String mailKey) {
        PlayerSession s = p != null && p.isOnline() ? ctx.active(p) : null;
        long rest = amount;
        if (s != null && s.character().id() == charId) {
            rest = Funds.give(s, amount);
            s.character().data().markDirty();
            ctx.plugin().profiles().saveNow(s);
        }
        if (rest > 0) {
            long r = rest;
            ctx.plugin().services().find(MailService.class).ifPresentOrElse(mail -> mail.send(account, MailRepository.Kind.SYSTEM,
                    Messages.get("social.guild.mail.sender"), Messages.get(mailKey + ".subject"),
                    Messages.get(mailKey + ".body", Text.ph("amount", Formats.integer(r))), List.of(), Currency.GOLD, r),
                    () -> ctx.plugin().getLogger().severe("[social] no mail service; " + r + " gold for " + account + " could not be delivered"));
        }
    }

    private void noteWithdrawn(long charId, int day, int items, long gold) {
        rollDay();
        if (day != withdrawnDay) return;
        GuildRepository.Withdrawn w = withdrawn.getOrDefault(charId, GuildRepository.Withdrawn.NONE);
        withdrawn.put(charId, new GuildRepository.Withdrawn(w.items() + items, w.gold() + gold));
    }

    private void rollDay() {
        int day = ctx.config().clock().day(ctx.now());
        if (day != withdrawnDay) {
            withdrawn.clear();
            withdrawnDay = day;
        }
    }

    // ------------------------------------------------------------------ bank

    /** Loads the bank of the player's guild (once) and runs {@code then} on the main thread. */
    public void withBank(Player p, Consumer<GuildBank> then) {
        Actor a = actor(p, GuildPermission.BANK_VIEW);
        if (a == null) return;
        long id = a.guild().id();
        GuildBank cached = banks.get(id);
        if (cached != null) {
            then.accept(cached);
            return;
        }
        List<Runnable> waiting = bankLoading.get(id);
        Runnable r = () -> {
            GuildBank b = banks.get(id);
            if (b != null && p.isOnline()) then.accept(b);
        };
        if (waiting != null) {
            waiting.add(r);
            return;
        }
        List<Runnable> list = new ArrayList<>();
        list.add(r);
        bankLoading.put(id, list);
        db.transaction(c -> repo.bank(c, id)).whenComplete((rows, err) -> ctx.plugin().sync(() -> {
            List<Runnable> run = bankLoading.remove(id);
            if (err != null || !guilds.containsKey(id)) {
                if (err != null) ctx.plugin().getLogger().log(Level.WARNING, "[social] guild bank load failed", err);
                if (p.isOnline()) fail(p, "social.guild.err.failed");
                return;
            }
            GuildBank b = new GuildBank(id);
            b.load(rows);
            banks.put(id, b);
            if (run != null) for (Runnable x : run) x.run();
        }));
    }

    /** Why an inventory stack cannot go into the guild bank (lang key), or null. */
    public String bankRefusal(ItemStack item) {
        if (item == null || item.isEmpty()) return "social.guild.bank.refuse.nothing";
        ItemService items = ctx.items();
        if (items != null && !items.isTradeable(item)) return "social.guild.bank.refuse.untradeable";
        if (gg.resona.social.common.Icons.isMenuItem(item)) return "social.guild.bank.refuse.nothing";
        return null;
    }

    /** Deposits the stack in inventory slot {@code invSlot} ({@code one} = a single item of it). */
    public void bankDeposit(Player p, int tab, int invSlot, ItemStack expected, boolean one, Runnable after) {
        Actor a = actor(p, GuildPermission.BANK_DEPOSIT);
        if (a == null) return;
        Guild g = a.guild();
        GuildBank bank = banks.get(g.id());
        if (bank == null) return;
        if (tab < 0 || tab >= bankTabs(g)) {
            fail(p, "social.guild.bank.refuse.tab_locked");
            return;
        }
        if (invSlot < 0 || invSlot > 35) return;
        PlayerInventory inv = p.getInventory();
        ItemStack cur = inv.getItem(invSlot);
        if (cur == null || !cur.isSimilar(expected) || cur.getAmount() != expected.getAmount()) return;
        String why = bankRefusal(cur);
        if (why != null) {
            fail(p, why);
            return;
        }
        int amount = one ? 1 : cur.getAmount();
        ItemStack moving = cur.clone();
        moving.setAmount(amount);
        GuildBank.Slot merge = bank.mergeTarget(tab, moving);
        int slot = merge != null ? merge.slot() : bank.firstEmpty(tab);
        if (slot < 0) {
            fail(p, "social.guild.bank.refuse.full");
            return;
        }
        if (!ops.begin(p.getUniqueId())) return;
        if (!bank.lock(tab, slot)) {
            ops.end(p.getUniqueId());
            return;
        }
        PlayerSession s = a.session();
        if (amount < cur.getAmount()) {
            ItemStack rest = cur.clone();
            rest.setAmount(cur.getAmount() - amount);
            inv.setItem(invSlot, rest);
        } else {
            inv.setItem(invSlot, null);
        }
        ItemService items = ctx.items();
        if (items != null) items.inventoryChanged(p);
        ItemStack stored;
        if (merge != null) {
            stored = merge.item().clone();
            stored.setAmount(stored.getAmount() + moving.getAmount());
        } else {
            stored = moving.clone();
        }
        byte[] bytes = ItemCodec.encode(stored);
        long now = ctx.now();
        int version = merge == null ? 0 : merge.version();
        UUID account = s.account().uuid();
        long charId = s.character().id();
        String label = Text.plain(gg.resona.social.common.Icons.name(moving)) + " x" + moving.getAmount();
        ctx.plugin().profiles().saveNow(s).thenCompose(x -> db.transaction(c -> {
            boolean ok = merge != null ? repo.bankUpdate(c, g.id(), tab, slot, version, bytes, now) : repo.bankInsert(c, g.id(), tab, slot, bytes, now);
            if (!ok) throw new SQLException("guild bank slot changed concurrently");
            repo.log(c, g.id(), now, "bank_in", p.getName(), label, moving.getAmount(), "tab " + (tab + 1));
            return true;
        })).whenComplete((ok, err) -> ctx.plugin().sync(() -> {
            ops.end(p.getUniqueId());
            bank.unlock(tab, slot);
            if (err != null) {
                ctx.plugin().getLogger().log(Level.WARNING, "[social] guild bank deposit failed for " + p.getName() + "; returning the item", err);
                giveBack(p, account, charId, List.of(moving));
                if (p.isOnline()) fail(p, "social.guild.err.failed");
            } else {
                bank.put(new GuildBank.Slot(tab, slot, stored, merge == null ? 0 : version + 1));
                if (p.isOnline()) p.playSound(net.kyori.adventure.sound.Sound.sound(org.bukkit.Sound.ITEM_BUNDLE_INSERT,
                        net.kyori.adventure.sound.Sound.Source.MASTER, 0.6f, 1.0f));
            }
            if (after != null && p.isOnline()) after.run();
        }));
    }

    public void bankWithdraw(Player p, int tab, int slot, boolean one, Runnable after) {
        Actor a = actor(p, GuildPermission.BANK_WITHDRAW);
        if (a == null) return;
        Guild g = a.guild();
        GuildBank bank = banks.get(g.id());
        if (bank == null || bank.busy(tab, slot)) return;
        GuildBank.Slot st = bank.get(tab, slot);
        if (st == null) return;
        if (st.item() == null) {
            fail(p, "social.guild.bank.refuse.damaged");
            return;
        }
        GuildMember m = a.member();
        int allowance = bankItemsLeft(g, m);
        if (allowance <= 0) {
            fail(p, "social.guild.bank.refuse.limit");
            return;
        }
        // the daily limit counts items, so a full stack is cut down to what is left of today's allowance
        int take = GuildBank.withdrawAmount(st.item().getAmount(), one, allowance);
        ItemStack out = st.item().clone();
        out.setAmount(take);
        if (!gg.resona.economy.common.InventorySpace.fits(p.getInventory(), List.of(out))) {
            fail(p, "social.guild.bank.refuse.no_space");
            return;
        }
        if (!ops.begin(p.getUniqueId())) return;
        bank.lock(tab, slot);
        byte[] rest;
        ItemStack left = null;
        if (take < st.item().getAmount()) {
            left = st.item().clone();
            left.setAmount(st.item().getAmount() - take);
            rest = ItemCodec.encode(left);
        } else {
            rest = null;
        }
        ItemStack leftFinal = left;
        int limit = g.ranks().get(m.rank()).bankItemsPerDay();
        int day = ctx.config().clock().day(ctx.now());
        long charId = m.charId();
        UUID account = a.session().account().uuid();
        long now = ctx.now();
        int version = st.version();
        String label = Text.plain(gg.resona.social.common.Icons.name(out)) + " x" + take;
        db.transaction(c -> {
            if (limit >= 0 && repo.withdrawn(c, g.id(), charId, day).items() + take > limit) return 2;
            boolean ok = rest == null ? repo.bankDelete(c, g.id(), tab, slot, version) : repo.bankUpdate(c, g.id(), tab, slot, version, rest, now);
            if (!ok) return 1;
            repo.addWithdrawn(c, g.id(), charId, day, take, 0);
            repo.log(c, g.id(), now, "bank_out", p.getName(), label, take, "tab " + (tab + 1));
            return 0;
        }).whenComplete((res, err) -> ctx.plugin().sync(() -> {
            ops.end(p.getUniqueId());
            bank.unlock(tab, slot);
            if (err != null || res == null || res != 0) {
                if (err != null) ctx.plugin().getLogger().log(Level.WARNING, "[social] guild bank withdrawal failed", err);
                if (p.isOnline()) fail(p, res != null && res == 2 ? "social.guild.bank.refuse.limit"
                        : res != null && res == 1 ? "social.guild.bank.refuse.changed" : "social.guild.err.failed");
                if (res != null && res == 1) reloadBank(g.id());
                if (after != null && p.isOnline()) after.run();
                return;
            }
            if (leftFinal == null) bank.remove(tab, slot);
            else bank.put(new GuildBank.Slot(tab, slot, leftFinal, version + 1));
            noteWithdrawn(charId, day, take, 0);
            giveBack(p, account, charId, List.of(out));
            if (p.isOnline()) p.playSound(net.kyori.adventure.sound.Sound.sound(org.bukkit.Sound.ITEM_BUNDLE_REMOVE_ONE,
                    net.kyori.adventure.sound.Sound.Source.MASTER, 0.6f, 1.0f));
            if (after != null && p.isOnline()) after.run();
        }));
    }

    private void reloadBank(long guildId) {
        db.transaction(c -> repo.bank(c, guildId)).whenComplete((rows, err) -> ctx.plugin().sync(() -> {
            GuildBank b = banks.get(guildId);
            if (err == null && b != null) b.load(rows);
        }));
    }

    /** Items to a character: inventory when that character is active, else (and for overflow) the account mailbox. */
    private void giveBack(Player p, UUID account, long charId, List<ItemStack> stacks) {
        PlayerSession s = p != null && p.isOnline() ? ctx.active(p) : null;
        ItemService items = ctx.items();
        if (s != null && s.character().id() == charId && items != null) {
            items.give(p, stacks.toArray(ItemStack[]::new));
            ctx.plugin().profiles().saveNow(s);
            return;
        }
        ctx.plugin().services().find(MailService.class).ifPresentOrElse(mail -> mail.send(account, MailRepository.Kind.SYSTEM,
                Messages.get("social.guild.mail.sender"), Messages.get("social.guild.mail.items.subject"),
                Messages.get("social.guild.mail.items.body"), stacks, null, 0),
                () -> {
                    StringBuilder sb = new StringBuilder();
                    for (ItemStack it : stacks) sb.append(ItemCodec.toBase64(it)).append(' ');
                    ctx.plugin().getLogger().severe("[social] no mail service; items for " + account + " lost: " + sb);
                });
    }

    // ------------------------------------------------------------------ logs

    public void logs(Player p, Consumer<List<GuildRepository.LogRow>> then) {
        Actor a = actor(p, GuildPermission.VIEW_LOGS);
        if (a == null) return;
        long id = a.guild().id();
        db.transaction(c -> repo.logs(c, id, LOG_PAGE)).whenComplete((rows, err) -> ctx.plugin().sync(() -> {
            if (err != null) {
                ctx.plugin().getLogger().log(Level.WARNING, "[social] guild log load failed", err);
                if (p.isOnline()) fail(p, "social.guild.err.failed");
                return;
            }
            if (p.isOnline()) then.accept(rows);
        }));
    }

    // ------------------------------------------------------------------ activity, levels, goals

    public void activity(RpgActivityEvent e) {
        Player p = e.player();
        PlayerSession s = ctx.active(p);
        if (s == null) return;
        Guild g = byChar.get(s.character().id());
        if (g == null) return;
        GuildMember m = g.member(s.character().id()).orElse(null);
        if (m == null) return;
        long now = ctx.now();
        int week = ctx.config().clock().week(now);
        ensureGoals(g, week);
        GuildXpRules rules = ctx.config().guild().xp();
        GuildXpRules.Gain gain = rules.gain(e.activity(), e.key(), e.amount(), e.context());
        if (gain != null) {
            SocialCharData data = s.get(SocialContext.CHAR);
            int day = ctx.config().clock().day(now);
            if (data.guildDay != day) {
                data.guildDay = day;
                data.guildEarned.clear();
            }
            long earned = data.guildEarned.getOrDefault(gain.category(), 0L);
            long xp = rules.capped(gain.category(), earned, gain.amount());
            if (xp > 0) {
                data.guildEarned.put(gain.category(), earned + xp);
                s.character().data().markDirty();
                m.contribute(xp, week);
                dirtyMembers.add(m.charId());
                addXp(g, xp);
            }
        }
        for (Guild.Goal goal : g.goals()) {
            if (goal.completed() || !goal.def().matches(e.activity(), e.key(), e.context())) continue;
            long next = Math.min(goal.def().target(), goal.progress() + goal.def().units(e.amount()));
            goal.progress(next);
            dirtyGoals.add(g.id());
            if (next >= goal.def().target()) completeGoal(g, goal);
        }
    }

    private void addXp(Guild g, long amount) {
        int before = g.level();
        GuildLevels.Progress pr = levels().add(g.level(), g.xp(), amount);
        g.level(pr.level(), pr.xp());
        dirtyGuilds.add(g.id());
        if (pr.level() > before) {
            broadcast(g, "social.guild.level_up", -1, Text.ph("level", pr.level()));
            long now = ctx.now();
            int lvl = pr.level();
            db.transaction(c -> {
                repo.log(c, g.id(), now, "level", null, null, lvl, null);
                return null;
            });
            for (GuildPerkDef perk : perks()) {
                if (perk.level() > before && perk.level() <= pr.level()) {
                    broadcast(g, "social.guild.perk_unlocked", -1, Text.ph("perk", perk.name()), Text.ph("desc", perk.description()));
                }
            }
            for (Player m : onlineMembers(g)) {
                PlayerSession ms = ctx.active(m);
                if (ms != null) ctx.plugin().stats().markDirty(ms);
                ctx.toast(m, Toast.Kind.LEVEL, null, "social.guild.toast.level_up", Text.ph("guild", g.name()), Text.ph("level", pr.level()));
            }
            fire(g);
        }
    }

    private void completeGoal(Guild g, Guild.Goal goal) {
        goal.complete();
        GuildGoalDef d = goal.def();
        long max = ctx.config().guild().treasuryMax();
        long gold = Math.max(0, Math.min(d.rewardTreasury(), max - g.treasury()));
        broadcast(g, "social.guild.goal_done", -1, Text.ph("goal", d.name()), Text.ph("xp", Formats.integer(d.rewardXp())),
                Text.ph("coins", Formats.integer(gold)));
        for (Player m : onlineMembers(g)) ctx.toast(m, Toast.Kind.ACHIEVE, null, "social.guild.toast.goal_done", Text.ph("goal", d.name()));
        long now = ctx.now();
        int week = g.goalWeek();
        long progress = goal.progress();
        db.transaction(c -> {
            repo.saveGoal(c, g.id(), week, d.id(), progress, true);
            long bal = gold > 0 ? repo.treasuryAdd(c, g.id(), gold, max) : repo.treasury(c, g.id());
            repo.log(c, g.id(), now, "goal", null, d.name(), gold, d.id());
            return bal;
        }).whenComplete((bal, err) -> ctx.plugin().sync(() -> {
            if (err != null) ctx.plugin().getLogger().log(Level.WARNING, "[social] guild goal reward failed", err);
            else if (bal != null && bal >= 0 && guilds.containsKey(g.id())) g.treasury(bal);
            fire(g);
        }));
        if (d.rewardXp() > 0) addXp(g, d.rewardXp());
    }

    /** Rolls the weekly goals when the reset week changed. */
    public void ensureGoals(Guild g, int week) {
        if (g.goalWeek() == week) return;
        restoreGoals(g, week, List.of());
        dirtyGoals.add(g.id());
    }

    private void restoreGoals(Guild g, int week, List<GuildRepository.GoalRow> rows) {
        List<GuildGoalDef> pool = new ArrayList<>(goalDefs.all());
        List<GuildGoalDef> picked;
        if (!rows.isEmpty()) {
            picked = new ArrayList<>();
            for (GuildRepository.GoalRow r : rows) goalDefs.find(r.goalId()).ifPresent(picked::add);
        } else {
            picked = GoalPicker.pick(pool, g.id(), week, g.level(), ctx.config().guild().weeklyGoals());
        }
        List<Guild.Goal> out = new ArrayList<>();
        for (GuildGoalDef d : picked) {
            GuildRepository.GoalRow row = rows.stream().filter(r -> r.goalId().equals(d.id())).findFirst().orElse(null);
            out.add(new Guild.Goal(d, row == null ? 0 : Math.min(row.progress(), d.target()), row != null && row.completed()));
        }
        g.goals(week, out);
    }

    /** Content reload: goal objects follow the new definitions, keeping progress. */
    public void contentReloaded() {
        for (Guild g : guilds.values()) {
            List<GuildRepository.GoalRow> rows = new ArrayList<>();
            for (Guild.Goal goal : g.goals()) rows.add(new GuildRepository.GoalRow(goal.def().id(), goal.progress(), goal.completed()));
            if (g.goalWeek() == Integer.MIN_VALUE) continue;
            if (rows.isEmpty()) continue;
            restoreGoals(g, g.goalWeek(), rows);
        }
        for (Player p : Bukkit.getOnlinePlayers()) {
            PlayerSession s = ctx.active(p);
            if (s != null && byChar.containsKey(s.character().id())) ctx.plugin().stats().markDirty(s);
        }
    }

    // ------------------------------------------------------------------ sessions

    public void characterLoaded(Player p, PlayerSession s) {
        long charId = s.character().id();
        Guild g = byChar.get(charId);
        SocialCharData data = s.get(SocialContext.CHAR);
        if (g == null) {
            online.remove(p.getUniqueId());
            if (data.lastGuild != 0) {
                SocialContext.send(p, "social.guild.removed_notice", Text.ph("guild", data.lastGuildName));
                forget(s);
            }
            return;
        }
        online.put(p.getUniqueId(), g.id());
        onlineChars.put(charId, p.getUniqueId());
        g.member(charId).ifPresent(m -> {
            m.seen(p.getName(), s.classId(), s.level(), ctx.now());
            dirtyMembers.add(charId);
        });
        remember(s, g);
        ensureGoals(g, week());
        showMotd(p, g);
        fire(g);
    }

    public void characterUnloaded(Player p, PlayerSession s) {
        online.remove(p.getUniqueId());
        invites.forget(p.getUniqueId());
        if (!s.hasCharacter()) return;
        long charId = s.character().id();
        onlineChars.remove(charId);
        Guild g = byChar.get(charId);
        if (g == null) return;
        g.member(charId).ifPresent(m -> {
            m.seen(p.getName(), s.classId(), s.level(), ctx.now());
            dirtyMembers.add(charId);
        });
        fire(g);
    }

    /** Level changes etc. of an online member (cheap; written with the next flush). */
    public void touch(Player p) {
        PlayerSession s = ctx.active(p);
        if (s == null) return;
        Guild g = byChar.get(s.character().id());
        if (g == null) return;
        g.member(s.character().id()).ifPresent(m -> {
            if (m.level() != s.level() || !java.util.Objects.equals(m.classId(), s.classId())) {
                m.seen(p.getName(), s.classId(), s.level(), ctx.now());
                dirtyMembers.add(m.charId());
            }
        });
    }

    private void remember(PlayerSession s, Guild g) {
        SocialCharData d = s.get(SocialContext.CHAR);
        if (d.lastGuild != g.id() || !g.name().equals(d.lastGuildName)) {
            d.lastGuild = g.id();
            d.lastGuildName = g.name();
            s.character().data().markDirty();
        }
    }

    private void forget(PlayerSession s) {
        SocialCharData d = s.get(SocialContext.CHAR);
        d.lastGuild = 0;
        d.lastGuildName = "";
        s.character().data().markDirty();
    }

    // ------------------------------------------------------------------ housekeeping

    /** Writes dirty levels, member rows and goal progress. */
    public void flush() {
        if (dirtyGuilds.isEmpty() && dirtyMembers.isEmpty() && dirtyGoals.isEmpty()) return;
        record LevelRow(long id, int level, long xp) {
        }
        record GoalRow(long guild, int week, String id, long progress, boolean done) {
        }
        List<LevelRow> lv = new ArrayList<>();
        for (long id : dirtyGuilds) {
            Guild g = guilds.get(id);
            if (g != null) lv.add(new LevelRow(id, g.level(), g.xp()));
        }
        List<GuildMember> ms = new ArrayList<>();
        for (long c : dirtyMembers) {
            Guild g = byChar.get(c);
            if (g != null) g.member(c).ifPresent(ms::add);
        }
        List<GoalRow> gs = new ArrayList<>();
        for (long id : dirtyGoals) {
            Guild g = guilds.get(id);
            if (g == null) continue;
            for (Guild.Goal goal : g.goals()) gs.add(new GoalRow(id, g.goalWeek(), goal.def().id(), goal.progress(), goal.completed()));
        }
        dirtyGuilds.clear();
        dirtyMembers.clear();
        dirtyGoals.clear();
        // member snapshots are taken now (main thread) so the DB thread never reads live objects
        List<GuildMember> snap = new ArrayList<>();
        for (GuildMember m : ms) snap.add(new GuildMember(m.charId(), m.account(), m.name(), m.classId(), m.level(), m.rank(), m.joinedAt(),
                m.contribution(), m.weekContributionRaw(), m.weekIndex(), m.lastSeen()));
        db.transaction(c -> {
            for (LevelRow r : lv) repo.saveLevel(c, r.id(), r.level(), r.xp());
            for (GuildMember m : snap) repo.saveMember(c, m);
            for (GoalRow r : gs) repo.saveGoal(c, r.guild(), r.week(), r.id(), r.progress(), r.done());
            return null;
        }).whenComplete((x, err) -> {
            if (err != null) ctx.plugin().getLogger().log(Level.WARNING, "[social] guild flush failed; retrying with the next flush", err);
            if (err != null) ctx.plugin().sync(() -> {
                for (LevelRow r : lv) dirtyGuilds.add(r.id());
                for (GuildMember m : snap) dirtyMembers.add(m.charId());
                for (GoalRow r : gs) dirtyGoals.add(r.guild());
            });
        });
    }

    /** Once a minute: weekly goal roll-over, expired invites. */
    public void minute() {
        long now = ctx.now();
        invites.purge(now);
        int week = ctx.config().clock().week(now);
        for (Guild g : guilds.values()) ensureGoals(g, week);
        rollDay();
    }

    /** Hourly: drop old logs, withdrawals and goal rows; remove deleted characters. */
    public void hourly() {
        long now = ctx.now();
        long logBefore = now - ctx.config().guild().logDays() * 86_400_000L;
        int day = ctx.config().clock().day(now);
        int week = ctx.config().clock().week(now);
        db.transaction(c -> {
            repo.purgeLogs(c, logBefore);
            repo.purgeWithdrawals(c, day - 1);
            repo.purgeGoals(c, week - 8);
            return repo.pruneDeleted(c);
        }).whenComplete((removed, err) -> ctx.plugin().sync(() -> {
            if (err != null) {
                ctx.plugin().getLogger().log(Level.WARNING, "[social] guild housekeeping failed", err);
                return;
            }
            for (GuildRepository.Removed r : removed) {
                Guild g = guilds.get(r.guildId());
                if (g == null) continue;
                g.remove(r.charId());
                byChar.remove(r.charId(), g);
                dirtyMembers.remove(r.charId());
                repairMaster(g, "character deleted");
                if (guilds.containsKey(g.id())) fire(g);
            }
        }));
    }

    public void shutdown() {
        flush();
    }

    // ------------------------------------------------------------------ helpers

    public static Component rankName(GuildRank r) {
        return Messages.get("social.guild.rank." + r.id());
    }

    /** Message to every online member except {@code exceptChar}. */
    public void broadcast(Guild g, String key, long exceptChar, TagResolver... r) {
        Component c = Messages.get(key, r);
        for (GuildMember m : g.members()) {
            if (m.charId() == exceptChar) continue;
            Player p = onlinePlayer(m.charId());
            if (p != null) p.sendMessage(c);
        }
    }

    private void fire(Guild g) {
        for (Events e : listeners) e.changed(g);
    }

    private static void fail(Player p, String key, TagResolver... r) {
        SocialContext.send(p, key, r);
        SocialContext.deny(p);
    }
}
