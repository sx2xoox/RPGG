package gg.resona.npc;

import gg.resona.core.content.ContentRegistry;
import gg.resona.core.util.Keys;
import gg.resona.npc.hook.QuestMarkerProvider;
import gg.resona.npc.model.NpcDef;
import gg.resona.npc.runtime.DialogueRunner;
import gg.resona.npc.runtime.NpcRuntime;
import gg.resona.npc.runtime.QuestMarkers;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * Town and field NPCs: definitions, where they stand, their mannequin entities and per-player quest markers.
 * Main thread only.
 *
 * <p>Quest module: {@link #setQuestMarkerProvider} supplies the marker over each NPC's head for each player
 * (available / in progress / turn-in); call {@link #refreshMarkers(Player)} when that player's quest state
 * changes so the marker updates before the next one-second sweep.
 */
public final class NpcService {

    private final ContentRegistry<NpcDef> npcs;
    private final NpcRuntime runtime;
    private final QuestMarkers markers;
    private final DialogueRunner runner;

    NpcService(ContentRegistry<NpcDef> npcs, NpcRuntime runtime, QuestMarkers markers, DialogueRunner runner) {
        this.npcs = npcs;
        this.runtime = runtime;
        this.markers = markers;
        this.runner = runner;
    }

    public Collection<NpcDef> npcs() {
        return npcs.all();
    }

    public Optional<NpcDef> npc(String id) {
        return npcs.find(id);
    }

    /** NPCs whose content lists them in a zone. */
    public List<NpcDef> inZone(String zone) {
        return npcs.all().stream().filter(n -> zone.equals(n.zone())).toList();
    }

    /** Where the NPC stands (null until its placement resolved, e.g. before the hub finished building). */
    public @Nullable Location location(String id) {
        return runtime.home(id);
    }

    /** The NPC's live mannequin, or null when it is not spawned (chunk unloaded). */
    public @Nullable Entity entity(String id) {
        return runtime.entity(id);
    }

    /** NPC id of a mannequin spawned by this module, else null. */
    public @Nullable String npcId(Entity e) {
        if (!(e instanceof Mannequin)) return null;
        return e.getPersistentDataContainer().get(Keys.NPC_ID, PersistentDataType.STRING);
    }

    public boolean isNpc(Entity e) {
        return npcId(e) != null;
    }

    /** Takes an NPC off its place for a while (a duelist who is fighting), or puts it back. */
    public void away(String id, boolean gone) {
        runtime.away(id, gone);
    }

    public void setQuestMarkerProvider(@Nullable QuestMarkerProvider provider) {
        markers.provider(provider);
    }

    /** Re-evaluates one player's markers on the next sweep. */
    public void refreshMarkers(Player p) {
        markers.invalidate(p);
    }

    /** Re-evaluates every player's markers on the next sweep. */
    public void refreshMarkers() {
        markers.invalidateAll();
    }

    /** True while the player has a conversation open (also inside a shop or forge opened from it). */
    public boolean talking(Player p) {
        return runner.talking(p);
    }
}
