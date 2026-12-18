package gg.resona.adventure;

import gg.resona.adventure.model.SiteRef;
import gg.resona.zone.ZoneService;
import gg.resona.zone.model.PoiDef;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.logging.Logger;

/**
 * Resolves {@link SiteRef}s to world locations: the admin marker saved in {@code plugins/Resona/adventure/sites.yml}
 * ({@code /rpgadv puzzle place <id>}) when one is placed, else the site anchor, then the fallback POI. The y of a ground site is NaN until
 * the chunk is loaded; callers ground it with {@code ActiveEvent.ground}.
 */
public final class Sites {

    private final ZoneService zones;
    private final File file;
    private final Logger log;
    private final Map<String, Location> markers = new HashMap<>();

    public Sites(ZoneService zones, File dataFolder, Logger log) {
        this.zones = zones;
        this.file = new File(new File(dataFolder, "adventure"), "sites.yml");
        this.log = log;
        load();
    }

    private void load() {
        markers.clear();
        if (!file.isFile()) return;
        YamlConfiguration y = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection s = y.getConfigurationSection("sites");
        if (s == null) return;
        for (String id : s.getKeys(false)) {
            ConfigurationSection c = s.getConfigurationSection(id);
            if (c == null) continue;
            World w = Bukkit.getWorld(c.getString("world", "world"));
            if (w == null) continue;
            markers.put(id, new Location(w, c.getDouble("x"), c.getDouble("y"), c.getDouble("z"), (float) c.getDouble("yaw"), 0));
        }
    }

    public void setMarker(String id, Location at) {
        markers.put(id, at.clone());
        save();
    }

    public boolean clearMarker(String id) {
        if (markers.remove(id) == null) return false;
        save();
        return true;
    }

    public @Nullable Location marker(String id) {
        Location l = markers.get(id);
        return l == null ? null : l.clone();
    }

    private void save() {
        YamlConfiguration y = new YamlConfiguration();
        for (var e : markers.entrySet()) {
            String k = "sites." + e.getKey();
            Location l = e.getValue();
            y.set(k + ".world", l.getWorld().getName());
            y.set(k + ".x", l.getX());
            y.set(k + ".y", l.getY());
            y.set(k + ".z", l.getZ());
            y.set(k + ".yaw", (double) l.getYaw());
        }
        try {
            file.getParentFile().mkdirs();
            y.save(file);
        } catch (IOException ex) {
            log.warning("Adventure: cannot save " + file + ": " + ex);
        }
    }

    /**
     * Where the site is right now, or null when none of its references exist. {@code markerId} names the admin marker;
     * a placed marker wins over the content reference so an admin can move a site that landed badly.
     */
    public @Nullable Location resolve(SiteRef ref, String markerId) {
        Location placed = marker(markerId);
        if (placed != null) {
            if (ref.kind() == SiteRef.Kind.MARKER) placed.add(ref.dx(), Double.isNaN(ref.dy()) ? 0 : ref.dy(), ref.dz());
            return placed;
        }
        Location base = null;
        double dx = ref.dx(), dy = ref.dy(), dz = ref.dz();
        switch (ref.kind()) {
            case ANCHOR -> base = zones.anchor(ref.ref()).orElse(null);
            case POI -> base = poi(ref.ref());
            case COORDS -> {
                World w = Bukkit.getWorld(ref.world() == null ? "world" : ref.world());
                if (w != null) base = new Location(w, 0, 0, 0);
            }
            case MARKER -> {
            }
        }
        if (base == null && ref.fallback() != null) {
            base = poi(ref.fallback());
            dx = ref.fdx();
            dz = ref.fdz();
            dy = Double.NaN;
        }
        if (base == null) return null;
        Location out = base.clone().add(dx, Double.isNaN(dy) ? 0 : dy, dz);
        if (Double.isNaN(dy)) out.setY(Double.NaN);
        return out;
    }

    private @Nullable Location poi(String id) {
        PoiDef p = zones.poi(id).orElse(null);
        if (p == null) return null;
        World w = zones.world(p);
        if (w == null) return null;
        return new Location(w, p.x(), w.getMinHeight(), p.z());
    }
}
