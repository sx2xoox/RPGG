package gg.resona.combat.engine;

import gg.resona.combat.CombatService;
import gg.resona.combat.Combatant;
import gg.resona.combat.DamageRequest;
import gg.resona.combat.DamageResult;
import gg.resona.combat.DamageResult.Outcome;
import gg.resona.combat.DamageType;
import gg.resona.combat.Element;
import gg.resona.combat.display.DamageIndicators;
import gg.resona.combat.event.RpgDamageEvent;
import gg.resona.combat.event.RpgPostDamageEvent;
import gg.resona.combat.status.StatusEffectEngine;
import gg.resona.core.balance.Balance;
import gg.resona.core.balance.Balance.MobRank;
import gg.resona.profile.PlayerSession;
import gg.resona.profile.SessionRegistry;
import gg.resona.stat.Stat;
import gg.resona.stat.StatSheet;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;

import java.util.SplittableRandom;
import java.util.UUID;

/**
 * Applies {@link DamageRequest}s: computes the amount with {@link DamageFormula}, fires the pre/post
 * events, consumes shields, writes the health pool, records contributions, tags combat, shows
 * indicators, resolves life steal and thorns, and hands zero-health targets to {@link DeathManager}.
 */
public final class DamageEngine {

    /** Proc chains (damage → post event → more damage) deeper than this are dropped. */
    private static final int MAX_DEPTH = 6;

    private final CombatService service;
    private final SessionRegistry sessions;
    private final StatusEffectEngine status;
    private final DamageIndicators indicators;
    private final DeathManager deaths;
    private final SplittableRandom random = new SplittableRandom();
    private final LifeStealBudget lifeSteal = new LifeStealBudget();
    private int depth;

    public DamageEngine(CombatService service, SessionRegistry sessions, StatusEffectEngine status,
                        DamageIndicators indicators, DeathManager deaths) {
        this.service = service;
        this.sessions = sessions;
        this.status = status;
        this.indicators = indicators;
        this.deaths = deaths;
    }

    public DamageResult deal(DamageRequest r) {
        if (depth >= MAX_DEPTH) return DamageResult.none(r, Outcome.CANCELLED);
        depth++;
        try {
            return apply(r);
        } finally {
            depth--;
        }
    }

