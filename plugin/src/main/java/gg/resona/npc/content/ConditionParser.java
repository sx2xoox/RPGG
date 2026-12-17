package gg.resona.npc.content;

import gg.resona.core.economy.Currency;
import gg.resona.core.content.ContentManager;
import gg.resona.npc.hook.QuestState;
import gg.resona.npc.model.Condition;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Parses {@code if:} values. A map with several keys means all of them; a list means all of its entries.
 * <pre>
 * level: 10 | [10, 20] | {min: 10, max: 20}      class: vanguard | [vanguard, seeker]
 * spec: breaker | none                           flag: key | {key, min, max, value}     not_flag: key
 * met: npc_id    not_met: npc_id                 item: id | {id, amount}
 * gold: 100 (also shard, bounty_token, rift_crystal) | currency: {type, amount}
 * discovered: zone_id                            quest: {id, state: active | [active, ready]}
 * all: [...]   any: [...]   not: {...}           &lt;other type&gt;: provider condition (args)
 * </pre>
 */
public final class ConditionParser {

    private ConditionParser() {
    }

    public static Condition parse(Object raw, String path, Problems p) {
        Object o = Plain.of(raw);
        if (o == null) return Condition.TRUE;
        List<?> list = Plain.list(o);
        if (list != null) {
            List<Condition> terms = new ArrayList<>();
            for (int i = 0; i < list.size(); i++) terms.add(parse(list.get(i), path + "[" + i + "]", p));
            return terms.size() == 1 ? terms.getFirst() : new Condition.All(terms);
        }
        Map<String, Object> m = Plain.map(o);
        if (m == null) {
            p.error(path, "condition must be a map or a list, got '" + o + "'");
            return Condition.TRUE;
        }
        List<Condition> terms = new ArrayList<>();
        for (Map.Entry<String, Object> e : m.entrySet()) {
            Condition c = term(e.getKey().toLowerCase(Locale.ROOT), e.getValue(), path + "." + e.getKey(), p);
            if (c != null) terms.add(c);
        }
        if (terms.isEmpty()) return Condition.TRUE;
        return terms.size() == 1 ? terms.getFirst() : new Condition.All(terms);
    }

    private static Condition term(String key, Object v, String path, Problems p) {
        switch (key) {
            case "all", "any" -> {
                List<?> l = Plain.list(v);
                if (l == null || l.isEmpty()) {
                    p.error(path, key + " needs a non-empty list");
                    return null;
                }
                List<Condition> terms = new ArrayList<>();
                for (int i = 0; i < l.size(); i++) terms.add(parse(l.get(i), path + "[" + i + "]", p));
                return key.equals("all") ? new Condition.All(terms) : new Condition.Any(terms);
            }
            case "not" -> {
                return new Condition.Not(parse(v, path, p));
            }
            case "level" -> {
                return level(v, path, p);
            }
            case "class" -> {
                Set<String> ids = ids(v, path, p);
                return ids == null ? null : new Condition.ClassIs(ids);
            }
            case "spec" -> {
                Set<String> ids = ids(v, path, p);
                return ids == null ? null : new Condition.SpecIs(ids);
            }
            case "flag" -> {
                return flag(v, path, p);
            }
            case "not_flag" -> {
                String k = id(v, path, p);
                return k == null ? null : new Condition.Flag(k, 0, 0);
            }
            case "met" -> {
                String k = id(v, path, p);
                return k == null ? null : new Condition.Met(k);
            }
            case "not_met" -> {
                String k = id(v, path, p);
                return k == null ? null : new Condition.Not(new Condition.Met(k));
            }
            case "item" -> {
                return item(v, path, p);
            }
            case "currency" -> {
                Map<String, Object> m = Plain.map(v);
                if (m == null) {
                    p.error(path, "currency needs {type, amount}");
                    return null;
                }
                Currency c = currency(Plain.str(m.get("type")), path + ".type", p);
                Integer amt = Plain.integer(m.get("amount"));
                if (c == null) return null;
                if (amt == null || amt < 0) {
                    p.error(path + ".amount", "amount must be a non-negative integer");
                    return null;
                }
                return new Condition.Currency(c, amt);
            }
            case "gold", "shard", "bounty_token", "rift_crystal" -> {
                Integer amt = Plain.integer(v);
                if (amt == null || amt < 0) {
                    p.error(path, "amount must be a non-negative integer");
                    return null;
                }
                return new Condition.Currency(Currency.parse(key), amt);
            }
            case "discovered" -> {
                String z = id(v, path, p);
                return z == null ? null : new Condition.Discovered(z);
            }
            case "quest" -> {
                return quest(v, path, p);
            }
            default -> {
                if (!ContentManager.ID_PATTERN.matcher(key).matches()) {
                    p.error(path, "invalid condition type '" + key + "'");
                    return null;
                }
                return new Condition.Custom(key, Plain.args(v));
            }
        }
    }

