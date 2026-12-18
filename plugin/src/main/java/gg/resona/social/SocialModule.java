package gg.resona.social;

import gg.resona.ResonaPlugin;
import gg.resona.core.action.ActionRegistry;
import gg.resona.core.content.ContentManager;
import gg.resona.core.content.ContentRegistry;
import gg.resona.core.module.RpgModule;
import gg.resona.core.text.Messages;
import gg.resona.hud.HudService;
import gg.resona.social.command.ChatCommands;
import gg.resona.social.command.FriendCommand;
import gg.resona.social.command.GuildCommand;
import gg.resona.social.command.PartyCommand;
import gg.resona.social.command.SocialAdminCommand;
import gg.resona.social.command.TradeCommand;
import gg.resona.social.common.Icons;
import gg.resona.social.common.SerialWriter;
import gg.resona.social.common.SocialContext;
import gg.resona.social.friend.FriendsMenu;
import gg.resona.social.guild.Guild;
import gg.resona.social.guild.GuildContent;
import gg.resona.social.guild.GuildGoalDef;
import gg.resona.social.guild.GuildPerkDef;
import gg.resona.social.guild.GuildRepository;
import gg.resona.social.guild.menu.GuildUi;
import gg.resona.social.party.Party;
import gg.resona.social.party.PartyFinderMenu;
import gg.resona.social.party.PartyMenu;
import gg.resona.social.party.PartyHud;
import gg.resona.social.party.PartyRules;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.logging.Logger;

/**
 * Parties, guilds, trades, chat channels and friends. Publishes {@link PartyService}, {@link GuildService},
 * {@link TradeService}, {@link ChatService} and {@link FriendService}; wires party XP sharing (mob), shared kill credit
 * (quest), loot release (item), friendly fire (combat) and skill allies (clazz); registers the actions {@code guild},
 * {@code party_finder} and {@code friends}. Format and rules: docs/modules/social.md.
 */
public final class SocialModule implements RpgModule {

    private static final String[] ACTIONS = {"guild", "party_finder", "friends", "party"};

    private SocialContext ctx;
    private SerialWriter writer;
    private Social social;
    private PartyHud hud;
    private PartyRules rules;
    private final List<BukkitTask> tasks = new ArrayList<>();
    private Consumer<Player> barsListener;

    @Override
    public String id() {
        return "social";
    }

