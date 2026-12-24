package gg.resona.clazz.talent;

import gg.resona.combat.Element;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.core.util.Formats;
import gg.resona.stat.Stat;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/**
 * Tooltip lines for talent effects with exact numbers. {@code rank} 0 previews rank 1; with {@code showNext}
 * the next rank's value follows an arrow. Lang keys {@code clazz.talents.fx.*}.
 */
public final class TalentDescriber {

    private final Function<String, Component> skillName;
    private final Function<String, Component> effectName;

    /**
     * @param skillName  skill id → display name
     * @param effectName status effect id → display name
     */
    public TalentDescriber(Function<String, Component> skillName, Function<String, Component> effectName) {
        this.skillName = skillName;
        this.effectName = effectName;
    }

    public List<Component> describe(List<TalentEffect> effects, int rank, int maxRank, boolean showNext) {
        int r = Math.max(1, rank);
        boolean next = showNext && rank >= 1 && rank < maxRank;
        List<Component> out = new ArrayList<>();
        for (TalentEffect e : effects) out.add(line(e, r, next ? r + 1 : 0));
        return out;
    }

    private Component line(TalentEffect e, int r, int n) {
        return switch (e) {
            case TalentEffect.StatBonus s -> Messages.get("clazz.talents.fx.stat",
                    Text.ph("stat", Messages.get("stat." + s.stat().id())),
                    Text.ph("value", value(s.perRank(), r, n, s.stat().format() == Stat.Format.PERCENT, true)));
            case TalentEffect.SkillPower p -> Messages.get("clazz.talents.fx.skill_power",
                    Text.ph("scope", scope(p.filter(), "clazz.talents.scope.all_skills")),
                    Text.ph("value", value(p.perRank(), r, n, true, true)));
            case TalentEffect.SkillCooldown c -> Messages.get("clazz.talents.fx.cooldown",
                    Text.ph("scope", scope(c.filter(), "clazz.talents.scope.all_skills")),
                    Text.ph("value", reduction(c.perRank(), r, n)));
            case TalentEffect.SkillCost c -> Messages.get("clazz.talents.fx.cost",
                    Text.ph("scope", scope(c.filter(), "clazz.talents.scope.all_skills")),
                    Text.ph("value", reduction(c.perRank(), r, n)));
            case TalentEffect.Damage d -> Messages.get("clazz.talents.fx.damage",
                    Text.ph("when", condition(d.when())),
                    Text.ph("scope", scope(d.filter(), "clazz.talents.scope.all_hits")),
                    Text.ph("value", value(d.perRank(), r, n, true, true)));
            case TalentEffect.CritDamage d -> Messages.get("clazz.talents.fx.crit_damage",
                    Text.ph("when", condition(d.when())),
                    Text.ph("scope", scope(d.filter(), "clazz.talents.scope.all_hits")),
                    Text.ph("value", value(d.perRank(), r, n, true, true)));
            case TalentEffect.DamageTaken t -> Messages.get("clazz.talents.fx.damage_taken",
                    Text.ph("when", condition(t.when())),
                    Text.ph("value", reduction(t.perRank(), r, n)));
            case TalentEffect.AttributePower a -> Messages.get("clazz.talents.fx.attribute_power",
                    Text.ph("value", value(a.perRank(), r, n, true, true)));
            case TalentEffect.AttributeBurst a -> Messages.get("clazz.talents.fx.attribute_burst",
                    Text.ph("value", value(a.perRank(), r, n, true, false)),
                    Text.ph("s", Formats.decimal(gg.resona.clazz.build.Attribute.BURST_COOLDOWN)));
            case TalentEffect.Trigger t -> trigger(t, r, n);
        };
    }

