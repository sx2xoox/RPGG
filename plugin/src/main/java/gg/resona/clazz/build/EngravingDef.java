package gg.resona.clazz.build;

import gg.resona.item.model.WeaponType;

import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Resonance engraving (공명 각인, {@code content/engravings/*.yml}): a variation of one skill. Applying it
 * rewrites the skill's numbers and actions into a new definition ({@link EngravingApplier}). Immutable.
 *
 * @param skill       target skill id
 * @param kind        element / form / extra (menu badge, validator coverage)
 * @param tier        1..4 unlock stage (cost and requirements: {@link EngravingTier})
 * @param changes     applied in order
 * @param hidden      only applied by gear (mythic relics); never unlocked or listed
 * @param variants    {@code by_weapon} overrides of name, description and changes for the skill's weapon variants (same id)
 */
public record EngravingDef(String id, String skill, Kind kind, String name, List<String> description, int tier,
                           List<EngravingChange> changes, boolean hidden, Map<WeaponType, EngravingDef> variants) {

    public EngravingDef(String id, String skill, Kind kind, String name, List<String> description, int tier,
                        List<EngravingChange> changes, boolean hidden) {
        this(id, skill, kind, name, description, tier, changes, hidden, Map.of());
    }

    /** What the engraving is and does with that weapon family in hand. */
    public EngravingDef forFamily(WeaponType family) {
        return family == null ? this : variants.getOrDefault(family, this);
    }

    public enum Kind {
        ELEMENT, FORM, EXTRA;

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public static final int MAX_PER_SKILL = 4;
}
