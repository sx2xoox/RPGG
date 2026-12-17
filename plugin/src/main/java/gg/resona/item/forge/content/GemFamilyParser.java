package gg.resona.item.forge.content;

import gg.resona.core.content.ContentContext;
import gg.resona.core.content.ContentManager;
import gg.resona.core.content.ContentParser;
import gg.resona.core.text.Palette;
import gg.resona.item.forge.GemFamily;
import org.bukkit.configuration.ConfigurationSection;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Parses {@code content/gems/*.yml}:
 * <pre>
 * ruby:
 *   name: 루비
 *   color: fire                       # palette tag
 *   ranks: [gem_ruby_1, ..., gem_ruby_10]
 * </pre>
 */
public final class GemFamilyParser implements ContentParser<GemFamily> {

    public static final int MIN_RANKS = 2;
    public static final int MAX_RANKS = 10;

    @Override
    public GemFamily parse(String id, ConfigurationSection s, ContentContext ctx) {
        String name = ctx.requireString(s, "name");
        String color = ctx.string(s, "color", "text").trim().toLowerCase(Locale.ROOT);
        if (!isPaletteTag(color)) {
            ctx.error(s, "color", "unknown palette color '" + color + "'");
            color = "text";
        }
        List<String> ranks = new ArrayList<>();
        for (String r : ctx.strings(s, "ranks")) {
            String rid = r.trim().toLowerCase(Locale.ROOT);
            if (!ContentManager.ID_PATTERN.matcher(rid).matches()) {
                ctx.error(s, "ranks", "invalid item id '" + r + "'");
                continue;
            }
            if (ranks.contains(rid)) {
                ctx.error(s, "ranks", "duplicate rank item '" + rid + "'");
                continue;
            }
            ranks.add(rid);
        }
        if (ranks.size() < MIN_RANKS || ranks.size() > MAX_RANKS) {
            ctx.error(s, "ranks", "a family needs " + MIN_RANKS + ".." + MAX_RANKS + " ranks, got " + ranks.size());
            if (ranks.size() < MIN_RANKS) return null;
            ranks = ranks.subList(0, MAX_RANKS);
        }
        return new GemFamily(id, name, color, List.copyOf(ranks));
    }

    static boolean isPaletteTag(String tag) {
        try {
            return Palette.class.getField(tag.toUpperCase(Locale.ROOT)).getType() == net.kyori.adventure.text.format.TextColor.class;
        } catch (NoSuchFieldException e) {
            return false;
        }
    }
}
