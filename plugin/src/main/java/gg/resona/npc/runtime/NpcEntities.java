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
import gg.resona.mob.body.BodyMath;
import gg.resona.mob.body.BodySpec;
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

    private final java.util.function.Function<String, BodySpec> bodies;

    NpcEntities(Supplier<NpcConfig> config, PackTextures textures, Supplier<ItemService> items,
                java.util.function.Function<String, BodySpec> bodies, Logger log) {
        this.bodies = bodies;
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
            if (d.body() != null) m.setInvisible(true);
            m.setRotation(at.getYaw(), 0);
            m.setBodyYaw(at.getYaw());
        });
    }

    /** The drawn body of an NPC that wears a mob's ({@code body:}): its parts at rest, turned with the display itself. */
    org.bukkit.entity.ItemDisplay[] body(NpcHandle h) {
        BodySpec spec = h.def.body() == null ? null : bodies.apply(h.def.body());
        if (spec == null) {
            if (h.def.body() != null) log.warning("[npc] " + h.id() + ": mob '" + h.def.body() + "' has no body");
            return new org.bukkit.entity.ItemDisplay[0];
        }
        org.bukkit.entity.ItemDisplay[] out = new org.bukkit.entity.ItemDisplay[spec.parts().size()];
        for (int i = 0; i < out.length; i++) {
            BodySpec.Part p = spec.parts().get(i);
            boolean first = i == 0;
            out[i] = h.home.getWorld().spawn(h.home, org.bukkit.entity.ItemDisplay.class, e -> {
                e.setPersistent(false);
                e.getPersistentDataContainer().set(PLATE, PersistentDataType.STRING, h.id());
                e.setItemStack(ItemBuilder.of(Material.PAPER).model(p.model()).build());
                e.setItemDisplayTransform(org.bukkit.entity.ItemDisplay.ItemDisplayTransform.NONE);
                e.setBillboard(Display.Billboard.FIXED);
                e.setTeleportDuration(3);
                if (first) e.setShadowRadius((float) spec.shadow());
                e.setTransformation(BodyMath.transform(p, h.def.scale(), 0, 0, 0, 0, 0, 1));
            });
        }
        return out;
    }

    /** One breath in or out: the chest rises by a hundredth, the feet stay where they are. */
    void breathe(NpcHandle h, boolean in, int ticks) {
        BodySpec spec = bodies.apply(h.def.body());
        if (spec == null || spec.parts().size() != h.body.length) return;
        for (int i = 0; i < h.body.length; i++) {
            h.body[i].setInterpolationDelay(0);
            h.body[i].setInterpolationDuration(ticks);
            h.body[i].setTransformation(BodyMath.transform(spec.parts().get(i), h.def.scale(), 0, 0, 0, 0, 0, in ? 1.012f : 1));
        }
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
            NpcConfig.BandPlacement bp = o.placement(b.name());
            PlateLayout.Result r = PlateLayout.layout(plateSpec(h.def, b.name(), fm), NpcEntities::glyphWidth);
            float scale = b.plateScale() * bp.scale();
            WorldPlate wp;
            if (bp.sign()) {
                // a sign hanging in front of the NPC (stall awnings): fixed in the world, not riding the mannequin
                Location sign = signLocation(h, bp, r, scale);
                wp = WorldPlate.spawn(sign, null, h.bandKey(), r,
                        WorldPlate.Placement.billboard(scale, 0, 0, (float) b.to() + 2, false),
                        t -> t.getPersistentDataContainer().set(PLATE, PersistentDataType.STRING, h.id()));
            } else {
                WorldPlate.Placement pl = WorldPlate.Placement.billboard(scale, (float) c.plateHeight() + headLift(h) + bp.lift(),
                        bp.forward(), (float) b.to() + 2, false);
                wp = WorldPlate.spawn(at, h.entity, h.bandKey(), r, pl, t -> t.getPersistentDataContainer()
                        .set(PLATE, PersistentDataType.STRING, h.id()));
            }
            if (wp == null) {
                for (WorldPlate x : out) if (x != null) x.remove();
                throw new IllegalStateException("cannot mount plate on npc " + h.id());
            }
            out[i] = wp;
        }
        return out;
    }

    /**
     * How much higher the head plate and markers ride because of what the NPC wears on its head
     * ({@code nameplate.head-lift} in modules/npc.yml): hats and helmets reach above {@code nameplate.height} and their
     * brims hide the plate's lower edge from eye height. 0 bare-headed.
     */
    float headLift(NpcHandle h) {
        BodySpec b = h.def.body() == null ? null : bodies.apply(h.def.body());
        if (b != null) return (float) (b.plateLift() * h.def.scale());
        Equipment e = h.def.equipment().get(Equipment.Slot.HEAD);
        if (e == null) return 0;
        return (float) config.get().headLift(e.kind().name().toLowerCase(Locale.ROOT), e.value());
    }

    /** Origin of a sign plate: {@code ahead} blocks along the NPC's facing, top edge {@code top} above its feet. */
    static Location signLocation(NpcHandle h, NpcConfig.BandPlacement bp, PlateLayout.Result r, float scale) {
        Location home = h.home != null ? h.home : h.entity.getLocation();
        double yaw = Math.toRadians(home.getYaw());
        double y = home.getY() + bp.top() - WorldPlate.height(r.size(), scale) - PlateStyle.GEM_RISE * PlateStyle.PX * scale;
        return new Location(home.getWorld(), home.getX() - Math.sin(yaw) * bp.ahead(), y,
                home.getZ() + Math.cos(yaw) * bp.ahead());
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
                    PlateLayout.Row.second(fm, role, icon(d, true)), gem, 0, pointer(kind, PlateStyle.Size.TALL));
        }
        String icon = band.equals("C") ? icon(d, false) : null;
        return new PlateLayout.Spec(PlateStyle.Size.SHORT, PlateLayout.Row.name(fm, name, icon), null, gem, 0,
                pointer(kind, PlateStyle.Size.SHORT));
    }

    private static String pointer(NpcKind kind, PlateStyle.Size size) {
        String g = PlateStyle.pointer(kind.id(), size);
        return Glyphs.has(g) ? g : null;
    }

    private static String icon(NpcDef d, boolean roleRow) {
        String g = PlateStyle.plateIcon(d.roleIcon(), roleRow);
        return g != null && Glyphs.has(g) ? g : null;
    }

    /**
     * Height of the head plate shown in a band above its base (blocks, including the gems above it), 0 when there is
     * none or the band's plate is a sign that does not ride the NPC.
     */
    static float plateTop(NpcHandle h, int band) {
        if (band >= h.plates.length || h.plates[band] == null) return 0;
        WorldPlate p = h.plates[band];
        if (p.back().getVehicle() == null) return 0;
        float s = p.placement().scale();
        return WorldPlate.height(p.layout().size(), s) + PlateStyle.GEM_RISE * PlateStyle.PX * s;
    }

    /** Placement override of a band for this NPC (default when the band index is out of range). */
    private NpcConfig.BandPlacement placement(NpcHandle h, int band) {
        NpcConfig c = config.get();
        return c.plateOverride(h.id()).placement(c.bands().get(band).name());
    }

    /** Base height (no bob) of the marker of one band: above that band's plate, or just above the head. */
    float markerY(NpcHandle h, int band) {
        NpcConfig c = config.get();
        NpcConfig.Band b = c.bands().get(band);
        NpcConfig.BandPlacement bp = placement(h, band);
        float lift = plateTop(h, band) > 0 ? bp.lift() : 0;
        float bottom = (float) c.plateHeight() + headLift(h) + lift + plateTop(h, band) + b.markerGap();
        // the marker glyph's bottom row sits 1 px above the display origin
        return bottom - PlateStyle.PX * b.markerScale();
    }

    /** Quest marker for one state and band: hidden by default, shown per player. */
    TextDisplay marker(NpcHandle h, QuestMarker q, int band) {
        NpcConfig c = config.get();
        NpcConfig.Band b = c.bands().get(band);
        NpcConfig.BandPlacement bp = placement(h, band);
        float forward = bp.sign() ? 0 : bp.forward();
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
