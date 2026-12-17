package gg.resona.core.text;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.Tag;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * MiniMessage with project tags:
 * <ul>
 *   <li>{@code <c:primary>…</c:primary>} – palette color by name (see {@link Palette} field names, lower case)</li>
 *   <li>{@code <glyph:hud.hp_frame>} – resource-pack glyph</li>
 *   <li>{@code <space:-8>} – pixel spacing</li>
 * </ul>
 * Item lore / menu text must be built with {@link #item(String, TagResolver...)} which removes the
 * default italic decoration.
 */
public final class Text {

    private static final Map<String, TextColor> COLORS = new HashMap<>();

    static {
        for (Field f : Palette.class.getFields()) {
            if (Modifier.isStatic(f.getModifiers()) && f.getType() == TextColor.class) {
                try {
                    COLORS.put(f.getName().toLowerCase(Locale.ROOT), (TextColor) f.get(null));
                } catch (IllegalAccessException ignored) {
                }
            }
        }
    }

    private static final TagResolver PROJECT_TAGS = TagResolver.resolver(
            TagResolver.resolver("c", (args, ctx) -> {
                String name = args.popOr("color name expected").value().toLowerCase(Locale.ROOT);
                TextColor c = COLORS.get(name);
                if (c == null) c = TextColor.fromHexString(name.startsWith("#") ? name : "#" + name);
                return Tag.styling(c == null ? Palette.TEXT : c);
            }),
            TagResolver.resolver("glyph", (args, ctx) ->
                    Tag.selfClosingInserting(Glyphs.of(args.popOr("glyph name expected").value()))),
            TagResolver.resolver("space", (args, ctx) ->
                    Tag.selfClosingInserting(Space.of(Integer.parseInt(args.popOr("pixels expected").value()))))
    );

    private static final MiniMessage MM = MiniMessage.builder()
            .tags(TagResolver.builder().resolver(TagResolver.standard()).resolver(PROJECT_TAGS).build())
            .build();

    private Text() {
    }

    public static MiniMessage miniMessage() {
        return MM;
    }

    public static Component mm(String input, TagResolver... resolvers) {
        return MM.deserialize(input, resolvers);
    }

    /** For item names/lore and menu items: no italics, default color TEXT. */
    public static Component item(String input, TagResolver... resolvers) {
        return MM.deserialize(input, resolvers)
                .decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE)
                .colorIfAbsent(Palette.TEXT);
    }

    public static Component noItalic(Component c) {
        return c.decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
    }

    public static TagResolver ph(String key, Object value) {
        if (value instanceof Component c) return Placeholder.component(key, c);
        return Placeholder.unparsed(key, String.valueOf(value));
    }

    public static String plain(Component c) {
        return PlainTextComponentSerializer.plainText().serialize(c);
    }

    public static String escape(String raw) {
        return MM.escapeTags(raw);
    }

    public static TextColor color(String paletteName) {
        return COLORS.getOrDefault(paletteName.toLowerCase(Locale.ROOT), Palette.TEXT);
    }
}
