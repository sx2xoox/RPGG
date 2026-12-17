package gg.resona.profession.model;

/** An entry of {@code content/gathering_nodes}: a block node or a zone fishing table. */
public sealed interface GatheringDef permits NodeDef, FishTableDef {

    String id();

    /** Canonical zone id (aliases are resolved by the validator). */
    String zone();
}
