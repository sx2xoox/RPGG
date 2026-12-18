package gg.resona.progression.title;

import gg.resona.core.content.ContentContext;
import gg.resona.core.content.ContentParser;
import gg.resona.progression.common.Parse;
import org.bukkit.configuration.ConfigurationSection;

import java.util.Set;

/**
 * Parses {@code content/titles/*.yml}: {@code name} (MiniMessage, palette tags), {@code description}, {@code source},
 * {@code order}, {@code hidden}, {@code cost} (cosmetic tokens to exchange it for; required for {@code source: token}).
 */
public final class TitleParser implements ContentParser<TitleDef> {

    /** Longest visible title (characters without tags); nameplate prefixes and chat stay readable. */
    public static final int MAX_LENGTH = 12;
    private static final Set<String> KEYS = Set.of("name", "description", "source", "order", "hidden", "cost");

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
        int cost = ctx.integer(s, "cost", 0);
        if (cost < 0 || cost > 1000) {
            ctx.error(s, "cost", "cost must be 0..1000 tokens");
            cost = 0;
        }
        if (source == TitleDef.Source.TOKEN && cost == 0) ctx.error(s, "cost", "token titles need a cost");
        boolean hidden = ctx.bool(s, "hidden", false);
        if (cost > 0 && hidden) ctx.error(s, "hidden", "an exchangeable title cannot be hidden");
        return new TitleDef(id, name, description, source, ctx.integer(s, "order", 0), hidden, cost);
    }
}
