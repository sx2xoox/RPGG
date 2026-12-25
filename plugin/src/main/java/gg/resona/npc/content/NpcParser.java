package gg.resona.npc.content;

import gg.resona.core.content.ContentContext;
import gg.resona.core.content.ContentParser;
import gg.resona.npc.model.Equipment;
import gg.resona.npc.model.Gestures;
import gg.resona.npc.model.NpcDef;
import gg.resona.npc.model.Placement;
import gg.resona.npc.model.SkinSpec;
import gg.resona.npc.model.Voice;
import org.bukkit.configuration.ConfigurationSection;

import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

/** Parses {@code content/npcs/*.yml}. Format: docs/modules/npc.md §3.1. */
public final class NpcParser implements ContentParser<NpcDef> {

    /** Poses a mannequin can hold. */
    public static final Set<String> POSES = Set.of("standing", "sneaking", "sleeping");
    private static final Set<String> KEYS = Set.of("name", "role", "icon", "place", "zone", "location", "skin", "equipment",
            "dialogue", "portrait", "pose", "look_at", "gestures", "scale", "voice", "left_handed", "body");

    private final Predicate<String> isMaterial;

    /** @param isMaterial true for vanilla item material names (equipment {@code material:}) */
    public NpcParser(Predicate<String> isMaterial) {
        this.isMaterial = isMaterial;
    }

    @Override
    public NpcDef parse(String id, ConfigurationSection s, ContentContext ctx) {
        Problems p = new Problems(ctx.issues(), ctx.file());
        return parse(id, Plain.map(Plain.of(s)), p);
    }

    public NpcDef parse(String id, Map<String, Object> m, Problems p) {
        for (String k : m.keySet()) if (!KEYS.contains(k)) p.warn(id + "." + k, "unknown npc key");
        String name = Plain.str(m.get("name"));
        if (name == null || name.isBlank()) {
            p.error(id + ".name", "name missing");
            name = id;
        }
        String role = str(m.get("role"));
        String icon = Plain.str(m.get("icon"));
        if (icon != null && !icon.contains(".")) icon = "icon.ui.npc_" + icon;
        String place = str(m.get("place"));
        String zone = m.containsKey("zone") ? ConditionParser.id(m.get("zone"), id + ".zone", p) : null;
        Placement placement = placement(m.get("location"), id + ".location", p);
        SkinSpec skin = skin(id, m.get("skin"), id + ".skin", p);
        Map<Equipment.Slot, Equipment> eq = equipment(m.get("equipment"), id + ".equipment", p);
        String dialogue = m.containsKey("dialogue") ? ConditionParser.id(m.get("dialogue"), id + ".dialogue", p) : null;
        String portrait = m.containsKey("portrait") ? ConditionParser.id(m.get("portrait"), id + ".portrait", p) : id;
        String pose = str(m.get("pose")).toLowerCase(Locale.ROOT);
        if (pose.isEmpty()) pose = "standing";
        if (!POSES.contains(pose)) {
            p.error(id + ".pose", "pose must be one of " + POSES);
            pose = "standing";
        }
        boolean look = !Boolean.FALSE.equals(m.get("look_at"));
        Gestures g = gestures(m.get("gestures"), id + ".gestures", p);
        double scale = 1.0;
        if (m.containsKey("scale")) {
            Double d = Plain.number(m.get("scale"));
            if (d == null || d < 0.5 || d > 1.5) p.error(id + ".scale", "scale must be 0.5..1.5");
            else scale = d;
        }
        Voice voice = voice(m.get("voice"), id + ".voice", p);
        boolean left = Boolean.TRUE.equals(m.get("left_handed"));
        if (placement == null) placement = new Placement(Placement.Kind.COORDS, null, null, 0, Double.NaN, 0, Float.NaN);
        return new NpcDef(id, name, role, icon, place, zone, placement, skin, eq, dialogue, portrait, pose, look, g, scale,
                voice, left, m.containsKey("body") ? ConditionParser.id(m.get("body"), id + ".body", p) : null);
    }

    private static String str(Object o) {
        String s = Plain.str(o);
        return s == null ? "" : s;
    }

