package gg.resona.dungeon.ui;

import gg.resona.core.text.Glyphs;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Space;
import gg.resona.core.util.ItemBuilder;
import gg.resona.dungeon.content.StyleRole;
import gg.resona.dungeon.content.ThemeDef;
import gg.resona.dungeon.content.ThemeStyle;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

import java.io.InputStream;
import java.util.HashSet;
import java.util.Set;
import java.util.logging.Logger;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Menu icons of the rift UI. An icon points at its {@code resona:} item model only when the bundled pack has it and
 * otherwise shows a vanilla carrier, so no menu ever shows the missing-model cube while art is pending.
 */
public final class RiftIcons {

    private static final String PREFIX = "assets/resona/items/";
    private static volatile Set<String> models = Set.of();

    private RiftIcons() {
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
                log.warning("Cannot read item models from the bundled resource pack: " + ex);
            }
        }
        models = Set.copyOf(out);
    }

    public static boolean has(String model) {
        return model != null && models.contains(model);
    }

    /** Builder on the first model the pack has, else on the vanilla fallback. */
    public static ItemBuilder base(Material fallback, String... candidates) {
        for (String m : candidates) {
            if (has(m)) return ItemBuilder.of(Material.PAPER).model(m);
        }
        return ItemBuilder.of(fallback);
    }

    public static ItemStack nav(String model, Material fallback, String key, TagResolver... r) {
        return base(fallback, model).name(Messages.item(key, r)).hideVanillaTooltip().menuItem().build();
    }

    /** A theme's own art, its zone's art, or the theme's signature trim block. */
    public static ItemBuilder theme(ThemeDef t) {
        return base(signature(t), "gui/rift/theme/" + t.id(), "gui/zone/" + t.zone());
    }

    static Material signature(ThemeDef t) {
        for (StyleRole role : new StyleRole[]{StyleRole.FLOOR_ACCENT, StyleRole.WALL_TRIM, StyleRole.WALL}) {
            if (!t.style().has(role)) continue;
            Material m = Material.matchMaterial(ThemeStyle.baseName(t.style().first(role)));
            if (m != null && m.isItem() && !m.isAir()) return m;
        }
        return Material.CRYING_OBSIDIAN;
    }

    /** Inline glyph followed by 1px, or the fallback lang key. */
    public static Component glyph(String name, String fallbackKey) {
        if (Glyphs.has(name)) {
            Glyphs.Glyph g = Glyphs.get(name);
            if (g.width() > 0) return Component.empty().append(g.component()).append(Space.of(1));
        }
        return Messages.item(fallbackKey);
    }

    /** Background glyph of a menu, falling back to the generic 6-row frame while the art is pending. */
    public static String background(String name) {
        return Glyphs.has(name) ? name : "menu.bg.generic_6";
    }
}
