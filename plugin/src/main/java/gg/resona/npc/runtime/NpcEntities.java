package gg.resona.npc.runtime;

import gg.resona.core.text.Glyphs;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.core.util.ItemBuilder;
import gg.resona.core.util.Keys;
import gg.resona.item.ItemService;
import gg.resona.npc.NpcConfig;
import gg.resona.npc.hook.QuestMarker;
import gg.resona.npc.model.Equipment;
import gg.resona.npc.model.NpcDef;
import gg.resona.npc.model.SkinSpec;
import io.papermc.paper.datacomponent.item.ResolvableProfile;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Pose;
import org.bukkit.entity.TextDisplay;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.MainHand;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.profile.PlayerTextures;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.util.Locale;
import java.util.function.Supplier;
import java.util.logging.Logger;

/** Spawns and dresses the entities of an NPC: the mannequin, its name plate and its quest markers. */
final class NpcEntities {

    /** Marks the name plate and quest marker displays (value = NPC id). */
    static final NamespacedKey PLATE = Keys.of("npc_plate");
    /** Text display line spacing at scale 1 (blocks per line), used to stack the marker above the plate. */
    private static final float LINE = 0.25f;

    private final Supplier<NpcConfig> config;
    private final PackTextures textures;
    private final Supplier<ItemService> items;
    private final Logger log;

    NpcEntities(Supplier<NpcConfig> config, PackTextures textures, Supplier<ItemService> items, Logger log) {
        this.config = config;
        this.textures = textures;
        this.items = items;
        this.log = log;
    }

    static boolean isNpcEntity(Entity e) {
        return e.getPersistentDataContainer().has(Keys.NPC_ID, PersistentDataType.STRING)
                || e.getPersistentDataContainer().has(PLATE, PersistentDataType.STRING);
    }

    static String npcId(Entity e) {
        if (!(e instanceof Mannequin)) return null;
        return e.getPersistentDataContainer().get(Keys.NPC_ID, PersistentDataType.STRING);
    }

    Mannequin spawn(NpcHandle h) {
        NpcDef d = h.def;
        Location at = h.home.clone();
        return at.getWorld().spawn(at, Mannequin.class, m -> {
            m.setPersistent(false);
            m.getPersistentDataContainer().set(Keys.NPC_ID, PersistentDataType.STRING, d.id());
            m.setImmovable(true);
            m.setInvulnerable(true);
            m.setSilent(true);
            m.setGravity(false);
            m.setCanPickupItems(false);
            m.setCustomNameVisible(false);
            m.setDescription(null);
            m.setProfile(profile(d));
            m.setSkinParts(com.destroystokyo.paper.SkinParts.allParts());
            m.setMainHand(d.leftHanded() ? MainHand.LEFT : MainHand.RIGHT);
            dress(m, d);
            if (d.scale() != 1.0) {
                AttributeInstance a = m.getAttribute(Attribute.SCALE);
                if (a != null) a.setBaseValue(d.scale());
            }
            Pose pose = pose(d.pose());
            if (pose != Pose.STANDING) m.setPose(pose, true);
            m.setRotation(at.getYaw(), 0);
            m.setBodyYaw(at.getYaw());
        });
    }

    /** Skin: the pack texture when the pack has it, else the vanilla fallback skin. */
    ResolvableProfile profile(NpcDef d) {
        SkinSpec s = d.skin();
        String tex = textures.has(SkinSpec.packPath(s.texture())) ? s.texture() : s.vanillaTexture();
        PlayerTextures.SkinModel model = s.slim() ? PlayerTextures.SkinModel.SLIM : PlayerTextures.SkinModel.CLASSIC;
        return ResolvableProfile.resolvableProfile()
                .skinPatch(p -> p.body(Key.key(tex)).model(model))
                .build();
    }

    /** True when the NPC shows its own pack skin (not the fallback). */
    boolean hasPackSkin(NpcDef d) {
        return textures.has(SkinSpec.packPath(d.skin().texture()));
    }

    private void dress(Mannequin m, NpcDef d) {
        EntityEquipment eq = m.getEquipment();
        for (var e : d.equipment().entrySet()) {
            ItemStack stack = stack(d, e.getValue());
            if (stack == null) continue;
            eq.setItem(slot(e.getKey()), stack, true);
        }
    }

