package gg.resona.builds.content;

import gg.resona.builds.model.UniqueEffectDef;
import gg.resona.core.content.ContentIssues;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Predicate;

/** Cross references of unique effects: items, sets, status effects, summon models, hidden engravings. */
public final class UniqueEffectValidator {

    private UniqueEffectValidator() {
    }

    /**
     * @param setPieces   number of pieces of a set id, or null when unknown
     * @param patchExists hidden engraving id exists (true for any id when the class module is absent)
     */
    public static void validate(Map<String, UniqueEffectDef> defs, Predicate<String> itemExists, Function<String, Integer> setPieces,
                                Predicate<String> effectExists, Predicate<String> patchExists, ContentIssues issues) {
        Map<String, String> owner = new HashMap<>();
        for (UniqueEffectDef d : defs.values()) {
            String where = "unique_effects/" + d.id();
            for (String i : d.items()) {
                if (!itemExists.test(i)) issues.error(where, "unknown item " + i);
                String prev = owner.put(i, d.id());
                if (prev != null) issues.error(where, "item " + i + " already has unique effect " + prev);
            }
            if (d.isSet()) {
                Integer n = setPieces.apply(d.setId());
                if (n == null) issues.error(where, "unknown set " + d.setId());
                else if (d.setPieces() > n) issues.error(where, "set " + d.setId() + " has only " + n + " pieces");
            }
            if (d.skillPatch() != null && !patchExists.test(d.skillPatch())) issues.error(where, "unknown hidden engraving " + d.skillPatch());
            for (UniqueEffectDef.Proc p : d.procs()) {
                if (p.when().targetStatus() != null && !effectExists.test(p.when().targetStatus()))
                    issues.error(where, "unknown status " + p.when().targetStatus());
                if (p.when().selfStatus() != null && !effectExists.test(p.when().selfStatus()))
                    issues.error(where, "unknown status " + p.when().selfStatus());
                for (UniqueEffectDef.Act a : p.actions()) {
                    if (a.effect() != null && !effectExists.test(a.effect())) issues.error(where, "unknown status " + a.effect());
                    for (String e : a.effects()) if (!effectExists.test(e)) issues.error(where, "unknown status " + e);
                }
            }
            if (d.axes().isEmpty()) issues.warn(where, "no synergy axis listed");
        }
    }
}
