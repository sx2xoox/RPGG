package gg.resona.clazz.talent;

import gg.resona.clazz.engine.SkillEngine;
import gg.resona.clazz.skill.SkillDef;
import gg.resona.combat.CombatService;
import gg.resona.combat.Combatant;
import gg.resona.combat.DamageRequest;
import gg.resona.combat.DamageResult;
import gg.resona.combat.event.RpgDamageEvent;
import gg.resona.combat.event.RpgPostDamageEvent;
import gg.resona.core.balance.Balance;
import gg.resona.profile.PlayerSession;
import gg.resona.profile.SessionRegistry;
import gg.resona.stat.Stat;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.function.Function;

/**
 * Applies talent damage modifiers and triggers to RPG damage. Costs one session lookup and a few list scans
 * per hit; characters without damage talents return immediately.
 */
public final class TalentCombatListener implements Listener {

    private static final PlayerSession.Attachment<Cooldowns> ICD = new PlayerSession.Attachment<>("clazz.talent_icd", Cooldowns.class);

    /** Internal cooldowns of triggers: armed id → ready time (ms). */
    public static final class Cooldowns {
        final Map<String, Long> readyAt = new HashMap<>();
    }

    private final TalentService talents;
    private final SessionRegistry sessions;
    private final CombatService combat;
    private final SkillEngine engine;
    private final Function<String, SkillDef> skills;
    private final SplittableRandom random = new SplittableRandom();

    public TalentCombatListener(TalentService talents, SessionRegistry sessions, CombatService combat, SkillEngine engine,
                                Function<String, SkillDef> skills) {
        this.talents = talents;
        this.sessions = sessions;
        this.combat = combat;
        this.engine = engine;
        this.skills = skills;
    }

