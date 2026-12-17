package gg.resona.clazz.engine;

import gg.resona.clazz.skill.Delivery;
import gg.resona.clazz.skill.Fx;
import gg.resona.clazz.skill.Selector;
import gg.resona.clazz.skill.SkillAction;
import gg.resona.combat.CombatService;
import gg.resona.combat.Combatant;
import gg.resona.combat.DamageRequest;
import gg.resona.combat.DamageResult;
import gg.resona.combat.DamageType;
import gg.resona.combat.status.StatusEffectEngine;
import gg.resona.core.balance.Balance;
import gg.resona.profile.PlayerSession;
import gg.resona.profile.SessionRegistry;
import gg.resona.stat.Stat;
import org.bukkit.Location;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.UUID;

/** Executes {@link SkillAction}s in a {@link SkillContext}. Main thread only. */
public final class ActionExecutor {

    private final CombatService combat;
    private final SessionRegistry sessions;
    private final TargetFinder targets;
    private final FxPlayer fx;
    private final SkillRuntime runtime;
    private final SplittableRandom random = new SplittableRandom();

    public ActionExecutor(CombatService combat, SessionRegistry sessions, TargetFinder targets, FxPlayer fx, SkillRuntime runtime) {
        this.combat = combat;
        this.sessions = sessions;
        this.targets = targets;
        this.fx = fx;
        this.runtime = runtime;
    }

    public TargetFinder targets() {
        return targets;
    }

    public FxPlayer fx() {
        return fx;
    }

    /** Runs actions in order. Stops quietly when the caster left. */
    public void run(List<SkillAction> actions, SkillContext ctx) {
        for (SkillAction a : actions) {
            if (!ctx.valid()) return;
            run(a, ctx);
        }
    }

    private void run(SkillAction action, SkillContext ctx) {
        switch (action) {
            case SkillAction.Damage d -> damage(d, ctx);
            case SkillAction.Heal h -> heal(h, ctx);
            case SkillAction.Shield s -> shield(s, ctx);
            case SkillAction.Status s -> status(s, ctx);
            case SkillAction.Cleanse c -> {
                for (LivingEntity e : targets.select(withDefault(c.selector(), Selector.Who.ALLIES), ctx)) {
                    if (combat.effects().cleanse(e) > 0 || c.hit() != null) fx.hit(c.hit(), e);
                }
            }
            case SkillAction.Knockback k -> knockback(k, ctx);
            case SkillAction.Taunt t -> {
                int ticks = (int) Math.round(t.duration().at(ctx.rank()) * 20);
                boolean taunted = false;
                for (LivingEntity e : targets.select(withDefault(t.selector(), Selector.Who.ENEMIES), ctx)) {
                    if (e instanceof Mob m && targets.isEnemy(ctx.caster(), m)) {
                        runtime.taunt(m, ctx.caster(), ticks);
                        taunted = true;
                    }
                }
                if (taunted) tagCaster(ctx);
            }
            case SkillAction.RestoreMana m -> {
                PlayerSession s = sessions.active(ctx.caster());
                if (s != null) s.setMana(s.mana() + m.flat().at(ctx.rank()) + s.maxMana() * m.percent().at(ctx.rank()));
            }
            case SkillAction.Zone z -> runtime.zone(z, ctx);
            case SkillAction.Delay d -> runtime.delay(d, ctx);
            case SkillAction.Chain c -> chain(c, ctx);
            case SkillAction.Particles p -> fx.particles(p.spec(), ctx);
            case SkillAction.Sound s -> fx.sound(s.spec(), ctx);
        }
    }

    private static Selector withDefault(Selector s, Selector.Who who) {
        return s.who() == null ? s.withWho(who) : s;
    }

    // ------------------------------------------------------------------ actions

    private void damage(SkillAction.Damage d, SkillContext ctx) {
        Selector sel = withDefault(d.selector(), Selector.Who.ENEMIES);
        double coefficient = d.coefficient().at(ctx.rank()) * ctx.power();
        if (coefficient <= 0) return;
        for (LivingEntity e : targets.select(sel, ctx)) {
            if (e == ctx.caster()) continue;
            if (!targets.isEnemy(ctx.caster(), e)) continue;
            Combatant target = combat.resolve(e);
            if (target == null) continue;
            DamageRequest req = DamageRequest.builder(ctx.combatant(), target)
                    .type(d.basic() ? DamageType.PROJECTILE : d.dot() ? DamageType.DOT : DamageType.SKILL)
                    .element(d.element())
                    .coefficient(coefficient)
                    .canCrit(d.canCrit() != null ? d.canCrit() : !d.dot())
                    .ignoreArmor(d.ignoreArmor())
                    .aoe(sel.isArea())
                    .skill(d.basic() ? null : ctx.skill().id())
                    .build();
            DamageResult r = combat.deal(req);
            if (r.applied()) fx.hit(d.hit(), e);
        }
    }

