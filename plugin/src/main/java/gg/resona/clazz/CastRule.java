package gg.resona.clazz;

import gg.resona.clazz.skill.SkillDef;
import gg.resona.profile.PlayerSession;

/**
 * Veto hook evaluated before every skill cast (safe zones, cutscenes, minigames). Register through
 * {@link SkillService#addCastRule(CastRule)}. Main thread, must be cheap.
 */
@FunctionalInterface
public interface CastRule {

    /**
     * @return null to allow, or a lang key whose message is shown to the caster
     */
    String deny(PlayerSession session, SkillDef skill);
}
