package gg.resona.clazz.engine;

import gg.resona.core.text.Text;
import org.bukkit.Color;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The two colours a drawn effect is painted with: {@code veil} is the body of the effect, {@code light} its edges and
 * cores. Palette names give their own pair; names of the text palette that are too pale to read as a body
 * (physical, holy) get a deeper one here.
 */
public record Tone(Color veil, Color light) {

    private static final Map<String, Tone> OWN = Map.ofEntries(
            own("physical", 0xAEBBC9, 0xFFFFFF), own("hp", 0xE5484D, 0xFDE9A8), own("fire", 0xFF6A2A, 0xFFE9A6),
            own("frost", 0x62BEFA, 0xF0FCFF), own("lightning", 0xFFC928, 0xFFFEEA), own("void", 0x8A52F0, 0xEADAFF),
            own("holy", 0xF0B94A, 0xFFFDF0), own("legendary", 0xFF8A24, 0xFFF0C4), own("mythic", 0xFF6F95, 0xFFF1F4),
            own("uncommon", 0x57C65C, 0xF1FFD6), own("rare", 0x3F93FF, 0xE2F5FF), own("set", 0x35CFA4, 0xE8FFF6),
            own("common", 0xB9AE9E, 0xF4EEE2), own("muted", 0x8E8271, 0xD8CCB8), own("dim", 0x5E554B, 0xA89C8B),
            own("stone", 0x80776C, 0xFFC45E), own("shade", 0x3A2F4A, 0xB49AD8), own("venom", 0x7FA82E, 0xEAF7A8));

    private static final Map<String, Tone> CACHE = new ConcurrentHashMap<>(OWN);

    private static Map.Entry<String, Tone> own(String name, int veil, int light) {
        return Map.entry(name, new Tone(Color.fromRGB(veil), Color.fromRGB(light)));
    }

    public static boolean known(String name) {
        return name != null && (OWN.containsKey(name) || gg.resona.clazz.content.FxParser.isPaletteColor(name));
    }

    public static Tone of(String name) {
        return CACHE.computeIfAbsent(name == null ? "physical" : name, n -> {
            Color c = Color.fromRGB(Text.color(n).value());
            return new Tone(c, Color.fromRGB(pale(c.getRed()), pale(c.getGreen()), pale(c.getBlue())));
        });
    }

    private static int pale(int v) {
        return v + (int) Math.round((255 - v) * 0.76);
    }
}
