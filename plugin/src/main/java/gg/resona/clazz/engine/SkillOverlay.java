package gg.resona.clazz.engine;

import gg.resona.clazz.skill.SkillDef;
import gg.resona.profile.PlayerSession;

/**
 * Per-character build layer on top of skill definitions (engravings, crossing, gear skill patches —
 * docs/modules/diversity_builds.md). The engine asks it on every resolve and cast; implementations must be
 * cheap (cached). Installed with {@link SkillEngine#overlay(SkillOverlay)}.
 */
public interface SkillOverlay {

    SkillOverlay NONE = new SkillOverlay() {
    };

    /** The definition the character casts: {@code resolved} is the base or its weapon variant. */
    default SkillDef apply(PlayerSession s, SkillDef resolved) {
        return resolved;
    }

    /** Skill of another class this character may equip and cast (resonance crossing), or null. */
    default String crossSkill(PlayerSession s) {
        return null;
    }

    /** Rank the crossed skill is cast at (0 = none). */
    default int crossRank(PlayerSession s) {
        return 0;
    }

    /** Extra multiplier on damage/heal/shield coefficients (crossed skills: below 1). */
    default double powerFactor(PlayerSession s, SkillDef skill) {
        return 1;
    }

    /** Extra multiplier on the base cooldown, applied after talents (crossed skills: above 1). */
    default double cooldownScale(PlayerSession s, SkillDef skill) {
        return 1;
    }
}
