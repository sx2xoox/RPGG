package gg.resona.adventure.model;

import java.util.List;

/**
 * An environment puzzle ({@code content/puzzles/*.yml}).
 *
 * @param elements  devices relative to the site origin
 * @param solution  bell / plate indices in order (bell_sequence, pressure_plates); unused for light_beam
 * @param lore      codex lore unlocked (account) on the first solve, or null
 * @param hidden    hidden POI whose clue the first-solve chest carries, or null
 */
public record PuzzleDef(String id, PuzzleType type, String name, String zone, SiteRef site, List<Element> elements,
                        List<Integer> solution, String lore, String hidden, Rewards rewards, List<String> hint,
                        List<List<String>> riddles) {

    public PuzzleDef {
        elements = List.copyOf(elements);
        solution = List.copyOf(solution);
        hint = List.copyOf(hint);
        riddles = riddles == null ? List.of() : riddles.stream().map(List::copyOf).toList();
    }

    /** The clue the tablet reads: 0 is {@link #hint}, 1.. the alternative {@link #riddles} (§4.4). */
    public List<String> clue(int variant) {
        return variant <= 0 || variant > riddles.size() ? hint : riddles.get(variant - 1);
    }

    public List<Element> elements(String role) {
        return elements.stream().filter(e -> e.role().equals(role)).toList();
    }

    /**
     * One device. Roles: {@code bell}, {@code listen} (bell_sequence); {@code plate}, {@code clue} (pressure_plates);
     * {@code emitter}, {@code mirror}, {@code target}, {@code blocker} (light_beam).
     *
     * @param y     NaN = on the ground
     * @param value bell pitch (0..24 note index), mirror start state (0 '/', 1 '\'), emitter direction (0 E, 1 S, 2 W, 3 N)
     */
    public record Element(String role, double x, double y, double z, int value) {
    }

    /** @param xp in normal mobs of the zone level; first/daily loot tables */
    public record Rewards(double xp, String first, String daily) {
    }
}
