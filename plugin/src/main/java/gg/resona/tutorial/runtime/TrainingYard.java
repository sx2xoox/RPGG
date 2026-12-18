package gg.resona.tutorial.runtime;

import gg.resona.combat.CombatService;
import gg.resona.combat.CombatantResolver;
import gg.resona.combat.dummy.TrainingDummies;
import gg.resona.core.util.Keys;
import gg.resona.mob.MobService;
import gg.resona.mob.SpawnOptions;
import gg.resona.mob.model.AbilityDef;
import gg.resona.mob.model.MobDef;
import gg.resona.tutorial.TutorialConfig;
import gg.resona.zone.ZoneService;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.logging.Level;

/**
 * The training yard: keeps a combat-module training dummy on every {@code training_dummy_*} hub anchor (only in
 * loaded chunks, checked every few seconds), and runs one weak scripted construct per player for the dodge drill.
 *
 * <p>Dodge detection: the mob module roots a casting mob with the movement modifier {@code resona:mob_cast_root}.
 * A dodge counts when the player stood within the attack radius (+1) as the cast began, took no hit from that
 * ability, and was outside the radius when it went off.
 */
final class TrainingYard {

    /** Marks dummies this module placed (so admins can tell them apart). */
    static final NamespacedKey OWN_DUMMY = Keys.of("tutorial_dummy");
    private static final NamespacedKey CAST_ROOT = Keys.of("mob_cast_root");
    private static final long RESPAWN_MILLIS = 3000;

    /** STALLED: the player stood in reach for {@link #STALL_MILLIS} and the construct never attacked (AI or zone rules). */
    enum CastResult { NONE, DODGED, HIT, TOO_FAR, STALLED }

    static final long STALL_MILLIS = 30_000;

    static final class Construct {
        final LivingEntity entity;
        final String skillId;
        final double radius;
        boolean casting;
        boolean nearAtCast;
        long castStart;
        long lastHit;
        long lastSample;
        long nearIdle;

        Construct(LivingEntity entity, String skillId, double radius) {
            this.entity = entity;
            this.skillId = skillId;
            this.radius = radius;
        }
    }

    private final Hooks hooks;
    private TutorialConfig cfg;
    private TrainingDummies dummies;
    private final Map<UUID, Construct> constructs = new HashMap<>();
    private final Map<UUID, Long> lostAt = new HashMap<>();

    TrainingYard(Hooks hooks, TutorialConfig cfg) {
        this.hooks = hooks;
        this.cfg = cfg;
    }

    void config(TutorialConfig cfg) {
        this.cfg = cfg;
    }

    // ------------------------------------------------------------------ dummies

    /** Places missing dummies on loaded hub anchors. Cheap: a handful of anchors, a small box query each. */
    void maintainDummies() {
        if (!cfg.training().maintainDummies()) return;
        ZoneService zones = hooks.zones();
        CombatService combat = hooks.combat();
        if (zones == null || combat == null) return;
        for (Location a : zones.anchors(cfg.training().dummyPrefix())) {
            World w = a.getWorld();
            if (w == null || !w.isChunkLoaded(a.getBlockX() >> 4, a.getBlockZ() >> 4)) continue;
            boolean present = !w.getNearbyEntities(a, 1.5, 2, 1.5,
                    e -> e instanceof Mannequin && e.getPersistentDataContainer().has(TrainingDummies.DUMMY)).isEmpty();
            if (present) continue;
            TrainingDummies td = dummies(combat, a);
            if (td == null) return;
            Location at = a.clone();
            Mannequin m = td.spawn(at, cfg.training().dummyLevel());
            m.getPersistentDataContainer().set(OWN_DUMMY, PersistentDataType.BYTE, (byte) 1);
        }
    }

    /**
     * The combat module's dummy owner. It is only reachable through {@link CombatService#owner}: a marked
     * mannequin is created and removed in the same tick (never sent to clients) to ask who owns it.
     */
    private TrainingDummies dummies(CombatService combat, Location at) {
        if (dummies != null) return dummies;
        Mannequin probe = at.getWorld().spawn(at, Mannequin.class, e -> {
            e.setPersistent(false);
            e.setInvisible(true);
            e.setSilent(true);
            e.getPersistentDataContainer().set(TrainingDummies.DUMMY, PersistentDataType.INTEGER, 1);
            e.getPersistentDataContainer().set(Keys.TRANSIENT, PersistentDataType.BYTE, (byte) 1);
        });
        try {
            CombatantResolver owner = combat.owner(probe);
            if (owner instanceof TrainingDummies td) {
                dummies = td;
                td.onRemove(probe);
            }
        } finally {
            probe.remove();
            combat.forgetEntity(probe.getUniqueId());
        }
        if (dummies == null) {
            hooks.plugin().getLogger().log(Level.FINE, "Tutorial: training dummy owner not found");
        }
        return dummies;
    }

    // ------------------------------------------------------------------ dodge construct

