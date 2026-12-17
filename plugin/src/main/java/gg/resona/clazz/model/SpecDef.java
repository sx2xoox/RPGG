package gg.resona.clazz.model;

import java.util.List;

/**
 * Specialization (전직) of a class, unlocked at {@link ClassDef#SPEC_LEVEL}. This module stores the data;
 * the selection UI, spec-only skills and passives are added by the specialization assignment.
 *
 * @param skills   spec-only skill ids (validated when present)
 * @param passives passive ids reserved for the passive system
 */
public record SpecDef(String id, String name, String role, List<String> description, String icon,
                      List<String> skills, List<String> passives) {
}
