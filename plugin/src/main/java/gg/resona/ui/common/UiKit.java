package gg.resona.ui.common;

import gg.resona.ResonaPlugin;
import gg.resona.core.text.Glyphs;
import gg.resona.core.text.Messages;
import gg.resona.core.text.PackModels;
import gg.resona.core.text.Text;
import gg.resona.core.util.ItemBuilder;
import gg.resona.ui.menu.IconState;
import gg.resona.ui.menu.MenuService;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.ResolvableProfile;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Icons, text and sound cues shared by the ui module's menus. Icons use their {@code resona:} model only when the
 * bundled pack has it ({@link PackModels}); every icon is a GUI-only item ({@code resona:menu_item}).
 */
public final class UiKit {

    /** Sound cues of the ui module, scaled by the player's UI volume setting. */
    public enum Cue {
        OPEN(org.bukkit.Sound.ITEM_BOOK_PAGE_TURN, 0.55f, 1.15f),
        TOGGLE(org.bukkit.Sound.BLOCK_NOTE_BLOCK_HAT, 0.6f, 1.6f),
        ALLOCATE(org.bukkit.Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.7f, 1.4f),
        CONFIRM(org.bukkit.Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.5f, 1.2f),
        DENY(org.bukkit.Sound.BLOCK_NOTE_BLOCK_BASS, 0.6f, 0.7f);

        final org.bukkit.Sound sound;
        final float volume;
        final float pitch;

        Cue(org.bukkit.Sound sound, float volume, float pitch) {
            this.sound = sound;
            this.volume = volume;
            this.pitch = pitch;
        }
    }

    private UiKit() {
    }

    // ------------------------------------------------------------------ sound

    public static void cue(Player p, Cue cue) {
        ResonaPlugin plugin = ResonaPlugin.get();
        float factor = plugin == null ? 1f : plugin.services().find(MenuService.class).map(m -> m.uiVolume(p)).orElse(1f);
        float vol = cue.volume * factor;
        if (vol <= 0) return;
        p.playSound(Sound.sound(cue.sound, Sound.Source.MASTER, vol, cue.pitch));
    }

    // ------------------------------------------------------------------ clicks

    /**
     * True for the plain mouse clicks a value-changing button reacts to (left, right, shift+left, shift+right).
     * Number keys, Q/Ctrl+Q, F (offhand swap), middle click and the extra DOUBLE_CLICK event the client sends after
     * a second left click are ignored, so one physical click never applies twice and stray keys change nothing.
     */
    public static boolean plainClick(org.bukkit.event.inventory.ClickType click) {
        return click == org.bukkit.event.inventory.ClickType.LEFT || click == org.bukkit.event.inventory.ClickType.RIGHT
                || click == org.bukkit.event.inventory.ClickType.SHIFT_LEFT
                || click == org.bukkit.event.inventory.ClickType.SHIFT_RIGHT;
    }

    // ------------------------------------------------------------------ backgrounds

    /** The dedicated menu background, or the generic frame of the same height while the pack lacks it. */
    public static String background(String glyph, int rows) {
        if (Glyphs.has(glyph)) return glyph;
        String generic = "menu.bg.generic_" + Math.clamp(rows, 1, 6);
        return Glyphs.has(generic) ? generic : glyph;
    }

    // ------------------------------------------------------------------ icons

    public static ItemStack icon(String model, Material fallback, Component name, List<Component> lore) {
        boolean has = model != null && !model.isEmpty() && PackModels.has(model);
        ItemBuilder b = ItemBuilder.of(has ? Material.PAPER : fallback).name(name).hideVanillaTooltip().menuItem();
        if (lore != null && !lore.isEmpty()) b.lore(lore);
        if (has) b.model(model);
        return b.build();
    }

    public static ItemStack icon(String model, Material fallback, Component name, List<Component> lore, boolean glint, boolean dim) {
        ItemStack s = icon(model, fallback, name, lore);
        if (glint) s.setData(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, true);
        if (dim) IconState.dim(s);
        return s;
    }

    /** Invisible tooltip-only item (screen/blank) or null when the pack lacks the blank model. */
    public static ItemStack hint(Component name, List<Component> lore) {
        if (!PackModels.contains(gg.resona.ui.screen.Art.BLANK_MODEL) || !PackModels.indexed()) return null;
        return icon(gg.resona.ui.screen.Art.BLANK_MODEL, Material.PAPER, name, lore);
    }

    /** Player head showing the player's live skin (no web lookup). */
    public static ItemStack head(Player p, Component name, List<Component> lore) {
        ItemBuilder b = ItemBuilder.of(Material.PLAYER_HEAD).name(name).hideVanillaTooltip().menuItem();
        if (lore != null && !lore.isEmpty()) b.lore(lore);
        ItemStack s = b.build();
        s.setData(DataComponentTypes.PROFILE, ResolvableProfile.resolvableProfile(p.getPlayerProfile()));
        return s;
    }

    // ------------------------------------------------------------------ text

    /** One lang line for lore (no italics, default text colour). */
    public static Component line(String key, TagResolver... r) {
        return Messages.item(key, r);
    }

    /** A lang entry that may hold several lines (list or {@code <newline>}) as lore lines. */
    public static List<Component> lines(String key, TagResolver... r) {
        List<Component> out = new ArrayList<>();
        for (String l : Messages.raw(key).split("<newline>")) out.add(Text.item(l, r));
        return out;
    }

    /** Text progress bar "▰▰▰▱▱" of {@code cells} cells (filled only when there is progress, full only at 100%). */
    public static String bar(double fraction, int cells) {
        double f = Double.isFinite(fraction) ? Math.clamp(fraction, 0, 1) : 0;
        int filled = (int) Math.floor(f * cells + 1e-9);
        if (f > 0 && filled == 0) filled = 1;
        if (f < 1 && filled == cells) filled = cells - 1;
        return "▰".repeat(filled) + "▱".repeat(cells - filled);
    }
}