    private Component trigger(TalentEffect.Trigger t, int r, int n) {
        String on = switch (t.on()) {
            case HIT -> "clazz.talents.trigger.on_hit";
            case CRIT -> "clazz.talents.trigger.on_crit";
            case KILL -> "clazz.talents.trigger.on_kill";
        };
        Component outcome = switch (t.outcome()) {
            case TalentEffect.Mana m -> Messages.get("clazz.talents.outcome.mana", Text.ph("value", value(m.perRank(), r, n, false, false)));
            case TalentEffect.Heal h -> Messages.get("clazz.talents.outcome.heal", Text.ph("value", value(h.perRank(), r, n, true, false)));
            case TalentEffect.Refund f -> Messages.get("clazz.talents.outcome.refund",
                    Text.ph("skills", names(f.skills())), Text.ph("value", seconds(f.perRank(), r, n)));
            case TalentEffect.Apply a -> Messages.get(a.self() ? "clazz.talents.outcome.apply_self" : "clazz.talents.outcome.apply",
                    Text.ph("effect", effectName.apply(a.effect())),
                    Text.ph("stacks", a.stacks() > 1 ? Messages.get("clazz.talents.outcome.stacks", Text.ph("n", a.stacks())) : Component.empty()),
                    Text.ph("duration", a.seconds() > 0
                            ? Messages.get("clazz.talents.outcome.duration", Text.ph("s", Formats.decimal(a.seconds())))
                            : Component.empty()));
            case TalentEffect.Consume c -> Messages.get("clazz.talents.outcome.consume", Text.ph("effect", effectName.apply(c.effect())));
        };
        Component chance = Component.empty();
        if (t.chancePerRank() > 0) {
            chance = Messages.get("clazz.talents.trigger.chance", Text.ph("value", value(t.chancePerRank(), r, n, true, false)));
        } else if (t.chance() < 1) {
            chance = Messages.get("clazz.talents.trigger.chance",
                    Text.ph("value", Messages.get("clazz.desc.value", Text.ph("v", Formats.decimal(t.chance() * 100) + "%"))));
        }
        Component icd = t.cooldown() > 0
                ? Messages.get("clazz.talents.trigger.icd", Text.ph("s", Formats.decimal(t.cooldown())))
                : Component.empty();
        return Messages.get("clazz.talents.fx.trigger",
                Text.ph("when", condition(t.when())),
                Text.ph("scope", scope(t.filter(), "clazz.talents.scope.all_hits")),
                Text.ph("on", Messages.get(on)),
                Text.ph("chance", chance), Text.ph("outcome", outcome), Text.ph("icd", icd));
    }

    // ------------------------------------------------------------------ parts

    /** "화염구 · 운석 낙하 단일 대상 화염" style scope, or the default label. */
    Component scope(HitFilter f, String allKey) {
        if (f.isAny()) return Messages.get(allKey);
        List<Component> parts = new ArrayList<>();
        if (!f.skills().isEmpty()) parts.add(names(f.skills()));
        for (String tag : f.tags()) {
            parts.add(Messages.has("clazz.talents.tag." + tag) ? Messages.get("clazz.talents.tag." + tag) : Component.text(tag));
        }
        if (f.area() != null) {
            // area alone reads "광역 공격", not "광역 모든 공격"
            boolean alone = f.skills().isEmpty() && f.tags().isEmpty() && f.kinds().isEmpty() && f.elements().isEmpty();
            if (alone && allKey.equals("clazz.talents.scope.all_hits")) {
                return Messages.get(f.area() ? "clazz.talents.scope.area_hits" : "clazz.talents.scope.single_hits");
            }
            parts.add(Messages.get(f.area() ? "clazz.talents.scope.area" : "clazz.talents.scope.single"));
        }
        for (Element el : f.elements()) {
            parts.add(Messages.get("clazz.talents.scope.element", Text.ph("element", Messages.get("combat.element." + el.name().toLowerCase(java.util.Locale.ROOT)))));
        }
        if (!f.kinds().isEmpty()) {
            List<Component> kinds = new ArrayList<>();
            for (HitFilter.Kind k : f.kinds()) kinds.add(Messages.get("clazz.talents.kind." + k.name().toLowerCase(java.util.Locale.ROOT)));
            parts.add(Component.join(JoinConfiguration.separator(Messages.get("clazz.talents.or")), kinds));
        } else if (f.skills().isEmpty() && f.tags().isEmpty()) {
            parts.add(Messages.get(allKey));
        }
        return Component.join(JoinConfiguration.separator(Component.space()), parts);
    }

    private Component names(java.util.Collection<String> skills) {
        List<Component> list = new ArrayList<>();
        for (String id : skills) list.add(skillName.apply(id));
        return Component.join(JoinConfiguration.separator(Messages.get("clazz.talents.list_sep")), list);
    }

