package gg.resona.social.party;

import gg.resona.ResonaPlugin;
import gg.resona.clazz.AllyRule;
import gg.resona.clazz.SkillService;
import gg.resona.combat.CombatService;
import gg.resona.combat.hook.PvpRule;
import gg.resona.item.ItemService;
import gg.resona.item.LootOwnershipHook;
import gg.resona.mob.MobService;
import gg.resona.mob.hook.RewardPolicy;
import gg.resona.profile.PlayerSession;
import gg.resona.quest.QuestService;
import gg.resona.quest.api.PartyHook;
import gg.resona.social.PartyService;
import gg.resona.social.common.SocialContext;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiPredicate;

/**
 * Hooks the party into the other modules:
 * <ul>
 *   <li>mob {@link RewardPolicy}: kill XP split with nearby members ({@link PartyXp}); loot rolls stay personal.</li>
 *   <li>quest {@link PartyHook}: shared kill credit (the quest module filters distance).</li>
 *   <li>item {@link LootOwnershipHook}: a member may pick up another member's personal drop only once the owner has
 *       left it behind (offline, dead, other world or farther than {@code party.loot.release-distance}).</li>
 *   <li>combat {@link PvpRule} + skill {@link AllyRule}: no friendly fire inside a party (and guild, see
 *       {@code guild.friendly-fire}); party and guild members count as allies for heals and buffs.</li>
 * </ul>
 */
public final class PartyRules {

    private final ResonaPlugin plugin;
    private final SocialContext ctx;
    private final PartyService parties;
    private final BiPredicate<UUID, UUID> sameGuild;
    private final PvpRule pvp;
    private final AllyRule ally;
    private final List<String> wired = new ArrayList<>();

    public PartyRules(SocialContext ctx, PartyService parties, BiPredicate<UUID, UUID> sameGuild) {
        this.ctx = ctx;
        this.plugin = ctx.plugin();
        this.parties = parties;
        this.sameGuild = sameGuild;
        this.pvp = (attacker, victim) -> !friendly(attacker, victim);
        this.ally = (caster, other) -> parties.sameParty(caster.getUniqueId(), other.getUniqueId())
                || (ctx.config().guild().skillAllies() && sameGuild.test(caster.getUniqueId(), other.getUniqueId()));
    }

    /** Whether the pair is protected from each other's damage. */
    private boolean friendly(Player a, Player b) {
        if (a == null || b == null || a.equals(b)) return false;
        if (!ctx.config().party().friendlyFire() && parties.sameParty(a.getUniqueId(), b.getUniqueId())) return true;
        return !ctx.config().guild().friendlyFire() && sameGuild.test(a.getUniqueId(), b.getUniqueId());
    }

    public List<String> wire() {
        plugin.services().find(MobService.class).ifPresent(m -> {
            m.rewardPolicy(this::recipients);
            wired.add("mob");
        });
        plugin.services().find(QuestService.class).ifPresent(q -> {
            q.setPartyHook((PartyHook) parties::onlineMembers);
            wired.add("quest");
        });
        plugin.services().find(ItemService.class).ifPresent(i -> {
            i.setLootOwnershipHook(this::canPickUp);
            wired.add("item");
        });
        plugin.services().find(CombatService.class).ifPresent(c -> {
            c.addPvpRule(pvp);
            wired.add("combat");
        });
        plugin.services().find(SkillService.class).ifPresent(s -> {
            s.addAllyRule(ally);
            wired.add("clazz");
        });
        return List.copyOf(wired);
    }

    public void unwire() {
        plugin.services().find(MobService.class).ifPresent(m -> m.rewardPolicy(null));
        plugin.services().find(QuestService.class).ifPresent(q -> q.setPartyHook(null));
        plugin.services().find(ItemService.class).ifPresent(i -> i.setLootOwnershipHook(null));
        plugin.services().find(CombatService.class).ifPresent(c -> c.removePvpRule(pvp));
        plugin.services().find(SkillService.class).ifPresent(s -> s.removeAllyRule(ally));
    }

    // ------------------------------------------------------------------ XP

    /** Mob kill recipients: solo players keep full credit, party groups split via {@link PartyXp}. */
    List<RewardPolicy.Share> recipients(Player killer, List<Player> credited) {
        Map<UUID, RewardPolicy.Share> out = new LinkedHashMap<>();
        Map<Long, List<Player>> groups = new LinkedHashMap<>();
        for (Player p : credited) {
            Party party = parties.party(p).orElse(null);
            if (party == null) out.put(p.getUniqueId(), new RewardPolicy.Share(p, 1.0, true));
            else groups.computeIfAbsent(party.id(), k -> new ArrayList<>()).add(p);
        }
        double radius = ctx.config().party().xpRadius();
        double r2 = radius * radius;
        for (Map.Entry<Long, List<Player>> g : groups.entrySet()) {
            Party party = parties.byId(g.getKey()).orElse(null);
            List<Player> fighters = g.getValue();
            List<PartyXp.Candidate<UUID>> cands = new ArrayList<>();
            Map<UUID, Player> players = new LinkedHashMap<>();
            for (Player f : fighters) {
                PlayerSession s = ctx.active(f);
                cands.add(new PartyXp.Candidate<>(f.getUniqueId(), s == null ? 1 : s.level(), true));
                players.put(f.getUniqueId(), f);
            }
            if (party != null) {
                for (UUID u : party.onlineMembers()) {
                    if (players.containsKey(u)) continue;
                    Player m = Bukkit.getPlayer(u);
                    PlayerSession s = ctx.active(m);
                    if (m == null || s == null || s.isDead() || !near(m, fighters, r2)) continue;
                    cands.add(new PartyXp.Candidate<>(u, s.level(), false));
                    players.put(u, m);
                }
            }
            Map<UUID, PartyXp.Share> split = PartyXp.split(cands, ctx.config().party().bonusPerMember(), ctx.config().party().maxLevelGap());
            for (Map.Entry<UUID, PartyXp.Share> e : split.entrySet()) {
                out.put(e.getKey(), new RewardPolicy.Share(players.get(e.getKey()), e.getValue().xpFactor(), e.getValue().loot()));
            }
        }
        // killer first, as the default policy does
        List<RewardPolicy.Share> list = new ArrayList<>(out.size());
        if (killer != null && out.containsKey(killer.getUniqueId())) list.add(out.remove(killer.getUniqueId()));
        list.addAll(out.values());
        return list;
    }

    private static boolean near(Player m, List<Player> fighters, double r2) {
        Location at = m.getLocation();
        for (Player f : fighters) {
            if (f.getWorld() == m.getWorld() && f.getLocation().distanceSquared(at) <= r2) return true;
        }
        return false;
    }

    // ------------------------------------------------------------------ loot

    boolean canPickUp(UUID owner, Player picker) {
        if (!parties.sameParty(owner, picker.getUniqueId())) return false;
        Player o = Bukkit.getPlayer(owner);
        if (o == null || !o.isOnline()) return true;
        PlayerSession os = plugin.sessions().get(o);
        if (os == null || !os.hasCharacter() || os.isDead()) return true;
        if (o.getWorld() != picker.getWorld()) return true;
        double d = ctx.config().party().lootReleaseDistance();
        return d > 0 && o.getLocation().distanceSquared(picker.getLocation()) > d * d;
    }
}