    static Placement placement(Object o, String w, Problems p) {
        Map<String, Object> m = Plain.map(o);
        if (m == null) {
            p.error(w, "location needs {anchor | waystone | poi | xyz | xz}");
            return null;
        }
        float yaw = Float.NaN;
        if (m.containsKey("yaw")) {
            Double y = Plain.number(m.get("yaw"));
            if (y == null) p.error(w + ".yaw", "yaw must be a number (degrees)");
            else yaw = (float) (double) y;
        }
        double[] off = {0, 0, 0};
        boolean flat = false;
        if (m.containsKey("offset")) {
            List<?> l = Plain.list(m.get("offset"));
            if (l == null || (l.size() != 2 && l.size() != 3)) {
                p.error(w + ".offset", "offset needs [dx, dz] or [dx, dy, dz]");
            } else {
                for (Object x : l) {
                    if (Plain.number(x) == null) {
                        p.error(w + ".offset", "offset values must be numbers");
                        return null;
                    }
                }
                if (l.size() == 2) {
                    flat = true;
                    off[0] = Plain.number(l.get(0));
                    off[2] = Plain.number(l.get(1));
                } else {
                    off[0] = Plain.number(l.get(0));
                    off[1] = Plain.number(l.get(1));
                    off[2] = Plain.number(l.get(2));
                }
            }
        }
        int kinds = 0;
        for (String k : List.of("anchor", "waystone", "poi", "xyz", "xz")) if (m.containsKey(k)) kinds++;
        if (kinds != 1) {
            p.error(w, "location needs exactly one of anchor, waystone, poi, xyz, xz");
            return null;
        }
        if (m.containsKey("anchor")) {
            String a = Plain.str(m.get("anchor"));
            if (a == null || a.isBlank()) {
                p.error(w + ".anchor", "anchor name missing");
                return null;
            }
            // [dx, dz] = stand on the ground near the anchor; [dx, dy, dz] or no offset = exactly there
            return new Placement(Placement.Kind.ANCHOR, a, null, off[0], flat ? Double.NaN : off[1], off[2], yaw);
        }
        if (m.containsKey("waystone") || m.containsKey("poi")) {
            boolean ws = m.containsKey("waystone");
            String ref = ConditionParser.id(m.get(ws ? "waystone" : "poi"), w + (ws ? ".waystone" : ".poi"), p);
            if (ref == null) return null;
            if (off[1] != 0) p.warn(w + ".offset", "dy is ignored for waystone/poi placements (they stand on the ground)");
            return new Placement(ws ? Placement.Kind.WAYSTONE : Placement.Kind.POI, ref, null, off[0], 0, off[2], yaw);
        }
        String world = Plain.str(m.get("world"));
        List<?> c = Plain.list(m.containsKey("xyz") ? m.get("xyz") : m.get("xz"));
        int need = m.containsKey("xyz") ? 3 : 2;
        if (c == null || c.size() != need || c.stream().anyMatch(x -> Plain.number(x) == null)) {
            p.error(w, (need == 3 ? "xyz needs [x, y, z]" : "xz needs [x, z]"));
            return null;
        }
        double x = Plain.number(c.get(0)) + off[0];
        double y = need == 3 ? Plain.number(c.get(1)) + off[1] : Double.NaN;
        double z = Plain.number(c.get(need - 1)) + off[2];
        return new Placement(Placement.Kind.COORDS, null, world == null || world.isBlank() ? null : world, x, y, z, yaw);
    }

    static SkinSpec skin(String npcId, Object o, String w, Problems p) {
        Map<String, Object> m = o == null ? Map.of() : Plain.map(o);
        if (m == null) {
            p.error(w, "skin must be a map");
            m = Map.of();
        }
        String texture = Plain.str(m.get("texture"));
        if (texture == null || texture.isBlank()) texture = SkinSpec.defaultTexture(npcId);
        if (!net.kyori.adventure.key.Key.parseable(texture)) {
            p.error(w + ".texture", "invalid texture id '" + texture + "'");
            texture = SkinSpec.defaultTexture(npcId);
        }
        String model = str(m.get("model")).toLowerCase(Locale.ROOT);
        if (!model.isEmpty() && !model.equals("wide") && !model.equals("slim")) {
            p.error(w + ".model", "model must be wide or slim");
        }
        String fallback = str(m.get("fallback")).toLowerCase(Locale.ROOT);
        if (fallback.isEmpty()) fallback = model.equals("slim") ? "alex" : "steve";
        if (!SkinSpec.VANILLA.contains(fallback)) {
            p.error(w + ".fallback", "fallback must be a vanilla skin: " + SkinSpec.VANILLA);
            fallback = "steve";
        }
        return new SkinSpec(texture, model.equals("slim"), fallback);
    }

