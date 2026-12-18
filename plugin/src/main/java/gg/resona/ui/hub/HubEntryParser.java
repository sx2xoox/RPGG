package gg.resona.ui.hub;

import gg.resona.core.content.ContentContext;
import gg.resona.core.content.ContentParser;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;

import java.util.Locale;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Parses {@code content/main_menu/*.yml}:
 * <pre>
 * character:
 *   slot: 10
 *   model: gui/feature/character
 *   fallback: armor_stand
 *   open: character            # builtin | action:&lt;prefix&gt;[:arg] | command:&lt;line&gt;
 *   badge: attribute_points    # optional
 *   name: "..."                # optional, else lang ui.hub.entry.&lt;id&gt;.name
 *   lore: "..."                # optional, else lang ui.hub.entry.&lt;id&gt;.lore
 *   order: 10                  # optional
 * </pre>
 * Slot clashes and references (action prefixes, lang keys, models) are checked by {@link HubValidator}.
 */
public final class HubEntryParser implements ContentParser<HubEntry> {

    public static final int ROWS = 6;
    private final Supplier<Set<Integer>> reserved;
    private final java.util.function.Predicate<Material> itemMaterial;

    public HubEntryParser(Supplier<Set<Integer>> reserved) {
        this(reserved, m -> m.isItem() && !m.isAir());
    }

    /** @param itemMaterial whether a material can be shown as a menu icon (injected so tests run without a server) */
    public HubEntryParser(Supplier<Set<Integer>> reserved, java.util.function.Predicate<Material> itemMaterial) {
        this.itemMaterial = itemMaterial;
        this.reserved = reserved;
    }

    @Override
    public HubEntry parse(String id, ConfigurationSection s, ContentContext ctx) {
        int slot = ctx.requireInt(s, "slot", 0, ROWS * 9 - 1);
        if (reserved.get().contains(slot)) {
            ctx.error(s, "slot", "slot " + slot + " is reserved by the menu frame (" + reserved.get() + ")");
            return null;
        }
        String model = ctx.string(s, "model", "");
        if (!model.isEmpty() && !model.matches("[a-z0-9_]+(/[a-z0-9_]+)*")) {
            ctx.error(s, "model", "invalid item model id '" + model + "'");
            model = "";
        }
        Material fallback = Material.PAPER;
        String rawFallback = s.getString("fallback");
        if (rawFallback != null) {
            Material m = Material.matchMaterial(rawFallback.trim().toUpperCase(Locale.ROOT));
            if (m == null || !itemMaterial.test(m)) ctx.error(s, "fallback", "unknown item material '" + rawFallback + "'");
            else fallback = m;
        }
        String rawOpen = ctx.requireString(s, "open");
        HubTarget target = HubTarget.parse(rawOpen);
        if (target == null) {
            if (!rawOpen.isEmpty()) {
                ctx.error(s, "open", "unknown target '" + rawOpen + "' (builtins: " + builtins() + ", or action:<prefix>, command:<line>)");
            }
            return null;
        }
        HubEntry.Badge badge = null;
        String rawBadge = s.getString("badge");
        if (rawBadge != null && !rawBadge.isBlank()) {
            badge = HubEntry.Badge.parse(rawBadge);
            if (badge == null) ctx.error(s, "badge", "unknown badge '" + rawBadge + "'");
        }
        String name = s.getString("name");
        String lore = s.getString("lore");
        int order = ctx.integer(s, "order", slot);
        String requires = blankToNull(s.getString("requires"));
        if (requires != null && !requires.matches("[a-z0-9_]+")) {
            ctx.error(s, "requires", "invalid module id '" + requires + "'");
            requires = null;
        }
        return new HubEntry(id, slot, model, fallback, blankToNull(name), blankToNull(lore), target, badge, order, requires);
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s;
    }

    static String builtins() {
        StringBuilder sb = new StringBuilder();
        for (HubTarget.Builtin.Id id : HubTarget.Builtin.Id.values()) {
            if (!sb.isEmpty()) sb.append(", ");
            sb.append(id.id());
        }
        return sb.toString();
    }
}
