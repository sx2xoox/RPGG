package gg.resona.adventure.fx;

import gg.resona.core.util.ItemBuilder;
import gg.resona.core.util.Keys;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.TextDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.io.InputStream;
import java.util.HashSet;
import java.util.Set;
import java.util.logging.Logger;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Display and interaction entities of events, puzzles and treasure. Every entity is non-persistent (never saved with
 * the chunk) and tagged {@link #TAG} with its owner id, so leftovers from a crash are removed at startup and on chunk
 * load ({@link #isOurs}).
 */
public final class Displays {

    public static final NamespacedKey TAG = Keys.of("adv_entity");
    private static volatile Set<String> models = Set.of();
    private static volatile Set<String> skins = Set.of();

    private Displays() {
    }

    public static void loadModels(InputStream pack, Logger log) {
        Set<String> out = new HashSet<>();
        Set<String> sk = new HashSet<>();
        if (pack != null) {
            try (ZipInputStream z = new ZipInputStream(pack)) {
                ZipEntry e;
                while ((e = z.getNextEntry()) != null) {
                    String n = e.getName();
                    if (n.startsWith("assets/resona/items/") && n.endsWith(".json")) {
                        out.add(n.substring("assets/resona/items/".length(), n.length() - 5));
                    } else if (n.startsWith("assets/resona/textures/entity/npc/") && n.endsWith(".png")) {
                        sk.add(n.substring("assets/resona/textures/entity/npc/".length(), n.length() - 4));
                    }
                }
            } catch (Exception ex) {
                log.warning("Adventure: cannot read item models from the bundled pack: " + ex);
            }
        }
        models = Set.copyOf(out);
        skins = Set.copyOf(sk);
    }

    /** Whether the pack has the NPC skin {@code resona:entity/npc/<id>}. */
    public static boolean hasSkin(String id) {
        return id != null && skins.contains(id);
    }

    public static boolean hasModel(String model) {
        return models.contains(model);
    }

    /** Pack model item, or the vanilla fallback while the pack lacks it. */
    public static ItemStack model(String model, Material fallback) {
        if (hasModel(model)) return ItemBuilder.of(Material.PAPER).model(model).build();
        return new ItemStack(fallback);
    }

    public static boolean isOurs(Entity e) {
        return e.getPersistentDataContainer().has(TAG, PersistentDataType.STRING);
    }

    public static String owner(Entity e) {
        return e.getPersistentDataContainer().get(TAG, PersistentDataType.STRING);
    }

    private static void tag(Entity e, String owner) {
        e.setPersistent(false);
        e.getPersistentDataContainer().set(TAG, PersistentDataType.STRING, owner);
        e.getPersistentDataContainer().set(Keys.TRANSIENT, PersistentDataType.BYTE, (byte) 1);
    }

    public static ItemDisplay item(Location at, ItemStack stack, float scale, String owner) {
        World w = at.getWorld();
        return w.spawn(at, ItemDisplay.class, d -> {
            tag(d, owner);
            d.setItemStack(stack);
            d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
            d.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(scale), new Quaternionf()));
            d.setViewRange(1.5f);
            d.setShadowRadius(0);
        });
    }

    public static BlockDisplay block(Location at, BlockData data, Vector3f translation, Vector3f scale, String owner) {
        return at.getWorld().spawn(at, BlockDisplay.class, d -> {
            tag(d, owner);
            d.setBlock(data);
            d.setTransformation(new Transformation(translation, new Quaternionf(), scale, new Quaternionf()));
            d.setViewRange(1.2f);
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
            t.setSeeThrough(false);
            t.setDefaultBackground(false);
            t.setBackgroundColor(org.bukkit.Color.fromARGB(0x90, 0x0d, 0x0a, 0x09));
            t.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(scale), new Quaternionf()));
            t.setViewRange(0.6f);
        });
    }

    /** Tags an entity spawned elsewhere (mannequins, pack animals). */
    public static void own(Entity e, String owner) {
        tag(e, owner);
    }

    /** Smoothly moves/rotates/scales a display over {@code ticks}. */
    public static void animate(Display d, Vector3f translation, float yawDeg, float scale, int ticks) {
        d.setInterpolationDelay(0);
        d.setInterpolationDuration(ticks);
        Quaternionf rot = new Quaternionf(new AxisAngle4f((float) Math.toRadians(yawDeg), 0, 1, 0));
        d.setTransformation(new Transformation(translation, rot, new Vector3f(scale), new Quaternionf()));
    }

    /** Mannequin skin: the pack texture {@code resona:entity/npc/<skin>} when present, else a vanilla default skin. */
    public static io.papermc.paper.datacomponent.item.ResolvableProfile profile(String skin, String fallback, boolean slim) {
        String tex = hasSkin(skin) ? "resona:entity/npc/" + skin
                : "minecraft:entity/player/" + (slim ? "slim/" : "wide/") + (fallback == null || fallback.isBlank() ? "steve" : fallback);
        org.bukkit.profile.PlayerTextures.SkinModel model = slim ? org.bukkit.profile.PlayerTextures.SkinModel.SLIM
                : org.bukkit.profile.PlayerTextures.SkinModel.CLASSIC;
        return io.papermc.paper.datacomponent.item.ResolvableProfile.resolvableProfile()
                .skinPatch(p -> p.body(net.kyori.adventure.key.Key.key(tex)).model(model)).build();
    }

    /** A still, invulnerable, non-persistent mannequin owned by an adventure feature. */
    public static org.bukkit.entity.Mannequin mannequin(Location at, String skin, String fallback, boolean slim, String owner) {
        return at.getWorld().spawn(at, org.bukkit.entity.Mannequin.class, m -> {
            tag(m, owner);
            m.setImmovable(true);
            m.setInvulnerable(true);
            m.setSilent(true);
            m.setCanPickupItems(false);
            m.setCustomNameVisible(false);
            m.setDescription(null);
            m.setProfile(profile(skin, fallback, slim));
            m.setSkinParts(com.destroystokyo.paper.SkinParts.allParts());
            m.setRotation(at.getYaw(), 0);
            m.setBodyYaw(at.getYaw());
        });
    }

    public static void remove(Entity e) {
        if (e != null && e.isValid()) e.remove();
    }
}
