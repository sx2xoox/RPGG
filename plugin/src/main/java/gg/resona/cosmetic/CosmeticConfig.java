package gg.resona.cosmetic;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.logging.Logger;

/**
 * {@code modules/cosmetic.yml}. Immutable; replaced on reload. Bad values are logged and replaced by defaults.
 * {@code mountSpeed}/{@code mountJump} are shared by every mount: mounts differ in looks only (GDD §0).
 */
public record CosmeticConfig(int followTicks, int maxPets, float viewRange, Set<String> petDisabledZones,
                             double summonSeconds, double mountSpeed, double mountJump, double resummonCooldown, Set<String> mountZones,
                             boolean allowInTowns, Map<String, Kind> npcServices, Map<String, String> npcShops,
                             boolean playerCommands) {

    /** Zone type ids (lower case) a mount may be summoned in. */
    public static final Set<String> ZONE_TYPES = Set.of("safe_town", "field", "dungeon_entry", "pvp", "uncharted");

    public static CosmeticConfig defaults() {
        return load(new YamlConfiguration(), Logger.getAnonymousLogger());
    }

    public static CosmeticConfig load(YamlConfiguration y, Logger log) {
        int follow = clampInt(y, "pets.follow-ticks", 2, 1, 10, log);
        int max = clampInt(y, "pets.max-active", 300, 0, 5000, log);
        float view = (float) clamp(y, "pets.view-range", 0.6, 0.1, 2.0, log);
        Set<String> petOff = zones(y, "pets.disabled-zone-types", List.of(), log);
        double summon = clamp(y, "mounts.summon-seconds", 1.5, 0, 10, log);
        if (y.contains("mounts.max-speed") && !y.contains("mounts.speed")) {
            log.warning("Cosmetic: mounts.max-speed is gone; every mount now runs at mounts.speed (default 0.26)");
        }
        double speed = clamp(y, "mounts.speed", 0.26, 0.18, 0.30, log);
        double jump = clamp(y, "mounts.jump", 0.55, 0.4, 0.8, log);
        double cd = clamp(y, "mounts.resummon-cooldown-seconds", 4, 0, 120, log);
        Set<String> mountZones = zones(y, "mounts.allowed-zone-types", List.of("field", "pvp", "dungeon_entry", "uncharted"), log);
        boolean towns = y.getBoolean("mounts.allow-in-towns", false);
        Map<String, Kind> npc = new LinkedHashMap<>();
        ConfigurationSection n = y.getConfigurationSection("npc-services");
        if (n == null) {
            npc.put("emi", Kind.APPEARANCE);
            npc.put("kasim", Kind.MOUNT);
        } else {
            for (String id : n.getKeys(false)) {
                String v = n.getString(id, "");
                Kind k = switch (v.toLowerCase(Locale.ROOT)) {
                    case "wardrobe" -> Kind.APPEARANCE;
                    case "pets" -> Kind.PET;
                    case "mounts" -> Kind.MOUNT;
                    case "collection", "dyes" -> Kind.DYE;
                    default -> null;
                };
                if (k == null) log.warning("Cosmetic: npc-services." + id + " must be wardrobe, pets, mounts or collection");
                else npc.put(id, k);
            }
        }
        Map<String, String> shops = new LinkedHashMap<>();
        ConfigurationSection sh = y.getConfigurationSection("npc-shops");
        if (sh == null) {
            shops.put("kasim", "stable");
            shops.put("emi", "dye_stall");
        } else {
            for (String id : sh.getKeys(false)) {
                String v = sh.getString(id, "");
                if (v.matches("[a-z0-9_]+")) shops.put(id, v);
                else log.warning("Cosmetic: npc-shops." + id + " must be a shop id");
            }
        }
        return new CosmeticConfig(follow, max, view, petOff, summon, speed, jump, cd, mountZones, towns, Map.copyOf(npc),
                Map.copyOf(shops), y.getBoolean("player-commands", true));
    }

    private static Set<String> zones(YamlConfiguration y, String path, List<String> def, Logger log) {
        List<String> raw = y.contains(path) ? y.getStringList(path) : def;
        Set<String> out = new java.util.HashSet<>();
        for (String r : raw) {
            String z = r.toLowerCase(Locale.ROOT);
            if (ZONE_TYPES.contains(z)) out.add(z);
            else log.warning("Cosmetic: " + path + " has unknown zone type '" + r + "'");
        }
        return Set.copyOf(out);
    }

    private static double clamp(YamlConfiguration y, String path, double def, double min, double max, Logger log) {
        double v = y.getDouble(path, def);
        if (v < min || v > max || Double.isNaN(v)) {
            log.warning("Cosmetic: " + path + " must be " + min + ".." + max + "; using " + def);
            return def;
        }
        return v;
    }

    private static int clampInt(YamlConfiguration y, String path, int def, int min, int max, Logger log) {
        int v = y.getInt(path, def);
        if (v < min || v > max) {
            log.warning("Cosmetic: " + path + " must be " + min + ".." + max + "; using " + def);
            return def;
        }
        return v;
    }

    /** Whether a mount may be summoned in a zone type (null zone = outside every zone: allowed). */
    public boolean mountAllowed(String zoneType) {
        if (zoneType == null) return true;
        if (zoneType.equals("safe_town")) return allowInTowns;
        return mountZones.contains(zoneType);
    }
}