    private Map<Equipment.Slot, Equipment> equipment(Object o, String w, Problems p) {
        Map<Equipment.Slot, Equipment> out = new EnumMap<>(Equipment.Slot.class);
        if (o == null) return out;
        Map<String, Object> m = Plain.map(o);
        if (m == null) {
            p.error(w, "equipment must be a map of slot -> {item | model | material}");
            return out;
        }
        for (Map.Entry<String, Object> e : m.entrySet()) {
            String sw = w + "." + e.getKey();
            Equipment.Slot slot;
            try {
                slot = Equipment.Slot.valueOf(e.getKey().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException ex) {
                p.error(sw, "unknown slot (main_hand, off_hand, head, chest, legs, feet)");
                continue;
            }
            Map<String, Object> spec = Plain.map(e.getValue());
            if (spec == null || spec.size() != 1) {
                p.error(sw, "needs exactly one of {item: id}, {model: id}, {material: NAME}");
                continue;
            }
            Map.Entry<String, Object> kv = spec.entrySet().iterator().next();
            String v = Plain.str(kv.getValue());
            switch (kv.getKey()) {
                case "item" -> {
                    String id = ConditionParser.id(v, sw + ".item", p);
                    if (id != null) out.put(slot, new Equipment(Equipment.Kind.ITEM, id));
                }
                case "model" -> {
                    if (v == null || !v.matches("[a-z0-9_/.-]+")) p.error(sw + ".model", "invalid model id '" + v + "'");
                    else out.put(slot, new Equipment(Equipment.Kind.MODEL, v));
                }
                case "material" -> {
                    String mat = v == null ? "" : v.toUpperCase(Locale.ROOT);
                    if (!isMaterial.test(mat)) p.error(sw + ".material", "unknown item material '" + v + "'");
                    else out.put(slot, new Equipment(Equipment.Kind.MATERIAL, mat));
                }
                default -> p.error(sw, "unknown equipment kind '" + kv.getKey() + "'");
            }
        }
        return out;
    }

    private static Gestures gestures(Object o, String w, Problems p) {
        if (o == null) return Gestures.DEFAULT;
        Map<String, Object> m = Plain.map(o);
        if (m == null) {
            p.error(w, "gestures must be a map");
            return Gestures.DEFAULT;
        }
        int min = 0, max = 0;
        if (m.containsKey("swing")) {
            List<?> l = Plain.list(m.get("swing"));
            Integer a = l != null && l.size() == 2 ? Plain.integer(l.get(0)) : null;
            Integer b = l != null && l.size() == 2 ? Plain.integer(l.get(1)) : null;
            if (a == null || b == null || a < 10 || b < a) p.error(w + ".swing", "swing needs [min, max] ticks, 10 <= min <= max");
            else {
                min = a;
                max = b;
            }
        }
        boolean glance = !Boolean.FALSE.equals(m.get("glance"));
        boolean nod = !Boolean.FALSE.equals(m.get("nod"));
        return new Gestures(min, max, glance, nod);
    }

    private static Voice voice(Object o, String w, Problems p) {
        if (o == null) return null;
        Map<String, Object> m = Plain.map(o);
        if (m == null) {
            p.error(w, "voice must be a map (docs/WRITING.md §4)");
            return null;
        }
        List<String> tics = Plain.strings(m.get("tics"));
        List<String> avoid = Plain.strings(m.get("avoid"));
        if (tics == null) {
            p.error(w + ".tics", "tics must be a list of strings");
            tics = List.of();
        }
        if (avoid == null) {
            p.error(w + ".avoid", "avoid must be a list of strings");
            avoid = List.of();
        }
        Voice v = new Voice(str(m.get("age")), str(m.get("origin")), str(m.get("register")), tics, str(m.get("wants")),
                str(m.get("fears")), avoid);
        if (v.register().isBlank() || v.wants().isBlank()) p.error(w, "voice needs at least register and wants");
        return v;
    }
}