    /** Healing/shield power: average weapon damage × coefficient × main-stat multiplier + target max health × percent. */
    double supportAmount(SkillContext ctx, double coefficient, double percent, Combatant target) {
        Combatant src = ctx.combatant();
        double weapon = (src.stats().get(Stat.WEAPON_DAMAGE_MIN) + src.stats().get(Stat.WEAPON_DAMAGE_MAX)) / 2.0;
        double base = weapon * coefficient * Balance.mainStatMultiplier(src.mainStatValue());
        return (base + target.maxHealth() * percent) * ctx.power();
    }

    private void heal(SkillAction.Heal h, SkillContext ctx) {
        double coef = h.coefficient().at(ctx.rank());
        double pct = h.percent().at(ctx.rank());
        for (LivingEntity e : targets.select(withDefault(h.selector(), Selector.Who.ALLIES), ctx)) {
            if (!targets.isAlly(ctx.caster(), e)) continue;
            Combatant t = combat.resolve(e);
            if (t == null) continue;
            double amount = supportAmount(ctx, coef, pct, t);
            if (amount <= 0) continue;
            combat.heal(ctx.combatant(), t, amount, false);
            fx.hit(h.hit(), e);
        }
    }

    private void shield(SkillAction.Shield s, SkillContext ctx) {
        double coef = s.coefficient().at(ctx.rank());
        double pct = s.percent().at(ctx.rank());
        int ticks = (int) Math.round(s.duration().at(ctx.rank()) * 20);
        double healing = 1 + Math.max(-0.9, ctx.combatant().stats().get(Stat.HEALING_PERCENT));
        for (LivingEntity e : targets.select(withDefault(s.selector(), Selector.Who.ALLIES), ctx)) {
            if (!targets.isAlly(ctx.caster(), e)) continue;
            Combatant t = combat.resolve(e);
            if (t == null) continue;
            double amount = supportAmount(ctx, coef, pct, t) * healing;
            if (amount < 1) continue;
            StatusEffectEngine.ApplyResult r = combat.applyEffect(e, "shield", ctx.combatant(), ticks, 1, amount, ctx.skill().id());
            if (r == StatusEffectEngine.ApplyResult.APPLIED || r == StatusEffectEngine.ApplyResult.REFRESHED) fx.hit(s.hit(), e);
        }
    }

    private void status(SkillAction.Status s, SkillContext ctx) {
        var def = combat.effects().registry() == null ? null : combat.effects().registry().find(s.effect()).orElse(null);
        if (def == null) return;
        Selector sel = withDefault(s.selector(), def.harmful() ? Selector.Who.ENEMIES : Selector.Who.ALLIES);
        double chance = s.chance().at(ctx.rank());
        int ticks = (int) Math.round(s.duration().at(ctx.rank()) * 20);
        boolean hitEnemy = false;
        for (LivingEntity e : targets.select(sel, ctx)) {
            if (def.harmful() && (e == ctx.caster() || !targets.isEnemy(ctx.caster(), e))) continue;
            if (chance < 1 && random.nextDouble() >= chance) continue;
            StatusEffectEngine.ApplyResult r = combat.applyEffect(e, s.effect(), ctx.combatant(), ticks, s.stacks(), 0, ctx.skill().id());
            boolean landed = r == StatusEffectEngine.ApplyResult.APPLIED || r == StatusEffectEngine.ApplyResult.REFRESHED
                    || r == StatusEffectEngine.ApplyResult.CONVERTED;
            if (landed) fx.hit(s.hit(), e);
            if (def.harmful() && r != StatusEffectEngine.ApplyResult.BLOCKED && r != StatusEffectEngine.ApplyResult.INVALID_TARGET) {
                hitEnemy = true;
                hostile(e, ctx);
            }
        }
        if (hitEnemy) tagCaster(ctx);
    }

