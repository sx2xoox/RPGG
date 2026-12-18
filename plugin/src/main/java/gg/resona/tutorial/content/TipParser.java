package gg.resona.tutorial.content;

import gg.resona.core.content.ContentContext;
import gg.resona.core.content.ContentParser;
import gg.resona.tutorial.model.StepId;
import gg.resona.tutorial.model.TipDef;
import gg.resona.tutorial.model.TipTrigger;
import org.bukkit.configuration.ConfigurationSection;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * {@code content/tutorial_tips/*.yml}:
 * <pre>
 * first_loot:
 *   trigger: loot          # inventory, loot, level_up, death, elite, rare_item, waystone
 *   order: 2
 *   title: 전리품
 *   toast: 떨어진 물건은 가까이 가면 줍는다
 *   lines: [...]
 *   suppress_during: [guide]   # optional: wait while the tutorial teaches the same thing
 * </pre>
 */
public final class TipParser implements ContentParser<TipDef> {

    @Override
    public TipDef parse(String id, ConfigurationSection s, ContentContext ctx) {
        if (!s.contains("trigger")) {
            ctx.error(s, "trigger", "required trigger missing");
            return null;
        }
        TipTrigger trigger = ctx.enumValue(s, "trigger", TipTrigger.class, null);
        if (trigger == null) return null;
        String title = ctx.requireString(s, "title");
        String toast = ctx.requireString(s, "toast");
        List<String> lines = ctx.strings(s, "lines");
        if (lines.isEmpty()) ctx.error(s, "lines", "a tip needs at least one line");
        if (title.isEmpty() || toast.isEmpty() || lines.isEmpty()) return null;
        Set<StepId> during = EnumSet.noneOf(StepId.class);
        for (String raw : ctx.strings(s, "suppress_during")) {
            StepId.parse(raw).ifPresentOrElse(during::add, () -> ctx.error(s, "suppress_during", "unknown step '" + raw + "'"));
        }
        String icon = ctx.string(s, "icon", null);
        return new TipDef(id, trigger, ctx.integer(s, "order", 100), title, toast, lines, during,
                icon == null || icon.isBlank() ? null : icon.trim());
    }
}
