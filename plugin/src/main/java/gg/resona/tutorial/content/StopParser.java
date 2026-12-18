package gg.resona.tutorial.content;

import gg.resona.core.content.ContentContext;
import gg.resona.core.content.ContentParser;
import gg.resona.tutorial.model.ObjectiveKind;
import gg.resona.tutorial.model.TourStop;
import org.bukkit.configuration.ConfigurationSection;

import java.util.Locale;

/**
 * {@code content/tutorial_stops/*.yml}:
 * <pre>
 * orban:
 *   order: 3
 *   type: talk            # talk (npc) | waystone (waystone)
 *   npc: orban
 *   name: 대장장이 오르반
 *   objective: 대장장이 오르반과 대화
 *   description: [강화와 보석 세공은 대장간에서 한다.]
 *   icon: gui/feature/forge_enhance   # optional item model
 * </pre>
 */
public final class StopParser implements ContentParser<TourStop> {

    @Override
    public TourStop parse(String id, ConfigurationSection s, ContentContext ctx) {
        String type = ctx.string(s, "type", "talk").trim().toLowerCase(Locale.ROOT);
        ObjectiveKind kind;
        String target;
        switch (type) {
            case "talk" -> {
                kind = ObjectiveKind.TALK;
                target = ctx.requireString(s, "npc");
            }
            case "waystone" -> {
                kind = ObjectiveKind.WAYSTONE;
                target = ctx.requireString(s, "waystone");
            }
            default -> {
                ctx.error(s, "type", "unknown stop type '" + type + "' (talk, waystone)");
                return null;
            }
        }
        if (target.isEmpty()) return null;
        String name = ctx.requireString(s, "name");
        String objective = ctx.requireString(s, "objective");
        if (name.isEmpty() || objective.isEmpty()) return null;
        int order = ctx.integer(s, "order", 100);
        String icon = ctx.string(s, "icon", null);
        return new TourStop(id, order, kind, target, name, objective, ctx.strings(s, "description"),
                icon == null || icon.isBlank() ? null : icon.trim());
    }
}
