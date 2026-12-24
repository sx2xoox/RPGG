package gg.resona.mob.runtime;

import com.destroystokyo.paper.entity.Pathfinder;
import gg.resona.combat.Combatant;
import gg.resona.combat.DamageRequest;
import gg.resona.combat.DamageType;
import gg.resona.combat.Element;
import gg.resona.mob.ability.Strike;
import gg.resona.mob.logic.LeashRules;
import gg.resona.mob.model.AttackStyle;
import gg.resona.mob.model.ProjectileKind;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.AbstractSkeleton;
import org.bukkit.entity.Blaze;
import org.bukkit.entity.Breeze;
import org.bukkit.entity.Creeper;
import org.bukkit.entity.Enemy;
import org.bukkit.entity.Ghast;
import org.bukkit.entity.Giant;
import org.bukkit.entity.Guardian;
import org.bukkit.entity.IronGolem;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Phantom;
import org.bukkit.entity.Pillager;
import org.bukkit.entity.Player;
import org.bukkit.entity.PolarBear;
import org.bukkit.entity.Shulker;
import org.bukkit.entity.Slime;
import org.bukkit.entity.Spellcaster;
import org.bukkit.entity.Warden;
import org.bukkit.entity.Witch;
import org.bukkit.entity.Wolf;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Mob AI; the carrier entities have no goals of their own ({@link Locomotion} moves them). Only mobs near players are awake (found by a cheap chunk-bucket pass over
 * online players every second); awake mobs think every {@link #PERIOD} ticks: keep/acquire a target, leash and
 * evade, movement and the basic attack, and idle life (strolls, ambient sound, aura).
 */
public final class MobBrain {

    public static final int PERIOD = 5;
    /** Ticks an evading mob walks home before the reset completes wherever it is. */
    private static final int EVADE_TIMEOUT = 160;

    private final MobEngine engine;
    private final MobRuntime rt;
    private final Set<ActiveMob> awake = new LinkedHashSet<>();
    /** Not Long.MIN_VALUE: {@code now - MIN_VALUE} overflows to a negative number and the pass would never run. */
    private long nextWakePass;

    MobBrain(MobEngine engine) {
        this.engine = engine;
        this.rt = engine.rt;
    }

    public Collection<ActiveMob> awake() {
        return awake;
    }

    public void wake(ActiveMob m, long now) {
        m.lastNearTick = now;
        if (awake.add(m)) m.awake = true;
    }

    public void forget(ActiveMob m) {
        awake.remove(m);
        m.awake = false;
        m.target = null;
    }

    // ------------------------------------------------------------------ tick

    void tick(long now) {
        if (now >= nextWakePass) {
            nextWakePass = now + 20;
            wakePass(now);
        }
        if (awake.isEmpty()) return;
        for (ActiveMob m : awake.toArray(new ActiveMob[0])) {
            if (m.removed || !m.entity.isValid()) {
                awake.remove(m);
                continue;
            }
            if (m.target == null && !m.evading && m.engagedSince < 0 && now - m.lastNearTick > 60) {
                awake.remove(m);
                m.awake = false;
                continue;
            }
            rt.registry.reindex(m);
            think(m, now);
        }
    }

    private void wakePass(long now) {
        double r = Math.max(rt.config.activationRange(), rt.config.despawnRange());
        double r2 = r * r;
        Location tmp = new Location(null, 0, 0, 0);
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (p.getGameMode() == org.bukkit.GameMode.SPECTATOR) continue;
            Location pl = p.getLocation();
            rt.registry.forEachNear(p.getWorld().getUID(), pl.getX(), pl.getZ(), r, m -> {
                if (!m.entity.isValid()) return;
                m.entity.getLocation(tmp);
                if (tmp.distanceSquared(pl) <= r2) wake(m, now);
            });
        }
    }

    private void think(ActiveMob m, long now) {
        Mob e = m.entity;
        if (m.health() <= 0 || rt.combat.isDying(e)) return;
        if (m.evading) {
            evadeTick(m, now);
            return;
        }
        if (!m.shieldAdds.isEmpty() && m.shieldPhaseUntil > 0 && now >= m.shieldPhaseUntil) {
            m.shieldAdds.clear();
            m.shieldPhaseUntil = 0;
            m.plateDirty = true;
            engine.bosses.shieldBroken(m);
        }
        Player t = m.target;
        if (t != null && !keep(m, t)) {
            t = null;
            m.target = null;
        }
        if (t == null) t = acquire(m);
        if (t == null) {
            if (m.engagedSince >= 0 && !targetLost(m, now)) return; // grace: stay put, vulnerable, re-aggroable
            idle(m, now);
            return;
        }
        if (t != m.target || m.engagedSince < 0) engage(m, t, now);
        m.lostTargetSince = -1;
        if (leashVerdict(m, now) == LeashRules.Verdict.EVADE) {
            startEvade(m, now);
            return;
        }
        boolean driven = gg.resona.mob.boss.BossManager.driven(m);
        if (!driven && unreachable(m, t, now)) {
            startEvade(m, now);
            m.evadeUnreachable = m.evading;
            return;
        }
        engine.affixes.tick(m, t, now);
        if (((now / PERIOD) & 1) == 0) m.plateDirty = true; // status icons
        if (!driven) drive(m, t, now);
        flavour(m, now);
    }

    private boolean keep(ActiveMob m, Player t) {
        if (!engine.validTarget(t) || t.getWorld() != m.entity.getWorld()) return false;
        double max = Math.max(24, Math.max(m.def.aggroRange() * 2.5, m.leash + 8));
        return t.getLocation().distanceSquared(m.entity.getLocation()) <= max * max;
    }

    private Player acquire(ActiveMob m) {
        Mob e = m.entity;
        double range = m.def.aggroRange();
        if (range <= 0) return null;
        // During the target-loss grace the mob is still looking for its fight: re-acquire at keep range,
        // not just aggro range, so a player hovering nearby is not dropped into a reset.
        if (m.lostTargetSince >= 0) range = Math.max(range, Math.max(24, Math.max(range * 2.5, m.leash + 8)));
        Location at = e.getLocation();
        Player best = null;
        double bestD = Double.MAX_VALUE;
        for (Player p : at.getWorld().getNearbyPlayers(at, range)) {
            if (!engine.validTarget(p)) continue;
            double d = p.getLocation().distanceSquared(at);
            if (d >= bestD || !e.hasLineOfSight(p)) continue;
            best = p;
            bestD = d;
        }
        return best;
    }

    /**
     * Makes the mob fight {@code p}.
     */
    public void engage(ActiveMob m, Player p, long now) {
        if (!m.isAlive() || p == null) return;
        if (m.evading) {
            // A resetting boss cannot be pulled back; a normal mob that is hit or taunted on its way home
            // turns around and fights where it stands (re-anchored, so it does not immediately return again).
            if (!LeashRules.hitCancelsEvade(m.boss != null, m.leash <= 0) || m.evadeUnreachable) return;
            m.evading = false;
            // Re-anchor where it stands, but never drag the anchor more than one leash from the spawn point:
            // repeated hits on the way home must not walk a mob into town.
            Location here = m.entity.getLocation();
            m.home = here.getWorld() == m.spawnHome.getWorld()
                    && horizontalDistSq(here, m.spawnHome) <= m.leash * m.leash ? here : m.spawnHome.clone();
            m.leashBreachSince = -1;
            m.lostTargetSince = -1;
            m.plateDirty = true;
        }
        // Re-acquiring a target after the loss grace restarts abilities like a fresh engage (they were stood
        // down while the mob waited); a plain target swap mid-fight does not.
        boolean fresh = m.engagedSince < 0 || m.lostTargetSince >= 0;
        m.lostTargetSince = -1;
        m.target = p;
        wake(m, now);
        if (fresh) {
            m.engagedSince = now;
            m.lastDealtTick = now;
            engine.abilities.engage(m, now);
            engine.bosses.onEngage(m, now);
            groupAggro(m, p, now);
        }
    }

    public void engage(ActiveMob m, Player p) {
        engage(m, p, MobRuntime.now());
    }

    private void groupAggro(ActiveMob m, Player p, long now) {
        double r = rt.config.groupAggroRadius();
        if (r <= 0) return;
        Location at = m.entity.getLocation();
        for (ActiveMob o : rt.registry.near(at, r)) {
            if (o == m || o.engagedSince >= 0 || o.evading || !o.isAlive() || o.def.aggroRange() <= 0) continue;
            if (!(Objects.equals(o.group, m.group) && o.group != null) && o.def != m.def) continue;
            o.target = p;
            o.lostTargetSince = -1;
            wake(o, now);
            o.engagedSince = now;
            o.lastDealtTick = now;
            engine.abilities.engage(o, now);
            engine.bosses.onEngage(o, now);
        }
    }

    /**
     * The mob has no target. Returns false while the target-loss grace is still running (the caller leaves the
     * mob standing where it is: vulnerable, and a hit or a reappearing player re-engages it at once). Once the
     * grace expires it either returns home to reset or, when already home and whole — or leashless — simply
     * disengages. Returns true when the mob is idle again.
     */
    private boolean targetLost(ActiveMob m, long now) {
        if (m.lostTargetSince < 0) {
            m.lostTargetSince = now;
            m.target = null;
            engine.locomotion.stop(m);
            engine.abilities.disengage(m); // stand abilities down while waiting; re-engage restarts them
        }
        long sinceLost = now - m.lostTargetSince;
        long sinceHurt = now - m.lastHurtTick;
        if (!LeashRules.targetLostGraceExpired(sinceLost, sinceHurt)) return false;
        m.lostTargetSince = -1;
        engine.abilities.disengage(m);
        double distHome = Math.sqrt(horizontalDistSq(m.entity.getLocation(), m.home));
        if (LeashRules.targetLostEvade(sinceLost, sinceHurt, distHome, m.hpFraction() < 1,
                !m.summons.isEmpty(), m.leash <= 0)) {
            startEvade(m, now);
        } else {
            m.engagedSince = -1;
        }
        return true;
    }

    /** Leash verdict for a mob with a target; tracks how long the breach has continuously lasted. */
    private LeashRules.Verdict leashVerdict(ActiveMob m, long now) {
        // Leashless first: a boss-def mob spawned by a moving event (caravan ambush pool) must not get its
        // arena leash substituted back in — leash <= 0 means never return, whatever the def.
        if (m.leash <= 0) return LeashRules.Verdict.FIGHT;
        // Chasing players who escort a cart: the fight moves with the cart, so the leash is suspended there.
        if (m.boss == null && m.target != null && rt.leashFree(m.target.getLocation())) {
            m.leashBreachSince = -1;
            return LeashRules.Verdict.FIGHT;
        }
        double leash = m.boss != null ? m.boss.spec.arenaRadius() + 4 : m.leash;
        Location at = m.entity.getLocation();
        if (at.getWorld() != m.home.getWorld()) return LeashRules.Verdict.EVADE;
        double distHome = Math.sqrt(horizontalDistSq(at, m.home));
        if (distHome <= leash) {
            m.leashBreachSince = -1;
            return LeashRules.Verdict.FIGHT;
        }
        if (m.leashBreachSince < 0) m.leashBreachSince = now;
        long sinceCombat = Math.min(now - m.lastHurtTick, now - m.lastDealtTick);
        return LeashRules.leashVerdict(distHome, leash, m.boss != null, sinceCombat, now - m.leashBreachSince);
    }

    /**
     * Anti-pillar/cheese: a melee mob that has dealt no damage for a long while, whose path checks keep failing
     * across a long span while the target stays put and the mob gets no closer, resets. One bad path check, a
     * kiting player or a mob still working its way around terrain never does (see {@link LeashRules}).
     */
    private boolean unreachable(ActiveMob m, Player t, long now) {
        if (m.leash <= 0 || m.def.attack() != AttackStyle.MELEE
                || now - m.lastDealtTick < LeashRules.UNREACHABLE_NO_DEALT_TICKS) {
            m.unreachableSince = -1;
            return false;
        }
        if (now - m.lastReachCheck < 40) return false;
        m.lastReachCheck = now;
        Mob e = m.entity;
        if (m.def.move().flies()) return false; // fliers reach anything
        Pathfinder.PathResult path = e.getPathfinder().findPath(t);
        if (path != null && path.canReachFinalPoint()) {
            m.unreachableSince = -1;
            return false;
        }
        Location at = e.getLocation(), tl = t.getLocation();
        double dist = Math.sqrt(horizontalDistSq(at, tl));
        if (m.unreachableSince < 0) {
            m.unreachableSince = now;
            m.unreachableTargetX = tl.getX();
            m.unreachableTargetZ = tl.getZ();
            m.unreachableDist = dist;
            return false;
        }
        double moved = Math.hypot(tl.getX() - m.unreachableTargetX, tl.getZ() - m.unreachableTargetZ);
        return LeashRules.unreachableEvade(now - m.lastDealtTick, now - m.unreachableSince, moved,
                m.unreachableDist - dist, false);
    }

    /**
     * Leash reset: walks home, then full heal and a clean slate. Only a boss is invulnerable on the way; a
     * normal mob can be hit, which cancels the return and re-engages it (see {@link #engage}).
     */
    public void startEvade(ActiveMob m, long now) {
        // Leashless event mobs never return home, through any caller (boss arena-empty reset included);
        // the owning event despawns them on cleanup.
        if (m.evading || m.leash <= 0) return;
        m.evading = true;
        m.evadeUnreachable = false;
        m.evadeSince = now;
        m.lostTargetSince = -1;
        m.leashBreachSince = -1;
        m.unreachableSince = -1;
        m.target = null;
        engine.locomotion.stop(m);
        m.engagedSince = -1;
        engine.abilities.reset(m);
        engine.bosses.reset(m);
        m.plateDirty = true;
        engine.locomotion.homeward(m, 1.3, now);
    }

    private void evadeTick(ActiveMob m, long now) {
        Mob e = m.entity;
        Location at = e.getLocation();
        boolean sameWorld = at.getWorld() == m.home.getWorld();
        double d2 = sameWorld ? horizontalDistSq(at, m.home) : Double.MAX_VALUE;
        if (d2 <= 6.25 || now - m.evadeSince > EVADE_TIMEOUT) {
            // A mob that cannot find its way back settles where it is and strolls home later: vanishing in front of
            // a player read as a despawn. Only a boss has to be back in its arena.
            if (d2 > 6.25 && (m.boss != null || !sameWorld)) {
                MobFactory.spawnFx(m.def.spawnParticles(), at.add(0, e.getHeight() / 2, 0));
                engine.teleport(m, m.home);
                MobFactory.spawnFx(m.def.spawnParticles(), m.home.clone().add(0, e.getHeight() / 2, 0));
            }
            finishEvade(m);
            return;
        }
        engine.locomotion.homeward(m, 1.3, now);
    }

    private void finishEvade(ActiveMob m) {
        m.evading = false;
        m.restoreFull();
        rt.combat.effects().clear(m.entity);
        rt.combat.resetContributions(m.entity);
        engine.despawnSummons(m);
        m.shieldPhaseUntil = 0;
        m.invulnerableUntil = 0;
        m.engagedSince = -1;
        m.plateDirty = true;
        engine.locomotion.stop(m);
    }

    // ------------------------------------------------------------------ attacks

    private void drive(ActiveMob m, Player t, long now) {
        if (engine.abilities.isBusy(m) || !rt.combat.canAct(m.entity)) return;
        if (m.def.attack() == AttackStyle.MELEE) engine.locomotion.approach(m, t, now);
        else engine.locomotion.shoot(m, t, now);
    }

    // ------------------------------------------------------------------ idle

    private void idle(ActiveMob m, long now) {
        flavour(m, now);
        if (m.leash > 0 && horizontalDistSq(m.entity.getLocation(), m.home) > m.leash * m.leash * 0.64) {
            engine.locomotion.homeward(m, 0.9, now);
        } else {
            engine.locomotion.wander(m, now);
        }
    }

    private void flavour(ActiveMob m, long now) {
        if (now >= m.nextAmbientTick) {
            m.nextAmbientTick = now + 120 + ThreadLocalRandom.current().nextInt(200);
            if (m.def.ambient() != null) {
                engine.sound(m, m.def.ambient(), false, m.entity.getLocation());
            }
        }
        if (m.def.aura() != null && ((now / PERIOD) % 2 == 0)) {
            MobFactory.spawnFx(m.def.aura(), m.entity.getLocation().add(0, m.entity.getHeight() / 2, 0));
        }
        engine.affixes.aura(m, now);
        if (m.def.nameplate() && (m.plate == null || !m.plate.isValid() || !m.entity.getPassengers().contains(m.plate))
                && now % 40 == 0) {
            engine.plates.remove(m);
            engine.plates.create(m);
        }
    }

    static double horizontalDistSq(Location a, Location b) {
        double dx = a.getX() - b.getX(), dz = a.getZ() - b.getZ();
        return dx * dx + dz * dz;
    }
}