    private void knockback(SkillAction.Knockback k, SkillContext ctx) {
        Location o = ctx.origin();
        boolean moved = false;
        for (LivingEntity e : targets.select(withDefault(k.selector(), Selector.Who.ENEMIES), ctx)) {
            if (e == ctx.caster() || !targets.isEnemy(ctx.caster(), e)) continue;
            Combatant c = combat.resolve(e);
            double resist = c == null ? 0 : Math.clamp(c.controlResistance(), 0, 1);
            if (resist >= 1) continue;
            Vector away = e.getLocation().toVector().subtract(o.toVector());
            away.setY(0);
            double dist = away.length();
            Vector dir = dist < 1e-3 ? Geometry.flatten(ctx.direction()) : away.multiply(1.0 / dist);
            Vector v;
            if (k.pull()) {
                double s = Math.min(k.strength(), Math.max(0.2, dist * 0.28));
                v = dir.multiply(-s);
            } else {
                v = dir.multiply(k.strength());
            }
            v.setY(k.vertical());
            v.multiply(1 - resist);
            e.setVelocity(v);
            hostile(e, ctx);
            moved = true;
        }
        if (moved) tagCaster(ctx);
    }

    private void chain(SkillAction.Chain c, SkillContext ctx) {
        int jumps = (int) Math.round(c.jumps().at(ctx.rank()));
        LivingEntity first = ctx.primary();
        if (first == null || !targets.isEnemy(ctx.caster(), first)) {
            first = nearestEnemy(ctx, ctx.origin(), c.range(), Set.of());
        }
        if (first == null) return;
        // a chain cast straight from the hand (not from a projectile or zone) starts its first link at the caster
        Location from = ctx.skill().delivery() instanceof Delivery.Instant && first == ctx.primary()
                ? ctx.caster().getEyeLocation().subtract(0, 0.3, 0) : null;
        chainStep(c, ctx, first, from, 0, jumps, new HashSet<>());
    }

    private void chainStep(SkillAction.Chain c, SkillContext ctx, LivingEntity target, Location from, int index, int jumps,
                           Set<UUID> visited) {
        if (!ctx.valid() || target == null || !target.isValid() || index >= jumps) return;
        visited.add(target.getUniqueId());
        Location at = TargetFinder.center(target);
        if (from != null) fx.link(c.link(), from, at);
        SkillContext hop = ctx.withOrigin(at).withPrimary(target).withPower(ctx.power() * Math.pow(c.falloff(), index));
        run(c.actions(), hop);
        if (index + 1 >= jumps) return;
        LivingEntity next = nearestEnemy(ctx, at, c.range(), visited);
        if (next == null) return;
        Runnable step = () -> chainStep(c, ctx, next, at, index + 1, jumps, visited);
        if (c.jumpDelay() <= 0) step.run();
        else runtime.later(ctx.caster().getUniqueId(), c.jumpDelay(), step);
    }

    private LivingEntity nearestEnemy(SkillContext ctx, Location around, double range, Set<UUID> exclude) {
        if (around.getWorld() == null) return null;
        LivingEntity best = null;
        double bestD = Double.MAX_VALUE;
        Vector from = around.toVector();
        for (LivingEntity e : around.getWorld().getNearbyLivingEntities(around, range, range, range)) {
            if (exclude.contains(e.getUniqueId()) || !targets.isEnemy(ctx.caster(), e)) continue;
            Vector c = e.getBoundingBox().getCenter();
            double d = c.distanceSquared(from);
            if (d > range * range || d >= bestD) continue;
            if (!TargetFinder.clearPath(around.getWorld(), from, c)) continue;
            best = e;
            bestD = d;
        }
        return best;
    }

    /** Status-only or displacement hits start combat like damage does. */
    private void tagCaster(SkillContext ctx) {
        PlayerSession s = sessions.active(ctx.caster());
        if (s != null) s.tagCombat(combat.config().combatTagMillis());
    }

    /** A harmful non-damage hit: provokes mobs and puts a player victim in combat. */
    private void hostile(LivingEntity e, SkillContext ctx) {
        provoke(e, ctx.caster());
        if (e instanceof Player victim) {
            PlayerSession vs = sessions.active(victim);
            if (vs != null) vs.tagCombat(combat.config().combatTagMillis());
        }
    }

    private static void provoke(LivingEntity e, Player caster) {
        if (e instanceof Mob m && m.getTarget() == null) m.setTarget(caster);
    }

    /** Draws a particle spec relative to the context (used by deliveries). */
    void draw(Fx.Particle spec, SkillContext ctx) {
        fx.particles(spec, ctx);
    }
}
