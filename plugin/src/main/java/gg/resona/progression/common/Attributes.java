package gg.resona.progression.common;

import gg.resona.core.event.Activity;
import gg.resona.item.model.ItemDef;
import gg.resona.mob.model.MobDef;
import gg.resona.progression.Ctx;
import gg.resona.zone.model.ZoneDef;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Derived attributes of an activity key that filters may test besides the event context: {@code mob_category},
 * {@code mob_rank} (KILL, WORLD_BOSS), {@code item_category}, {@code item_rarity} (item activities) and
 * {@code zone_type} (REACH of a zone).
 */
public final class Attributes {

    private Attributes() {
    }

    public static Map<String, String> of(Ctx ctx, Activity a, String key) {
        if (key == null) return Map.of();
        Map<String, String> out = new HashMap<>(4);
        switch (a) {
            case KILL, WORLD_BOSS -> {
                if (ctx.mobs != null) {
                    MobDef m = ctx.mobs.def(key).orElse(null);
                    if (m != null) {
                        if (m.codex() != null && !m.codex().isEmpty()) out.put("mob_category", m.codex().toLowerCase(Locale.ROOT));
                        out.put("mob_rank", m.rank().name().toLowerCase(Locale.ROOT));
                    }
                }
            }
            case COLLECT, CRAFT, ENHANCE, SALVAGE, SHOP_BUY, SHOP_SELL, MARKET_BUY, MARKET_SELL -> {
                if (ctx.items != null && a != Activity.CRAFT) {
                    ItemDef d = ctx.items.def(key).orElse(null);
                    if (d != null) {
                        out.put("item_category", d.category().name().toLowerCase(Locale.ROOT));
                        if (d.rarity() != null) out.put("item_rarity", d.rarity().id());
                    }
                }
            }
            case REACH -> {
                if (ctx.zones != null && !key.startsWith("poi:")) {
                    ZoneDef z = ctx.zones.zone(key).orElse(null);
                    if (z != null) out.put("zone_type", z.type().id());
                }
            }
            default -> {
            }
        }
        return out;
    }
}
