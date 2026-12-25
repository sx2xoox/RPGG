package gg.resona.duel;

import gg.resona.ResonaPlugin;
import gg.resona.combat.CombatService;
import gg.resona.combat.event.CombatKillEvent;
import gg.resona.combat.event.RpgDamageEvent;
import gg.resona.core.event.CharacterUnloadEvent;
import gg.resona.core.module.RpgModule;
import gg.resona.item.ItemService;
import gg.resona.mob.MobService;
import gg.resona.npc.DialogueService;
import gg.resona.npc.NpcService;
import gg.resona.npc.hook.ActionHook;
import gg.resona.npc.hook.NpcContext;
import gg.resona.zone.ZoneService;
import com.mojang.brigadier.arguments.StringArgumentType;
import io.papermc.paper.command.brigadier.Commands;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.scheduler.BukkitTask;

import java.util.Map;

/** The six duelists: challenged by talking to them, fought alone (docs/modules/region_bosses.md). */
public final class DuelModule implements RpgModule, Listener {
    private static final String ACTION = "duel";

    private DuelService duels;
    private DialogueService dialogue;
    private BukkitTask task;

    @Override
    public String id() {
        return "duel";
    }

    @Override
    public void enable(ResonaPlugin plugin) {
        var sv = plugin.services();
        CombatService combat = sv.find(CombatService.class).orElse(null);
        MobService mobs = sv.find(MobService.class).orElse(null);
        NpcService npcs = sv.find(NpcService.class).orElse(null);
        ZoneService zones = sv.find(ZoneService.class).orElse(null);
        dialogue = sv.find(DialogueService.class).orElse(null);
        if (combat == null || mobs == null || npcs == null || zones == null || dialogue == null) {
            plugin.getLogger().warning("[duel] combat, mob, npc or zone module missing: no duels");
            return;
        }
        duels = new DuelService(plugin, mobs, npcs, dialogue, zones, combat);
        duels.lines(plugin.moduleConfig(id()));
        dialogue.registerAction(ACTION, new ActionHook() {
            @Override
            public boolean open(Player player, NpcContext context, Map<String, String> args, Runnable back) {
                return duels.challenge(player, args.getOrDefault("id", ""));
            }

            @Override
            public String validate(Map<String, String> args) {
                return DuelRules.SIX.contains(args.getOrDefault("id", "")) ? null : "unknown duelist '" + args.get("id") + "'";
            }
        });
        sv.find(ItemService.class).ifPresent(i -> i.setPotionBan(p -> duels.fighting(p) ? "duel.no_potions" : null));
        combat.healRule(duels::mayHeal);
        Bukkit.getPluginManager().registerEvents(this, plugin);
        task = Bukkit.getScheduler().runTaskTimer(plugin, duels::tick, 40L, 20L);
        sv.register(DuelService.class, duels);
        plugin.commands().register(Commands.literal("rpgduel")
                .requires(s -> s.getSender().hasPermission("resona.admin"))
                .then(Commands.argument("duelist", StringArgumentType.word())
                        .suggests((c, b) -> {
                            DuelRules.SIX.forEach(b::suggest);
                            return b.buildFuture();
                        })
                        .executes(c -> c.getSource().getExecutor() instanceof Player p
                                && duels.challenge(p, StringArgumentType.getString(c, "duelist")) ? 1 : 0))
                .build(), "RESONA 결투 관리: 대화 없이 결투 시작");
    }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.HIGHEST)
    public void onDamage(RpgDamageEvent e) {
        duels.onDamage(e);
    }

    @EventHandler
    public void onKill(CombatKillEvent e) {
        duels.onKill(e.victim().uuid());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onQuit(PlayerQuitEvent e) {
        duels.onQuit(e.getPlayer());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onUnload(CharacterUnloadEvent e) {
        if (e.session().player() != null) duels.onQuit(e.session().player());
    }

    @Override
    public void reload(ResonaPlugin plugin) {
        if (duels != null) duels.lines(plugin.moduleConfig(id()));
    }

    @Override
    public void disable(ResonaPlugin plugin) {
        if (task != null) task.cancel();
        HandlerList.unregisterAll(this);
        if (duels == null) return;
        duels.stop();
        dialogue.unregisterAction(ACTION);
        plugin.services().find(ItemService.class).ifPresent(i -> i.setPotionBan(null));
        plugin.services().find(CombatService.class).ifPresent(c -> c.healRule(null));
        duels = null;
    }
}
