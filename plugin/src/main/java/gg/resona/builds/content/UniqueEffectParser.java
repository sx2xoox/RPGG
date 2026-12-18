package gg.resona.builds.content;

import gg.resona.builds.model.UniqueEffectDef;
import gg.resona.builds.model.UniqueEffectDef.Act;
import gg.resona.builds.model.UniqueEffectDef.ActType;
import gg.resona.builds.model.UniqueEffectDef.Cond;
import gg.resona.builds.model.UniqueEffectDef.Modifier;
import gg.resona.builds.model.UniqueEffectDef.Proc;
import gg.resona.combat.Element;
import gg.resona.core.content.ContentContext;
import gg.resona.core.content.ContentParser;
import org.bukkit.configuration.ConfigurationSection;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Parses {@code content/unique_effects/*.yml} (docs/modules/diversity_builds.md §3.2). */
public final class UniqueEffectParser implements ContentParser<UniqueEffectDef> {

    @Override
    public UniqueEffectDef parse(String id, ConfigurationSection s, ContentContext ctx) {
        Set<String> items = new LinkedHashSet<>();
        for (String i : ctx.strings(s, "items")) items.add(i.toLowerCase(Locale.ROOT));
        String setId = null;
        int pieces = 0;
        ConfigurationSection set = s.getConfigurationSection("set");
        if (set != null) {
            setId = ctx.requireString(set, "id").toLowerCase(Locale.ROOT);
            pieces = ctx.requireInt(set, "pieces", 2, 6);
        }
        if (items.isEmpty() == (setId == null)) ctx.error(s, "items", "give exactly one of items or set");
        String name = ctx.requireString(s, "name");
        List<String> description = ctx.strings(s, "description");
        if (description.isEmpty()) ctx.error(s, "description", "required description missing");
        List<String> axes = new ArrayList<>();
        for (String a : ctx.strings(s, "axis")) {
            try {
                axes.add(UniqueEffectDef.Axis.valueOf(a.toUpperCase(Locale.ROOT)).id());
            } catch (IllegalArgumentException ex) {
                ctx.error(s, "axis", "unknown axis " + a);
            }
        }
        List<Proc> procs = new ArrayList<>();
        for (ConfigurationSection p : ctx.sectionList(s, "procs")) {
            Proc proc = proc(p, ctx);
            if (proc != null) procs.add(proc);
        }
        List<Modifier> mods = new ArrayList<>();
        for (ConfigurationSection m : ctx.sectionList(s, "modifiers")) {
            UniqueEffectDef.ModKind kind = ctx.enumValue(m, "type", UniqueEffectDef.ModKind.class, UniqueEffectDef.ModKind.DEALING);
            double mult = m.getDouble("multiplier", 1);
            if (mult < 0.3 || mult > 2.5) ctx.error(m, "multiplier", "multiplier must be in 0.3..2.5");
            mods.add(new Modifier(kind, Math.clamp(mult, 0.3, 2.5), cond(m.getConfigurationSection("when"), ctx)));
        }
        List<String> patches = new ArrayList<>();
        if (s.isList("skill_patch")) for (String p : s.getStringList("skill_patch")) patches.add(p.toLowerCase(Locale.ROOT));
        else if (s.getString("skill_patch") != null) patches.add(s.getString("skill_patch").toLowerCase(Locale.ROOT));
        if (procs.isEmpty() && mods.isEmpty() && patches.isEmpty()) ctx.error(s, "procs", "unique effect does nothing");
        return new UniqueEffectDef(id, Set.copyOf(items), setId, pieces, name, List.copyOf(description), List.copyOf(axes),
                List.copyOf(procs), List.copyOf(mods), List.copyOf(patches), ctx.bool(s, "quality_scaled", false));
    }

    private static Proc proc(ConfigurationSection p, ContentContext ctx) {
        UniqueEffectDef.Trigger t = ctx.enumValue(p, "trigger", UniqueEffectDef.Trigger.class, null);
        if (t == null) {
            ctx.error(p, "trigger", "required trigger missing");
            return null;
        }
        double icd = p.getDouble("icd", -1);
        if (icd < 0.2 || icd > 600) ctx.error(p, "icd", "every proc needs an internal cooldown of 0.2..600 seconds");
        double chance = Math.clamp(p.getDouble("chance", 1), 0, 1);
        int interval = p.getInt("interval", 0);
        if (t == UniqueEffectDef.Trigger.INTERVAL && interval < 20) ctx.error(p, "interval", "interval procs need interval >= 20 ticks");
        double threshold = p.getDouble("threshold", 0.35);
        List<Act> acts = new ArrayList<>();
        for (ConfigurationSection a : ctx.sectionList(p, "do")) {
            Act act = act(a, ctx);
            if (act != null) acts.add(act);
        }
        if (acts.isEmpty()) ctx.error(p, "do", "proc does nothing");
        return new Proc(t, Math.max(0.2, icd), chance, Math.max(0, interval), Math.clamp(threshold, 0.05, 0.95),
                cond(p.getConfigurationSection("when"), ctx), List.copyOf(acts));
    }

    static Cond cond(ConfigurationSection w, ContentContext ctx) {
        if (w == null) return Cond.ANY;
        Element el = null;
        if (w.contains("element")) el = element(w, "element", ctx);
        UniqueEffectDef.Source src = ctx.enumValue(w, "source", UniqueEffectDef.Source.class, UniqueEffectDef.Source.ANY);
        Boolean crit = w.contains("crit") ? w.getBoolean("crit") : null;
        return new Cond(lower(w.getString("target_status")), Math.max(0, w.getInt("min_stacks", 0)), lower(w.getString("self_status")),
                el, src, lower(w.getString("skill_tag")), Math.max(0, w.getDouble("min_distance", 0)), Math.max(0, w.getDouble("max_distance", 0)),
                Math.clamp(w.getDouble("below_health", 0), 0, 1), Math.clamp(w.getDouble("target_below_health", 0), 0, 1), crit);
    }

    private static Act act(ConfigurationSection a, ContentContext ctx) {
        ActType type = ctx.enumValue(a, "type", ActType.class, null);
        if (type == null) {
            ctx.error(a, "type", "unknown or missing action type");
            return null;
        }
        UniqueEffectDef.To to = ctx.enumValue(a, "to", UniqueEffectDef.To.class,
                type == ActType.HEAL || type == ActType.SHIELD || type == ActType.MANA ? UniqueEffectDef.To.SELF : UniqueEffectDef.To.TARGET);
        UniqueEffectDef.At at = ctx.enumValue(a, "at", UniqueEffectDef.At.class, UniqueEffectDef.At.TARGET);
        double radius = a.getDouble("radius", 0);
        if (radius < 0 || radius > 8) ctx.error(a, "radius", "radius must be in 0..8");
        double coef = a.getDouble("coefficient", 0);
        if (coef < 0 || coef > 6) ctx.error(a, "coefficient", "coefficient must be in 0..6");
        int jumps = a.getInt("jumps", 0);
        if (jumps < 0 || jumps > 6) ctx.error(a, "jumps", "jumps must be in 0..6");
        int max = a.getInt("max", 1);
        if (type == ActType.SUMMON && (max < 1 || max > 4)) ctx.error(a, "max", "summon max must be in 1..4");
        int interval = a.getInt("interval", 20);
        if (type == ActType.SUMMON && interval < 10) ctx.error(a, "interval", "summon interval must be >= 10 ticks");
        double percent = a.getDouble("percent", 0);
        if (percent < 0 || percent > 0.5) ctx.error(a, "percent", "percent must be in 0..0.5");
        Element el = a.contains("element") ? element(a, "element", ctx) : null;
        List<String> effects = new ArrayList<>();
        for (String e : ctx.strings(a, "effects")) effects.add(e.toLowerCase(Locale.ROOT));
        String effect = lower(a.getString("effect"));
        if ((type == ActType.STATUS || type == ActType.REMOVE_STATUS) && effect == null) ctx.error(a, "effect", "required effect missing");
        String summon = lower(a.getString("summon"));
        if (type == ActType.SUMMON && summon == null) ctx.error(a, "summon", "required summon model missing");
        return new Act(type, effect, Math.max(0, a.getDouble("duration", 0)), Math.max(1, a.getInt("stacks", 1)), to, at,
                Math.clamp(radius, 0, 8), el, Math.clamp(coef, 0, 6), Math.clamp(jumps, 0, 6), Math.clamp(a.getDouble("range", 6), 1, 12),
                Math.clamp(a.getDouble("falloff", 0.8), 0.1, 1), Math.clamp(percent, 0, 0.5), Math.max(0, a.getDouble("amount", 0)),
                summon, Math.clamp(max, 1, 4), Math.max(10, interval), List.copyOf(effects));
    }

    private static Element element(ConfigurationSection s, String key, ContentContext ctx) {
        try {
            return Element.valueOf(s.getString(key, "physical").toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            ctx.error(s, key, "unknown element");
            return null;
        }
    }

    private static String lower(String s) {
        return s == null ? null : s.toLowerCase(Locale.ROOT);
    }
}
