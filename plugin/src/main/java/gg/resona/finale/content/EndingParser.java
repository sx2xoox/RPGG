package gg.resona.finale.content;

import gg.resona.core.content.ContentContext;
import gg.resona.core.content.ContentParser;
import gg.resona.finale.model.EndingDef;
import org.bukkit.configuration.ConfigurationSection;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Parses {@code content/endings/*.yml}. A line is either a string (narration, written with a leading {@code *} like
 * boss lines, the star is dropped) or a one-key map {@code {<speaker>: "text"}}. Cross references (speakers that must be
 * NPCs or declared voices) are checked by {@link EndingValidator} once NPCs are loaded.
 */
public final class EndingParser implements ContentParser<EndingDef> {

    private static final Pattern ID = Pattern.compile("[a-z][a-z0-9_]*");
    private static final Pattern FLAG = Pattern.compile("quest\\.[a-z0-9_.]+");

    @Override
    public EndingDef parse(String id, ConfigurationSection s, ContentContext ctx) {
        Map<String, String> voices = new LinkedHashMap<>();
        ConfigurationSection vs = s.getConfigurationSection("voices");
        if (vs != null) {
            for (String k : vs.getKeys(false)) {
                if (!ID.matcher(k).matches()) ctx.error(vs, k, "voice id must be lower_snake_case");
                String name = vs.getString(k, "");
                if (name.isBlank()) ctx.error(vs, k, "voice needs a name");
                voices.put(k, name);
            }
        }
        List<EndingDef.Beat> beats = new ArrayList<>();
        Set<String> ids = new LinkedHashSet<>();
        List<Map<?, ?>> raw = s.getMapList("beats");
        if (raw.isEmpty()) ctx.error(s, "beats", "an ending needs beats");
        for (int i = 0; i < raw.size(); i++) {
            EndingDef.Beat b = beat(raw.get(i), "beats[" + i + "]", s, ctx);
            if (b == null) continue;
            if (!ids.add(b.id())) ctx.error(s, "beats[" + i + "]", "duplicate beat id " + b.id());
            beats.add(b);
        }
        return new EndingDef(id, voices, beats);
    }

    private static EndingDef.Beat beat(Map<?, ?> m, String w, ConfigurationSection s, ContentContext ctx) {
        String id = str(m.get("id"));
        if (id == null || !ID.matcher(id).matches()) {
            ctx.error(s, w + ".id", "beat id must be lower_snake_case");
            return null;
        }
        String place = str(m.get("place"));
        Map<String, Set<Integer>> when = new LinkedHashMap<>();
        if (m.get("when") instanceof Map<?, ?> wm) {
            for (Map.Entry<?, ?> e : wm.entrySet()) {
                String key = String.valueOf(e.getKey());
                if (!FLAG.matcher(key).matches()) ctx.error(s, w + ".when", "condition key must be a quest.* flag: " + key);
                Set<Integer> vals = new LinkedHashSet<>();
                if (e.getValue() instanceof List<?> l) {
                    for (Object o : l) vals.add(intOf(o, s, w + ".when." + key, ctx));
                } else {
                    vals.add(intOf(e.getValue(), s, w + ".when." + key, ctx));
                }
                when.put(key, vals);
            }
        } else if (m.containsKey("when")) {
            ctx.error(s, w + ".when", "when must be a map of flag: value(s)");
        }
        List<EndingDef.Line> lines = lines(m.get("lines"), s, w + ".lines", ctx);
        EndingDef.Choice choice = null;
        if (m.get("choice") instanceof Map<?, ?> cm) choice = choice(cm, s, w + ".choice", ctx);
        if (lines.isEmpty() && choice == null) ctx.error(s, w, "beat has neither lines nor a choice");
        return new EndingDef.Beat(id, when, place, lines, choice);
    }

    private static EndingDef.Choice choice(Map<?, ?> m, ConfigurationSection s, String w, ContentContext ctx) {
        String flag = str(m.get("flag"));
        if (flag == null || !FLAG.matcher(flag).matches()) ctx.error(s, w + ".flag", "choice flag must be a quest.* flag");
        String speaker = str(m.get("speaker"));
        String prompt = str(m.get("prompt"));
        if (prompt == null || prompt.isBlank()) ctx.error(s, w + ".prompt", "choice needs a prompt line");
        List<EndingDef.Option> options = new ArrayList<>();
        Set<Integer> values = new LinkedHashSet<>();
        if (m.get("options") instanceof List<?> l) {
            for (int i = 0; i < l.size(); i++) {
                if (!(l.get(i) instanceof Map<?, ?> om)) continue;
                String ow = w + ".options[" + i + "]";
                int value = intOf(om.get("value"), s, ow + ".value", ctx);
                if (value < 1 || !values.add(value)) ctx.error(s, ow + ".value", "option values are distinct and ≥ 1");
                String label = str(om.get("label"));
                if (label == null || label.isBlank()) ctx.error(s, ow + ".label", "option needs a label");
                options.add(new EndingDef.Option(value, label == null ? "" : label, lines(om.get("reply"), s, ow + ".reply", ctx)));
            }
        }
        if (options.size() < 2 || options.size() > 4) ctx.error(s, w + ".options", "a choice has 2 to 4 options");
        return new EndingDef.Choice(flag == null ? "" : flag, speaker, prompt == null ? "" : prompt, options);
    }

    private static List<EndingDef.Line> lines(Object raw, ConfigurationSection s, String w, ContentContext ctx) {
        List<EndingDef.Line> out = new ArrayList<>();
        if (raw == null) return out;
        if (!(raw instanceof List<?> l)) {
            ctx.error(s, w, "lines must be a list");
            return out;
        }
        for (int i = 0; i < l.size(); i++) {
            Object o = l.get(i);
            if (o instanceof String str) {
                String t = str.startsWith("*") ? str.substring(1).strip() : str.strip();
                if (t.isEmpty()) ctx.error(s, w + "[" + i + "]", "empty line");
                out.add(new EndingDef.Line(null, t));
            } else if (o instanceof Map<?, ?> m && m.size() == 1) {
                Map.Entry<?, ?> e = m.entrySet().iterator().next();
                String sp = String.valueOf(e.getKey());
                String t = e.getValue() == null ? "" : String.valueOf(e.getValue()).strip();
                if (t.isEmpty()) ctx.error(s, w + "[" + i + "]", "empty line");
                out.add(new EndingDef.Line(sp, t));
            } else {
                ctx.error(s, w + "[" + i + "]", "a line is \"*narration\" or {speaker: text}");
            }
        }
        return out;
    }

    private static String str(Object o) {
        return o == null ? null : String.valueOf(o);
    }

    private static int intOf(Object o, ConfigurationSection s, String w, ContentContext ctx) {
        if (o instanceof Number n) return n.intValue();
        try {
            return Integer.parseInt(String.valueOf(o).strip());
        } catch (NumberFormatException e) {
            ctx.error(s, w, "expected a whole number, got " + o);
            return -1;
        }
    }
}
