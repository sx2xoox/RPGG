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
        if (!r.applied() || r.amount() + r.absorbed() <= 0) return;
        Combatant atk = r.request().attacker(), tgt = r.request().target();
        if (tgt == null || tgt.entity() == null) return;
        if (tgt.isPlayer() && tgt.entity() instanceof Player p) {
            if (r.amount() > 0) {
                treasure.onPlayerDamaged(p);
                for (ActiveEvent ev : events.active()) ev.onPlayerDamaged(p);
            }
            // a hit taken from an event monster counts for the one who took it (tanks, taunts: §2.4)
            if (atk != null && !atk.isPlayer() && atk.entity() != null) {
                MobView m = adv.mobs().mob(atk.entity()).orElse(null);
                ActiveEvent ev = m == null ? null : events.byTag(m.tag());
                if (ev != null && !ev.done()) ev.onHitTaken(p, r.amount() + r.absorbed(), System.currentTimeMillis());
            }
            return;
        }
        if (r.amount() <= 0) return;
        if (atk == null || !atk.isPlayer() || !(atk.entity() instanceof Player p)) return;
        MobView v = adv.mobs().mob(tgt.entity()).orElse(null);
        if (v == null || v.tag() == null) return;
        ActiveEvent ev = events.byTag(v.tag());
        if (ev != null && !ev.done()) ev.onMobDamaged(p, r.amount(), System.currentTimeMillis());
    }

    /**
     * Who besides the damage dealers shares a rare or variant kill: the event's eligible players (support included)
     * when the mob belongs to an event, and the party members within 32 blocks of anyone credited, so a healer who
     * kept the fighters standing logs the kill too.
     */
    private java.util.Set<java.util.UUID> killCredit(MobView v, Player killer, long now) {
        java.util.Set<java.util.UUID> out = new java.util.HashSet<>();
        if (v.tag() != null) {
            ActiveEvent ev = events.byTag(v.tag());
            if (ev != null) out.addAll(ev.eligibleNow(now));
        }
        var parties = adv.find(gg.resona.social.PartyService.class).orElse(null);
        if (parties == null) return out;
        java.util.Set<java.util.UUID> seeds = new java.util.HashSet<>(out);
        if (killer != null) seeds.add(killer.getUniqueId());
        org.bukkit.Location at = v.entity().getLocation();
        for (java.util.UUID id : seeds) {
            Player p = org.bukkit.Bukkit.getPlayer(id);
            if (p == null) continue;
            for (Player m : parties.onlineMembers(p)) {
                if (m.getWorld() == at.getWorld() && m.getLocation().distanceSquared(at) <= 32 * 32) out.add(m.getUniqueId());
            }
        }
        return out;
    }

    /** Heals, shields and buffs on someone fighting an event (§2.4). */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onSupport(gg.resona.combat.event.RpgSupportEvent e) {
        Player src = org.bukkit.Bukkit.getPlayer(e.source());
        Player tgt = org.bukkit.Bukkit.getPlayer(e.target());
        if (src == null || tgt == null || adv.session(src) == null) return;
        long now = System.currentTimeMillis();
        boolean buff = e.kind() == gg.resona.combat.event.RpgSupportEvent.Kind.BUFF;
        for (ActiveEvent ev : events.active()) {
            if (ev.done() || !ev.near(tgt, 48)) continue;
            ev.onSupport(src, tgt, e.amount(), buff, now);
            break;
        }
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
        variants.onKill(v, e.contributions(), e.killer(), killCredit(v, e.killer(), now));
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

    /** Unpaid treasure claims of this character (logout, shutdown or crash mid-dig) are paid on load. */
    @EventHandler
    public void onCharacterLoad(gg.resona.core.event.CharacterLoadEvent e) {
        treasure.onLoad(e.session());
    }

    /** Quit, switch or shutdown: the character's digs go away and their claims wait for the next load. */
    @EventHandler
    public void onCharacterUnload(gg.resona.core.event.CharacterUnloadEvent e) {
        treasure.onUnload(e.session());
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
        if (e.activity() == Activity.SHOP_BUY) traded(e.player(), e.context("shop", ""));
    }

    /** A purchase from a wandering merchant's shop counts toward "trade with every merchant" (§6). */
    private void traded(Player p, String shop) {
        if (shop.isEmpty()) return;
        var s = adv.session(p);
        if (s == null) return;
        for (gg.resona.adventure.model.WorldEventDef d : adv.events.all()) {
            if (!(d.params() instanceof gg.resona.adventure.model.EventParams.Merchant m) || !m.shop().equals(shop)) continue;
            var data = adv.data(s);
            data.merchants.add(m.id());
            if (data.traded.add(m.id())) {
                Adv.activity(p, "merchant:" + m.id(), java.util.Map.of("zone", String.valueOf(adv.zoneId(p.getLocation()))));
            }
            return;
        }
    }

    /**
     * A glowing variant left the world without a kill (despawn, unload; RESONA mobs are not saved, so either is final):
     * drop its glow-team entry now instead of at the next boot sweep.
     */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onRemoved(org.bukkit.event.entity.EntityRemoveEvent e) {
        if (e.getEntity() instanceof org.bukkit.entity.LivingEntity le && !(le instanceof Player) && le.isGlowing()) variants.forget(le);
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
