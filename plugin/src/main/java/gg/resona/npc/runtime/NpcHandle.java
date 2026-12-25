package gg.resona.npc.runtime;

import gg.resona.npc.hook.QuestMarker;
import gg.resona.npc.model.NpcDef;
import gg.resona.ui.world.WorldPlate;
import org.bukkit.Location;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.TextDisplay;

import java.util.EnumMap;
import java.util.Map;

/** Runtime state of one NPC: where it stands, its entities and its idle animation clock. Main thread only. */
final class NpcHandle {

    final NpcDef def;
    /** Standing location (null until resolved: hub anchors or the ground under a waystone not known yet). */
    Location home;
    Mannequin entity;
    /** Name plate per distance band (null = no plate in that band, or not spawned). */
    WorldPlate[] plates = new WorldPlate[0];
    /** Quest marker displays per state, one per distance band (created when first needed). */
    final Map<QuestMarker, TextDisplay[]> markers = new EnumMap<>(QuestMarker.class);
    /** Bumped every spawn, so per-player marker caches know their entity is new. */
    int generation;
    /** Logged once when the placement cannot be resolved. */
    boolean warnedUnresolved;

    // head and gestures
    float yaw;
    float pitch;
    long nextSwing;
    long nextGlance;
    float glanceYaw = Float.NaN;
    long glanceUntil;
    long nodUntil;
    boolean bobUp;

    /** Parts of a drawn body ({@link NpcDef#body}); the mannequin under them is invisible. */
    org.bukkit.entity.ItemDisplay[] body = {};
    long nextBreath;
    boolean breathIn;

    NpcHandle(NpcDef def) {
        this.def = def;
    }

    String id() {
        return def.id();
    }

    /** Key of the NPC's entry in {@link gg.resona.ui.world.PlateBands}. */
    String bandKey() {
        return "npc:" + def.id();
    }

    /** True when the plates were spawned and are all still alive. */
    boolean platesValid() {
        if (plates.length == 0) return false;
        for (WorldPlate p : plates) if (p != null && !p.valid()) return false;
        return true;
    }

    /** True when {@code id} is one of this NPC's plate or marker displays. */
    boolean ownsDisplay(java.util.UUID id) {
        for (var b : body) if (b.getUniqueId().equals(id)) return true;
        for (WorldPlate p : plates) {
            if (p != null && (p.back().getUniqueId().equals(id) || p.front().getUniqueId().equals(id))) return true;
        }
        for (TextDisplay[] arr : markers.values()) {
            for (TextDisplay t : arr) if (t != null && t.getUniqueId().equals(id)) return true;
        }
        return false;
    }

    boolean spawned() {
        if (entity == null || !entity.isValid()) return false;
        for (var b : body) if (!b.isValid()) return false;
        return true;
    }

    float homeYaw() {
        return home == null ? 0 : home.getYaw();
    }

    int chunkX() {
        return home.getBlockX() >> 4;
    }

    int chunkZ() {
        return home.getBlockZ() >> 4;
    }
}
