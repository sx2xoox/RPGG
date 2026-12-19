package gg.resona.activity.fx;

import gg.resona.adventure.fx.Displays;
import gg.resona.core.util.ItemBuilder;
import gg.resona.core.util.Keys;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jetbrains.annotations.Nullable;

/**
 * Entities of the activity module (commission board, race arches and rings). Non-persistent and tagged
 * {@link #TAG} with their owner key ({@code board}, {@code race:<id>}, {@code ring:<uuid>}), so crash leftovers are
 * swept at startup and on chunk load. Models come from the bundled pack (the list the adventure module reads).
 */
public final class Fx {

    public static final NamespacedKey TAG = Keys.of("act_entity");

    private Fx() {
    }

    public static boolean isOurs(Entity e) {
        return e.getPersistentDataContainer().has(TAG, PersistentDataType.STRING);
    }

    public static @Nullable String owner(Entity e) {
        return e.getPersistentDataContainer().get(TAG, PersistentDataType.STRING);
    }

    private static void tag(Entity e, String owner) {
        e.setPersistent(false);
        e.getPersistentDataContainer().set(TAG, PersistentDataType.STRING, owner);
        e.getPersistentDataContainer().set(Keys.TRANSIENT, PersistentDataType.BYTE, (byte) 1);
    }

    public static ItemStack model(String model, Material fallback) {
        if (Displays.hasModel(model)) return ItemBuilder.of(Material.PAPER).model(model).build();
        return new ItemStack(fallback);
    }

    /**
     * Item display facing {@code yaw}; {@code viewer} non-null = only that player sees it. The entity itself is spawned
     * unrotated: a display renders its own yaw on top of the transformation, so a rotated {@code at} would turn the
     * model twice (a board set to face west ended up edge-on to the player).
     */
    public static ItemDisplay item(Plugin plugin, Location at, ItemStack stack, float scale, float yaw, String owner, @Nullable Player viewer) {
        Location flat = at.clone();
        flat.setYaw(0);
        flat.setPitch(0);
        return at.getWorld().spawn(flat, ItemDisplay.class, d -> {
            tag(d, owner);
            if (viewer != null) d.setVisibleByDefault(false);
            d.setItemStack(stack);
            d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
            d.setTransformation(new Transformation(new Vector3f(), new Quaternionf(new AxisAngle4f((float) Math.toRadians(-yaw), 0, 1, 0)),
                    new Vector3f(scale), new Quaternionf()));
            d.setViewRange(2.5f);
            d.setShadowRadius(0);
            d.setBrightness(new Display.Brightness(15, 15));
            if (viewer != null) viewer.showEntity(plugin, d);
        });
    }

    public static Interaction hitbox(Location at, float width, float height, String owner) {
        return at.getWorld().spawn(at, Interaction.class, i -> {
            tag(i, owner);
            i.setInteractionWidth(width);
            i.setInteractionHeight(height);
            i.setResponsive(true);
        });
    }

    public static TextDisplay text(Location at, Component text, float scale, String owner) {
        return at.getWorld().spawn(at, TextDisplay.class, t -> {
            tag(t, owner);
            t.text(text);
            t.setBillboard(Display.Billboard.CENTER);
            t.setShadowed(true);
            t.setDefaultBackground(false);
            t.setBackgroundColor(org.bukkit.Color.fromARGB(0x90, 0x0d, 0x0a, 0x09));
            t.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(scale), new Quaternionf()));
            t.setViewRange(0.6f);
        });
    }

    public static void remove(@Nullable Entity e) {
        if (e != null && e.isValid()) e.remove();
    }
}
