package gg.resona.tutorial.model;

import java.util.List;
import java.util.Set;

/**
 * A contextual tip (content {@code tutorial_tips}).
 *
 * @param title          heading in lists and the detail screen
 * @param toast          one line for the HUD notification
 * @param lines          detail text (the chat line links to it)
 * @param suppressDuring steps of an active tutorial during which the tip waits (the step teaches the same thing)
 */
public record TipDef(String id, TipTrigger trigger, int order, String title, String toast, List<String> lines,
                     Set<StepId> suppressDuring, String icon) {

    public TipDef {
        lines = List.copyOf(lines);
        suppressDuring = Set.copyOf(suppressDuring);
    }
}
