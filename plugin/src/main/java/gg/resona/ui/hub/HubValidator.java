package gg.resona.ui.hub;

import gg.resona.core.content.ContentIssues;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Predicate;

/**
 * Cross-reference checks of the main-menu tiles, run after every content load:
 * <ul>
 *   <li>two tiles on one slot: error (the later one would be invisible)</li>
 *   <li>{@code action:} with an unknown prefix: warning (the owning module is disabled; the tile is hidden);
 *       known prefix with a bad argument: error</li>
 *   <li>no inline name/lore and no lang key: warning (the key itself would be shown)</li>
 *   <li>item model missing from the bundled pack: warning (the vanilla fallback is shown)</li>
 * </ul>
 */
public final class HubValidator {

    /** Lookups the validator needs; all main-thread, content-load time. */
    public record Lookups(Predicate<String> actionValid, Predicate<String> actionPrefixKnown, Predicate<String> langHas,
                          Predicate<String> modelHas, Predicate<String> moduleKnown) {
    }

    private HubValidator() {
    }

    public static void validate(Collection<HubEntry> entries, Lookups l, ContentIssues issues) {
        Map<Integer, String> bySlot = new HashMap<>();
        for (HubEntry e : entries) {
            String where = "main_menu:" + e.id();
            String prev = bySlot.putIfAbsent(e.slot(), e.id());
            if (prev != null) issues.error(where + ".slot", "slot " + e.slot() + " already used by '" + prev + "'");
            if (e.target() instanceof HubTarget.Action a) {
                String prefix = gg.resona.core.action.ActionRegistry.split(a.action())[0];
                if (!l.actionPrefixKnown().test(prefix)) {
                    issues.warn(where + ".open", "action prefix '" + prefix + "' is not registered (module disabled?); tile hidden");
                } else if (!l.actionValid().test(a.action())) {
                    issues.error(where + ".open", "action '" + a.action() + "' rejected by its module (bad argument)");
                }
            }
            if (e.requires() != null && !l.moduleKnown().test(e.requires())) {
                issues.error(where + ".requires", "unknown module '" + e.requires() + "'");
            }
            if (e.name() == null && !l.langHas().test(e.nameKey())) {
                issues.warn(where + ".name", "no name and no lang key " + e.nameKey());
            }
            if (e.lore() == null && !l.langHas().test(e.loreKey())) {
                issues.warn(where + ".lore", "no lore and no lang key " + e.loreKey());
            }
            if (!e.model().isEmpty() && !l.modelHas().test(e.model())) {
                issues.warn(where + ".model", "item model '" + e.model() + "' is not in the bundled pack; fallback shown");
            }
        }
    }
}
