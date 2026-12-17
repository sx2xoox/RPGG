package gg.resona.npc.runtime;

import gg.resona.npc.hook.QuestMarker;
import gg.resona.npc.model.NpcDef;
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
    TextDisplay plate;
    final Map<QuestMarker, TextDisplay> markers = new EnumMap<>(QuestMarker.class);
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
    /** Marker display height without the bob offset. */
    float markerBase;

    NpcHandle(NpcDef def) {
        this.def = def;
    }

    String id() {
        return def.id();
    }

    boolean spawned() {
        return entity != null && entity.isValid();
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