    boolean hasConstruct(UUID player) {
        return constructs.containsKey(player);
    }

    /** The player whose drill construct {@code entity} is, or null (at most {@code max-active} entries to look at). */
    UUID ownerOf(UUID entity) {
        for (Map.Entry<UUID, Construct> e : constructs.entrySet()) {
            if (e.getValue().entity.getUniqueId().equals(entity)) return e.getKey();
        }
        return null;
    }

    Optional<LivingEntity> construct(UUID player) {
        Construct c = constructs.get(player);
        return c == null || !c.entity.isValid() ? Optional.empty() : Optional.of(c.entity);
    }

    /** False when the yard is full (too many drills at once). */
    boolean ensureConstruct(Player p, long now) {
        Construct c = constructs.get(p.getUniqueId());
        if (c != null && c.entity.isValid() && !c.entity.isDead()) return true;
        if (c != null) {
            constructs.remove(p.getUniqueId());
            lostAt.put(p.getUniqueId(), now);
        }
        Long lost = lostAt.get(p.getUniqueId());
        if (lost != null && now - lost < RESPAWN_MILLIS) return true;
        if (constructs.size() >= cfg.training().dodge().maxActive()) return false;
        MobService mobs = hooks.mobs();
        ZoneService zones = hooks.zones();
        TutorialConfig.Dodge dc = cfg.training().dodge();
        if (mobs == null || zones == null) return true;
        MobDef def = mobs.def(dc.mob()).orElse(null);
        Location anchor = zones.anchor(cfg.training().anchor()).orElse(null);
        if (def == null || anchor == null || anchor.getWorld() != p.getWorld()) return true;
        AbilityDef ability = def.abilities().stream().filter(a -> a.id().equals(dc.ability())).findFirst().orElse(null);
        if (ability == null) return true;
        Location at = anchor.clone().add(dc.offset()[0], dc.offset()[1], dc.offset()[2]);
        SpawnOptions opts = SpawnOptions.builder().noLoot(true).noRewards(true).hpScale(dc.hpScale()).damageScale(dc.damageScale())
                .home(at).leash(dc.leash()).tag(tag(p.getUniqueId())).build();
        var view = mobs.spawn(def.id(), at, dc.level(), opts).orElse(null);
        lostAt.remove(p.getUniqueId());
        if (view == null) return true;
        constructs.put(p.getUniqueId(), new Construct(view.entity(), ability.skillId(def.id()), Math.max(1, ability.radius())));
        return true;
    }

    static String tag(UUID player) {
        return "tutorial:" + player;
    }

    void removeConstruct(UUID player) {
        Construct c = constructs.remove(player);
        lostAt.remove(player);
        MobService mobs = hooks.mobs();
        if (mobs == null) return;
        if (c != null && c.entity.isValid()) mobs.despawn(c.entity);
        mobs.despawnTagged(tag(player));
    }

    void removeAll() {
        for (UUID u : java.util.List.copyOf(constructs.keySet())) removeConstruct(u);
        lostAt.clear();
    }

    /** Samples the construct's cast state for its player (called every few ticks). */
    CastResult sample(Player p, long now) {
        Construct c = constructs.get(p.getUniqueId());
        if (c == null || !c.entity.isValid()) return CastResult.NONE;
        AttributeInstance speed = c.entity.getAttribute(Attribute.MOVEMENT_SPEED);
        boolean casting = speed != null && speed.getModifier(CAST_ROOT) != null;
        CastResult out = CastResult.NONE;
        double dist = p.getWorld() == c.entity.getWorld() ? p.getLocation().distance(c.entity.getLocation()) : Double.MAX_VALUE;
        long dt = c.lastSample == 0 ? 0 : Math.min(1000, now - c.lastSample);
        c.lastSample = now;
        if (casting || dist > c.radius + 2.0) {
            c.nearIdle = 0;
        } else if ((c.nearIdle += dt) >= STALL_MILLIS) {
            c.nearIdle = 0;
            out = CastResult.STALLED;
        }
        if (casting && !c.casting) {
            c.castStart = now;
            c.nearAtCast = dist <= c.radius + 1.0;
        } else if (!casting && c.casting) {
            boolean hit = c.lastHit >= c.castStart;
            if (!c.nearAtCast) out = CastResult.TOO_FAR;
            else if (hit) out = CastResult.HIT;
            else if (dist > c.radius) out = CastResult.DODGED;
        }
        c.casting = casting;
        return out;
    }

    /** A hit landed: remembers construct-ability hits on the construct's player. */
    void onHit(Entity attacker, UUID target, String skill, long now) {
        Construct c = constructs.get(target);
        if (c == null || attacker == null || !attacker.getUniqueId().equals(c.entity.getUniqueId())) return;
        if (skill != null && skill.equals(c.skillId)) c.lastHit = now;
    }

    /** Drops the cached dummy owner (combat module reloaded or disabled). */
    void forgetDummyOwner() {
        dummies = null;
    }
}