    private ItemStack stack(NpcDef d, Equipment e) {
        return switch (e.kind()) {
            case ITEM -> {
                ItemService is = items.get();
                if (is == null || is.def(e.value()).isEmpty()) {
                    log.warning("[npc] " + d.id() + ": equipment item '" + e.value() + "' unavailable");
                    yield null;
                }
                yield is.create(e.value(), 1);
            }
            case MODEL -> ItemBuilder.of(Material.PAPER).model(e.value()).build();
            case MATERIAL -> {
                Material mat = Material.matchMaterial(e.value());
                yield mat == null || !mat.isItem() ? null : new ItemStack(mat);
            }
        };
    }

    private static EquipmentSlot slot(Equipment.Slot s) {
        return switch (s) {
            case MAIN_HAND -> EquipmentSlot.HAND;
            case OFF_HAND -> EquipmentSlot.OFF_HAND;
            case HEAD -> EquipmentSlot.HEAD;
            case CHEST -> EquipmentSlot.CHEST;
            case LEGS -> EquipmentSlot.LEGS;
            case FEET -> EquipmentSlot.FEET;
        };
    }

    static Pose pose(String name) {
        return switch (name.toLowerCase(Locale.ROOT)) {
            case "sneaking" -> Pose.SNEAKING;
            case "sleeping" -> Pose.SLEEPING;
            default -> Pose.STANDING;
        };
    }

    // ------------------------------------------------------------------ name plate

    /** Name + role line, riding the mannequin. */
    TextDisplay plate(NpcHandle h) {
        NpcConfig c = config.get();
        TextDisplay t = display(h, (float) c.plateHeight(), 1f, true);
        t.text(plateText(h.def));
        t.setVisibleByDefault(true);
        return t;
    }

    static Component plateText(NpcDef d) {
        Component name = Messages.get("npc.plate.name", Text.ph("name", Text.mm(d.name())));
        if (d.role().isBlank()) return name;
        Component icon = d.roleIcon() != null && Glyphs.has(d.roleIcon())
                ? Messages.get("npc.plate.icon", Text.ph("icon", Glyphs.of(d.roleIcon()))) : Component.empty();
        return name.append(Component.newline())
                .append(Messages.get("npc.plate.role", Text.ph("icon", icon), Text.ph("role", Text.mm(d.role()))));
    }

    /** Quest marker for one state: hidden by default, shown per player. */
    TextDisplay marker(NpcHandle h, QuestMarker q) {
        NpcConfig c = config.get();
        int lines = h.def.role().isBlank() ? 1 : 2;
        float y = (float) c.plateHeight() + lines * LINE + 0.08f;
        TextDisplay t = display(h, y, c.markerScale(), false);
        t.setVisibleByDefault(false);
        t.text(Glyphs.has(q.glyph()) ? Glyphs.of(q.glyph()) : Messages.get("npc.marker." + q.name().toLowerCase(Locale.ROOT)));
        t.setInterpolationDuration(20);
        return t;
    }

    private TextDisplay display(NpcHandle h, float height, float scale, boolean shadow) {
        Location at = h.entity.getLocation();
        NpcConfig c = config.get();
        float range = (float) (c.plateViewRange() / 64.0);
        TextDisplay d = at.getWorld().spawn(at, TextDisplay.class, t -> {
            t.setPersistent(false);
            t.getPersistentDataContainer().set(PLATE, PersistentDataType.STRING, h.id());
            t.getPersistentDataContainer().set(Keys.TRANSIENT, PersistentDataType.BYTE, (byte) 1);
            t.setBillboard(Display.Billboard.CENTER);
            t.setAlignment(TextDisplay.TextAlignment.CENTER);
            t.setBackgroundColor(Color.fromARGB(0, 0, 0, 0));
            t.setDefaultBackground(false);
            t.setShadowed(shadow);
            t.setSeeThrough(false);
            t.setLineWidth(200);
            t.setViewRange(range);
            t.setBrightness(new Display.Brightness(15, 15));
            t.setTransformation(transform(height, scale));
        });
        if (!h.entity.addPassenger(d)) {
            d.remove();
            throw new IllegalStateException("cannot mount display on npc " + h.id());
        }
        return d;
    }

    static Transformation transform(float height, float scale) {
        return new Transformation(new Vector3f(0, height, 0), new AxisAngle4f(), new Vector3f(scale, scale, scale), new AxisAngle4f());
    }
}
