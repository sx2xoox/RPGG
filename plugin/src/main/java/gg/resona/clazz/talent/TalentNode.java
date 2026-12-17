package gg.resona.clazz.talent;

import java.util.List;
import java.util.Map;

/**
 * Content definition of a talent ({@code content/talents/*.yml}). Immutable.
 *
 * <p>Three kinds share the format:
 * <ul>
 *   <li>class nodes ({@code spec == null}): the class tree, tiers 1..10;</li>
 *   <li>spec nodes: the specialization tree, tiers 1..3, learnable only with that specialization;</li>
 *   <li>synergies ({@code synergy == true}): not bought; active while every skill in {@code skills} is learned.</li>
 * </ul>
 *
 * @param category  icon family ({@code gui/talent_<category>}): offense, defense, utility, mastery, keystone, synergy
 * @param tier      row in its tree (1-based); gated by points spent in that tree
 * @param column    0..4 (class and synergy pages) or 0..1 (spec half page)
 * @param maxRank   1..5 (synergies: 1)
 * @param requires  node id → minimum rank of a node in the same tree
 * @param skills    synergies: skills that must all be learned
 * @param flavor    optional MiniMessage line under the name
 */
public record TalentNode(String id, String classId, String spec, boolean synergy, String name, String flavor,
                         String category, int tier, int column, int maxRank, Map<String, Integer> requires,
                         List<String> skills, List<TalentEffect> effects) {

    public static final int CLASS_TIERS = 10;
    public static final int SPEC_TIERS = 3;
    public static final int COLUMNS = 5;
    public static final int SPEC_COLUMNS = 2;
    public static final int MAX_RANK = 5;

    public boolean isClassNode() {
        return spec == null && !synergy;
    }

    public boolean isSpecNode() {
        return spec != null && !synergy;
    }

    /** Item model of the node icon in a state: {@code learned}, {@code available} or {@code locked}. */
    public String icon(String state) {
        return "gui/talent_" + category + (state.equals("learned") ? "" : "_" + state);
    }
}
