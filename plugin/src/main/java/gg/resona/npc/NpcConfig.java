package gg.resona.npc;

import gg.resona.npc.logic.CommandWhitelist;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** {@code modules/npc.yml}. */
public record NpcConfig(long interactCooldownMs, double maxDistance, double lookRange, int lookInterval, float lookStep,
                        float pitchLimit, double idleRange, double plateHeight, double plateHysteresis, List<Band> bands,
                        Map<String, PlateOverride> plateOverrides, double markerRange, boolean markerBob,
                        int respawnInterval, CommandWhitelist commands) {

    /**
     * One distance band of the head name plate (docs/modules/npc_presentation.md §4.3-§4.4).
     *
     * @param to          far edge (blocks); the band starts where the previous one ends
     * @param plateScale  plate display scale, 0 = no plate in this band (quest marker only)
     * @param markerScale quest marker display scale
     * @param markerGap   gap between the plate top (or the plate base when there is no plate) and the marker
     */
    public record Band(String name, double to, float plateScale, float markerScale, float markerGap) {
    }

    /** Per-NPC plate fixes for stalls and eaves (§4.5). {@code bands} = band names shown, null = all. */
    public record PlateOverride(float forward, List<String> bands) {
        public boolean shows(String band) {
            return bands == null || bands.contains(band);
        }
    }

    public static final List<Band> DEFAULT_BANDS = List.of(
            new Band("A", 4, 0.37f, 0.6f, 0.06f),
            new Band("B", 8, 0.74f, 1.2f, 0.06f),
            new Band("C", 16, 1.47f, 2.4f, 0.08f),
            new Band("D", 32, 2.95f, 4.7f, 0.10f),
            new Band("E", 48, 0f, 7.0f, 0.10f));

    /** Band edges: 0, then every band's far edge. */
    public double[] bandEdges() {
        double[] e = new double[bands.size() + 1];
        for (int i = 0; i < bands.size(); i++) e[i + 1] = bands.get(i).to();
        return e;
    }

    public PlateOverride plateOverride(String npcId) {
        return plateOverrides.getOrDefault(npcId, NO_OVERRIDE);
    }

    private static final PlateOverride NO_OVERRIDE = new PlateOverride(0, null);

    public static NpcConfig load(YamlConfiguration y) {
        return new NpcConfig(
                Math.max(100, y.getLong("interaction.cooldown-ms", 600)),
                Math.max(3, y.getDouble("interaction.max-distance", 8.0)),
                Math.clamp(y.getDouble("look.range", 7.0), 2, 32),
                Math.clamp(y.getInt("look.interval-ticks", 4), 1, 40),
                (float) Math.clamp(y.getDouble("look.max-step-degrees", 28), 5, 180),
                (float) Math.clamp(y.getDouble("look.pitch-limit", 30), 0, 89),
                Math.clamp(y.getDouble("look.idle-range", 24.0), 4, 64),
                Math.clamp(y.getDouble("nameplate.height", 0.22), -1, 2),
                Math.clamp(y.getDouble("nameplate.hysteresis", 0.5), 0, 4),
                bands(y.getMapList("nameplate.bands")),
                overrides(section(y, "nameplate.npc")),
                Math.clamp(y.getDouble("markers.range", 48), 8, 128),
                y.getBoolean("markers.bob", true),
                Math.clamp(y.getInt("respawn.check-interval-ticks", 20), 5, 1200),
                new CommandWhitelist(y.getStringList("commands.whitelist")));
    }

    private static List<Band> bands(List<Map<?, ?>> raw) {
        if (raw == null || raw.isEmpty()) return DEFAULT_BANDS;
        List<Band> out = new ArrayList<>();
        double last = 0;
        for (Map<?, ?> m : raw) {
            String name = String.valueOf(m.containsKey("name") ? m.get("name") : (char) ('A' + out.size())).toUpperCase(Locale.ROOT);
            double to = num(m.get("to"), last + 8);
            if (to <= last) return DEFAULT_BANDS;
            out.add(new Band(name, to, (float) Math.clamp(num(m.get("scale"), 0), 0, 8),
                    (float) Math.clamp(num(m.get("marker"), 1), 0.1, 12), (float) Math.clamp(num(m.get("gap"), 0.06), 0, 1)));
            last = to;
        }
        return List.copyOf(out);
    }

    private static double num(Object o, double def) {
        return o instanceof Number n ? n.doubleValue() : def;
    }

    /**
     * A section of the server copy, or the bundled default when the server copy has no such key: an older
     * {@code plugins/Resona/modules/npc.yml} predates {@code nameplate.npc}, and {@code setDefaults} does not hand out
     * default section keys. Writing {@code npc: {}} in the server copy still turns every override off.
     */
    private static ConfigurationSection section(YamlConfiguration y, String path) {
        if (y.contains(path, true)) return y.getConfigurationSection(path);
        return y.getDefaults() == null ? null : y.getDefaults().getConfigurationSection(path);
    }

    private static Map<String, PlateOverride> overrides(ConfigurationSection s) {
        if (s == null) return Map.of();
        Map<String, PlateOverride> out = new HashMap<>();
        for (String id : s.getKeys(false)) {
            ConfigurationSection o = s.getConfigurationSection(id);
            if (o == null) continue;
            List<String> bands = o.isList("bands")
                    ? o.getStringList("bands").stream().map(b -> b.toUpperCase(Locale.ROOT)).toList() : null;
            out.put(id, new PlateOverride((float) Math.clamp(o.getDouble("forward", 0), -2, 2), bands));
        }
        return Map.copyOf(out);
    }
}
