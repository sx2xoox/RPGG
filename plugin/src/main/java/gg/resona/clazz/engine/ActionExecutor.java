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
    private final WhipMotion whip;
    private final SkillRuntime runtime;
    private final SplittableRandom random = new SplittableRandom();
    private SkillModifiers modifiers = SkillModifiers.NONE;

    public ActionExecutor(CombatService combat, SessionRegistry sessions, TargetFinder targets, FxPlayer fx, SkillRuntime runtime) {
        this.combat = combat;
        this.sessions = sessions;
        this.targets = targets;
        this.fx = fx;
        this.whip = new WhipMotion(fx);
        this.runtime = runtime;
    }

    void modifiers(SkillModifiers m) {
        this.modifiers = m;
    }

    /** Talent power of the context's skill for its caster (1 for basic attacks). */
    private double talentPower(SkillContext ctx, boolean basic) {
        if (basic) return 1;
        PlayerSession s = sessions.active(ctx.caster());
        return s == null ? 1 : Math.max(0, modifiers.power(s, ctx.skill()));
    }

    public TargetFinder targets() {
        return targets;
    }

    WhipMotion whip() {
        return whip;
    }

    public FxPlayer fx() {
        return fx;
    }

    /** Runs actions in order. Stops quietly when the caster left. */
    public void run(List<SkillAction> actions, SkillContext ctx) {
        for (SkillAction a : actions) {                           // the whip leaves first: hits listed above it wait for its tip
            if (a instanceof SkillAction.Drawn d && d.arm() && ctx.valid()) lashOut(d, ctx);
        }
        for (SkillAction a : actions) {
            if (!ctx.valid()) return;
            run(a, ctx);
        }
    }

    private void lashOut(SkillAction.Drawn d, SkillContext ctx) {
        whip.strike(sessions.active(ctx.caster()), WhipMotion.ticks(d.book()));
    }

    private void run(SkillAction action, SkillContext ctx) {
        switch (action) {
            case SkillAction.Damage d -> damage(d, ctx);
            case SkillAction.Heal h -> heal(h, ctx);
            case SkillAction.Shield s -> shield(s, ctx);
            case SkillAction.Status s -> status(s, ctx);
            case SkillAction.Cleanse c -> {
                for (LivingEntity e : select(withDefault(c.selector(), Selector.Who.ALLIES), ctx)) {
                    int n = c.max() > 0 ? combat.effects().cleanse(e, c.max()) : combat.effects().cleanse(e);
                    if (n > 0 || c.hit() != null) fx.hit(c.hit(), e);
                }
            }
            case SkillAction.Knockback k -> knockback(k, ctx);
            case SkillAction.Taunt t -> {
                int ticks = (int) Math.round(t.duration().at(ctx.rank()) * 20);
                boolean taunted = false;
                for (LivingEntity e : select(withDefault(t.selector(), Selector.Who.ENEMIES), ctx)) {
                    if (e instanceof Mob m && targets.isEnemy(ctx.caster(), m)) {
                        runtime.taunt(m, ctx.caster(), ticks);
                        taunted = true;
                    }
                }
                if (taunted) tagCaster(ctx);
            }
            case SkillAction.RestoreMana m -> {
                if (m.selector() == null) {
                    restoreMana(sessions.active(ctx.caster()), m, ctx);
                } else {
                    for (LivingEntity e : select(withDefault(m.selector(), Selector.Who.ALLIES), ctx)) {
                        if (e instanceof Player pl && targets.isAlly(ctx.caster(), pl)) restoreMana(sessions.active(pl), m, ctx);
                    }
                }
            }
            case SkillAction.Zone z -> runtime.zone(z, ctx);
            case SkillAction.Delay d -> runtime.delay(d, ctx);
            case SkillAction.Chain c -> chain(c, ctx);
            case SkillAction.Hasten h -> hasten(h, ctx);
            case SkillAction.Rewind r -> rewind(r, ctx);
            case SkillAction.Hop h -> hop(h, ctx);
            case SkillAction.Dart d -> dart(d, ctx);
            case SkillAction.Particles p -> fx.particles(p.spec(), ctx);
            case SkillAction.Sound s -> fx.sound(s.spec(), ctx);
            case SkillAction.Show s -> runtime.show(s, ctx);
            case SkillAction.Drawn d -> {
                if (d.arm()) {
                    ctx.caster().swingMainHand();
                    lashOut(d, ctx);
                }
                if (d.book().name().startsWith("lash") && !d.book().look().link() && ctx.direction() != null) {
                    Player p = ctx.caster();
                    Vector aim = ctx.direction().clone().normalize().multiply(d.book().look().length() + 1);
                    fx.play(d.book(), p.getLocation(), FxPlayer.converge(p, d.book(), p.getEyeLocation().add(aim)), p);
                } else {
                    fx.play(d.book(), ctx);
                }
            }
            case SkillAction.Rain r -> fx.rain(r, FxPlayer.anchor(r.book().at(), ctx), ctx.direction());
            case SkillAction.Rubble r -> fx.rubble(r, FxPlayer.anchor(r.at(), ctx), ctx.direction());
            case SkillAction.RemoveStatus r -> {
                for (LivingEntity e : select(r.selector(), ctx)) combat.effects().removeStacks(e, r.effect(), r.stacks());
            }
            case SkillAction.When w -> when(w, ctx);
            case SkillAction.ScaleByStacks sb -> {
                LivingEntity holder = sb.ofCaster() ? ctx.caster() : ctx.primary();
                int stacks = holder == null ? 0 : combat.effects().stacks(holder, sb.effect());
                run(sb.action(), ctx.withPower(ctx.power() * stackScale(stacks, sb.perStack(), sb.max())));
            }
            case SkillAction.Guard g -> guard(g, ctx);
        }
    }

    private static void restoreMana(PlayerSession s, SkillAction.RestoreMana m, SkillContext ctx) {
        if (s != null) s.setMana(s.mana() + m.flat().at(ctx.rank()) + s.maxMana() * m.percent().at(ctx.rank()));
    }

    /** Power multiplier of {@code scale_by_stacks}: 1 + perStack × min(stacks, max). */
    static double stackScale(int stacks, double perStack, int max) {
        return 1 + perStack * Math.clamp(stacks, 0, Math.max(0, max));
    }

    /** Extra filter on selected entities while a per-target {@code when} runs (main thread, nested safely). */
    private java.util.function.Predicate<LivingEntity> filter;

    private List<LivingEntity> select(Selector sel, SkillContext ctx) {
        List<LivingEntity> all = targets.select(sel, ctx);
        if (filter == null || all.isEmpty()) return all;
        List<LivingEntity> out = new java.util.ArrayList<>(all.size());
        for (LivingEntity e : all) if (filter.test(e)) out.add(e);
        return out;
    }

    private void when(SkillAction.When w, SkillContext ctx) {
        switch (w.condition()) {
            case SkillAction.Condition.HasStatus hs when hs.ofCaster() -> {
                if (combat.effects().stacks(ctx.caster(), hs.effect()) >= hs.minStacks()) run(w.action(), ctx);
            }
            case SkillAction.Condition.HasStatus hs -> perTarget(e -> combat.effects().stacks(e, hs.effect()) >= hs.minStacks(), w, ctx);
            case SkillAction.Condition.Behind b -> perTarget(e -> Footing.behind(ctx.caster(), e), w, ctx);
            case SkillAction.Condition.PreviousSkill ps -> {
                PlayerSession s = sessions.active(ctx.caster());
                CasterState st = s == null ? null : s.attachment(CasterState.KEY);
                if (previousMatches(st == null ? null : st.previousSkill, ctx.skill().id(), ps.same())) run(w.action(), ctx);
            }
            case SkillAction.Condition.CasterWithin cw -> {
                Location c = ctx.caster().getLocation();
                Location o = ctx.origin();
                if (o.getWorld() != null && o.getWorld().equals(c.getWorld())) {
                    double dx = c.getX() - o.getX(), dz = c.getZ() - o.getZ();
                    if (dx * dx + dz * dz <= cw.radius() * cw.radius() && Math.abs(c.getY() - o.getY()) <= 3) run(w.action(), ctx);
                }
            }
        }
    }

    /** Runs the wrapped action on those selected entities that pass; a drawing at the primary follows the primary's answer. */
    private void perTarget(java.util.function.Predicate<LivingEntity> test, SkillAction.When w, SkillContext ctx) {
        if (w.action() instanceof SkillAction.Drawn || w.action() instanceof SkillAction.Sound) {
            if (ctx.primary() != null && test.test(ctx.primary())) run(w.action(), ctx);
            return;
        }
        java.util.function.Predicate<LivingEntity> prev = filter;
        filter = prev == null ? test : prev.and(test);
        try {
            run(w.action(), ctx);
        } finally {
            filter = prev;
        }
    }

    private void hasten(SkillAction.Hasten h, SkillContext ctx) {
        PlayerSession s = sessions.active(ctx.caster());
        CasterState st = s == null ? null : s.attachment(CasterState.KEY);
        if (st == null) return;
        long now = System.currentTimeMillis(), off = Math.round(h.seconds().at(ctx.rank()) * 1000);
        String self = ctx.skill().id();
        st.readyAt.replaceAll((id, at) -> id.equals(self) || at <= now ? at : Math.max(now, at - off));
    }

    private void rewind(SkillAction.Rewind r, SkillContext ctx) {
        LivingEntity target = ctx.primary();
        PlayerSession s = sessions.active(ctx.caster());
        if (s == null || target == null || !targets.isEnemy(ctx.caster(), target)) return;
        CasterState st = s.attachment(CasterState.KEY, CasterState::new);
        CasterState.Tally tally = new CasterState.Tally(target.getUniqueId());
        st.tallies.add(tally);
        // the owner may leave before the end: later() drops the task then, and the session with its tallies goes too
        runtime.later(ctx.caster().getUniqueId(), r.ticks(), () -> {
            st.tallies.remove(tally);
            if (!ctx.valid() || !target.isValid() || !targets.isEnemy(ctx.caster(), target)) return;
            Combatant t = combat.resolve(target);
            double amount = tally.sum * r.share().at(ctx.rank());
            if (t != null && amount >= 1) {
                combat.deal(DamageRequest.builder(ctx.combatant(), t).type(DamageType.TRUE).element(r.element()).flat(amount)
                        .canCrit(false).noLifeSteal(true).skill(ctx.skill().id()).build());
            }
            if (target.isValid()) run(r.actions(), ctx.withOrigin(TargetFinder.center(target)));
        });
    }

    /** Called for every hit a caster lands: feeds the running {@code rewind}s on that target. */
    public void dealt(PlayerSession s, LivingEntity target, double amount) {
        CasterState st = s.attachment(CasterState.KEY);
        if (st == null || st.tallies.isEmpty() || target == null) return;
        for (CasterState.Tally t : st.tallies) if (t.target.equals(target.getUniqueId())) t.sum += amount;
    }

    /** Blocks a hop covers per block/tick of launch speed: nine ticks in the air under vanilla drag, then a short slide. */
    private static final double HOP_REACH = 6.8;

    private void hop(SkillAction.Hop h, SkillContext ctx) {
        Player p = ctx.caster();
        PlayerSession s = sessions.active(p);
        CasterState st = s == null ? null : s.attachment(CasterState.KEY);
        if (st != null && st.motion != null || !combat.canAct(p)) return;
        Vector v = Geometry.horizontal(p.getLocation().getYaw()).multiply(-h.distance() / HOP_REACH);
        p.setVelocity(v.setY(h.lift()));
        p.setFallDistance(0);
    }

    private void dart(SkillAction.Dart d, SkillContext ctx) {
        Player p = ctx.caster();
        PlayerSession s = sessions.active(p);
        if (s == null) return;
        List<UUID> struck = s.attachment(CasterState.KEY, CasterState::new).struck;
        LivingEntity next = null;
        int bestRank = Integer.MAX_VALUE;
        double bestD = 0;
        for (LivingEntity e : p.getWorld().getNearbyLivingEntities(p.getLocation(), d.range(), 4, d.range())) {
            if (!targets.isEnemy(p, e)) continue;
            double dist = e.getLocation().distanceSquared(p.getLocation());
            int rank = struck.indexOf(e.getUniqueId()); // -1: not struck yet; later in the list = more recent
            if (dist > d.range() * d.range() || rank > bestRank || rank == bestRank && dist >= bestD) continue;
            if (!TargetFinder.clearPath(p.getWorld(), p.getEyeLocation().toVector(), e.getBoundingBox().getCenter())) continue;
            next = e;
            bestRank = rank;
            bestD = dist;
        }
        if (next == null) return;
        struck.remove(next.getUniqueId());
        struck.add(next.getUniqueId());
        if (struck.size() > 24) struck.removeFirst();
        double near = d.reach() + next.getWidth() / 2 + 0.8;
        Vector to = next.getLocation().toVector().subtract(p.getLocation().toVector()).setY(0);
        boolean ahead = to.lengthSquared() < 1e-6 || to.clone().normalize().dot(Geometry.horizontal(p.getLocation().getYaw())) > 0.5;
        if (to.lengthSquared() > near * near || !ahead) {
            // walled off: no hit from afar
            if (!Footing.approach(p, next, d.reach()) && to.lengthSquared() > near * near) return;
            to = next.getLocation().toVector().subtract(p.getLocation().toVector()).setY(0);
        }
        Vector dir = to.lengthSquared() < 1e-6 ? ctx.direction() : to.normalize();
        run(d.actions(), ctx.withOrigin(TargetFinder.center(next)).withPrimary(next).withDirection(dir));
    }

    /** {@code previous_skill}: no previous skill counts as different. */
    static boolean previousMatches(String previous, String current, boolean wantSame) {
        boolean same = previous != null && previous.equals(current);
        return same == wantSame;
    }

    private void guard(SkillAction.Guard g, SkillContext ctx) {
        PlayerSession s = sessions.active(ctx.caster());
        if (s == null) return;
        CasterState st = s.attachment(CasterState.KEY, CasterState::new);
        long ticks = Math.max(1, Math.round(g.duration().at(ctx.rank()) * 20));
        st.guard = new CasterState.GuardState(g, ctx, runtime.tick() + ticks);
    }

    /**
     * Applies an active guard to damage the caster is about to take: returns the reduced amount and
     * schedules the counter (next tick, from the caster toward the attacker) for the first attackers in range.
     */
    public double guarded(PlayerSession s, LivingEntity attacker, double amount) {
        CasterState st = s.attachment(CasterState.KEY);
        if (st == null || st.guard == null) return amount;
        CasterState.GuardState gs = st.guard;
        if (runtime.tick() > gs.untilTick || !gs.ctx.valid()) {
            st.guard = null;
            return amount;
        }
        Player p = s.player();
        double reduced = amount * (1 - Math.clamp(gs.spec.reduction(), 0, 1));
        fx.sound(GUARD_SOUND, p.getLocation());
        if (attacker != null && attacker != p && gs.counters < gs.spec.maxCounters() && !gs.spec.counter().isEmpty()
                && attacker.getWorld().equals(p.getWorld())
                && attacker.getLocation().distanceSquared(p.getLocation()) <= gs.spec.counterRange() * gs.spec.counterRange()) {
            gs.counters++;
            runtime.later(p.getUniqueId(), 1, () -> {
                if (!p.isOnline() || p.isDead() || !attacker.isValid()) return;
                Vector dir = attacker.getLocation().toVector().subtract(p.getLocation().toVector());
                dir.setY(0);
                Vector aim = dir.lengthSquared() < 1e-6 ? Geometry.horizontal(p.getLocation().getYaw()) : dir.normalize();
                SkillContext c = gs.ctx.withOrigin(p.getLocation()).withDirection(aim).withPrimary(attacker);
                run(gs.spec.counter(), c);
            });
        }
        return reduced;
    }

    private static final Fx.Sound GUARD_SOUND = new Fx.Sound("minecraft:item.shield.block", 0.8f, 1.5f, Fx.At.CASTER);

    private static Selector withDefault(Selector s, Selector.Who who) {
        return s.who() == null ? s.withWho(who) : s;
    }

    // ------------------------------------------------------------------ actions

    /** Last area-telegraph draw per caster+shape, so zone pulses and multi-action skills do not redraw every tick. */
    private final java.util.Map<String, Long> telegraphAt = new java.util.HashMap<>();

    /**
     * Draws the judged area on the ground (sector / disc / lane) in the action's colour. This is what
     * makes a skill's range readable regardless of its authored particles; throttled per caster and
     * shape so channels and zones pulse instead of flooding.
     */
    private void telegraph(Selector sel, SkillContext ctx, String color) {
        if (!sel.isArea()) return;
        String key = ctx.caster().getUniqueId() + "|" + sel.shape() + "|" + Math.round(sel.radius() * 2)
                + "|" + Math.round(sel.length() * 2) + "|" + Math.round(sel.angle());
        long now = runtime.tick();
        Long last = telegraphAt.get(key);
        if (last != null && now - last < 14) return;
        telegraphAt.put(key, now);
        if (telegraphAt.size() > 512) telegraphAt.clear();
        Location center = switch (sel.anchor()) {
            case CASTER -> ctx.caster().getLocation();
            case PRIMARY -> ctx.primary() != null && ctx.primary().isValid() ? ctx.primary().getLocation() : ctx.origin();
            case ORIGIN -> ctx.origin();
        };
        Vector dir = ctx.direction();
        if (dir == null || dir.getX() * dir.getX() + dir.getZ() * dir.getZ() < 1e-6) {
            dir = Geometry.horizontal(ctx.caster().getLocation().getYaw());
        }
        if (sel.shape() == Selector.Shape.CIRCLE && sel.offset() != 0 && center.getWorld() != null) {
            center = TargetFinder.offsetCenter(center.getWorld(), center, Geometry.flatten(dir), sel.offset());
        }
        // line areas start at the caster's chest / origin; the lane is drawn from that same start
        fx.areaTelegraph(center, dir, sel, color);
    }

    private void damage(SkillAction.Damage d, SkillContext ctx) {
        Selector sel = withDefault(d.selector(), Selector.Who.ENEMIES);
        double coefficient = d.coefficient().at(ctx.rank()) * ctx.power() * talentPower(ctx, d.basic());
        if (coefficient <= 0) return;
        // drawn skills show their own area; the particle outline is for the rest
        boolean drawn = d.hit() != null && d.hit().flash() != null;
        if (!d.dot() && !d.basic() && !drawn) telegraph(sel, ctx, d.element() == null ? "physical" : d.element().id());
        for (LivingEntity e : select(sel, ctx)) {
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
            if (r.applied()) {
                fx.hit(d.hit(), e, d.dot() ? 0 : whip.landing(ctx.caster()));
                if (!d.basic()) modifiers.skillHit(ctx.caster(), ctx.skill(), e);
            }
        }
    }

    /** Healing/shield power: average weapon damage × coefficient × main-stat multiplier + target max health × percent. */
    double supportAmount(SkillContext ctx, double coefficient, double percent, Combatant target) {
        Combatant src = ctx.combatant();
        double weapon = (src.stats().get(Stat.WEAPON_DAMAGE_MIN) + src.stats().get(Stat.WEAPON_DAMAGE_MAX)) / 2.0;
        double base = weapon * coefficient * Balance.mainStatMultiplier(src.mainStatValue());
        return (base + target.maxHealth() * percent) * ctx.power() * talentPower(ctx, false);
    }

    private void heal(SkillAction.Heal h, SkillContext ctx) {
        telegraph(withDefault(h.selector(), Selector.Who.ALLIES), ctx, "success");
        double coef = h.coefficient().at(ctx.rank());
        double pct = h.percent().at(ctx.rank());
        double most = 0;
        for (LivingEntity e : select(withDefault(h.selector(), Selector.Who.ALLIES), ctx)) {
            if (!targets.isAlly(ctx.caster(), e)) continue;
            Combatant t = combat.resolve(e);
            if (t == null) continue;
            double amount = supportAmount(ctx, coef, pct, t);
            if (amount <= 0) continue;
            most = Math.max(most, amount);
            combat.heal(ctx.combatant(), t, amount, false);
            fx.hit(h.hit(), e);
        }
        if (most > 0) runtime.answer(ctx, most);
    }

    /** A bell tower repeats part of a heal for the allies around it. */
    void answered(SkillContext zone, double radius, double amount) {
        Selector around = new Selector(Selector.Target.AREA, Selector.Who.ALLIES, Selector.Shape.CIRCLE, radius, 0, 0, 0,
                Selector.Anchor.ORIGIN, Selector.DEFAULT_MAX, true, true);
        boolean any = false;
        for (LivingEntity e : targets.select(around, zone)) {
            Combatant t = combat.resolve(e);
            if (t == null || !targets.isAlly(zone.caster(), e)) continue;
            combat.heal(zone.combatant(), t, amount, false);
            fx.play(Fx.Book.of("flare", "set", 1.1).place(1.2, 0, 0), e.getLocation(), null, null);
            any = true;
        }
        if (!any) return;
        fx.play(Fx.Book.of("wave", "gold", radius).place(0.1, 0, 0), zone.origin(), null, null);
        fx.play(Fx.Book.of("toll", "gold", 1.5).place(3.6, 0, 0), zone.origin(), null, null);
        fx.sound(ANSWER_SOUND, zone.origin());
    }

    private static final Fx.Sound ANSWER_SOUND = new Fx.Sound("minecraft:block.bell.use", 0.5f, 1.6f, Fx.At.ORIGIN);

    private void shield(SkillAction.Shield s, SkillContext ctx) {
        telegraph(withDefault(s.selector(), Selector.Who.ALLIES), ctx, "secondary");
        double coef = s.coefficient().at(ctx.rank());
        double pct = s.percent().at(ctx.rank());
        int ticks = (int) Math.round(s.duration().at(ctx.rank()) * 20);
        double healing = 1 + Math.max(-0.9, ctx.combatant().stats().get(Stat.HEALING_PERCENT));
        for (LivingEntity e : select(withDefault(s.selector(), Selector.Who.ALLIES), ctx)) {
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
        telegraph(sel, ctx, def.harmful() ? "void" : "success");
        double chance = s.chance().at(ctx.rank());
        int ticks = (int) Math.round(s.duration().at(ctx.rank()) * 20);
        boolean hitEnemy = false;
        for (LivingEntity e : select(sel, ctx)) {
            if (def.harmful() && (e == ctx.caster() || !targets.isEnemy(ctx.caster(), e))) continue;
            int stacks = s.stacks();
            if (s.stacksFrom() != null) {
                LivingEntity holder = s.stacksFrom().ofCaster() ? ctx.caster() : e;
                stacks = combat.effects().stacks(holder, s.stacksFrom().effect());
                if (stacks <= 0) continue;
            }
            if (chance < 1 && random.nextDouble() >= chance) continue;
            StatusEffectEngine.ApplyResult r = combat.applyEffect(e, s.effect(), ctx.combatant(), ticks, stacks, 0, ctx.skill().id());
            boolean landed = r == StatusEffectEngine.ApplyResult.APPLIED || r == StatusEffectEngine.ApplyResult.REFRESHED
                    || r == StatusEffectEngine.ApplyResult.CONVERTED;
            if (landed) fx.hit(s.hit(), e);
            if (def.harmful() && r != StatusEffectEngine.ApplyResult.BLOCKED && r != StatusEffectEngine.ApplyResult.INVALID_TARGET) {
                hitEnemy = true;
                hostile(e, ctx);
                modifiers.skillHit(ctx.caster(), ctx.skill(), e);
            }
        }
        if (hitEnemy) tagCaster(ctx);
    }

    /** Knockback/pull strength on player targets (PvP: displacement chains would make escape impossible). */
    static final double PVP_DISPLACEMENT_FACTOR = 0.5;

    private void knockback(SkillAction.Knockback k, SkillContext ctx) {
        Location o = k.fromCaster() ? ctx.caster().getLocation() : ctx.origin();
        boolean moved = false;
        for (LivingEntity e : select(withDefault(k.selector(), Selector.Who.ENEMIES), ctx)) {
            if (e == ctx.caster() || !targets.isEnemy(ctx.caster(), e)) continue;
            if (!k.players() && e instanceof Player) continue;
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
            if (e instanceof Player) v.multiply(PVP_DISPLACEMENT_FACTOR);
            e.setVelocity(v);
            hostile(e, ctx);
            moved = true;
        }
        if (moved) tagCaster(ctx);
    }

    private void chain(SkillAction.Chain c, SkillContext ctx) {
        int jumps = (int) Math.round(c.jumps().at(ctx.rank()));
        if (c.allies()) {
            LivingEntity one = ctx.primary() != null && ctx.primary().isValid() && targets.isAlly(ctx.caster(), ctx.primary()) ? ctx.primary() : ctx.caster();
            chainStep(c, ctx, one, one == ctx.caster() ? null : ctx.caster().getEyeLocation().subtract(0, 0.3, 0), 0, jumps, new HashSet<>());
            return;
        }
        LivingEntity first = ctx.primary();
        boolean aimed = first != null;
        if (first == null || !targets.isEnemy(ctx.caster(), first)) {
            first = nearestEnemy(ctx, ctx.origin(), c.range(), Set.of());
        }
        if (first == null) return;
        // a chain cast straight from the hand (not from a projectile or zone) starts its first link at the caster
        boolean hand = ctx.skill().delivery() instanceof Delivery.Instant && first == ctx.primary()
                || ctx.skill().delivery() instanceof Delivery.Channel && !aimed;
        Location from = hand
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
        LivingEntity near = nearest(ctx, at, c.range(), visited, c.allies());
        LivingEntity next = near == null && c.allies() && index == 0 ? target : near;
        if (next == null) return;
        Runnable step = () -> chainStep(c, ctx, next, at, index + 1, jumps, visited);
        if (c.jumpDelay() <= 0) step.run();
        else runtime.later(ctx.caster().getUniqueId(), c.jumpDelay(), step);
    }

    LivingEntity nearestEnemy(SkillContext ctx, Location around, double range, Set<UUID> exclude) {
        return nearest(ctx, around, range, exclude, false);
    }

    private LivingEntity nearest(SkillContext ctx, Location around, double range, Set<UUID> exclude, boolean allies) {
        if (around.getWorld() == null) return null;
        LivingEntity best = null;
        double bestD = Double.MAX_VALUE;
        Vector from = around.toVector();
        for (LivingEntity e : around.getWorld().getNearbyLivingEntities(around, range, range, range)) {
            if (exclude.contains(e.getUniqueId()) || !(allies ? targets.isAlly(ctx.caster(), e) : targets.isEnemy(ctx.caster(), e))) continue;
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
