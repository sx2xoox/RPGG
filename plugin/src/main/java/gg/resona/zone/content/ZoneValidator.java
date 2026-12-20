package gg.resona.zone.content;

import gg.resona.core.content.ContentIssues;
import gg.resona.zone.logic.ZoneIndex;
import gg.resona.zone.model.PoiDef;
import gg.resona.zone.model.WaystoneDef;
import gg.resona.zone.model.ZoneDef;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/** Cross-reference checks between zones, waystones and points of interest. */
public final class ZoneValidator {

    private ZoneValidator() {
    }

    /**
     * @param sockets   valid {@code map_slot} values of the waystone map menu
     * @param mainWorld world used for definitions without an explicit world
     */
    public static void validate(Map<String, ZoneDef> zones, Map<String, WaystoneDef> waystones, Map<String, PoiDef> pois,
                                Set<Integer> sockets, String mainWorld, ContentIssues issues) {
        Map<String, String> owners = new HashMap<>();
        for (ZoneDef z : zones.values()) owners.put(z.id(), z.id());
        for (ZoneDef z : zones.values()) {
            String w = "zones:" + z.id();
            for (String a : z.aliases()) {
                String prev = owners.putIfAbsent(a, z.id());
                if (prev != null) issues.error(w + ".aliases", "alias '" + a + "' already names zone '" + prev + "'");
            }
            if (z.hasLevel() && z.type() == gg.resona.zone.model.ZoneType.SAFE_TOWN) {
                issues.warn(w + ".level", "safe towns usually have no level range");
            }
        }
        ZoneIndex index = new ZoneIndex(zones.values(), mainWorld, 4096);

        Map<Integer, String> slots = new HashMap<>();
        boolean starter = false;
        for (WaystoneDef ws : waystones.values()) {
            String w = "waystones:" + ws.id();
            starter |= ws.starter();
            ZoneDef zone = ws.zone() == null ? null : zones.get(ws.zone());
            if (ws.zone() != null && zone == null) {
                issues.error(w + ".zone", "unknown zone '" + ws.zone() + "'" + aliasHint(owners, ws.zone()));
            }
            if (ws.palette() != null && !zones.containsKey(ws.palette())) {
                issues.error(w + ".palette", "unknown zone '" + ws.palette() + "'");
            }
            if (ws.mapSlot() >= 0) {
                if (!sockets.contains(ws.mapSlot())) {
                    issues.error(w + ".map_slot", "slot " + ws.mapSlot() + " is not a socket of the waystone map " + sockets);
                } else {
                    String prev = slots.putIfAbsent(ws.mapSlot(), ws.id());
                    if (prev != null) issues.error(w + ".map_slot", "slot " + ws.mapSlot() + " already used by '" + prev + "'");
                }
            } else if (ws.mapSlot() != -1) {
                issues.error(w + ".map_slot", "must be a socket slot or -1");
            }
            if (zone != null) {
                String world = ws.world() == null ? mainWorld : ws.world();
                ZoneDef at = index.resolveColumn(world, ws.x() + 0.5, ws.z() + 0.5);
                if (!insideDeclared(zone, world, ws.x() + 0.5, ws.z() + 0.5, mainWorld, at)) {
                    issues.warn(w + ".location", "lies in zone '" + (at == null ? "none" : at.id()) + "', not '" + zone.id() + "'");
                }
                if (!zone.rules().enterable()) issues.error(w + ".zone", "waystones cannot be placed in a non-enterable zone");
            }
        }
        if (!waystones.isEmpty() && !starter) {
            issues.warn("waystones", "no starter waystone: new characters respawn at the world spawn until they activate one");
        }

        for (PoiDef p : pois.values()) {
            String w = "points_of_interest:" + p.id();
            ZoneDef zone = p.zone() == null ? null : zones.get(p.zone());
            if (p.zone() != null && zone == null) {
                issues.error(w + ".zone", "unknown zone '" + p.zone() + "'" + aliasHint(owners, p.zone()));
                continue;
            }
            if (zone == null) continue;
            String world = p.world() == null ? mainWorld : p.world();
            ZoneDef at = index.resolveColumn(world, p.x(), p.z());
            if (!insideDeclared(zone, world, p.x(), p.z(), mainWorld, at)) {
                issues.warn(w + ".location", "lies in zone '" + (at == null ? "none" : at.id()) + "', not '" + zone.id() + "'");
            }
        }
    }

    /**
     * Whether a position counts as inside its declared zone. A nested higher-priority zone (a safe-town village
     * inside its field region, e.g. reedpipe_village inside whispering_fields) wins resolution without making the
     * placement wrong: the declared zone is the owning region (menu grouping, shrine palette), so containment in
     * its shape is enough. The shape test only applies when both live in the same world.
     */
    private static boolean insideDeclared(ZoneDef zone, String world, double x, double z, String mainWorld, ZoneDef at) {
        if (at != null && at.id().equals(zone.id())) return true;
        String zoneWorld = zone.world() == null ? mainWorld : zone.world();
        return zoneWorld.equals(world) && zone.shape().containsColumn(x, z);
    }

    private static String aliasHint(Map<String, String> owners, String id) {
        String canonical = owners.get(id);
        return canonical != null && !canonical.equals(id) ? " (use the zone id '" + canonical + "', not its alias)" : "";
    }
}
