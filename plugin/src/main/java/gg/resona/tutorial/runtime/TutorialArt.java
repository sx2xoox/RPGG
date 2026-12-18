package gg.resona.tutorial.runtime;

import gg.resona.core.text.Glyphs;
import gg.resona.core.util.ItemBuilder;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

import java.io.InputStream;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.logging.Logger;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Icons of the tutorial screens. An item model is only referenced when the bundled pack contains it; otherwise the
 * next candidate (an existing generic model) or a vanilla item is shown, so menus never show the missing-model cube.
 */
public final class TutorialArt {

    private static final String PREFIX = "assets/resona/items/";
    private static volatile Set<String> models = Set.of();

    private TutorialArt() {
    }

    public static void load(InputStream pack, Logger log) {
        Set<String> out = new HashSet<>();
        if (pack != null) {
            try (ZipInputStream zin = new ZipInputStream(pack)) {
                ZipEntry e;
                while ((e = zin.getNextEntry()) != null) {
                    String n = e.getName();
                    if (n.startsWith(PREFIX) && n.endsWith(".json")) out.add(n.substring(PREFIX.length(), n.length() - 5));
                }
            } catch (Exception ex) {
                log.warning("Tutorial: cannot read item models from the bundled resource pack: " + ex);
            }
        }
        models = Set.copyOf(out);
    }

    public static boolean has(String model) {
        return model != null && models.contains(model);
    }

    /** First candidate model the pack contains, or null. */
    public static String pick(String... candidates) {
        for (String c : candidates) if (has(c)) return c;
        return null;
    }

    /** GUI icon: the first present model on paper, else the vanilla {@code fallback} item. */
    public static ItemStack icon(Material fallback, Component name, List<Component> lore, String... models) {
        String model = pick(models);
        ItemBuilder b = ItemBuilder.of(model != null ? Material.PAPER : fallback).name(name);
        if (model != null) b.model(model);
        if (lore != null && !lore.isEmpty()) b.lore(lore);
        return b.hideVanillaTooltip().menuItem().build();
    }

    /** A glyph name when the pack has it, else null (no missing-glyph warning). */
    public static String glyph(String name) {
        return name != null && Glyphs.has(name) ? name : null;
    }
}
