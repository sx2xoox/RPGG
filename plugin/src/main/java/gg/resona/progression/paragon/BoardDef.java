package gg.resona.progression.paragon;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * A constellation board ({@code content/constellations/*.yml}). Unlocked when the character's paragon level reaches
 * {@code unlock}. Nodes sit on a {@code width × height} grid; orthogonally adjacent nodes are linked.
 */
public record BoardDef(String id, String name, int order, int unlock, String icon, List<String> description,
                       int width, int height, Map<String, NodeDef> nodes, BoardGraph graph) {

    public BoardDef {
        description = List.copyOf(description);
        nodes = Map.copyOf(nodes);
    }

    public NodeDef node(String id) {
        return nodes.get(id);
    }

    public NodeDef at(int x, int y) {
        return nodes.get(NodeDef.id(x, y));
    }

    public Collection<NodeDef> all() {
        return nodes.values();
    }

    public NodeDef start() {
        return nodes.get(graph.start());
    }

    /** Points the board can hold (sum of ranks). */
    public int capacity() {
        int n = 0;
        for (NodeDef d : nodes.values()) if (d.allocatable()) n += d.ranks();
        return n;
    }

    public NodeDef keystone() {
        for (NodeDef d : nodes.values()) if (d.kind() == NodeKind.KEYSTONE) return d;
        return null;
    }
}
