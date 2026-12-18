package gg.resona.tutorial.model;

import java.util.EnumSet;
import java.util.Set;

/** What a tutorial objective waits for. */
public enum ObjectiveKind {
    /** The intro cinematic finished or was skipped. */
    INTRO,
    /** The class welcome screen was seen. */
    CLASS_WELCOME(Feature.CLASS),
    /** Talk to an NPC ({@code target} = npc id). */
    TALK(Feature.NPC),
    /** Use a waystone ({@code target} = waystone id). */
    WAYSTONE(Feature.WAYSTONE),
    /** Hit a training dummy {@code required} times. */
    DUMMY_HITS(Feature.COMBAT),
    /** Enter Resonance Stance. */
    STANCE(Feature.CLASS),
    /** Cast the skill in bar slot {@code target} (1-based). */
    SKILL(Feature.CLASS),
    /** Step out of the training construct's telegraphed attack {@code required} times. */
    DODGE(Feature.MOB, Feature.COMBAT),
    /** No unspent attribute points left. */
    ATTRIBUTES,
    /** Wear an accessory. */
    EQUIP(Feature.ITEM),
    /** Accept the main quest {@code target}. */
    QUEST_ACCEPT(Feature.QUEST),
    /** Enter a zone of one of the configured types (leave town). */
    DEPART(Feature.ZONE);

    private final Set<Feature> needs;

    ObjectiveKind(Feature... needs) {
        this.needs = needs.length == 0 ? Set.of() : Set.copyOf(EnumSet.of(needs[0], needs));
    }

    public Set<Feature> needs() {
        return needs;
    }
}
