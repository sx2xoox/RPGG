package gg.resona.mob.content;

import gg.resona.core.text.Palette;
import net.kyori.adventure.text.format.TextColor;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/** Names usable in {@code <c:name>} tags (fields of {@link Palette}, lower case). */
public final class PaletteNames {
    private PaletteNames() {
    }

    private static final Set<String> NAMES = new HashSet<>();

    static {
        for (Field f : Palette.class.getFields()) {
            if (Modifier.isStatic(f.getModifiers()) && f.getType() == TextColor.class) NAMES.add(f.getName().toLowerCase(Locale.ROOT));
        }
    }

    public static boolean has(String name) {
        return name != null && NAMES.contains(name.toLowerCase(Locale.ROOT));
    }
}
