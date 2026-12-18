package gg.resona.adventure.content;

import gg.resona.adventure.model.RewardSpec;
import gg.resona.adventure.model.SiteRef;
import gg.resona.core.content.ContentContext;
import org.bukkit.configuration.ConfigurationSection;

import java.util.ArrayList;
import java.util.List;

/** Shared readers of the adventure content parsers. */
final class Read {

    private Read() {
    }

    static double[] numbers(ConfigurationSection s, String key, ContentContext ctx) {
        if (!s.contains(key)) return null;
        List<?> raw = s.getList(key);
        if (raw == null) {
            ctx.error(s, key, "expected a list of numbers");
            return null;
        }
        double[] out = new double[raw.size()];
        for (int i = 0; i < raw.size(); i++) {
            if (!(raw.get(i) instanceof Number n)) {
                ctx.error(s, key, "expected a number at index " + i);
                return null;
            }
            out[i] = n.doubleValue();
        }
        return out;
    }

    /** [x, z] or [x, y, z] → {x, y (NaN), z}. */
    static double[] xyz(ConfigurationSection s, String key, ContentContext ctx) {
        double[] v = numbers(s, key, ctx);
        if (v == null) return null;
        if (v.length == 2) return new double[]{v[0], Double.NaN, v[1]};
        if (v.length == 3) return v;
        ctx.error(s, key, "expected [x, z] or [x, y, z]");
        return null;
    }

    static SiteRef site(ConfigurationSection parent, String key, ContentContext ctx) {
        if (!parent.contains(key)) return null;
        if (parent.isString(key)) {
            if ("marker".equalsIgnoreCase(parent.getString(key))) return SiteRef.marker();
            ctx.error(parent, key, "expected a section or 'marker'");
            return null;
        }
        ConfigurationSection s = ctx.section(parent, key);
        return s == null ? null : site(s, ctx);
    }

    static SiteRef site(ConfigurationSection s, ContentContext ctx) {
        double[] off = s.contains("offset") ? xyz(s, "offset", ctx) : new double[]{0, Double.NaN, 0};
        if (off == null) off = new double[]{0, Double.NaN, 0};
        String fb = s.getString("fallback_poi");
        double[] fo = s.contains("fallback_offset") ? xyz(s, "fallback_offset", ctx) : new double[]{0, Double.NaN, 0};
        if (fo == null) fo = new double[]{0, Double.NaN, 0};
        String world = s.getString("world");
        if (s.contains("anchor")) {
            String a = s.getString("anchor", "");
            if (!a.contains(".")) ctx.error(s, "anchor", "expected <site>.<anchor>");
            return new SiteRef(SiteRef.Kind.ANCHOR, a, off[0], off[1], off[2], world, fb, fo[0], fo[2]);
        }
        if (s.contains("poi")) {
            return new SiteRef(SiteRef.Kind.POI, s.getString("poi"), off[0], off[1], off[2], world, null, 0, 0);
        }
        if (s.contains("at")) {
            double[] at = xyz(s, "at", ctx);
            if (at == null) return null;
            return new SiteRef(SiteRef.Kind.COORDS, null, at[0], at[1], at[2], world, null, 0, 0);
        }
        if (s.getBoolean("marker", false)) {
            return new SiteRef(SiteRef.Kind.MARKER, null, off[0], off[1], off[2], world, fb, fo[0], fo[2]);
        }
        ctx.error(s, "anchor", "site needs one of anchor, poi, at, marker");
        return null;
    }

    static RewardSpec rewards(ConfigurationSection parent, ContentContext ctx) {
        ConfigurationSection s = ctx.section(parent, "rewards");
        if (s == null) return RewardSpec.NONE;
        double xp = ctx.number(s, "xp", 0);
        int gmin = 0, gmax = 0;
        double[] g = numbers(s, "gold", ctx);
        if (g != null && g.length == 2) {
            gmin = (int) g[0];
            gmax = (int) g[1];
        } else if (g != null) {
            ctx.error(s, "gold", "expected [min, max]");
        }
        double map = ctx.number(s, "map_chance", 0);
        if (xp < 0 || xp > 200) ctx.error(s, "xp", "xp must be within 0..200 mob-equivalents");
        if (map < 0 || map > 1) ctx.error(s, "map_chance", "chance must be within 0..1");
        return new RewardSpec(xp, gmin, gmax, s.getString("loot"), map);
    }

    static List<String> ids(ConfigurationSection s, String key, ContentContext ctx) {
        return new ArrayList<>(ctx.strings(s, key));
    }
}
