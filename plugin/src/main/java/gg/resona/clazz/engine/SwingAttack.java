package gg.resona.clazz.engine;

import gg.resona.clazz.build.Attribute;
import gg.resona.clazz.model.BasicGrowth;
import gg.resona.clazz.model.ClassDef;
import gg.resona.clazz.model.SpecDef;
import gg.resona.clazz.model.WeaponFamily;
import gg.resona.clazz.skill.Delivery;
import gg.resona.clazz.skill.Fx;
import gg.resona.clazz.skill.Scaled;
import gg.resona.clazz.skill.Selector;
import gg.resona.clazz.skill.SkillAction;
import gg.resona.clazz.skill.SkillDef;
import gg.resona.combat.CombatService;
import gg.resona.combat.Combatant;
import gg.resona.combat.DamageRequest;
import gg.resona.combat.DamageResult;
import gg.resona.combat.DamageType;
import gg.resona.combat.Element;
import gg.resona.profile.PlayerSession;
import gg.resona.stat.Stat;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Server-side swing basic attack ({@code basic: swing}: whips, sickles, war fans). Hits resolve instantly:
 * a line from the eyes (first bodies along the ray, stopped by walls) or a horizontal cone, each target
 * checked for line of sight. Shares the basic-attack timer with the bolt. Main thread only.
 */
final class SwingAttack {

    /** One resolved hit: target and its distance from the caster (ray entry for lines, horizontal for cones). */
    record Hit(LivingEntity target, double distance) {
    }

    private final CombatService combat;
    private final ActionExecutor exec;
    private final SkillRuntime runtime;
    private final Map<WeaponFamily, SkillDef> defs = new HashMap<>();
    /** Swing per family, spec and growth step ({@link BasicGrowth}). */
    private final Map<String, WeaponFamily.Swing> grown = new HashMap<>();

    SwingAttack(CombatService combat, ActionExecutor exec, SkillRuntime runtime) {
        this.combat = combat;
        this.exec = exec;
        this.runtime = runtime;
    }

    void contentReloaded() {
        defs.clear();
        grown.clear();
    }

