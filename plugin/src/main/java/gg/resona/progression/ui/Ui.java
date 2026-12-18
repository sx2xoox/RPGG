package gg.resona.progression.ui;

import gg.resona.core.text.Glyphs;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.core.util.Formats;
import gg.resona.core.util.ItemBuilder;
import gg.resona.stat.Stat;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.logging.Logger;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Text and icon helpers of the progression menus. An icon uses its {@code resona:} item model only when the bundled
 * pack has it, otherwise the vanilla fallback material; every icon is a GUI-only item.
 */
public final class Ui {

    private static final String PREFIX = "assets/resona/items/";
    private static volatile Set<String> models = Set.of();

    private Ui() {
    }

    public static void loadModels(InputStream pack, Logger log) {
        Set<String> out = new HashSet<>();
        if (pack != null) {
            try (ZipInputStream zin = new ZipInputStream(pack)) {
                ZipEntry e;
                while ((e = zin.getNextEntry()) != null) {
                    String n = e.getName();
                    if (n.startsWith(PREFIX) && n.endsWith(".json")) out.add(n.substring(PREFIX.length(), n.length() - 5));
                }
            } catch (Exception ex) {
                log.warning("Progression: cannot read item models from the bundled resource pack: " + ex);
            }
        }
        models = Set.copyOf(out);
    }

    public static boolean hasModel(String model) {
        return model != null && !model.isEmpty() && models.contains(model);
    }

    /** Menu background glyph, or the plain six-row frame while the pack lacks the dedicated one. */
    public static String background(String glyph) {
        return Glyphs.has(glyph) ? glyph : "menu.bg.generic_6";
    }

    public static ItemStack icon(String model, Material fallback, Component name, List<Component> lore, boolean glint) {
        boolean has = hasModel(model);
        ItemBuilder b = ItemBuilder.of(has ? Material.PAPER : fallback).name(name).hideVanillaTooltip().menuItem();
        if (lore != null && !lore.isEmpty()) b.lore(lore);
        if (has) b.model(model);
        if (glint) b.glint(true);
        return b.build();
    }

    public static ItemStack icon(String model, Material fallback, Component name, List<Component> lore) {
        return icon(model, fallback, name, lore, false);
    }

    /** One lang line rendered for item lore (no italics). */
    public static Component line(String key, TagResolver... r) {
        return Messages.item(key, r);
    }

    /** A multi-line lang entry as lore lines. */
    public static List<Component> lines(String key, TagResolver... r) {
        List<Component> out = new ArrayList<>();
        for (String l : Messages.raw(key).split("<newline>")) out.add(Text.item(l, r));
        return out;
    }

    /** Content text (palette tags allowed, other tags escaped by the parser rules of {@link Text}) as lore lines. */
    public static List<Component> content(List<String> lines, String palette) {
        List<Component> out = new ArrayList<>();
        for (String l : lines) {
            for (String part : wrap(l, 30)) out.add(Text.item("<c:" + palette + ">" + part + "</c:" + palette + ">"));
        }
        return out;
    }

    /** Splits text at spaces into lines of about {@code width} characters (Korean UI text has spaces between words). */
    public static List<String> wrap(String text, int width) {
        List<String> out = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        for (String w : text.split(" ")) {
            if (cur.length() > 0 && cur.length() + 1 + w.length() > width) {
                out.add(cur.toString());
                cur.setLength(0);
            }
            if (cur.length() > 0) cur.append(' ');
            cur.append(w);
        }
        if (cur.length() > 0) out.add(cur.toString());
        return out;
    }

    /** "▰▰▰▱▱" progress bar of {@code cells} cells. */
    public static Component bar(double fraction, int cells) {
        int filled = (int) Math.floor(Math.max(0, Math.min(1, fraction)) * cells + 1e-9);
        return Messages.get("progression.ui.bar", Text.ph("full", "▰".repeat(filled)), Text.ph("empty", "▱".repeat(cells - filled)));
    }

    public static String formatStat(Stat stat, double value) {
        String sign = value < 0 ? "-" : "+";
        double a = Math.abs(value);
        return switch (stat.format()) {
            case FLAT -> sign + Formats.integer(a);
            case DECIMAL -> sign + Formats.decimal(a);
            case PERCENT -> sign + Formats.percent(a);
        };
    }

    /** Lore lines "<stat> <value>" for a stat map, multiplied by {@code times}. */
    public static List<Component> stats(Map<Stat, Double> stats, double times) {
        List<Component> out = new ArrayList<>();
        for (Map.Entry<Stat, Double> e : stats.entrySet()) {
            out.add(Messages.item("progression.ui.stat_line", Text.ph("stat", Messages.get(e.getKey().langKey())),
                    Text.ph("value", formatStat(e.getKey(), e.getValue() * times))));
        }
        return out;
    }

    public static Component back() {
        return Messages.item("progression.ui.back");
    }
}
