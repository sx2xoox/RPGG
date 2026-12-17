package gg.resona.profession.model;

import org.bukkit.Material;

import java.util.List;
import java.util.Set;

/**
 * A gathering node kind. Which blocks of a zone are nodes is decided by a deterministic position hash
 * ({@code density}), so the same block is a node for every player and after every restart.
 *
 * @param blocks   real block types that may be this node
 * @param display  look shown to players for the node (sent as a fake block), or null to keep the real block
 * @param depleted look while depleted for a player: a material, or null = {@link Depleted#REAL}/{@link Depleted#STRIPPED}
 * @param exposed  the block must touch a non-occluding block (in its own chunk, or above/below)
 * @param sparkle  show the node sparkle (default: nodes with a display look)
 */
public record NodeDef(String id, String zone, Profession profession, int tier, int level, Set<Material> blocks,
                      Material display, Depleted depletedMode, Material depleted, double density, boolean exposed,
                      int minY, int maxY, int respawnSeconds, double gatherSeconds, int xp, List<Yield> yields,
                      boolean sparkle) implements GatheringDef {

    /** How a depleted node looks for the player who emptied it. */
    public enum Depleted {
        /** The fixed material in {@code depleted}. */
        MATERIAL,
        /** The real block (a promoted look disappears). */
        REAL,
        /** The stripped variant of a log. */
        STRIPPED
    }

    public NodeDef {
        blocks = Set.copyOf(blocks);
        yields = List.copyOf(yields);
    }

    /** The node is only visible through the fake look, so it must be indexed to be gathered. */
    public boolean promoted() {
        return display != null;
    }

    public boolean inHeight(int y) {
        return y >= minY && y <= maxY;
    }
}