    /** Swings once. Returns false when the basic attack is not ready or the caster cannot act. */
    boolean swing(PlayerSession s, CasterState st, ClassDef cls, WeaponFamily fam, SpecDef spec, Element attribute, double minSeconds) {
        if (fam.swingAttack() == null) return false;
        BasicGrowth.Tier tier = BasicGrowth.of(spec, s.level());
        WeaponFamily.Swing sw = tier.step() == 0 && attribute == null ? fam.swingAttack() : grown.computeIfAbsent(
                cls.id() + "/" + fam.type().id() + "/" + (tier.step() == 0 ? "" : spec.id()) + "/" + tier.step() + "/" + attribute,
                k -> Attribute.swing(tier.step() == 0 ? fam.swingAttack()
                        : BasicGrowth.grow(fam.swingAttack(), tier, spec.basic()), attribute));
        Player p = s.player();
        long now = System.currentTimeMillis();
        if (now < st.boltReadyAt) {
            // a click a moment early is kept, so a steady rhythm never drops a combo step
            long wait = st.boltReadyAt - now;
            if (!sw.strikes().isEmpty() && wait <= EARLY_CLICK_MS && !st.strikeQueued) {
                st.strikeQueued = true;
                exec.fx().later((int) Math.ceil(wait / 50.0), () -> {
                    st.strikeQueued = false;
                    if (p.isOnline() && s.player() == p && p.getInventory().getHeldItemSlot() == st.strikeSlot) {
                        swing(s, st, cls, fam, spec, attribute, minSeconds);
                    }
                });
                st.strikeSlot = p.getInventory().getHeldItemSlot();
            }
            return false;
        }
        if (p.isDead() || s.isDead() || combat.isDying(p) || !combat.canAct(p)) return false;
        if ((st.cast != null && !st.cast.channel) || st.motion != null) return false;
        Combatant me = combat.player(p);
        if (me == null) return false;
        st.boltReadyAt = now + Cooldowns.attackIntervalMillis(sw.cooldown(), s.stat(Stat.ATTACK_SPEED_PERCENT), minSeconds);

        st.basicSeq++;

        Location eye = p.getEyeLocation();
        Vector look = eye.getDirection();
        Vector flat = Geometry.flatten(look);
        if (flat.lengthSquared() < 1e-6) flat = Geometry.horizontal(p.getLocation().getYaw());
        List<Hit> hits = sw.shape() == WeaponFamily.Swing.Shape.LINE ? lineHits(p, sw, look) : coneHits(p, sw, flat);

        exec.whip().strike(s, WhipMotion.POSES);
        WeaponFamily.Swing.Strike strike = null;
        if (sw.strikes().isEmpty()) {
            for (Fx.Sound snd : sw.sounds()) exec.fx().sound(snd, p.getLocation());
        } else {
            int step = strikeStep(st.strikeStep, st.lastStrikeAt, now, sw.strikes().size());
            st.strikeStep = step + 1;
            st.lastStrikeAt = now;
            strike = sw.strikes().get(step);
            for (Fx.Sound snd : strike.sounds()) exec.fx().sound(snd, p.getLocation());
            for (Fx.Book b : strike.books()) {
                if (sw.shape() == WeaponFamily.Swing.Shape.LINE) lash(p, sw, b, look, hits);
                else exec.fx().play(b, p.getLocation(), look, p);
            }
        }
        if (hits.isEmpty()) return true;

        boolean comboHit = false;
        WeaponFamily.Swing.Combo combo = sw.combo();
        if (combo != null) {
            int count = nextCombo(st.comboCount, st.lastSwingAt, now, combo.window());
            comboHit = count >= combo.every();
            st.comboCount = comboHit ? 0 : count;
        }
        st.lastSwingAt = now;
        SkillDef def = defs.computeIfAbsent(fam, f -> basicDef(cls, f));
        boolean tipSounded = false;
        boolean landed = false;
        for (int i = 0; i < hits.size(); i++) {
            Hit h = hits.get(i);
            Combatant target = combat.resolve(h.target());
            if (target == null) continue;
            double coef = hitCoefficient(sw, h.distance(), i, comboHit) * (strike == null ? 1 : strike.factor());
            boolean tip = sw.isTip(h.distance());
            DamageRequest req = DamageRequest.builder(me, target)
                    .type(DamageType.MELEE)
                    .element(attribute == null ? Element.PHYSICAL : attribute)
                    .coefficient(coef)
                    .critBonus(sw.critBonusAt(h.distance()))
                    .aoe(hits.size() > 1)
                    .build();
            DamageResult r = combat.deal(req);
            if (!r.applied()) continue;
            exec.fx().hit(tip && sw.tipHit() != null ? sw.tipHit() : sw.hit(), h.target(), exec.whip().landing(p));
            if (strike != null) {
                if (!landed) for (Fx.Sound snd : strike.hitSounds()) exec.fx().sound(snd, TargetFinder.center(h.target()));
                landed = true;
                if (!strike.actions().isEmpty()) {
                    exec.run(strike.actions(), new SkillContext(p, me, def, 1, TargetFinder.center(h.target()), flat.clone(),
                            h.target(), 1.0));
                }
            }
            if (tip && !tipSounded) {
                tipSounded = true;
                for (Fx.Sound snd : sw.tipSounds()) exec.fx().sound(snd, TargetFinder.center(h.target()));
            }
            if (comboHit && !combo.actions().isEmpty()) {
                SkillContext ctx = new SkillContext(p, me, def, 1, TargetFinder.center(h.target()), flat.clone(), h.target(), 1.0);
                exec.run(combo.actions(), ctx);
            }
        }
        if (comboHit) {
            for (Fx.Sound snd : sw.comboSounds()) exec.fx().sound(snd, p.getLocation());
            if (combo.bolt() != null) fireComboBolt(p, me, cls, fam, combo.bolt(), look);
        }
        s.tagCombat(combat.config().combatTagMillis());
        return true;
    }

