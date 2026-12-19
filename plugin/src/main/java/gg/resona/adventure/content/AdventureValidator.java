package gg.resona.adventure.content;

import gg.resona.adventure.logic.BeamGrid;
import gg.resona.adventure.model.EventParams;
import gg.resona.adventure.model.EventTwist;
import gg.resona.adventure.model.EventType;
import gg.resona.adventure.model.PuzzleDef;
import gg.resona.adventure.model.PuzzleType;
import gg.resona.adventure.model.SiteRef;
import gg.resona.adventure.model.TreasureMapDef;
import gg.resona.adventure.model.VariantDef;
import gg.resona.adventure.model.WorldEventDef;
import gg.resona.core.content.ContentIssues;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Cross-reference and design-rule checks of the adventure content. Pure: the world is read through {@link Refs}. */
public final class AdventureValidator {

    /** Lookups into other modules' content. */
    public interface Refs {
        boolean zone(String id);

        boolean mob(String id);

        /** Lower-case entity type of a mob ("wolf"), or null. */
        String entity(String mobId);

        boolean item(String id);

        boolean lootTable(String id);

        boolean shop(String id);

        boolean poi(String id);

        boolean hiddenPoi(String id);

        boolean lore(String id);
    }

    /** Vanilla sub-variants the variant service can apply, by entity type. */
    public static final Map<String, Set<String>> ENTITY_VARIANTS = Map.of(
            "wolf", Set.of("pale", "spotted", "snowy", "black", "ashen", "rusty", "woods", "chestnut", "striped"),
            "frog", Set.of("temperate", "warm", "cold"),
            "parrot", Set.of("red", "blue", "green", "cyan", "gray"),
            "fox", Set.of("red", "snow"),
            "goat", Set.of("screaming"),
            "slime", Set.of("big"),
            "magma_cube", Set.of("big"),
            "rabbit", Set.of("brown", "white", "black", "black_and_white", "gold", "salt_and_pepper"));

    public static final Set<String> GLOWS = Set.of("black", "dark_blue", "dark_green", "dark_aqua", "dark_red",
            "dark_purple", "gold", "gray", "dark_gray", "blue", "green", "aqua", "red", "light_purple", "yellow", "white");

    private AdventureValidator() {
    }

    public static void validate(Map<String, WorldEventDef> events, Map<String, TreasureMapDef> maps,
                                Map<String, PuzzleDef> puzzles, Map<String, VariantDef> variants, Refs r,
                                ContentIssues issues) {
        events.values().forEach(d -> event(d, r, issues));
        maps.values().forEach(d -> map(d, r, issues));
        puzzles.values().forEach(d -> puzzle(d, r, issues));
        Map<String, String> byBase = new HashMap<>();
        for (VariantDef v : variants.values()) variant(v, r, issues);
        for (VariantDef v : variants.values()) {
            if (variants.containsKey(v.base())) issues.error("mob_variants:" + v.id(), "base '" + v.base() + "' is itself a variant");
            byBase.merge(v.base(), v.id(), (a, b) -> a + "," + b);
        }
        Set<String> itemsOfMaps = new HashSet<>();
        for (TreasureMapDef m : maps.values()) {
            if (!itemsOfMaps.add(m.item())) issues.error("treasure_maps:" + m.id(), "item '" + m.item() + "' used by two maps");
        }
    }

    private static void event(WorldEventDef d, Refs r, ContentIssues issues) {
        String w = "world_events:" + d.id();
        for (String z : d.zones()) if (!r.zone(z)) issues.error(w, "unknown zone '" + z + "'");
        if (d.rewards().loot() != null && !r.lootTable(d.rewards().loot())) issues.error(w, "unknown loot table '" + d.rewards().loot() + "'");
        List<String> mobs = new ArrayList<>();
        switch (d.params()) {
            case EventParams.ShardFall p -> mobs.addAll(p.mobs());
            case EventParams.Invasion p -> {
                mobs.addAll(p.mobs());
                if (p.lieutenant() != null) mobs.add(p.lieutenant());
            }
            case EventParams.Caravan p -> mobs.addAll(p.mobs());
            case EventParams.RareMonster p -> {
                mobs.add(p.mob());
                if (d.zones().size() != 1) issues.error(w, "a rare monster belongs to exactly one zone");
            }
            case EventParams.Merchant p -> {
                if (!r.shop(p.shop())) issues.error(w, "unknown shop '" + p.shop() + "'");
                if (p.lines().isEmpty()) issues.error(w, "a merchant needs greeting lines");
                if (!Set.of("llama", "mule", "camel", "none").contains(p.pack())) issues.error(w, "pack must be llama | mule | camel | none");
            }
        }
        for (String m : mobs) if (!r.mob(m)) issues.error(w, "unknown mob '" + m + "'");
        twist(w, d, issues);
        if (d.duration() * 1000L > d.cooldown() * 1000L * 2 && d.cooldown() > 0) {
            issues.warn(w, "cooldown shorter than half the duration");
        }
    }

