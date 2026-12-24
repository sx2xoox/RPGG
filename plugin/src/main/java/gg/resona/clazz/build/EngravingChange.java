package gg.resona.clazz.build;

import gg.resona.clazz.skill.SkillAction;
import gg.resona.combat.Element;

import java.util.List;
import java.util.Locale;
import java.util.Map;

/** One step of an engraving. See docs/modules/diversity_builds.md §1.2. */
public sealed interface EngravingChange {

    /**
     * Damage element (null = unchanged) and status replacements. Element changes also recolour hit,
     * trail and burst particles, and swap a projectile's display for the element orb unless {@code keepDisplay}.
     */
    record ElementSwap(Element element, Map<String, String> statuses, boolean keepDisplay, Paint paint) implements EngravingChange {
        /** An engraving: only what is painted as an element changes, the skill's own accents stay. */
        public ElementSwap(Element element, Map<String, String> statuses, boolean keepDisplay) {
            this(element, statuses, keepDisplay, Paint.ELEMENTS);
        }

    }

    /** Multipliers (1 = unchanged). */
    record Scale(double power, double cooldown, double cost, double castTime) implements EngravingChange {
    }

    /** Re-shapes how the skill reaches its targets; fields not used by the type are ignored. */
    record Form(FormType type, double radius, double duration, int interval, double power, int jumps, double range,
                double falloff, int delay, double speed, int pierce, double distance, int count, double spread,
                int limit) implements EngravingChange {
    }

    /** Appends actions (skill action syntax) to the impact actions, the cast actions and/or a dash's path actions. */
    record Add(List<SkillAction> impact, List<SkillAction> onCast, List<SkillAction> onPath) implements EngravingChange {
        public Add(List<SkillAction> impact, List<SkillAction> onCast) {
            this(impact, onCast, List.of());
        }
    }

    /** Replaces every impact action. */
    record Replace(List<SkillAction> impact) implements EngravingChange {
    }

    enum FormType {
        ZONE, CHAIN, ECHO, PROJECTILE, VOLLEY, PIERCE, NOVA;

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }
    }
}
