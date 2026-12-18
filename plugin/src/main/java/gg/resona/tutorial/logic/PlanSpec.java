package gg.resona.tutorial.logic;

import java.util.List;

/**
 * Configured shape of the plan (module config), before availability filtering.
 *
 * @param intro       the intro cinematic has at least one scene
 * @param dummyHits   dummy hits to land (0 = no dummy objective)
 * @param stance      ask for Resonance Stance
 * @param skillSlots  bar slots (1-based) whose skill must be cast once
 * @param dodges      telegraphed attacks to dodge (0 = no dodge drill)
 * @param attributes  ask to spend attribute points
 * @param equip       ask to wear an accessory
 * @param mainQuest   main quest to accept (null = none)
 * @param depart      ask to leave town
 */
public record PlanSpec(boolean intro, int dummyHits, boolean stance, List<Integer> skillSlots, int dodges,
                       boolean attributes, boolean equip, String mainQuest, boolean depart) {

    public PlanSpec {
        skillSlots = List.copyOf(skillSlots);
    }
}
