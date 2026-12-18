package gg.resona.clazz.build;

import java.util.List;
import java.util.Locale;

/**
 * Resonance engraving (공명 각인, {@code content/engravings/*.yml}): a variation of one skill. Applying it
 * rewrites the skill's numbers and actions into a new definition ({@link EngravingApplier}). Immutable.
 *
 * @param skill       target skill id
 * @param kind        element / form / extra (menu badge, validator coverage)
 * @param tier        1..4 unlock stage (cost and requirements: {@link EngravingTier})
 * @param changes     applied in order
 * @param hidden      only applied by gear (mythic relics); never unlocked or listed
 */
public record EngravingDef(String id, String skill, Kind kind, String name, List<String> description, int tier,
                           List<EngravingChange> changes, boolean hidden) {

    public enum Kind {
        ELEMENT, FORM, EXTRA;

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public static final int MAX_PER_SKILL = 4;
}