    // ------------------------------------------------------------------ pure rules (unit tested)

    /**
     * Combo counter after a landed swing: +1 when within {@code windowSeconds} of the previous landed swing,
     * else this swing starts a new chain (1).
     */
    static int nextCombo(int count, long lastAt, long now, double windowSeconds) {
        boolean chained = lastAt > 0 && now - lastAt <= Math.round(windowSeconds * 1000);
        return chained ? count + 1 : 1;
    }

    /** Step (0-based) of a drawn combo for a swing now: the next one, or the first after a pause. */
    static int strikeStep(int next, long lastAt, long now, int steps) {
        boolean chained = lastAt > 0 && now - lastAt <= Math.round(WeaponFamily.Swing.STRIKE_WINDOW_SECONDS * 1000);
        return chained ? Math.floorMod(next, steps) : 0;
    }

    /** Clicks this long before the attack is ready still count. */
    private static final long EARLY_CLICK_MS = 300;

    /**
     * Puts the enemy closest to the aim first: it takes the full hit, the rest only the secondary share. Pure.
     *
     * @param dx east offset of the target from the caster, {@code dz} south offset
     */
    static double aimOffset(Vector flat, double dx, double dz) {
        double len = Math.sqrt(dx * dx + dz * dz);
        if (len < 1e-6) return 0;
        return Math.acos(Math.clamp((flat.getX() * dx + flat.getZ() * dz) / len, -1, 1));
    }

    /** Coefficient of the {@code index}-th nearest target hit at {@code distance}. */
    static double hitCoefficient(WeaponFamily.Swing sw, double distance, int index, boolean combo) {
        double c = sw.coefficientAt(distance);
        if (combo && sw.combo() != null && !Double.isNaN(sw.combo().coefficient())) c = sw.combo().coefficient();
        if (index > 0) c *= sw.secondaryFactor();
        return c;
    }

    // ------------------------------------------------------------------ hit detection

    /** Bodies the eye ray passes within {@code width/2} of, nearest first, cut at the first wall. */
    private List<Hit> lineHits(Player p, WeaponFamily.Swing sw, Vector look) {
        World w = p.getWorld();
        Location eye = p.getEyeLocation();
        Vector origin = eye.toVector();
        double reach = sw.reach();
        RayTraceResult wall = w.rayTraceBlocks(eye, look, reach, FluidCollisionMode.NEVER, true);
        if (wall != null) reach = wall.getHitPosition().distance(origin);
        double pad = sw.width() / 2;
        List<Hit> out = new ArrayList<>();
        double r = reach + 1;
        for (LivingEntity e : w.getNearbyLivingEntities(eye.clone().add(look.clone().multiply(reach / 2)), r, r, r)) {
            if (e == p || !exec.targets().isEnemy(p, e)) continue;
            BoundingBox box = e.getBoundingBox().clone().expand(pad);
            double d;
            if (box.contains(origin)) {
                d = 0;
            } else {
                RayTraceResult hit = box.rayTrace(origin, look, reach);
                if (hit == null) continue;
                d = hit.getHitPosition().distance(origin);
            }
            out.add(new Hit(e, d));
        }
        out.sort(Comparator.comparingDouble(Hit::distance));
        return out.size() > sw.maxTargets() ? List.copyOf(out.subList(0, sw.maxTargets())) : out;
    }

