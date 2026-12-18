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
                        int respawnInterval, CommandWhitelist commands, Map<String, Double> headLift) {

    public NpcConfig {
        headLift = headLift == null ? Map.of() : Map.copyOf(headLift);
    }

    /**
     * Extra height of the head plate and markers for an NPC wearing something on its head
     * ({@code nameplate.head-lift}): a hat model or helmet pokes up through a plate at {@code nameplate.height}.
     * Looked up by the worn id ({@code npc/straw_hat}, an item id or a material name), then by its kind
     * ({@code model}, {@code item}, {@code material}); 0 when nothing matches.
     */
    public double headLift(String kind, String id) {
        Double v = id == null ? null : headLift.get(id.toLowerCase(Locale.ROOT));
        if (v == null) v = headLift.get(kind);
        return v == null ? 0 : v;
    }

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

    /**
     * Where one band's plate sits for one NPC (§4.5).
     *
     * @param forward toward the camera (billboard z), blocks
     * @param lift    added to {@code nameplate.height}: the plate's bottom edge rises this much
     * @param scale   multiplies the band's plate scale (compensates a large {@code forward}, which brings the plate closer)
     * @param ahead   when above 0 the plate does not ride the NPC: it hangs this far in front of the NPC (along the
     *                NPC's facing, horizontally), like a sign under a stall awning
     * @param top     with {@code ahead}: height of the plate's top edge above the NPC's feet
     */
    public record BandPlacement(float forward, float lift, float scale, float ahead, float top) {
        public boolean sign() {
            return ahead > 0;
        }
    }

    /**
     * Per-NPC plate fixes for stalls and eaves (§4.5). {@code bands} = band names shown, null = all;
     * {@code placements} = per-band placement, a band missing there uses {@code forward} alone.
     */
    public record PlateOverride(float forward, List<String> bands, Map<String, BandPlacement> placements) {
        public PlateOverride {
            placements = placements == null ? Map.of() : Map.copyOf(placements);
        }

        public boolean shows(String band) {
            return bands == null || bands.contains(band);
        }

        public BandPlacement placement(String band) {
            BandPlacement p = placements.get(band);
            return p != null ? p : new BandPlacement(forward, 0, 1, 0, 0);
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

    private static final PlateOverride NO_OVERRIDE = new PlateOverride(0, null, Map.of());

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
                overrides(section(y, "nameplate.npc"), section(y, "nameplate.profiles")),
                Math.clamp(y.getDouble("markers.range", 48), 8, 128),
                y.getBoolean("markers.bob", true),
                Math.clamp(y.getInt("respawn.check-interval-ticks", 20), 5, 1200),
                new CommandWhitelist(y.getStringList("commands.whitelist")),
                headLift(section(y, "nameplate.head-lift")));
    }

    private static Map<String, Double> headLift(ConfigurationSection s) {
        if (s == null) return Map.of();
        Map<String, Double> out = new HashMap<>();
        for (String k : s.getKeys(false)) {
            if (s.isDouble(k) || s.isInt(k)) out.put(k.toLowerCase(Locale.ROOT), Math.clamp(s.getDouble(k), 0, 1.5));
        }
        return out;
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

    /**
     * {@code nameplate.npc.<id>}: {@code profile} (a {@code nameplate.profiles} entry the NPC starts from), then its own
     * {@code forward}, {@code bands} and per-band maps ({@code A: {forward, lift, scale, ahead, top}}) on top.
     */
    private static Map<String, PlateOverride> overrides(ConfigurationSection s, ConfigurationSection profiles) {
        if (s == null) return Map.of();
        Map<String, PlateOverride> out = new HashMap<>();
        for (String id : s.getKeys(false)) {
            ConfigurationSection o = s.getConfigurationSection(id);
            if (o == null) continue;
            String profile = o.getString("profile");
            ConfigurationSection base = profile == null || profiles == null ? null : profiles.getConfigurationSection(profile);
            PlateOverride from = base == null ? NO_OVERRIDE : override(base, NO_OVERRIDE);
            out.put(id, override(o, from));
        }
        return Map.copyOf(out);
    }

    private static PlateOverride override(ConfigurationSection o, PlateOverride from) {
        float forward = o.contains("forward") ? (float) Math.clamp(o.getDouble("forward", 0), -2, 4) : from.forward();
        List<String> bands = o.isList("bands")
                ? o.getStringList("bands").stream().map(b -> b.toUpperCase(Locale.ROOT)).toList() : from.bands();
        Map<String, BandPlacement> placements = new HashMap<>(from.placements());
        for (String key : o.getKeys(false)) {
            ConfigurationSection b = o.getConfigurationSection(key);
            if (b == null) continue;
            placements.put(key.toUpperCase(Locale.ROOT), new BandPlacement(
                    (float) Math.clamp(b.getDouble("forward", forward), -2, 4),
                    (float) Math.clamp(b.getDouble("lift", 0), -1, 2),
                    (float) Math.clamp(b.getDouble("scale", 1), 0.25, 2),
                    (float) Math.clamp(b.getDouble("ahead", 0), 0, 6),
                    (float) Math.clamp(b.getDouble("top", 2.9), 0, 6)));
        }
        return new PlateOverride(forward, bands, placements);
    }
}