    /** Twist rules (§2.5): breakdown is a caravan's, merchants have none, a twist must come round at least twice. */
    static void twist(String w, WorldEventDef d, ContentIssues issues) {
        EventTwist t = d.twist();
        if (t == null) return;
        if (!d.type().rewarded()) issues.error(w, "a wandering merchant has no twist");
        if (t.type() == EventTwist.Type.BREAKDOWN && d.type() != EventType.CARAVAN_ESCORT) {
            issues.error(w, "twist breakdown only fits caravan_escort");
        }
        if (t.type() == EventTwist.Type.STORM && t.lasts() >= t.every()) issues.error(w, "a storm must end before the next one (lasts < every)");
        if (t.every() * 2 > d.duration()) issues.warn(w, "twist comes round less than twice in the event's duration");
    }

    private static void site(String w, SiteRef s, Refs r, ContentIssues issues) {
        if (s == null) return;
        if (s.kind() == SiteRef.Kind.POI && !r.poi(s.ref())) issues.error(w, "unknown poi '" + s.ref() + "'");
        if (s.fallback() != null && !r.poi(s.fallback())) issues.error(w, "unknown fallback poi '" + s.fallback() + "'");
    }

    private static void map(TreasureMapDef d, Refs r, ContentIssues issues) {
        String w = "treasure_maps:" + d.id();
        if (!r.item(d.item())) issues.error(w, "unknown item '" + d.item() + "'");
        if (!r.zone(d.zone())) issues.error(w, "unknown zone '" + d.zone() + "'");
        if (!r.lootTable(d.loot())) issues.error(w, "unknown loot table '" + d.loot() + "'");
        if (d.levelMin() < 1 || d.levelMax() < d.levelMin() || d.levelMax() > 100) issues.error(w, "bad level range");
        for (TreasureMapDef.DigSite s : d.sites()) site(w + "." + s.id(), s.ref(), r, issues);
        for (String m : d.guardians().mobs()) if (!r.mob(m)) issues.error(w, "unknown guardian mob '" + m + "'");
        for (String h : d.chain().hidden()) if (!r.hiddenPoi(h)) issues.error(w, "chain target '" + h + "' is not a hidden poi");
        if (d.sites().size() + d.randomSites() < 3) issues.warn(w, "fewer than three dig sites");
    }

    private static void puzzle(PuzzleDef d, Refs r, ContentIssues issues) {
        String w = "puzzles:" + d.id();
        if (!r.zone(d.zone())) issues.error(w, "unknown zone '" + d.zone() + "'");
        site(w, d.site(), r, issues);
        if (d.lore() != null && !r.lore(d.lore())) issues.error(w, "unknown lore '" + d.lore() + "'");
        if (d.hidden() != null && !r.hiddenPoi(d.hidden())) issues.error(w, "'" + d.hidden() + "' is not a hidden poi");
        for (String t : new String[]{d.rewards().first(), d.rewards().daily()}) {
            if (t != null && !r.lootTable(t)) issues.error(w, "unknown loot table '" + t + "'");
        }
        List<String> problems = rules(d);
        for (String p : problems) issues.error(w, p);
        for (int i = 0; i < d.riddles().size(); i++) {
            int n = d.riddles().get(i).size();
            if (n == 0 || n > 4) issues.error(w, "riddle " + (i + 1) + " needs 1..4 lines (got " + n + ")");
        }
        if (!d.riddles().isEmpty() && d.type() == PuzzleType.LIGHT_BEAM) issues.warn(w, "light_beam riddles are never read (no clue tablet)");
    }

    /** Rune pictures a pressure plate can carry (models adventure/rune_plate_1..6). */
    public static final int PLATE_PICTURES = 6;

