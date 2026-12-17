package gg.resona.clazz.talent;

import gg.resona.combat.Element;

import java.util.Set;

/**
 * Which hits (or skills) a talent effect applies to. Every non-empty set must match; empty sets match
 * everything. {@code skills} lists skill ids, {@code tags} skill tags (e.g. {@code ultimate}).
 *
 * @param kinds    basic attacks, skill hits, damage over time
 * @param elements damage elements
 * @param area     true = area hits only, false = single-target hits only, null = both
 */
public record HitFilter(Set<String> skills, Set<String> tags, Set<Kind> kinds, Set<Element> elements, Boolean area) {

    public static final HitFilter ANY = new HitFilter(Set.of(), Set.of(), Set.of(), Set.of(), null);

    /** What produced a hit. */
    public enum Kind { BASIC, SKILL, DOT }

    public boolean isAny() {
        return skills.isEmpty() && tags.isEmpty() && kinds.isEmpty() && elements.isEmpty() && area == null;
    }

    /** Skill-scoped check (power, cooldown, cost): only the skill and tag sets apply. */
    public boolean matchesSkill(String skill, Set<String> skillTags) {
        if (!skills.isEmpty() && (skill == null || !skills.contains(skill))) return false;
        if (!tags.isEmpty()) {
            if (skillTags == null) return false;
            boolean any = false;
            for (String t : tags) {
                if (skillTags.contains(t)) {
                    any = true;
                    break;
                }
            }
            if (!any) return false;
        }
        return true;
    }

    /** Hit-scoped check. {@code skill} is the attributed skill (null for basic attacks). */
    public boolean matchesHit(String skill, Set<String> skillTags, Kind kind, Element element, boolean isArea) {
        if (!kinds.isEmpty() && !kinds.contains(kind)) return false;
        if (!elements.isEmpty() && !elements.contains(element)) return false;
        if (area != null && area != isArea) return false;
        return matchesSkill(skill, skillTags);
    }
}
