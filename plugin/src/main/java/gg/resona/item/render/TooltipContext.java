package gg.resona.item.render;

import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Who a tooltip is rendered for. {@link #GENERIC} renders requirement and set information neutrally
 * (used for stackables, ground drops and stacks whose holder is unknown).
 *
 * @param setPieces    equipped piece count per set id
 * @param equippedDefs definition ids of currently equipped (active) gear, for set piece highlighting
 */
public record TooltipContext(boolean known, int level, String classId, UUID account,
                             Map<String, Integer> setPieces, Set<String> equippedDefs) {

    public static final TooltipContext GENERIC = new TooltipContext(false, 0, null, null, Map.of(), Set.of());

    public int pieces(String setId) {
        return setPieces.getOrDefault(setId, 0);
    }
}
