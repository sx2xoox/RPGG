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
 * Mob AI on top of vanilla movement. Only mobs near players are awake (found by a cheap chunk-bucket pass over
 * online players every second); awake mobs think every {@link #PERIOD} ticks: keep/acquire a target, leash and
 * evade, the basic attack for mobs whose vanilla goals cannot do it, and idle flavour (ambient sound, aura).
 */
public final class MobBrain {

    public static final int PERIOD = 5;
    /** Ticks an evading mob walks home before it is teleported. */
    private static final int EVADE_TIMEOUT = 100;

    private final MobEngine engine;
    private final MobRuntime rt;
    private final Set<ActiveMob> awake = new LinkedHashSet<>();
    private long lastWakePass = Long.MIN_VALUE;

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

    /** Whether vanilla goals perform this mob's basic attack (decided once at spawn). */
    static boolean vanillaAttack(ActiveMob m) {
        Mob e = m.entity;
        return switch (m.def.attack()) {
            // Vanilla melee always deals physical damage: elemental melee mobs are driven by the brain instead.
            case MELEE -> m.def.attackElement() == Element.PHYSICAL && (e instanceof Enemy && !(e instanceof Creeper || e instanceof Ghast || e instanceof Blaze
                    || e instanceof Witch || e instanceof Spellcaster || e instanceof Pillager || e instanceof Shulker
                    || e instanceof Guardian || e instanceof Breeze || e instanceof Warden
                    || e instanceof Giant || e instanceof AbstractSkeleton && holdsLauncher(e))
                    || e instanceof IronGolem || e instanceof PolarBear || e instanceof Wolf || e instanceof Phantom
                    || e instanceof Slime);
            case RANGED -> (e instanceof AbstractSkeleton || e instanceof Pillager) && holdsLauncher(e)
                    && m.def.attackElement() == Element.PHYSICAL;
            case CASTER -> false;
        };
    }

    private static boolean holdsLauncher(Mob e) {
        ItemStack hand = e.getEquipment().getItemInMainHand();
        Material t = hand.getType();
        return t == Material.BOW || t == Material.CROSSBOW;
    }

    // ------------------------------------------------------------------ tick

    void tick(long now) {
        if (now - lastWakePass >= 20) {
            lastWakePass = now;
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
            if (m.vanillaAttack && e.getTarget() != null) e.setTarget(null);
        }
        if (t == null) t = acquire(m);
        if (t == null) {
            if (m.engagedSince >= 0 && !targetLost(m, now)) return; // grace: stay put, vulnerable, re-aggroable
            idle(m, now);
            return;
        }
        if (t != m.target || m.engagedSince < 0) engage(m, t, now, true);
        m.lostTargetSince = -1;
        if (leashVerdict(m, now) == LeashRules.Verdict.EVADE) {
            startEvade(m, now);
            return;
        }
        if (unreachable(m, t, now)) {
            startEvade(m, now);
            m.evadeUnreachable = m.evading;
            return;
        }
        engine.affixes.tick(m, t, now);
        if (((now / PERIOD) & 1) == 0) m.plateDirty = true; // status icons
        drive(m, t, now);
        flavour(m, now);
    }

    private boolean keep(ActiveMob m, Player t) {
        if (!engine.validTarget(t) || t.getWorld() != m.entity.getWorld()) return false;
        double max = Math.max(24, Math.max(m.def.aggroRange() * 2.5, m.leash + 8));
        return t.getLocation().distanceSquared(m.entity.getLocation()) <= max * max;
    }

    private Player acquire(ActiveMob m) {
        Mob e = m.entity;
        if (e.getTarget() instanceof Player vt && keep(m, vt)) return vt;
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
     * Makes the mob fight {@code p}. {@code setVanilla} false is used from inside target events (the event itself
     * sets the vanilla target).
     */
    public void engage(ActiveMob m, Player p, long now, boolean setVanilla) {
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
        if (setVanilla && m.vanillaAttack && m.entity.getTarget() != p) m.entity.setTarget(p);
        if (fresh) {
            m.engagedSince = now;
            m.lastDealtTick = now;
            engine.abilities.engage(m, now);
            engine.bosses.onEngage(m, now);
            groupAggro(m, p, now);
        }
    }

    public void engage(ActiveMob m, Player p) {
        engage(m, p, MobRuntime.now(), true);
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
            if (o.vanillaAttack) o.entity.setTarget(p);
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
            if (m.entity.getTarget() != null) m.entity.setTarget(null);
            m.entity.getPathfinder().stopPathfinding();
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
        if (e instanceof Phantom || e instanceof Ghast || e instanceof Blaze) return false; // fliers reach anything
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
        m.entity.setTarget(null);
        m.engagedSince = -1;
        engine.abilities.reset(m);
        engine.bosses.reset(m);
        m.plateDirty = true;
        m.entity.getPathfinder().moveTo(m.home, 1.3);
    }

    private void evadeTick(ActiveMob m, long now) {
        Mob e = m.entity;
        Location at = e.getLocation();
        boolean sameWorld = at.getWorld() == m.home.getWorld();
        double d2 = sameWorld ? horizontalDistSq(at, m.home) : Double.MAX_VALUE;
        if (d2 <= 6.25 || now - m.evadeSince > EVADE_TIMEOUT) {
            if (d2 > 6.25) engine.teleport(m, m.home);
            finishEvade(m);
            return;
        }
        if (!e.getPathfinder().hasPath()) e.getPathfinder().moveTo(m.home, 1.3);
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
        m.entity.getPathfinder().stopPathfinding();
    }

    // ------------------------------------------------------------------ attacks

    private void drive(ActiveMob m, Player t, long now) {
        Mob e = m.entity;
        if (engine.abilities.isBusy(m) || !rt.combat.canAct(e)) return;
        if (m.vanillaAttack) {
            if (e.getTarget() != t) e.setTarget(t);
            return;
        }
        Location at = e.getLocation();
        Location tl = t.getLocation();
        double dist = Math.sqrt(horizontalDistSq(at, tl));
        double dy = tl.getY() - at.getY();
        Pathfinder nav = e.getPathfinder();
        if (m.def.attack() == AttackStyle.MELEE) {
            double reach = e.getWidth() / 2 + 0.3 + 1.3;
            if (dist > reach * 0.8) {
                if (!nav.hasPath() || now % 10 == 0) nav.moveTo(t, 1.0);
            } else {
                nav.stopPathfinding();
            }
            e.lookAt(t);
            if (dist <= reach && Math.abs(dy) < e.getHeight() + 1 && now >= m.nextAttackTick && e.hasLineOfSight(t)) {
                m.nextAttackTick = now + m.def.attackInterval();
                e.swingMainHand();
                engine.bodies.attack(m); // rig attack frame at swing time, not only when damage lands
                Combatant tc = rt.combat.resolve(t);
                if (tc != null) {
                    rt.combat.deal(DamageRequest.builder(m, tc).type(DamageType.MELEE).element(m.def.attackElement())
                            .coefficient(1.0).build());
                }
            }
            return;
        }
        double range = m.def.attackRange();
        boolean sight = e.hasLineOfSight(t);
        if (dist > range || !sight) {
            if (!nav.hasPath() || now % 10 == 0) nav.moveTo(t, 1.0);
        } else if (dist < range * 0.35) {
            Vector away = at.toVector().subtract(tl.toVector()).setY(0);
            if (away.lengthSquared() < 1e-4) away = new Vector(1, 0, 0);
            Location to = at.clone().add(away.normalize().multiply(5));
            nav.moveTo(to, 1.15);
        } else {
            nav.stopPathfinding();
        }
        e.lookAt(t);
        if (sight && dist <= range && now >= m.nextAttackTick) {
            m.nextAttackTick = now + m.def.attackInterval();
            Location eye = e.getEyeLocation();
            Vector aim = tl.clone().add(0, t.getHeight() * 0.55, 0).toVector().subtract(eye.toVector());
            boolean ranged = m.def.attack() == AttackStyle.RANGED;
            aim.normalize();
            if (ranged) {
                aim.setY(aim.getY() + Math.min(0.25, dist * 0.012));
                e.swingMainHand();
                e.getWorld().playSound(at, org.bukkit.Sound.ENTITY_SKELETON_SHOOT, 0.9f, 1.0f);
            }
            // rig cast/attack frame on the shot itself (casters raise both arms; the damage
            // event alone would only flash it when the orb lands, seconds later)
            engine.bodies.attack(m);
            engine.projectiles.fire(m, ranged ? ProjectileKind.ARROW : ProjectileKind.ORB, aim,
                    ranged ? 1.6 : 0.7, Strike.basic(m), m.def.attackModel());
        }
    }

    // ------------------------------------------------------------------ idle

    private void idle(ActiveMob m, long now) {
        flavour(m, now);
        if (m.leash > 0 && !m.entity.getPathfinder().hasPath()
                && horizontalDistSq(m.entity.getLocation(), m.home) > m.leash * m.leash * 0.64) {
            m.entity.getPathfinder().moveTo(m.home, 1.0);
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