    /** Bodies in the horizontal cone with an unobstructed line from the eyes, nearest first. */
    private List<Hit> coneHits(Player p, WeaponFamily.Swing sw, Vector flat) {
        World w = p.getWorld();
        Location feet = p.getLocation();
        Vector apex = feet.toVector();
        Vector eye = p.getEyeLocation().toVector();
        List<Hit> out = new ArrayList<>();
        double r = sw.reach() + 1.5;
        for (LivingEntity e : w.getNearbyLivingEntities(feet, r, r, r)) {
            if (e == p || !exec.targets().isEnemy(p, e)) continue;
            BoundingBox box = e.getBoundingBox();
            double pad = Math.max(box.getWidthX(), box.getWidthZ()) / 2.0;
            Vector point = new Vector(box.getCenterX(), Math.clamp(apex.getY(), box.getMinY(), box.getMaxY()), box.getCenterZ());
            if (!Geometry.inCone(apex, flat, point, sw.reach(), sw.angle(), 2.5, pad)) continue;
            if (!TargetFinder.clearPath(w, eye, box.getCenter())) continue;
            double dx = box.getCenterX() - apex.getX(), dz = box.getCenterZ() - apex.getZ();
            out.add(new Hit(e, Math.max(0, Math.sqrt(dx * dx + dz * dz) - pad)));
        }
        out.sort(Comparator.comparingDouble(Hit::distance));
        if (!sw.strikes().isEmpty() && out.size() > 1) {
            Hit aimed = java.util.Collections.min(out, Comparator.comparingDouble(h -> aimOffset(flat,
                    h.target().getX() - apex.getX(), h.target().getZ() - apex.getZ())));
            out.remove(aimed);
            out.addFirst(aimed);
        }
        return out.size() > sw.maxTargets() ? List.copyOf(out.subList(0, sw.maxTargets())) : out;
    }

    /** A whip ends where it is stopped: draws a line attack from the hand to the last body it hit, else to the end of its reach or the first wall. */
    private void lash(Player p, WeaponFamily.Swing sw, Fx.Book b, Vector look, List<Hit> hits) {
        Location to;
        if (hits.isEmpty()) {
            RayTraceResult wall = p.getWorld().rayTraceBlocks(p.getEyeLocation(), look, sw.reach(), FluidCollisionMode.NEVER, true);
            to = wall != null ? wall.getHitPosition().toLocation(p.getWorld())
                    : p.getEyeLocation().add(look.clone().normalize().multiply(sw.reach()));
        } else {
            to = TargetFinder.center(hits.getLast().target());
        }
        Vector line = FxPlayer.converge(p, b, to);
        double len = line.length();
        if (len < 0.6) line = look;
        exec.fx().play(b.with(b.look().size(b.look().wide(), b.look().tall(), Math.max(0.8, len))), p.getLocation(), line, p);
    }

    private void fireComboBolt(Player p, Combatant me, ClassDef cls, WeaponFamily fam, WeaponFamily.Bolt b, Vector look) {
        Delivery.Projectile pr = new Delivery.Projectile(b.speed(), 0, b.pierce(), b.hitRadius(), b.range(), 1, 0, 1, 1, false,
                b.trail(), b.display(), b.returns(), List.of(), b.flight());
        SkillAction dmg = new SkillAction.Damage(Selector.primary(Selector.Who.ENEMIES), Scaled.constant(b.coefficient()),
                b.element(), false, true, false, true, b.hit());
        SkillDef def = defs.computeIfAbsent(fam, f -> basicDef(cls, f));
        SkillContext ctx = new SkillContext(p, me, def, 1, p.getEyeLocation(), look.clone(), null, 1.0);
        for (Fx.Sound snd : b.sounds()) exec.fx().sound(snd, p.getLocation());
        runtime.fire(pr, ctx, List.of(dmg));
    }

    /** Synthetic definition so combo actions and bolts have a skill context (basic attack, no attribution). */
    private static SkillDef basicDef(ClassDef cls, WeaponFamily f) {
        return new SkillDef("basic_" + f.type().id(), cls.id(), null, f.type().id(), List.of(), "", "stick", 1, 0,
                Scaled.ZERO, Scaled.ZERO, Scaled.ZERO, 0, SkillDef.Aim.DIRECTION, f.swingAttack().reach(),
                new Delivery.Instant(), List.of(), List.of(), Set.of("basic"));
    }
}