    @Override
    public void enable(ResonaPlugin plugin) throws Exception {
        Logger log = plugin.getLogger();
        SocialConfig config = loadConfig(plugin);
        try (InputStream pack = plugin.getResource("pack/resona-pack.zip")) {
            Icons.loadModels(pack, log);
        } catch (IOException e) {
            log.warning("[social] cannot read the bundled resource pack index: " + e);
        }
        plugin.database().migrate(id(), GuildRepository.STEPS);

        warnGoals(plugin, config);
        ctx = new SocialContext(plugin, config);
        writer = new SerialWriter(plugin.database(), log);
        ContentManager cm = plugin.content();
        ContentRegistry<GuildGoalDef> goals = cm.register("guild_goals", GuildContent.goals());
        ContentRegistry<GuildPerkDef> perks = cm.register("guild_perks", GuildContent.perks());

        social = new Social(ctx);
        social.parties = new PartyService(ctx);
        social.guilds = new GuildService(ctx, plugin.database(), writer, goals, perks);
        social.trades = new TradeService(ctx);
        social.chat = new ChatService(ctx, writer);
        social.friends = new FriendService(ctx, writer);
        social.chat.bind(social);
        social.friends.bind(social);
        ctx.blockCheck(social.friends::blocks);

        social.guilds.load(plugin.database());
        social.chat.loadMutes(plugin.database());

        cm.validator(issues -> {
            GuildContent.validate(goals.all(), perks.all(), ctx.config().guild().levels().maxLevel(), ctx.config().guild().weeklyGoals(),
                    Icons.models(), issues);
            social.guilds.contentReloaded();
        });

        plugin.services().register(PartyService.class, social.parties);
        plugin.services().register(GuildService.class, social.guilds);
        plugin.services().register(TradeService.class, social.trades);
        plugin.services().register(ChatService.class, social.chat);
        plugin.services().register(FriendService.class, social.friends);

        hud = new PartyHud(ctx, social.parties);
        social.parties.listen(hud);
        HudService hudService = ctx.hud();
        if (hudService != null) {
            barsListener = hud::reshow;
            hudService.onBarsShown(barsListener);
        }
        social.parties.listen(new PartyService.Events() {
            @Override
            public void changed(Party party) {
                refreshChat(party.members());
            }

            @Override
            public void removed(UUID player, Party party) {
                Player p = Bukkit.getPlayer(player);
                if (p != null) social.chat.refresh(p);
            }

            @Override
            public void disbanded(Party party, Collection<UUID> members) {
                refreshChat(members);
            }
        });
        social.guilds.listen(new GuildService.Events() {
            @Override
            public void changed(Guild guild) {
                for (Player p : social.guilds.onlineMembers(guild)) social.chat.refresh(p);
            }

            @Override
            public void left(Guild guild, long charId) {
                for (Player p : Bukkit.getOnlinePlayers()) {
                    var s = ctx.active(p);
                    if (s != null && s.character().id() == charId) social.chat.refresh(p);
                }
            }
        });

        rules = new PartyRules(ctx, social.parties, social.guilds::sameGuild);
        List<String> wired = rules.wire();
        plugin.stats().register((s, acc) -> {
            if (social != null) social.guilds.contribute(s, acc);
        });

        Bukkit.getPluginManager().registerEvents(new SocialListener(social, hud), plugin);
        tasks.add(Bukkit.getScheduler().runTaskTimer(plugin, hud::tick, 20L, 1L));
        tasks.add(Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            social.parties.tick();
            social.friends.tick();
            social.chat.refreshAll();
        }, 20L, 20L));
        tasks.add(Bukkit.getScheduler().runTaskTimer(plugin, social.trades::tick, 5L, 5L));
        long flush = ctx.config().guild().flushSeconds() * 20L;
        tasks.add(Bukkit.getScheduler().runTaskTimer(plugin, social.guilds::flush, flush, flush));
        tasks.add(Bukkit.getScheduler().runTaskTimer(plugin, social.guilds::minute, 1200L, 1200L));
        tasks.add(Bukkit.getScheduler().runTaskTimer(plugin, social.guilds::hourly, 20L * 300, 20L * 3600));

        new PartyCommand(social).register(plugin.commands());
        new GuildCommand(social).register(plugin.commands());
        new TradeCommand(social).register(plugin.commands());
        new ChatCommands(social).register(plugin.commands());
        new FriendCommand(social).register(plugin.commands());
        new SocialAdminCommand(social).register(plugin.commands());

        ActionRegistry actions = ActionRegistry.of(plugin.services());
        // back-aware: opened from the hub, slot 45 returns to the hub (ActionRegistry.BackHandler)
        actions.register("guild", (ActionRegistry.BackHandler) (p, arg, back) -> {
            if (ctx.active(p) == null) return false;
            GuildUi.open(p, social, back);
            return true;
        }, String::isEmpty, "길드 창 열기 · 길드가 없으면 창설 안내 (guild)");
        actions.register("party_finder", (ActionRegistry.BackHandler) (p, arg, back) -> {
            if (ctx.active(p) == null) return false;
            new PartyFinderMenu(p, social, back).open();
            return true;
        }, String::isEmpty, "파티 찾기 게시판 열기 (party_finder)");
        actions.register("friends", (ActionRegistry.BackHandler) (p, arg, back) -> {
            if (ctx.session(p) == null) return false;
            new FriendsMenu(p, social, back).open();
            return true;
        }, String::isEmpty, "친구 목록 열기 (friends)");
        actions.register("party", (ActionRegistry.BackHandler) (p, arg, back) -> {
            if (ctx.active(p) == null) return false;
            new PartyMenu(p, social, back).open();
            return true;
        }, String::isEmpty, "파티 창 열기 (party)");

        log.info("[social] " + social.guilds.all().size() + " guilds loaded; hooks: " + String.join(", ", wired));
    }

    private void refreshChat(Collection<UUID> members) {
        for (UUID u : members) {
            Player p = Bukkit.getPlayer(u);
            if (p != null) social.chat.refresh(p);
        }
    }

    private SocialConfig loadConfig(ResonaPlugin plugin) {
        Set<String> seen = new HashSet<>();
        return SocialConfig.load(plugin.moduleConfig(id()), w -> {
            if (seen.add(w)) plugin.getLogger().warning("[social] modules/social.yml: " + w);
        });
    }

    /** Party finder goals named in the config need their lang lines. */
    private static void warnGoals(ResonaPlugin plugin, SocialConfig config) {
        for (String g : config.party().goals()) {
            if (!Messages.has("social.party.goal." + g) || !Messages.has("social.party.goal_desc." + g)) {
                plugin.getLogger().warning("[social] party.finder.goals: '" + g + "' has no social.party.goal." + g + " / goal_desc." + g
                        + " in lang/ko_kr; add both lines");
            }
        }
    }

    @Override
    public void reload(ResonaPlugin plugin) {
        if (ctx == null) return;
        SocialConfig config = loadConfig(plugin);
        warnGoals(plugin, config);
        ctx.config(config);
        social.chat.refreshAll();
    }

    @Override
    public void disable(ResonaPlugin plugin) {
        for (BukkitTask t : tasks) t.cancel();
        tasks.clear();
        ActionRegistry actions = ActionRegistry.of(plugin.services());
        for (String a : ACTIONS) actions.unregister(a);
        if (social == null) return;
        social.trades.shutdown();
        social.guilds.shutdown();
        if (writer != null) writer.drain(30);
        if (barsListener != null && ctx.hud() != null) ctx.hud().removeBarsListener(barsListener);
        barsListener = null;
        if (hud != null) hud.shutdown();
        if (rules != null) rules.unwire();
        social.parties.shutdown();
    }
}
