package gg.resona.profession.model;

import java.util.List;

/**
 * What a zone's water gives ({@code type: fishing}).
 *
 * @param junkChance      base junk chance (lowered by fishing level)
 * @param treasureChance  base treasure chance (raised by the rare-find perk)
 */
public record FishTableDef(String id, String zone, int tier, int level, List<FishEntry> fish, List<FishEntry> junk,
                           List<FishEntry> treasure, double junkChance, double treasureChance) implements GatheringDef {

    public FishTableDef {
        fish = List.copyOf(fish);
        junk = List.copyOf(junk);
        treasure = List.copyOf(treasure);
    }
}
