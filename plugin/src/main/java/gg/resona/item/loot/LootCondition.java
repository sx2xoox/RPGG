package gg.resona.item.loot;

import java.util.Set;

/** Level/class gate on a pool or entry. {@code classes} empty = any class. */
public record LootCondition(int minLevel, int maxLevel, Set<String> classes) {

    public static final LootCondition NONE = new LootCondition(0, Integer.MAX_VALUE, Set.of());

    public boolean test(LootContext ctx) {
        if (ctx.level() < minLevel || ctx.level() > maxLevel) return false;
        return classes.isEmpty() || (ctx.classId() != null && classes.contains(ctx.classId()));
    }
}
