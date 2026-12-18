package gg.resona.dungeon.content;

import java.util.List;
import java.util.Map;

/**
 * Rift theme ({@code content/rifts}): one per zone. Decides the palette, the enemy pools and the guardian pool.
 *
 * @param zone      zone id the theme draws from (menu icon {@code gui/zone/<zone>})
 * @param normals   normal enemy mob ids
 * @param elites    elite mob ids (one per fighting room, packs in the elite room)
 * @param guardians guardian mob id → weight
 * @param ambient   ambient particle name (no data), or null
 * @param weight    pick weight for "random theme"
 */
public record ThemeDef(String id, String name, String zone, String color, List<String> description,
                       List<String> normals, List<String> elites, Map<String, Integer> guardians,
                       String ambient, int weight, ThemeStyle style) {

    public ThemeDef {
        description = List.copyOf(description);
        normals = List.copyOf(normals);
        elites = List.copyOf(elites);
        guardians = Map.copyOf(guardians);
    }
}