    private DamageResult apply(DamageRequest r) {
        CombatConfig cfg = service.config();
        Combatant t = r.target();
        LivingEntity te = t.entity();
        if (te == null || t.isSnapshot() || !te.isValid() || te.isDead() || t.health() <= 0 || deaths.isDying(te)) {
            return DamageResult.none(r, Outcome.INVALID_TARGET);
        }
        PlayerSession targetSession = t.isPlayer() && te instanceof Player tp ? sessions.active(tp) : null;
        if (t.isPlayer() && targetSession == null) return DamageResult.none(r, Outcome.INVALID_TARGET);
        long nowMs = System.currentTimeMillis();
        if (targetSession != null && r.type() != DamageType.TRUE && service.state(targetSession).protectedUntil > nowMs) {
            return DamageResult.none(r, Outcome.INVALID_TARGET);
        }
        Combatant a = r.attacker();
        if (!service.harmAllowed(a, t)) return DamageResult.none(r, Outcome.PVP_BLOCKED);

        DamageFormula.Inputs in = inputs(r, a, t, te, cfg);
        DamageFormula.Outcome o = DamageFormula.compute(in, random::nextDouble);
        if (o.dodged()) {
            if (!r.silent()) indicators.dodge(a, t);
            DamageResult res = new DamageResult(r, 0, 0, 0, false, true, false, Outcome.DODGED);
            new RpgPostDamageEvent(res).callEvent();
            return res;
        }

        RpgDamageEvent pre = new RpgDamageEvent(r, o.amount(), o.crit());
        pre.callEvent();
        if (pre.isCancelled()) return DamageResult.none(r, Outcome.CANCELLED);
        // The target may have died or been removed by a listener.
        if (t.health() <= 0 || !te.isValid() || deaths.isDying(te)) return DamageResult.none(r, Outcome.INVALID_TARGET);
        double amount = pre.amount();
        if (a != null && a.isPlayer() && service.logsDamage(a.uuid())) log(r, t, in, o, amount);

        double afterShield = status.absorb(te, amount);
        double absorbed = amount - afterShield;
        double before = t.health();
        t.setHealth(before - afterShield);
        double applied = before - t.health();
        double effective = applied + absorbed;

        UUID creditor = a != null && a.isPlayer() ? a.uuid() : null;
        if (creditor != null && !t.isPlayer() && !t.isDummy()) service.tracker().record(t.uuid(), creditor, effective, nowMs);

        if (r.type() != DamageType.ENVIRONMENT) {
            if (targetSession != null) targetSession.tagCombat(cfg.combatTagMillis());
            if (creditor != null) {
                Player ap = org.bukkit.Bukkit.getPlayer(creditor);
                PlayerSession as = ap == null ? null : sessions.active(ap);
                if (as != null && !creditor.equals(t.uuid())) as.tagCombat(cfg.combatTagMillis());
            }
        }
        if (targetSession != null) {
            CombatState st = service.state(targetSession);
            st.lastHitAt = nowMs;
            st.lastAttackerName = a == null ? null : a.displayName();
            st.lastAttackerType = a == null ? null : a.typeId();
            st.lastCause = r.environmentCause();
        }
        if (!r.fromVanilla() && effective > 0) te.playHurtAnimation(0);
        if (!r.silent()) indicators.damage(a, t, r, amount, o.crit(), absorbed, applied);

        if (a != null && effective > 0) lifeSteal(r, a, effective, cfg);
        if (a != null && r.type() == DamageType.MELEE && !r.noThorns() && !a.isSnapshot()) thorns(t, a);

        DamageResult res = new DamageResult(r, applied, absorbed, amount, o.crit(), false, t.health() <= 0, Outcome.APPLIED);
        new RpgPostDamageEvent(res).callEvent();
        // Re-check: a post-damage listener may have saved the target (cheat death, heal on hit).
        if (t.health() <= 0) deaths.onZero(t, a, r);
        return res;
    }

    /** One line per hit with every term of {@link DamageFormula#compute} ({@code /rpgcombat log}). */
    private void log(DamageRequest r, Combatant t, DamageFormula.Inputs in, DamageFormula.Outcome o, double finalAmount) {
        service.recordDamageLog(r.attacker().uuid(), r.sourceSkill(), in.coefficient(), finalAmount, o.crit());
        double stat = Balance.mainStatMultiplier(Math.max(0, in.mainStat()));
        double level = in.attackerLevel() > 0 ? Balance.levelDiffDamageFactor(in.attackerLevel(), in.defenderLevel()) : 1;
        service.logger().info(String.format(java.util.Locale.ROOT,
                "[dmg] %s skill=%s type=%s el=%s coef=%.3f weapon=%.0f-%.0f main=%.0f(x%.3f) amp=x%.3f crit=%s(x%.2f) "
                        + "mitig=%.3f lvl=%d>%d(x%.3f) dealt=x%.3f taken=x%.3f dr=%.3f -> formula=%.0f final=%.0f target=%s",
                gg.resona.core.text.Text.plain(r.attacker().displayName()), r.sourceSkill(), r.type(), in.element(), in.coefficient(), in.weaponMin(), in.weaponMax(),
                in.mainStat(), stat, Math.max(0.1, 1 + in.amplifier()), o.crit(), o.crit() ? Math.max(1, in.critDamage()) : 1.0,
                o.mitigation(), in.attackerLevel(), in.defenderLevel(), level, in.dealtMultiplier(), in.takenMultiplier(),
                in.damageReduction(), o.amount(), finalAmount, t.typeId()));
    }

