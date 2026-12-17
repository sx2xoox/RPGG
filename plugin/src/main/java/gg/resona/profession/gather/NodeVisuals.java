package gg.resona.profession.gather;

import gg.resona.profession.content.GatheringParser;
import gg.resona.profession.model.NodeDef;
import io.papermc.paper.math.Position;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Orientable;
import org.bukkit.entity.Player;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;

/**
 * What each player sees at node positions: the promoted look for everyone, and the depleted look for the player
 * who emptied a node. Everything is sent as client-side block changes; the world is never modified.
 */
public final class NodeVisuals {

    private final NodeIndex index;
    private final Depletion depletion;
    private final Map<Material, BlockData> cache = new EnumMap<>(Material.class);

    public NodeVisuals(NodeIndex index, Depletion depletion) {
        this.index = index;
        this.depletion = depletion;
    }

    public BlockData data(Material m) {
        return cache.computeIfAbsent(m, Material::createBlockData).clone();
    }

    /** Look of a depleted node for its real block. */
    public BlockData depletedLook(NodeDef def, Block real) {
        return switch (def.depletedMode()) {
            case MATERIAL -> data(def.depleted());
            case REAL -> real.getBlockData();
            case STRIPPED -> {
                Material s = GatheringParser.stripped(real.getType());
                if (s == null) yield real.getBlockData();
                BlockData d = data(s);
                if (d instanceof Orientable o && real.getBlockData() instanceof Orientable r) o.setAxis(r.getAxis());
                yield d;
            }
        };
    }

    /** What {@code character}'s view should show at a block. */
    public BlockData view(long character, Block b, long now) {
        Depletion.Entry e = depletion.get(character, key(b), now);
        if (e != null) return e.look();
        NodeIndex.ChunkNodes c = index.get(NodeIndex.ChunkKey.of(b.getWorld().getUID(), b.getX(), b.getZ()));
        NodeDef d = c == null ? null : c.at(b.getX(), b.getY(), b.getZ());
        if (d != null && d.promoted() && b.getType() != d.display() && d.blocks().contains(b.getType())) return data(d.display());
        return b.getBlockData();
    }

    /** Re-sends one block of the player's view (after a click made the client show the real block). */
    public void refresh(Player p, long character, Block b) {
        if (!p.isOnline() || p.getWorld() != b.getWorld()) return;
        p.sendBlockChange(b.getLocation(), view(character, b, System.currentTimeMillis()));
    }

    /** Sends every fake block of a chunk the player just received. */
    public void sendChunk(Player p, long character, World w, NodeIndex.ChunkKey key) {
        if (p.getWorld() != w) return;
        Map<Position, BlockData> out = new HashMap<>();
        NodeIndex.ChunkNodes c = index.get(key);
        long now = System.currentTimeMillis();
        int bx = key.x() << 4, bz = key.z() << 4;
        if (c != null) {
            for (Map.Entry<Integer, NodeDef> e : c.all().entrySet()) {
                NodeDef d = e.getValue();
                if (!d.promoted()) continue;
                int k = e.getKey();
                int x = bx + NodeIndex.unpackLocalX(k), y = NodeIndex.unpackY(k), z = bz + NodeIndex.unpackLocalZ(k);
                if (d.blocks().contains(d.display())) {
                    Block b = w.getBlockAt(x, y, z);
                    if (b.getType() == d.display()) continue;
                }
                out.put(Position.block(x, y, z), data(d.display()));
            }
        }
        if (character != 0) {
            for (Map.Entry<Depletion.Key, Depletion.Entry> e : depletion.of(character).entrySet()) {
                Depletion.Key dk = e.getKey();
                if (!dk.world().equals(w.getUID()) || e.getValue().until() <= now) continue;
                int x = dk.x(), z = dk.z();
                if (x >> 4 != key.x() || z >> 4 != key.z()) continue;
                out.put(Position.block(x, dk.y(), z), e.getValue().look());
            }
        }
        if (!out.isEmpty()) p.sendMultiBlockChange(out);
    }

    /** Sends the view of every depleted block of {@code character} near the player (character load). */
    public void sendDepleted(Player p, long character, boolean asDepleted) {
        long now = System.currentTimeMillis();
        int view = Bukkit.getViewDistance() * 16 + 16;
        Location at = p.getLocation();
        for (Map.Entry<Depletion.Key, Depletion.Entry> e : depletion.of(character).entrySet()) {
            Depletion.Key dk = e.getKey();
            if (!dk.world().equals(p.getWorld().getUID())) continue;
            int x = dk.x(), y = dk.y(), z = dk.z();
            if (Math.abs(x - at.getBlockX()) > view || Math.abs(z - at.getBlockZ()) > view) continue;
            if (!p.getWorld().isChunkLoaded(x >> 4, z >> 4)) continue;
            Block b = p.getWorld().getBlockAt(x, y, z);
            BlockData d = asDepleted && e.getValue().until() > now ? e.getValue().look() : viewWithout(b);
            p.sendBlockChange(b.getLocation(), d);
        }
    }

    /** The view of a block ignoring depletion. */
    public BlockData viewWithout(Block b) {
        return view(0, b, 0);
    }

    public static Depletion.Key key(Block b) {
        return Depletion.Key.of(b.getWorld().getUID(), b.getX(), b.getY(), b.getZ());
    }
}