    private static Condition level(Object v, String path, Problems p) {
        Integer single = Plain.integer(v);
        if (single != null) return new Condition.Level(single, Integer.MAX_VALUE);
        List<?> l = Plain.list(v);
        Map<String, Object> m = Plain.map(v);
        Integer min = null, max = null;
        if (l != null && l.size() == 2) {
            min = Plain.integer(l.get(0));
            max = Plain.integer(l.get(1));
        } else if (m != null) {
            min = m.containsKey("min") ? Plain.integer(m.get("min")) : Integer.valueOf(1);
            max = m.containsKey("max") ? Plain.integer(m.get("max")) : Integer.valueOf(Integer.MAX_VALUE);
        }
        if (min == null || max == null || min > max) {
            p.error(path, "level needs N, [min, max] or {min, max} with min <= max");
            return null;
        }
        return new Condition.Level(min, max);
    }

    private static Condition flag(Object v, String path, Problems p) {
        if (Plain.scalar(v)) {
            String k = id(v, path, p);
            return k == null ? null : new Condition.Flag(k, 1, Integer.MAX_VALUE);
        }
        Map<String, Object> m = Plain.map(v);
        if (m == null) {
            p.error(path, "flag needs a key or {key, min, max, value}");
            return null;
        }
        String k = id(m.get("key"), path + ".key", p);
        if (k == null) return null;
        if (m.containsKey("value")) {
            Integer val = Plain.integer(m.get("value"));
            if (val == null || val < 0) {
                p.error(path + ".value", "value must be a non-negative integer");
                return null;
            }
            return new Condition.Flag(k, val, val);
        }
        Integer min = m.containsKey("min") ? Plain.integer(m.get("min")) : Integer.valueOf(1);
        Integer max = m.containsKey("max") ? Plain.integer(m.get("max")) : Integer.valueOf(Integer.MAX_VALUE);
        if (min == null || max == null || min > max || min < 0) {
            p.error(path, "flag min/max must be integers with 0 <= min <= max");
            return null;
        }
        return new Condition.Flag(k, min, max);
    }

    private static Condition item(Object v, String path, Problems p) {
        if (Plain.scalar(v)) {
            String id = id(v, path, p);
            return id == null ? null : new Condition.Item(id, 1);
        }
        Map<String, Object> m = Plain.map(v);
        if (m == null) {
            p.error(path, "item needs an id or {id, amount}");
            return null;
        }
        String id = id(m.get("id"), path + ".id", p);
        Integer amt = m.containsKey("amount") ? Plain.integer(m.get("amount")) : Integer.valueOf(1);
        if (id == null) return null;
        if (amt == null || amt < 1) {
            p.error(path + ".amount", "amount must be a positive integer");
            return null;
        }
        return new Condition.Item(id, amt);
    }

    private static Condition quest(Object v, String path, Problems p) {
        Map<String, Object> m = Plain.map(v);
        if (m == null) {
            p.error(path, "quest needs {id, state}");
            return null;
        }
        String id = id(m.get("id"), path + ".id", p);
        List<String> states = Plain.strings(m.get("state"));
        if (id == null) return null;
        if (states == null || states.isEmpty()) {
            p.error(path + ".state", "state needs one or more of locked, available, active, ready, completed");
            return null;
        }
        Set<QuestState> out = new LinkedHashSet<>();
        for (String s : states) {
            try {
                out.add(QuestState.parse(s));
            } catch (IllegalArgumentException e) {
                p.error(path + ".state", "unknown quest state '" + s + "'");
                return null;
            }
        }
        return new Condition.Quest(id, out);
    }

    static Currency currency(String raw, String path, Problems p) {
        if (raw == null) {
            p.error(path, "currency type missing");
            return null;
        }
        try {
            return Currency.parse(raw);
        } catch (IllegalArgumentException e) {
            p.error(path, "unknown currency '" + raw + "'");
            return null;
        }
    }

    static String id(Object v, String path, Problems p) {
        String s = Plain.scalar(v) ? String.valueOf(v).strip() : null;
        if (s == null || !ContentManager.ID_PATTERN.matcher(s).matches()) {
            p.error(path, "expected an id (lower_snake_case), got '" + v + "'");
            return null;
        }
        return s;
    }

    private static Set<String> ids(Object v, String path, Problems p) {
        List<String> l = Plain.strings(v);
        if (l == null || l.isEmpty()) {
            p.error(path, "expected an id or a list of ids");
            return null;
        }
        Set<String> out = new LinkedHashSet<>();
        for (String s : l) {
            String id = id(s, path, p);
            if (id == null) return null;
            out.add(id);
        }
        return out;
    }
}
