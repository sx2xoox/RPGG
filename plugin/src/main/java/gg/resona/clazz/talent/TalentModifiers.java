package gg.resona.clazz.talent;

import gg.resona.combat.Element;
import gg.resona.stat.Stat;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Talent, specialization-passive and synergy effects of one character compiled into lookups. Immutable
 * and pure: the live combat hooks and the balance simulator use the same instance type.
 */
public final class TalentModifiers {

    /** Most a skill's cooldown or mana cost can be lowered by talents (before cooldown reduction). */
    public static final double COOLDOWN_CAP = 0.5;
    public static final double COST_CAP = 0.6;
    /** Most damage taken can be lowered by talents. */
    public static final double TAKEN_CAP = 0.5;

    public static final TalentModifiers NONE = compile(List.of());

    /** One effect at a rank, with the id of its source (node, passive or synergy) for internal cooldowns. */
    public record Entry(TalentEffect effect, int rank, String source) {
    }

    /** A trigger ready to fire: value already multiplied by rank. */
    public record Armed(String id, TalentEffect.Trigger trigger, double chance, double value) {
    }

    /** What is known about a hit. {@code skill} null = basic attack or unattributed. */
    public record Hit(String skill, Set<String> tags, HitFilter.Kind kind, Element element, boolean area) {
    }

    private record Scoped(HitFilter filter, double value) {
    }

    private record Situational(HitFilter filter, Condition when, double value) {
    }

    private final Map<Stat, Double> stats;
    private final List<Scoped> power;
    private final List<Scoped> cooldown;
    private final List<Scoped> cost;
    private final List<Situational> damage;
    private final List<Situational> crit;
    private final List<Situational> taken;
    private final List<Armed> triggers;
    private final Set<String> markSkills;
    private final double attributePower;
    private final double attributeBurst;

    private TalentModifiers(Map<Stat, Double> stats, List<Scoped> power, List<Scoped> cooldown, List<Scoped> cost,
                            List<Situational> damage, List<Situational> crit, List<Situational> taken, List<Armed> triggers,
                            Set<String> markSkills, double attributePower, double attributeBurst) {
        this.attributePower = attributePower;
        this.attributeBurst = attributeBurst;
        this.stats = stats;
        this.power = power;
        this.cooldown = cooldown;
        this.cost = cost;
        this.damage = damage;
        this.crit = crit;
        this.taken = taken;
        this.triggers = triggers;
        this.markSkills = markSkills;
    }

    /** Compiles for a character with a resonance attribute: element talents mean the chosen element. */
    public static TalentModifiers compile(List<Entry> entries, Element attribute) {
        if (attribute == null) return compile(entries);
        List<Entry> out = new ArrayList<>(entries.size());
        for (Entry e : entries) out.add(new Entry(gg.resona.clazz.build.Attribute.adapt(e.effect(), attribute), e.rank(), e.source()));
        return compile(out);
    }

