package gg.resona.adventure;

import gg.resona.adventure.event.ActiveEvent;
import gg.resona.adventure.event.EventDirector;
import gg.resona.adventure.fx.Displays;
import gg.resona.adventure.puzzle.PuzzleService;
import gg.resona.adventure.treasure.TreasureService;
import gg.resona.adventure.variant.VariantService;
import gg.resona.combat.Combatant;
import gg.resona.combat.DamageResult;
import gg.resona.combat.event.CombatKillEvent;
import gg.resona.combat.event.RpgPostDamageEvent;
import gg.resona.core.event.Activity;
import gg.resona.core.event.RpgActivityEvent;
import gg.resona.mob.MobView;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

/** Routes combat, clicks and chunk loads to the adventure subsystems. */
final class AdventureListener implements Listener {

    private final Adv adv;
    private final EventDirector events;
    private final TreasureService treasure;
    private final PuzzleService puzzles;
    private final VariantService variants;
    /** Last time each player right-clicked an entity: the client follows a passed entity click with a use-item packet,
     *  which must not unfold or read a held treasure map (clicking a bell, shard or merchant with the map in hand). */
    private final java.util.Map<java.util.UUID, Long> lastEntityClick = new java.util.HashMap<>();

    AdventureListener(Adv adv, EventDirector events, TreasureService treasure, PuzzleService puzzles, VariantService variants) {
        this.adv = adv;
        this.events = events;
        this.treasure = treasure;
        this.puzzles = puzzles;
        this.variants = variants;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDamage(RpgPostDamageEvent e) {
        DamageResult r = e.result();
        if (!r.applied() || r.amount() <= 0) return;
        Combatant atk = r.request().attacker(), tgt = r.request().target();
        if (tgt == null || tgt.entity() == null) return;
        if (tgt.isPlayer() && tgt.entity() instanceof Player p) {
            treasure.onPlayerDamaged(p);
            for (ActiveEvent ev : events.active()) ev.onPlayerDamaged(p);
            return;
        }
        if (atk == null || !atk.isPlayer() || !(atk.entity() instanceof Player p)) return;
        MobView v = adv.mobs().mob(tgt.entity()).orElse(null);
        if (v == null || v.tag() == null) return;
        ActiveEvent ev = events.byTag(v.tag());
        if (ev != null && !ev.done()) ev.onMobDamaged(p, r.amount(), System.currentTimeMillis());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onKill(CombatKillEvent e) {
        Combatant victim = e.victim();
        if (victim == null || victim.isPlayer() || victim.entity() == null) return;
        MobView v = adv.mobs().mob(victim.entity()).orElse(null);
        if (v == null) return;
        long now = System.currentTimeMillis();
        if (v.tag() != null) {
            ActiveEvent ev = events.byTag(v.tag());
            if (ev != null) ev.onMobGone(victim.entity().getUniqueId(), true, now);
        }
        variants.onKill(v, e.contributions(), e.killer());
        Player killer = e.killer();
        if (killer != null && (v.tag() == null || !v.tag().startsWith("adv:"))) treasure.onKill(killer, v);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlayerHurt(EntityDamageEvent e) {
        if (e.getEntity() instanceof Player p && e.getFinalDamage() > 0) {
            treasure.onPlayerDamaged(p);
            for (ActiveEvent ev : events.active()) ev.onPlayerDamaged(p);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onAnyEntityClick(PlayerInteractEntityEvent e) {
        lastEntityClick.put(e.getPlayer().getUniqueId(), System.currentTimeMillis());
    }

    @EventHandler
    public void onQuit(org.bukkit.event.player.PlayerQuitEvent e) {
        lastEntityClick.remove(e.getPlayer().getUniqueId());
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onInteractEntity(PlayerInteractEntityEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;
        Entity target = e.getRightClicked();
        if (!Displays.isOurs(target)) return;
        e.setCancelled(true);
        Player p = e.getPlayer();
        if (adv.session(p) == null) return;
        long now = System.currentTimeMillis();
        String owner = Displays.owner(target);
        if (owner == null) return;
        if (owner.startsWith("adv:")) {
            ActiveEvent ev = events.byTag(owner);
            if (ev != null && !ev.done()) ev.onInteract(p, target, now);
        } else if (owner.startsWith("puz:")) {
            puzzles.onInteract(p, target, now);
        } else if (owner.startsWith("tre:")) {
            treasure.onInteract(p, target);
        }
    }

    /** Punching a device (bell, mirror) works like clicking it. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onHitDevice(org.bukkit.event.entity.EntityDamageByEntityEvent e) {
        if (!(e.getDamager() instanceof Player p) || !(e.getEntity() instanceof org.bukkit.entity.Interaction hit)) return;
        if (!Displays.isOurs(hit)) return;
        e.setCancelled(true);
        String owner = Displays.owner(hit);
        if (owner == null || adv.session(p) == null) return;
        long now = System.currentTimeMillis();
        if (owner.startsWith("puz:")) puzzles.onInteract(p, hit, now);
        else if (owner.startsWith("adv:")) {
            ActiveEvent ev = events.byTag(owner);
            if (ev != null && !ev.done()) ev.onInteract(p, hit, now);
        } else if (owner.startsWith("tre:")) treasure.onInteract(p, hit);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onUseMap(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;
        if (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        ItemStack it = e.getItem();
        if (it == null) return;
        Player p = e.getPlayer();
        Long clicked = lastEntityClick.get(p.getUniqueId());
        if (e.getAction() == Action.RIGHT_CLICK_AIR && clicked != null && System.currentTimeMillis() - clicked < 250) {
            if (treasure.read(it) != null || treasure.blankDef(it) != null) e.setCancelled(true);
            return;
        }
        if (treasure.read(it) == null) {
            var blank = treasure.blankDef(it);
            if (blank == null || adv.session(p) == null) return;
            e.setCancelled(true);
            treasure.unfold(p, it, blank);
            return;
        }
        if (adv.session(p) == null) return;
        e.setCancelled(true);
        if (p.isSneaking()) treasure.tryDig(p, it);
        else treasure.openReading(p, it);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onActivity(RpgActivityEvent e) {
        if (e.activity() == Activity.GATHER && "fishing".equals(e.context("profession", ""))) treasure.onFish(e.player());
    }

    /** Leftovers of events, digs or puzzles from before a crash or restart. */
    @EventHandler
    public void onEntitiesLoad(EntitiesLoadEvent e) {
        for (Entity en : e.getEntities()) {
            if (!Displays.isOurs(en)) continue;
            String owner = Displays.owner(en);
            if (owner == null) {
                en.remove();
                continue;
            }
            boolean alive = owner.startsWith("adv:") ? events.byTag(owner) != null
                    : owner.startsWith("puz:") ? puzzles.live(owner)
                    : owner.startsWith("tre:") && treasure.live(owner);
            if (!alive) en.remove();
        }
    }
}
