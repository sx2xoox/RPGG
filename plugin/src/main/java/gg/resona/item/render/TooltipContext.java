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
 * @param looks        cosmetic looks of the holder's equipped gear by item uid (wardrobe); a stack whose uid is not
 *                     here renders as itself, so a look never follows an item that leaves the holder's equipment
 */
public record TooltipContext(boolean known, int level, String classId, UUID account,
                             Map<String, Integer> setPieces, Set<String> equippedDefs, Map<String, Look> looks) {

    public static final TooltipContext GENERIC = new TooltipContext(false, 0, null, null, Map.of(), Set.of());

    public TooltipContext(boolean known, int level, String classId, UUID account,
                          Map<String, Integer> setPieces, Set<String> equippedDefs) {
        this(known, level, classId, account, setPieces, equippedDefs, Map.of());
    }

    public TooltipContext {
        looks = looks == null ? Map.of() : looks;
    }

    public int pieces(String setId) {
        return setPieces.getOrDefault(setId, 0);
    }

    /** Look of the stack with this uid, or null. */
    public Look look(String uid) {
        return uid == null ? null : looks.get(uid);
    }
}
