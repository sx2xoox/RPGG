package gg.resona.builds.model;

import gg.resona.combat.Element;

import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Unique effect ({@code content/unique_effects/*.yml}): play-changing behaviour of named gear — legendary and
 * mythic items, 4-piece set bonuses and crafted masterworks (docs/modules/diversity_builds.md §3). Immutable.
 *
 * @param items      item definitions that carry the effect (any one equipped)
 * @param setId      or: item set whose {@code setPieces} equipped pieces grant it
 * @param axes       synergy axes (tooltip badges, validator coverage)
 * @param skillPatches hidden engraving ids applied in order while equipped (mythic relics); empty = none
 * @param qualityScaled masterworks: numbers × (0.8 + 0.05 × crafted quality)
 */
public record UniqueEffectDef(String id, Set<String> items, String setId, int setPieces, String name, List<String> description,
                              List<String> axes, List<Proc> procs, List<Modifier> modifiers, List<String> skillPatches,
                              boolean qualityScaled) {

    public enum Axis {
        ELEMENT, STATUS, SUMMON, MELEE, RANGED, TANK, SUPPORT, CRIT, DOT;

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public enum Trigger {
        /** The wearer's damage landed (not DoT ticks, not unique-effect damage). */
        HIT,
        /** As HIT, critical only. */
        CRIT,
        /** A DoT tick of the wearer landed. */
        DOT_TICK,
        /** The wearer landed the killing blow. */
        KILL,
        /** The wearer took damage. */
        DAMAGED,
        /** The wearer's health fell below {@code threshold} after taking damage. */
        LOW_HEALTH,
        /** The wearer cast a skill. */
        CAST,
        /** Every {@code interval} ticks while equipped. */
        INTERVAL;

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public enum Source { ANY, SKILL, BASIC }

    /** All set conditions must hold. Nulls/zeros mean "don't care". */
    public record Cond(String targetStatus, int minStacks, String selfStatus, Element element, Source source, String skillTag,
                       double minDistance, double maxDistance, double belowHealth, double targetBelowHealth, Boolean crit) {
        public static final Cond ANY = new Cond(null, 0, null, null, Source.ANY, null, 0, 0, 0, 0, null);
    }

    /** One triggered behaviour. {@code icd} seconds between activations per wearer. */
    public record Proc(Trigger trigger, double icd, double chance, int interval, double threshold, Cond when, List<Act> actions) {
    }

    public enum ActType { STATUS, REMOVE_STATUS, BURST, CHAIN, HEAL, SHIELD, MANA, COOLDOWN, SUMMON, SPREAD }

    public enum At { TARGET, SELF }

    public enum To { TARGET, SELF, ALLIES, ENEMIES }

    /**
     * An action of a proc. Fields not used by the type are ignored.
     *
     * @param coefficient weapon damage × coefficient (burst, chain, summon hits); heal/shield: max health ×
     *                    {@code percent}
     * @param effects     SPREAD: status ids copied from the target to nearby enemies
     */
    public record Act(ActType type, String effect, double duration, int stacks, To to, At at, double radius, Element element,
                      double coefficient, int jumps, double range, double falloff, double percent, double amount, String summon,
                      int max, int interval, List<String> effects) {
    }

    public enum ModKind { DEALING, TAKING }

    /** Always-on conditional multiplier on damage dealt or taken. */
    public record Modifier(ModKind kind, double multiplier, Cond when) {
    }

    public boolean isMythic() {
        return !skillPatches.isEmpty();
    }

    public boolean isSet() {
        return setId != null;
    }
}
