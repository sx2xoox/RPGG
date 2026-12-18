package gg.resona.item.render;

import gg.resona.item.RpgItemView;
import gg.resona.profile.PlayerSession;

import java.util.List;
import java.util.Map;

/**
 * Supplies cosmetic {@link Look}s for a character's equipped gear (registered by the cosmetic module through
 * {@code ItemService.setLookSource}). Called while building a holder's {@link TooltipContext}; main thread.
 */
@FunctionalInterface
public interface LookSource {

    /** Item uid → look for the given equipped views (held weapon and worn armor among them). Empty for none. */
    Map<String, Look> looks(PlayerSession session, List<RpgItemView> equipped);
}
