package gg.resona.clazz.engine;

import gg.resona.clazz.skill.SkillDef;
import gg.resona.profile.PlayerSession;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;

/**
 * Per-character adjustments of skills (talents, specialization passives, synergies). The skill engine
 * asks this on every cast and hit; implementations must be cheap (cached per character).
 */
public interface SkillModifiers {

    SkillModifiers NONE = new SkillModifiers() {
    };

    /** Multiplier on damage, heal and shield coefficients of the skill. */
    default double power(PlayerSession s, SkillDef skill) {
        return 1;
    }

    /** Factor on the skill's base cooldown (applied before cooldown reduction). */
    default double cooldownFactor(PlayerSession s, SkillDef skill) {
        return 1;
    }

    /** Factor on the skill's mana cost. */
    default double costFactor(PlayerSession s, SkillDef skill) {
        return 1;
    }

    /** A damage or harmful status action of {@code skill} affected an enemy (marks for talent conditions). */
    default void skillHit(Player caster, SkillDef skill, LivingEntity target) {
    }
}