    /** Mechanic rules of a puzzle definition; empty when it is playable. */
    public static List<String> rules(PuzzleDef d) {
        List<String> out = new ArrayList<>();
        switch (d.type()) {
            case BELL_SEQUENCE, PRESSURE_PLATES -> {
                String role = d.type() == PuzzleType.BELL_SEQUENCE ? "bell" : "plate";
                int n = d.elements(role).size();
                if (n < 3 || n > 9) out.add(role + " count must be 3..9 (got " + n + ")");
                if (d.solution().size() < 3) out.add("solution needs at least 3 steps");
                for (int i : d.solution()) if (i < 0 || i >= n) out.add("solution index " + i + " out of range");
                for (int i = 1; i < d.solution().size(); i++) {
                    if (d.solution().get(i).equals(d.solution().get(i - 1))) out.add("solution repeats index " + d.solution().get(i) + " back to back");
                }
                if (d.type() == PuzzleType.BELL_SEQUENCE && d.elements("listen").size() != 1) out.add("bell_sequence needs one 'listen' element");
                if (d.type() == PuzzleType.PRESSURE_PLATES && d.elements("clue").isEmpty()) out.add("pressure_plates needs a 'clue' element");
                if (d.type() == PuzzleType.PRESSURE_PLATES) {
                    Set<Integer> pics = new HashSet<>();
                    for (PuzzleDef.Element e : d.elements("plate")) {
                        if (e.value() < 1 || e.value() > PLATE_PICTURES) out.add("plate value must be a picture 1.." + PLATE_PICTURES + " (got " + e.value() + ")");
                        else if (!pics.add(e.value())) out.add("two plates carry picture " + e.value() + ": the clue cannot tell them apart");
                    }
                }
                if (d.type() == PuzzleType.BELL_SEQUENCE) {
                    Set<Integer> notes = new HashSet<>();
                    for (PuzzleDef.Element e : d.elements("bell")) {
                        if (e.value() < 0 || e.value() > 24) out.add("bell pitch must be 0..24 (got " + e.value() + ")");
                        else if (!notes.add(e.value())) out.add("two bells share pitch " + e.value() + ": the melody cannot tell them apart");
                    }
                }
            }
            case LIGHT_BEAM -> {
                if (d.elements("emitter").size() != 1 || d.elements("target").size() != 1) {
                    out.add("light_beam needs one emitter and one target");
                    return out;
                }
                List<PuzzleDef.Element> mirrors = d.elements("mirror");
                if (mirrors.isEmpty() || mirrors.size() > 10) out.add("mirror count must be 1..10");
                PuzzleDef.Element em = d.elements("emitter").getFirst();
                PuzzleDef.Element tg = d.elements("target").getFirst();
                BeamGrid.Cell e = cell(em), t = cell(tg);
                List<BeamGrid.Cell> cells = new ArrayList<>();
                Map<BeamGrid.Cell, Integer> start = new HashMap<>();
                for (PuzzleDef.Element m : mirrors) {
                    cells.add(cell(m));
                    start.put(cell(m), m.value() & 1);
                }
                Set<BeamGrid.Cell> blockers = new HashSet<>();
                for (PuzzleDef.Element b : d.elements("blocker")) blockers.add(cell(b));
                if (!BeamGrid.solvable(e, em.value() & 3, cells, t, blockers, 64)) out.add("light_beam has no solution");
                if (BeamGrid.trace(e, em.value() & 3, start, t, blockers, 64).hit()) out.add("light_beam starts solved");
            }
        }
        return out;
    }

    public static BeamGrid.Cell cell(PuzzleDef.Element e) {
        return new BeamGrid.Cell((int) Math.floor(e.x()), (int) Math.floor(e.z()));
    }

    private static void variant(VariantDef v, Refs r, ContentIssues issues) {
        String w = "mob_variants:" + v.id();
        if (!r.mob(v.id())) issues.error(w, "variant needs its own mob definition '" + v.id() + "' in content/mobs");
        if (!r.mob(v.base())) issues.error(w, "unknown base mob '" + v.base() + "'");
        if (v.id().equals(v.base())) issues.error(w, "variant cannot replace itself");
        if (v.glow() != null && !GLOWS.contains(v.glow())) issues.error(w, "unknown glow colour '" + v.glow() + "'");
        if (v.entityVariant() != null) {
            String ent = r.entity(v.id());
            Set<String> ok = ent == null ? null : ENTITY_VARIANTS.get(ent);
            if (ok == null || !ok.contains(v.entityVariant())) {
                issues.error(w, "entity_variant '" + v.entityVariant() + "' not supported for " + ent);
            }
        }
        String be = r.entity(v.base()), ve = r.entity(v.id());
        if (be != null && ve != null && !be.equals(ve)) issues.warn(w, "variant body " + ve + " differs from base " + be);
    }
}
