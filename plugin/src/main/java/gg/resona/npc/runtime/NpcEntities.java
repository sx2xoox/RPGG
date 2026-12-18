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
import gg.resona.npc.model.NpcKind;
import gg.resona.npc.model.SkinSpec;
import gg.resona.ui.screen.text.FontMetrics;
import gg.resona.ui.screen.text.Span;
import gg.resona.ui.world.PlateLayout;
import gg.resona.ui.world.PlateStyle;
import gg.resona.ui.world.WorldPlate;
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

import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;
import java.util.logging.Logger;

/** Spawns and dresses the entities of an NPC: the mannequin, its name plates and its quest markers. */
final class NpcEntities {

    /** Marks the name plate and quest marker displays (value = NPC id). */
    static final NamespacedKey PLATE = Keys.of("npc_plate");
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

    /**
     * Spawns the name plate of every distance band (docs/modules/npc_presentation.md §4.3): two-layer glyph plates
     * riding the mannequin, hidden by default and shown per player by {@link gg.resona.ui.world.PlateBands}.
     * Index = band; null where the band has no plate (marker-only band, or an override hides it).
     */
    WorldPlate[] plates(NpcHandle h) {
        NpcConfig c = config.get();
        NpcConfig.PlateOverride o = c.plateOverride(h.id());
        List<NpcConfig.Band> bands = c.bands();
        WorldPlate[] out = new WorldPlate[bands.size()];
        if (!WorldPlate.available()) return out;
        FontMetrics fm = FontMetrics.bundled();
        Location at = h.entity.getLocation();
        for (int i = 0; i < bands.size(); i++) {
            NpcConfig.Band b = bands.get(i);
            if (b.plateScale() <= 0 || !o.shows(b.name())) continue;
            PlateLayout.Result r = PlateLayout.layout(plateSpec(h.def, b.name(), fm), NpcEntities::glyphWidth);
            WorldPlate.Placement pl = WorldPlate.Placement.billboard(b.plateScale(), (float) c.plateHeight(), o.forward(),
                    (float) b.to() + 2, false);
            WorldPlate wp = WorldPlate.spawn(at, h.entity, h.bandKey(), r, pl, t -> t.getPersistentDataContainer()
                    .set(PLATE, PersistentDataType.STRING, h.id()));
            if (wp == null) {
                for (WorldPlate x : out) if (x != null) x.remove();
                throw new IllegalStateException("cannot mount plate on npc " + h.id());
            }
            out[i] = wp;
        }
        return out;
    }

    static int glyphWidth(String name) {
        return Glyphs.get(name).width();
    }

    /**
     * What the plate shows in a band: A/B name over icon + role (name only without a role), C icon + name,
     * further bands the name alone; the gems carry the kind colour everywhere.
     */
    static PlateLayout.Spec plateSpec(NpcDef d, String band, FontMetrics fm) {
        NpcKind kind = NpcKind.of(d);
        List<Span> name = Span.of(Messages.get("npc.plate.name", Text.ph("name", Text.mm(d.name()))), PlateStyle.UI_TEXT);
        String gem = Glyphs.has(PlateStyle.gem(kind)) ? PlateStyle.gem(kind) : null;
        boolean full = band.equals("A") || band.equals("B");
        if (full && !d.role().isBlank()) {
            List<Span> role = Span.of(Messages.get("npc.plate.role", Text.ph("role", Text.mm(d.role()))), PlateStyle.roleColor(kind));
            return new PlateLayout.Spec(PlateStyle.Size.TALL, PlateLayout.Row.name(fm, name, null),
                    PlateLayout.Row.second(fm, role, icon(d, true)), gem, 0);
        }
        String icon = band.equals("C") ? icon(d, false) : null;
        return new PlateLayout.Spec(PlateStyle.Size.SHORT, PlateLayout.Row.name(fm, name, icon), null, gem, 0);
    }

    private static String icon(NpcDef d, boolean roleRow) {
        String g = PlateStyle.plateIcon(d.roleIcon(), roleRow);
        return g != null && Glyphs.has(g) ? g : null;
    }

    /** Height of the plate shown in a band (blocks, including the gems above it), 0 when there is none. */
    static float plateTop(NpcHandle h, int band) {
        if (band >= h.plates.length || h.plates[band] == null) return 0;
        WorldPlate p = h.plates[band];
        float s = p.placement().scale();
        return WorldPlate.height(p.layout().size(), s) + PlateStyle.GEM_RISE * PlateStyle.PX * s;
    }

    /** Base height (no bob) of the marker of one band: above that band's plate, or just above the head. */
    float markerY(NpcHandle h, int band) {
        NpcConfig c = config.get();
        NpcConfig.Band b = c.bands().get(band);
        float bottom = (float) c.plateHeight() + plateTop(h, band) + b.markerGap();
        // the marker glyph's bottom row sits 1 px above the display origin
        return bottom - PlateStyle.PX * b.markerScale();
    }

    /** Quest marker for one state and band: hidden by default, shown per player. */
    TextDisplay marker(NpcHandle h, QuestMarker q, int band) {
        NpcConfig c = config.get();
        NpcConfig.Band b = c.bands().get(band);
        float forward = c.plateOverride(h.id()).forward();
        Location at = h.entity.getLocation();
        TextDisplay d = at.getWorld().spawn(at, TextDisplay.class, t -> {
            t.setPersistent(false);
            t.getPersistentDataContainer().set(PLATE, PersistentDataType.STRING, h.id());
            t.getPersistentDataContainer().set(Keys.TRANSIENT, PersistentDataType.BYTE, (byte) 1);
            t.setBillboard(Display.Billboard.CENTER);
            t.setAlignment(TextDisplay.TextAlignment.CENTER);
            t.setBackgroundColor(Color.fromARGB(0, 0, 0, 0));
            t.setDefaultBackground(false);
            t.setShadowed(false);
            t.setSeeThrough(false);
            t.setLineWidth(200);
            t.setViewRange((float) (b.to() + 2) / 64f);
            t.setBrightness(new Display.Brightness(15, 15));
            t.setVisibleByDefault(false);
            t.setTransformation(transform(markerY(h, band), b.markerScale(), forward + PlateStyle.FRONT_DEPTH * 2));
            t.text(Glyphs.has(q.glyph()) ? Glyphs.of(q.glyph()) : Messages.get("npc.marker." + q.name().toLowerCase(Locale.ROOT)));
            t.setInterpolationDuration(20);
        });
        if (!h.entity.addPassenger(d)) {
            d.remove();
            throw new IllegalStateException("cannot mount display on npc " + h.id());
        }
        return d;
    }

    static Transformation transform(float height, float scale, float forward) {
        return new Transformation(new Vector3f(0, height, forward), new AxisAngle4f(), new Vector3f(scale, scale, scale), new AxisAngle4f());
    }
}
