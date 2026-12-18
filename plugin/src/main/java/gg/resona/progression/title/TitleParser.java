package gg.resona.progression.title;

import gg.resona.core.content.ContentContext;
import gg.resona.core.content.ContentParser;
import gg.resona.progression.common.Parse;
import org.bukkit.configuration.ConfigurationSection;

import java.util.Set;

/**
 * Parses {@code content/titles/*.yml}: {@code name} (MiniMessage, palette tags), {@code description}, {@code source},
 * {@code order}, {@code hidden}.
 */
public final class TitleParser implements ContentParser<TitleDef> {

    /** Longest visible title (characters without tags); nameplate prefixes and chat stay readable. */
    public static final int MAX_LENGTH = 12;
    private static final Set<String> KEYS = Set.of("name", "description", "source", "order", "hidden");

    @Override
    public TitleDef parse(String id, ConfigurationSection s, ContentContext ctx) {
        Parse.unknownKeys(s, KEYS, ctx);
        String name = ctx.requireString(s, "name");
        String plain = name.replaceAll("<[^>]*>", "");
        if (plain.isBlank()) ctx.error(s, "name", "title name is empty");
        if (plain.length() > MAX_LENGTH) ctx.error(s, "name", "title longer than " + MAX_LENGTH + " characters");
        if (name.matches("(?s).*<(?!/?c:)[^>]*>.*")) ctx.error(s, "name", "only <c:palette> tags are allowed in titles");
        String description = ctx.requireString(s, "description");
        TitleDef.Source source = TitleDef.Source.parse(s.getString("source"));
        if (source == null) {
            ctx.error(s, "source", "unknown or missing source '" + s.getString("source") + "'");
            source = TitleDef.Source.SPECIAL;
        }
        return new TitleDef(id, name, description, source, ctx.integer(s, "order", 0), ctx.bool(s, "hidden", false));
    }
}