    public static TalentModifiers compile(List<Entry> entries) {
        double attributePower = 0, attributeBurst = 0;
        Map<Stat, Double> stats = new EnumMap<>(Stat.class);
        List<Scoped> power = new ArrayList<>(), cooldown = new ArrayList<>(), cost = new ArrayList<>();
        List<Situational> damage = new ArrayList<>(), crit = new ArrayList<>(), taken = new ArrayList<>();
        List<Armed> triggers = new ArrayList<>();
        Set<String> marks = new HashSet<>();
        int index = 0;
        for (Entry en : entries) {
            int r = Math.max(0, en.rank());
            if (r == 0) continue;
            switch (en.effect()) {
                case TalentEffect.StatBonus s -> stats.merge(s.stat(), s.perRank() * r, Double::sum);
                case TalentEffect.SkillPower p -> power.add(new Scoped(p.filter(), p.perRank() * r));
                case TalentEffect.SkillCooldown c -> cooldown.add(new Scoped(c.filter(), c.perRank() * r));
                case TalentEffect.SkillCost c -> cost.add(new Scoped(c.filter(), c.perRank() * r));
                case TalentEffect.Damage d -> {
                    damage.add(new Situational(d.filter(), d.when(), d.perRank() * r));
                    if (d.when().markedBy() != null) marks.add(d.when().markedBy());
                }
                case TalentEffect.CritDamage d -> {
                    crit.add(new Situational(d.filter(), d.when(), d.perRank() * r));
                    if (d.when().markedBy() != null) marks.add(d.when().markedBy());
                }
                case TalentEffect.DamageTaken t -> taken.add(new Situational(HitFilter.ANY, t.when(), t.perRank() * r));
                case TalentEffect.AttributePower a -> attributePower += a.perRank() * r;
                case TalentEffect.AttributeBurst a -> attributeBurst += a.perRank() * r;
                case TalentEffect.Trigger t -> {
                    double value = switch (t.outcome()) {
                        case TalentEffect.Mana m -> m.perRank() * r;
                        case TalentEffect.Heal h -> h.perRank() * r;
                        case TalentEffect.Refund f -> f.perRank() * r;
                        case TalentEffect.Apply a -> a.seconds();
                        case TalentEffect.Consume c -> 0;
                    };
                    triggers.add(new Armed(en.source() + "#" + index, t, t.chanceAt(r), value));
                    if (t.when().markedBy() != null) marks.add(t.when().markedBy());
                }
            }
            index++;
        }
        return new TalentModifiers(Collections.unmodifiableMap(stats), List.copyOf(power), List.copyOf(cooldown),
                List.copyOf(cost), List.copyOf(damage), List.copyOf(crit), List.copyOf(taken), List.copyOf(triggers),
                Set.copyOf(marks), attributePower, attributeBurst);
    }

    public Map<Stat, Double> stats() {
        return stats;
    }

    /** Extra strength of the attribute's own effect (0.2 = +20 %). */
    public double attributePower() {
        return attributePower;
    }

    /** Weapon-damage coefficient of the attribute burst, 0 = not learned. */
    public double attributeBurst() {
        return attributeBurst;
    }

    public List<Armed> triggers() {
        return triggers;
    }

    /** Skills whose hits must be remembered for {@code marked_by} conditions. */
    public Set<String> markSkills() {
        return markSkills;
    }

    /** Coefficient multiplier of a skill (damage, heal and shield actions). */
    public double power(String skill, Set<String> tags) {
        double sum = 0;
        for (Scoped s : power) if (s.filter().matchesSkill(skill, tags)) sum += s.value();
        return Math.max(0, 1 + sum);
    }

    /** Factor on a skill's base cooldown. */
    public double cooldownFactor(String skill, Set<String> tags) {
        double sum = 0;
        for (Scoped s : cooldown) if (s.filter().matchesSkill(skill, tags)) sum += s.value();
        return 1 - Math.clamp(sum, 0, COOLDOWN_CAP);
    }

    /** Factor on a skill's mana cost. */
    public double costFactor(String skill, Set<String> tags) {
        double sum = 0;
        for (Scoped s : cost) if (s.filter().matchesSkill(skill, tags)) sum += s.value();
        return 1 - Math.clamp(sum, 0, COST_CAP);
    }

    /** Damage multiplier of a hit dealt by the character. */
    public double damage(Hit hit, Condition.View view) {
        double sum = 0;
        for (Situational s : damage) {
            if (s.filter().matchesHit(hit.skill(), hit.tags(), hit.kind(), hit.element(), hit.area()) && s.when().test(view)) {
                sum += s.value();
            }
        }
        return Math.max(0, 1 + sum);
    }

    /** Bonus added to the critical damage multiplier of a critical hit. */
    public double critBonus(Hit hit, Condition.View view) {
        double sum = 0;
        for (Situational s : crit) {
            if (s.filter().matchesHit(hit.skill(), hit.tags(), hit.kind(), hit.element(), hit.area()) && s.when().test(view)) {
                sum += s.value();
            }
        }
        return Math.max(0, sum);
    }

    /** Fraction of incoming damage removed. */
    public double takenReduction(Condition.View view) {
        double sum = 0;
        for (Situational s : taken) if (s.when().test(view)) sum += s.value();
        return Math.clamp(sum, 0, TAKEN_CAP);
    }

    public boolean hasDamageHooks() {
        return !damage.isEmpty() || !crit.isEmpty() || !triggers.isEmpty();
    }

    public boolean hasTakenHooks() {
        return !taken.isEmpty();
    }
}