    // ------------------------------------------------------------------ damage

    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onDamage(RpgDamageEvent e) {
        DamageRequest req = e.request();
        HitFilter.Kind kind = kind(req);
        boolean mitigated = mitigated(req);
        if (kind == null && !mitigated) return;
        double amount = e.amount();
        PlayerSession atk = kind == null ? null : session(req.attacker());
        if (atk != null) {
            if (kind == HitFilter.Kind.BASIC) amount *= 1 + engine.basicTier(atk).damage();
            TalentModifiers mods = talents.modifiers(atk);
            if (mods.hasDamageHooks()) {
                View view = new View(atk, req.target());
                TalentModifiers.Hit hit = hit(req, kind);
                amount *= mods.damage(hit, view);
                if (e.crit()) {
                    double bonus = mods.critBonus(hit, view);
                    if (bonus > 0) {
                        double cd = Math.max(1, req.attacker().stats().get(Stat.CRIT_DAMAGE));
                        amount *= (cd + bonus) / cd;
                    }
                }
            }
        }
        // damage taken talents cover every hit that goes through mitigation, including unattributed skill
        // damage (creeper blasts, sonic booms, witch magic) that offensive talents ignore
        PlayerSession victim = mitigated ? session(req.target()) : null;
        if (victim != null) {
            TalentModifiers mods = talents.modifiers(victim);
            if (mods.hasTakenHooks()) amount *= 1 - mods.takenReduction(new View(victim, req.attacker()));
        }
        if (amount != e.amount()) e.amount(amount);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPostDamage(RpgPostDamageEvent e) {
        DamageResult r = e.result();
        if (!r.applied()) return;
        DamageRequest req = r.request();
        HitFilter.Kind kind = kind(req);
        if (kind == null) return;
        PlayerSession s = session(req.attacker());
        if (s == null) return;
        engine.dealt(s, req.target().entity(), r.amount());
        if (kind == HitFilter.Kind.BASIC) engine.basicLanded(s, req.target().entity());
        TalentModifiers mods = talents.modifiers(s);
        if (mods.triggers().isEmpty()) return;
        LivingEntity target = req.target().entity();
        View view = new View(s, req.target());
        TalentModifiers.Hit hit = hit(req, kind);
        long now = System.currentTimeMillis();
        for (TalentModifiers.Armed a : mods.triggers()) {
            TalentEffect.Trigger t = a.trigger();
            boolean fires = switch (t.on()) {
                case HIT -> true;
                case CRIT -> r.crit();
                case KILL -> r.killed();
            };
            if (!fires) continue;
            // damage over time only procs triggers that ask for it, so a DoT cannot keep re-applying itself
            if (kind == HitFilter.Kind.DOT && !t.filter().kinds().contains(HitFilter.Kind.DOT)) continue;
            if (!t.filter().matchesHit(hit.skill(), hit.tags(), hit.kind(), hit.element(), hit.area())) continue;
            if (!t.when().test(view)) continue;
            Cooldowns icd = null;
            if (t.cooldown() > 0) {
                icd = s.attachment(ICD, Cooldowns::new);
                if (now < icd.readyAt.getOrDefault(a.id(), 0L)) continue;
            }
            if (a.chance() < 1 && random.nextDouble() >= a.chance()) continue;
            if (!fire(s, a, target, hit.element())) continue;
            if (icd != null) icd.readyAt.put(a.id(), now + Math.round(t.cooldown() * 1000));
        }
    }

    private boolean fire(PlayerSession s, TalentModifiers.Armed a, LivingEntity target, gg.resona.combat.Element hit) {
        Player p = s.player();
        switch (a.trigger().outcome()) {
            case TalentEffect.Mana m -> {
                if (s.mana() >= s.maxMana()) return false;
                s.setMana(Math.min(s.maxMana(), s.mana() + a.value()));
            }
            case TalentEffect.Heal h -> {
                Combatant me = combat.player(p);
                if (me == null || me.health() >= me.maxHealth()) return false;
                combat.heal(me, me, me.maxHealth() * a.value(), false);
            }
            case TalentEffect.Refund f -> {
                boolean any = false;
                for (String id : f.skills()) any |= engine.reduceCooldown(s, id, Math.round(a.value() * 1000));
                return any;
            }
            case TalentEffect.Apply ap -> {
                LivingEntity on = ap.self() ? p : target;
                if (on == null || !on.isValid()) return false;
                Combatant me = combat.player(p);
                var res = combat.applyEffect(on, gg.resona.clazz.build.Attribute.STATUS.equals(ap.effect())
                        ? gg.resona.clazz.build.Attribute.status(hit) : ap.effect(), me, (int) Math.round(ap.seconds() * 20), ap.stacks(), 0, null);
                return res == gg.resona.combat.status.StatusEffectEngine.ApplyResult.APPLIED
                        || res == gg.resona.combat.status.StatusEffectEngine.ApplyResult.REFRESHED
                        || res == gg.resona.combat.status.StatusEffectEngine.ApplyResult.CONVERTED;
            }
            case TalentEffect.Consume c -> {
                if (target == null || !target.isValid()) return false;
                return combat.removeEffect(target, c.effect());
            }
        }
        return true;
    }

    // ------------------------------------------------------------------ helpers

    /** Hit kind, or null for damage talents never touch (thorns, environment, true damage). */
    private static HitFilter.Kind kind(DamageRequest req) {
        return switch (req.type()) {
            case SKILL -> req.sourceSkill() == null ? null : HitFilter.Kind.SKILL;
            case DOT -> HitFilter.Kind.DOT;
            case MELEE, PROJECTILE -> HitFilter.Kind.BASIC;
            default -> null;
        };
    }

    /** Damage that goes through the full mitigation pipeline (not thorns, environment or true damage). */
    static boolean mitigated(DamageRequest req) {
        return switch (req.type()) {
            case MELEE, PROJECTILE, SKILL, DOT -> true;
            default -> false;
        };
    }

    private TalentModifiers.Hit hit(DamageRequest req, HitFilter.Kind kind) {
        String skill = req.sourceSkill();
        Set<String> tags = Set.of();
        if (skill != null) {
            SkillDef def = skills.apply(skill);
            if (def != null) tags = def.tags();
        }
        return new TalentModifiers.Hit(skill, tags, kind, req.element(), req.isAoE());
    }

    /** Session of a player combatant (live or snapshot) with a loaded character, else null. */
    private PlayerSession session(Combatant c) {
        if (c == null || !c.isPlayer()) return null;
        PlayerSession s = sessions.get(c.uuid());
        return s != null && s.hasCharacter() && !s.isLoading() ? s : null;
    }

    /** Condition view of one hit: "self" is {@code self}'s character, "target" the other combatant. */
    private final class View implements Condition.View {
        private final PlayerSession self;
        private final Combatant other;

        View(PlayerSession self, Combatant other) {
            this.self = self;
            this.other = other;
        }

        @Override
        public int targetStacks(String status) {
            LivingEntity e = other == null ? null : other.entity();
            return e == null ? 0 : gg.resona.clazz.build.Attribute.stacks(status, engine.attribute(self), id -> combat.effectStacks(e, id));
        }

        @Override
        public double targetHealthFraction() {
            if (other == null || other.maxHealth() <= 0) return 1;
            return other.health() / other.maxHealth();
        }

        @Override
        public boolean targetElite() {
            return other != null && other.rank() != Balance.MobRank.NORMAL;
        }

        @Override
        public boolean marked(String skill, double seconds) {
            return other != null && talents.marks().marked(self.uuid(), other.uuid(), skill, seconds, System.currentTimeMillis());
        }

        @Override
        public double distance() {
            LivingEntity e = other == null ? null : other.entity();
            Player p = self.player();
            if (e == null || !e.getWorld().equals(p.getWorld())) return 0;
            return e.getLocation().distance(p.getLocation());
        }

        @Override
        public boolean blades() {
            return engine.family(self) == gg.resona.item.model.WeaponType.DAGGERS;
        }

        @Override
        public boolean selfHas(String status) {
            return combat.hasEffect(self.player(), status);
        }

        @Override
        public double selfHealthFraction() {
            double max = self.maxHealth();
            return max <= 0 ? 1 : self.health() / max;
        }
    }
}
