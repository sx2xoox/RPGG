package gg.resona.clazz.model;

import gg.resona.clazz.talent.TalentEffect;

import java.util.List;

/**
 * Specialization (전직) of a class, chosen at {@link ClassDef#SPEC_LEVEL}. Adds three spec-only skills
 * (levels 30/45/60), a passive identity bonus that is always active, and a six-node talent tree.
 *
 * @param archetype          what the specialization trades for (balance simulation and comparison screen)
 * @param skills             spec-only skill ids in unlock order
 * @param passiveName        name of the identity passive
 * @param passiveDescription hand-written passive text (numbers are generated from {@code passive})
 * @param passive            identity passive effects (rank 1)
 * @param basic              what the basic attack becomes, or null
 */
public record SpecDef(String id, String name, String role, List<String> description, String icon, Archetype archetype,
                      List<String> skills, String passiveName, List<String> passiveDescription,
                      List<TalentEffect> passive, BasicForm basic) {

    public SpecDef(String id, String name, String role, List<String> description, String icon, Archetype archetype,
                   List<String> skills, String passiveName, List<String> passiveDescription, List<TalentEffect> passive) {
        this(id, name, role, description, icon, archetype, skills, passiveName, passiveDescription, passive, null);
    }

    /** Levels at which the three spec skills unlock. */
    public static final List<Integer> SKILL_LEVELS = List.of(30, 45, 60);

    /** Play style. AREA specs trade single-target damage for area damage; the balance test asserts it. */
    public enum Archetype { AREA, SINGLE, TANK, SUPPORT }
}
