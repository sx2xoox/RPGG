package gg.resona.dungeon.content;

import java.util.List;

/**
 * Weekly rift modifier ({@code content/rift_modifiers}).
 *
 * @param name        display name (MiniMessage)
 * @param color       palette color of the name
 * @param icon        item model of the menu icon ({@code resona:} namespace)
 * @param fallback    vanilla material shown when the pack has no icon model
 * @param description tooltip lines (MiniMessage)
 * @param weight      weekly pick weight (0 = only when forced)
 * @param excludes    modifiers that never roll in the same week
 */
public record ModifierDef(String id, String name, String color, String icon, String fallback, List<String> description,
                          int weight, List<String> excludes, List<ModifierEffect> effects) {

    public ModifierDef {
        description = List.copyOf(description);
        excludes = List.copyOf(excludes);
        effects = List.copyOf(effects);
    }

    public <T extends ModifierEffect> List<T> effects(Class<T> type) {
        return effects.stream().filter(type::isInstance).map(type::cast).toList();
    }
}