    private DamageFormula.Inputs inputs(DamageRequest r, Combatant a, Combatant t, LivingEntity te, CombatConfig cfg) {
        StatSheet ts = t.stats();
        Element el = r.element();
        double defense = ts.get(el.defenseStat()) * status.defenseMultiplier(te);
        double taken = status.takenMultiplier(te) * t.elementTaken(el);
        if (t.weakness() == el) taken *= 1 + cfg.weaknessBonus();
        double dr = ts.get(Stat.DAMAGE_REDUCTION);
        double dodge = ts.get(Stat.DODGE_CHANCE);
        if (a == null) {
            return new DamageFormula.Inputs(r.type(), el, r.coefficient(), r.hasFlatBase() ? r.flatBase() : 0,
                    0, 0, 0, 0, 0, 1, false, 0, t.level(), defense, 0, r.ignoreArmor(), 1, taken, dr, dodge, r.type().dodgeable());
        }
        StatSheet as = a.stats();
        boolean skill = r.sourceSkill() != null && (r.type() == DamageType.SKILL || r.type() == DamageType.DOT);
        double amp = DamageFormula.amplifier(as, el, skill, t.rank() != MobRank.NORMAL);
        double dealt = a.isSnapshot() && a instanceof SnapshotCombatant snap ? snap.dealtMultiplier() : status.dealtMultiplier(a.entity());
        return new DamageFormula.Inputs(r.type(), el, r.coefficient(), r.flatBase(),
                as.get(Stat.WEAPON_DAMAGE_MIN), as.get(Stat.WEAPON_DAMAGE_MAX), a.mainStatValue(), amp,
                Balance.critChanceWithBonus(as.get(Stat.CRIT_CHANCE), r.critBonus()), as.get(Stat.CRIT_DAMAGE), r.canCrit(),
                Math.max(1, a.level()), t.level(), defense, as.get(Stat.ARMOR_PENETRATION), r.ignoreArmor(),
                dealt, taken, dr, dodge, r.type().dodgeable());
    }

    private void lifeSteal(DamageRequest r, Combatant a, double effective, CombatConfig cfg) {
        if (r.noLifeSteal() || !r.type().lifeStealable()) return;
        double ls = a.stats().get(Stat.LIFE_STEAL);
        if (ls <= 0) return;
        Combatant live = a.isSnapshot() ? service.resolve(a.entity()) : a;
        if (live == null || !live.isAlive()) return;
        double amount = effective * ls * (r.isAoE() ? cfg.lifeStealAoeFactor() : 1);
        amount = Math.min(amount, live.maxHealth() * cfg.lifeStealCapPerHit());
        amount = lifeSteal.take(live.entity(), amount, LifeStealBudget.perSecond(ls, live.maxHealth()), System.currentTimeMillis());
        if (amount > 0) heal(null, live, amount, false, false);
    }

    private void thorns(Combatant defender, Combatant attacker) {
        double thorns = defender.stats().get(Stat.THORNS);
        if (thorns <= 0 || !attacker.isAlive()) return;
        deal(DamageRequest.builder(defender, attacker).type(DamageType.THORNS).element(Element.PHYSICAL)
                .flat(thorns).canCrit(false).noLifeSteal(true).noThorns(true).build());
    }

    /**
     * Heals a combatant. {@code source} supplies HEALING_PERCENT (null: no bonus).
     * @return health actually restored
     */
    public double heal(Combatant source, Combatant target, double amount, boolean crit, boolean indicator) {
        if (target == null || target.isSnapshot() || !(amount > 0) || !Double.isFinite(amount)) return 0;
        LivingEntity te = target.entity();
        if (te == null || !te.isValid() || target.health() <= 0 || deaths.isDying(te)) return 0;
        if (!service.healAllowed(source, target)) return 0;
        if (target.isPlayer() && te instanceof Player p && sessions.active(p) == null) return 0;
        double mult = 1 + (source == null ? 0 : Math.max(-0.9, source.stats().get(Stat.HEALING_PERCENT)));
        double before = target.health();
        target.setHealth(before + amount * mult);
        double healed = target.health() - before;
        if (indicator && healed > 0) indicators.heal(source, target, healed, crit);
        if (healed > 0 && source != null && source.isPlayer()) {
            gg.resona.combat.event.RpgSupportEvent.fire(gg.resona.combat.event.RpgSupportEvent.Kind.HEAL, source.uuid(),
                    target.uuid(), healed, null);
        }
        return healed;
    }
}