    /** Leading condition phrase ending with a space, or empty. */
    Component condition(Condition c) {
        if (c.always()) return Component.empty();
        List<Component> parts = new ArrayList<>();
        if (c.targetStatus() != null) {
            parts.add(c.targetStacks() > 1
                    ? Messages.get("clazz.talents.when.target_stacks", Text.ph("effect", effectName.apply(c.targetStatus())), Text.ph("n", c.targetStacks()))
                    : Messages.get("clazz.talents.when.target_status", Text.ph("effect", effectName.apply(c.targetStatus()))));
        }
        if (c.targetMissing() != null) {
            parts.add(Messages.get("clazz.talents.when.target_missing", Text.ph("effect", effectName.apply(c.targetMissing()))));
        }
        if (c.targetHealthBelow() > 0) parts.add(Messages.get("clazz.talents.when.target_below", Text.ph("p", pct(c.targetHealthBelow()))));
        if (c.targetHealthAbove() > 0) parts.add(Messages.get("clazz.talents.when.target_above", Text.ph("p", pct(c.targetHealthAbove()))));
        if (c.targetElite()) parts.add(Messages.get("clazz.talents.when.target_elite"));
        if (c.markedBy() != null) {
            parts.add(Messages.get("clazz.talents.when.marked", Text.ph("skill", skillName.apply(c.markedBy())),
                    Text.ph("s", Formats.decimal(c.markSeconds()))));
        }
        if (c.minDistance() > 0 && c.bladesWithin() > 0) parts.add(Messages.get("clazz.talents.when.min_distance_blades",
                Text.ph("d", Formats.decimal(c.minDistance())), Text.ph("m", Formats.decimal(c.bladesWithin()))));
        else if (c.minDistance() > 0) parts.add(Messages.get("clazz.talents.when.min_distance", Text.ph("d", Formats.decimal(c.minDistance()))));
        if (c.maxDistance() > 0) parts.add(Messages.get("clazz.talents.when.max_distance", Text.ph("d", Formats.decimal(c.maxDistance()))));
        if (c.selfStatus() != null) parts.add(Messages.get("clazz.talents.when.self_status", Text.ph("effect", effectName.apply(c.selfStatus()))));
        if (c.selfHealthBelow() > 0) parts.add(Messages.get("clazz.talents.when.self_below", Text.ph("p", pct(c.selfHealthBelow()))));
        if (c.selfHealthAbove() > 0) parts.add(Messages.get("clazz.talents.when.self_above", Text.ph("p", pct(c.selfHealthAbove()))));
        return Messages.get("clazz.talents.when.wrap",
                Text.ph("list", Component.join(JoinConfiguration.separator(Messages.get("clazz.talents.list_sep")), parts)));
    }

    private static String pct(double f) {
        return Formats.integer(f * 100) + "%";
    }

    /** Current (and next) value of a per-rank number. */
    private static Component value(double perRank, int r, int n, boolean percent, boolean signed) {
        String cur = number(Math.abs(perRank) * r, percent, signed && perRank >= 0, signed && perRank < 0);
        if (n <= 0) return Messages.get("clazz.desc.value", Text.ph("v", cur));
        String nx = number(Math.abs(perRank) * n, percent, signed && perRank >= 0, signed && perRank < 0);
        return Messages.get("clazz.desc.value_next", Text.ph("v", cur), Text.ph("n", nx));
    }

    /** A reduction (cooldown, cost, damage taken): both the current and the next value carry the minus sign. */
    private static Component reduction(double perRank, int r, int n) {
        String cur = number(Math.abs(perRank) * r, true, false, true);
        if (n <= 0) return Messages.get("clazz.desc.value", Text.ph("v", cur));
        return Messages.get("clazz.desc.value_next", Text.ph("v", cur), Text.ph("n", number(Math.abs(perRank) * n, true, false, true)));
    }

    private static Component seconds(double perRank, int r, int n) {
        Component cur = Messages.get("clazz.talents.seconds", Text.ph("s", Formats.decimal(perRank * r)));
        if (n <= 0) return Messages.get("clazz.desc.value", Text.ph("v", cur));
        return Messages.get("clazz.desc.value_next", Text.ph("v", cur),
                Text.ph("n", Messages.get("clazz.talents.seconds", Text.ph("s", Formats.decimal(perRank * n)))));
    }

    private static String number(double v, boolean percent, boolean plus, boolean minus) {
        String s = percent ? Formats.decimal(v * 100) + "%" : Formats.decimal(v);
        return (plus ? "+" : minus ? "-" : "") + s;
    }
}
