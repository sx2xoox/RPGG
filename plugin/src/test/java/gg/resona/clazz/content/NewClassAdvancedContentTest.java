package gg.resona.clazz.content;

import gg.resona.clazz.model.ClassDef;
import gg.resona.clazz.model.SpecDef;
import gg.resona.clazz.skill.Selector;
import gg.resona.clazz.skill.SkillAction;
import gg.resona.clazz.skill.SkillDef;
import gg.resona.combat.status.StatusEffectDef;
import gg.resona.combat.status.StatusMechanic;
import gg.resona.core.content.ContentContext;
import gg.resona.core.content.ContentIssues;
import gg.resona.item.model.WeaponType;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Lasher and dancer level-30+ content (docs/modules/clazz_new_classes_advanced.md): spec skills, ultimates,
 * the order rules of bind / shock / tempo, and the shared-tempo status the rhythmist hands to allies.
 */
class NewClassAdvancedContentTest {

    static final Map<String, List<String>> SPEC_SKILLS = Map.of(
            "binder", List.of("lashing_snare", "tether", "cinch"),
            "thunderlash", List.of("lightning_lash", "shock_burst", "finisher"),
            "bladedancer", List.of("gust_cut", "counter_dance", "gale_flurry"),
            "rhythmist", List.of("keep_time", "rhythm_cheer", "onrush"));

    static final List<String> LASHER_ADVANCED = List.of("lashing_snare", "tether", "cinch", "lightning_lash", "shock_burst",
            "finisher", "first_crack");
    static final List<String> DANCER_ADVANCED = List.of("gust_cut", "counter_dance", "gale_flurry", "keep_time", "rhythm_cheer",
            "onrush", "twelve_fans");

    @Test
    void specsUltimatesAndWeaponVariants() {
        BundledClassContent c = BundledClassContent.get();
        assertEquals("first_crack", c.classes.get("lasher").ultimate());
        assertEquals("twelve_fans", c.classes.get("dancer").ultimate());
        for (String cls : List.of("lasher", "dancer")) {
            ClassDef def = c.classes.get(cls);
            for (SpecDef sp : def.specs().values()) assertEquals(SPEC_SKILLS.get(sp.id()), sp.skills(), sp.id());
            SkillDef ult = c.skills.get(def.ultimate());
            assertEquals(ClassDef.ULTIMATE_LEVEL, ult.level());
            assertTrue(ult.tags().contains(ClassContentValidator.ULTIMATE_TAG));
        }
        // the lasher spec skills and the ultimate move differently with the chain sickle; the shock burst detonates
        // on the target whatever the weapon
        for (String id : LASHER_ADVANCED) {
            assertEquals(!id.equals("shock_burst"), c.skills.get(id).variants().containsKey(WeaponType.CHAIN_SICKLE), id);
        }
        // twin fans change the melee and placement skills; the two pure support songs are the same for both fans
        for (String id : List.of("gust_cut", "counter_dance", "gale_flurry", "onrush", "twelve_fans")) {
            assertTrue(c.skills.get(id).variants().containsKey(WeaponType.TWIN_FANS), id);
        }
        for (String id : List.of("keep_time", "rhythm_cheer")) assertFalse(c.skills.get(id).hasVariants(), id);
    }

    /** A bonus that reads a status must run before the action that removes it, in the same action list. */
    @Test
    void bonusesReadAStatusBeforeItIsRemoved() {
        var skills = BundledClassContent.get().skills;
        int checked = 0;
        for (String id : concat(LASHER_ADVANCED, DANCER_ADVANCED)) {
            SkillDef s = skills.get(id);
            List<SkillDef> forms = new ArrayList<>(List.of(s));
            forms.addAll(s.variants().values());
            for (SkillDef f : forms) {
                for (List<SkillAction> list : lists(f)) checked += checkOrder(id, list);
            }
        }
        assertTrue(checked >= 10, "expected the bind, shock and tempo spenders to be checked, got " + checked);
    }

    private static int checkOrder(String id, List<SkillAction> list) {
        int checked = 0;
        for (int i = 0; i < list.size(); i++) {
            if (!(list.get(i) instanceof SkillAction.RemoveStatus rs)) continue;
            for (int j = i + 1; j < list.size(); j++) {
                assertFalse(reads(list.get(j), rs.effect()), id + ": action " + j + " reads " + rs.effect() + " after it was removed");
            }
            for (int j = 0; j < i; j++) if (reads(list.get(j), rs.effect())) checked++;
        }
        return checked;
    }

    private static boolean reads(SkillAction a, String effect) {
        return switch (a) {
            case SkillAction.When w -> w.condition() instanceof SkillAction.Condition.HasStatus hs && hs.effect().equals(effect)
                    || reads(w.action(), effect);
            case SkillAction.ScaleByStacks sb -> sb.effect().equals(effect) || reads(sb.action(), effect);
            case SkillAction.Status st -> st.stacksFrom() != null && st.stacksFrom().effect().equals(effect);
            default -> false;
        };
    }

    @Test
    void tempoSpendersDoNotBuildTempoAndBuildersDo() {
        var skills = BundledClassContent.get().skills;
        for (String id : List.of("gale_flurry", "keep_time")) {
            assertFalse(givesTempo(skills.get(id).onCast()), id + " spends tempo and must not build it on cast");
        }
        for (String id : List.of("gust_cut", "counter_dance", "rhythm_cheer", "onrush", "twelve_fans")) {
            assertTrue(givesTempo(skills.get(id).onCast()), id + " should build tempo when cast after another skill");
        }
        // guard counters give no tempo: one cast is one beat, however many monsters hit the stance
        for (SkillAction a : ClassContentValidator.flatten(skills.get("counter_dance"))) {
            if (a instanceof SkillAction.Guard g) assertFalse(givesTempo(g.counter()), "counter_dance counter");
        }
    }

    private static boolean givesTempo(List<SkillAction> actions) {
        for (SkillAction a : actions) {
            SkillAction inner = a instanceof SkillAction.When w ? w.action() : a;
            if (inner instanceof SkillAction.Status st && st.effect().equals("tempo")) return true;
        }
        return false;
    }

    @Test
    void alliesReceiveSharedTempoNeverTempo() {
        var skills = BundledClassContent.get().skills;
        for (String id : DANCER_ADVANCED) {
            for (SkillAction a : ClassContentValidator.flatten(skills.get(id))) {
                SkillAction inner = a instanceof SkillAction.When w ? w.action() : a;
                if (!(inner instanceof SkillAction.Status st) || !st.effect().equals("tempo")) continue;
                assertEquals(Selector.Target.SELF, st.selector().target(), id + " gives tempo to someone other than the caster");
            }
        }
        SkillDef keep = skills.get("keep_time");
        SkillAction.Status hand = (SkillAction.Status) keep.actions().getFirst();
        assertEquals("shared_tempo", hand.effect());
        assertEquals(new SkillAction.StackSource("tempo", true), hand.stacksFrom());
        assertFalse(hand.selector().includeSelf(), "the rhythmist does not hand tempo to herself");
        assertEquals(Selector.Who.ALLIES, hand.selector().who());
        assertTrue(keep.actions().stream().anyMatch(a -> a instanceof SkillAction.RemoveStatus rs && rs.effect().equals("tempo")
                && rs.selector().target() == Selector.Target.SELF), "keep_time empties the caster's tempo");

        StatusEffectDef shared = BundledClassContent.get().effects.get("shared_tempo");
        StatusEffectDef tempo = BundledClassContent.get().effects.get("tempo");
        assertNotNull(shared);
        assertEquals(StatusMechanic.EMPOWER, shared.mechanic());
        assertFalse(shared.harmful());
        assertEquals(tempo.magnitude() * 2, shared.magnitude(), 1e-9, "received tempo is worth twice the dancer's own: her share of the fight is what she gives away");
        assertEquals(tempo.maxStacks(), shared.maxStacks());
        assertEquals(0.02, tempo.magnitude(), 1e-9, "tempo +2% per stack (advanced design B2)");
    }

    @Test
    void tetherDragsMonstersAlongButNeverPlayers() {
        SkillDef tether = BundledClassContent.get().skills.get("tether");
        for (SkillDef f : List.of(tether, tether.forFamily(WeaponType.CHAIN_SICKLE))) {
            SkillAction.Zone z = (SkillAction.Zone) f.actions().stream().filter(a -> a instanceof SkillAction.Zone).findFirst().orElseThrow();
            assertEquals(Selector.Anchor.PRIMARY, z.at());
            assertTrue(z.follow(), "the tether zone rides on the tethered monster");
            for (SkillAction a : z.actions()) {
                if (a instanceof SkillAction.Knockback k) assertFalse(k.players(), "pulsing pull would chain-drag players in PvP");
            }
        }
    }

    @Test
    void warFanMeleeSkillsDoNotPushTargetsOutOfReach() {
        var skills = BundledClassContent.get().skills;
        for (String id : List.of("wind_blade", "gust_cut", "counter_dance", "gale_flurry", "onrush", "twelve_fans")) {
            for (SkillAction a : allOf(skills.get(id))) {
                if (a instanceof SkillAction.Knockback k) assertTrue(k.pull(), id + " pushes with the war fan");
            }
        }
        // the twin-fan landing is the one ranged support push
        assertTrue(allOf(skills.get("onrush").forFamily(WeaponType.TWIN_FANS)).stream()
                .anyMatch(a -> a instanceof SkillAction.Knockback k && !k.pull()));
    }

    /**
     * The flurry is the bladedancer's single-target finisher: every hit is centred on the chosen enemy. A cone
     * from the caster sorts by distance to the caster, so two adds standing closer took all four hits.
     */
    @Test
    void flurryHitsAreCentredOnTheChosenEnemy() {
        SkillDef flurry = BundledClassContent.get().skills.get("gale_flurry");
        for (SkillDef f : List.of(flurry, flurry.forFamily(WeaponType.TWIN_FANS))) {
            int hits = 0;
            for (SkillAction a : allOf(f)) {
                if (!(a instanceof SkillAction.Damage d)) continue;
                hits++;
                Selector s = d.selector();
                boolean onTarget = s.target() == Selector.Target.PRIMARY
                        || s.target() == Selector.Target.AREA && s.anchor() == Selector.Anchor.PRIMARY && s.shape() == Selector.Shape.CIRCLE;
                assertTrue(onTarget, f.id() + " hit not centred on the target: " + s);
            }
            assertEquals(4, hits, f.id());
        }
    }

    @Test
    void parserReadsStacksFromAndRejectsBoth() {
        YamlConfiguration y = new YamlConfiguration();
        y.set("x.class", "dancer");
        y.set("x.name", "x");
        y.set("x.description", List.of("x"));
        y.set("x.level", 1);
        y.set("x.aim", "self");
        y.set("x.actions", List.of(
                Map.of("type", "status", "target", "self", "effect", "empower", "stacks_from", Map.of("status", "tempo")),
                Map.of("type", "status", "target", "self", "effect", "empower", "stacks", 2,
                        "stacks_from", Map.of("status", "tempo", "of", "target")),
                Map.of("type", "status", "target", "self", "effect", "empower", "stacks_from", "tempo")));
        ContentIssues issues = new ContentIssues();
        SkillDef s = new SkillParser(new FxParser(k -> true)).parse("x", y.getConfigurationSection("x"), new ContentContext(issues));
        assertNotNull(s);
        List<String> msgs = issues.all().stream().map(Object::toString).toList();
        assertEquals(new SkillAction.StackSource("tempo", true), ((SkillAction.Status) s.actions().get(0)).stacksFrom());
        assertEquals(new SkillAction.StackSource("tempo", false), ((SkillAction.Status) s.actions().get(1)).stacksFrom());
        assertNull(((SkillAction.Status) s.actions().get(2)).stacksFrom());
        assertTrue(msgs.stream().anyMatch(m -> m.contains("either stacks or stacks_from")), msgs.toString());
        assertTrue(msgs.stream().anyMatch(m -> m.contains("stacks_from") && m.contains("expected a section")), msgs.toString());
    }

    @Test
    void validatorReportsUnknownStacksFromStatus() {
        YamlConfiguration y = new YamlConfiguration();
        y.set("x.class", "dancer");
        y.set("x.spec", "rhythmist");
        y.set("x.name", "x");
        y.set("x.description", List.of("x"));
        y.set("x.level", 30);
        y.set("x.aim", "self");
        y.set("x.actions", List.of(Map.of("type", "status", "target", "self", "effect", "empower",
                "stacks_from", Map.of("status", "no_such_beat"))));
        ContentIssues parse = new ContentIssues();
        SkillDef s = new SkillParser(new FxParser(k -> true)).parse("x", y.getConfigurationSection("x"), new ContentContext(parse));
        BundledClassContent c = BundledClassContent.get();
        Map<String, SkillDef> skills = new java.util.LinkedHashMap<>(c.skills);
        skills.put("x", s);
        ContentIssues issues = new ContentIssues();
        ClassContentValidator.validate(c.classes, skills, c.items::get, c.effects::containsKey, BundledClassContent::materialOk, issues);
        assertTrue(issues.all().stream().map(Object::toString).anyMatch(m -> m.contains("no_such_beat")), issues.all().toString());
    }

    // ------------------------------------------------------------------ helpers

    /** Every ordered action list of one skill form (main, on-cast and nested lists; variants excluded). */
    private static List<List<SkillAction>> lists(SkillDef s) {
        List<List<SkillAction>> out = new ArrayList<>();
        collectLists(s.actions(), out);
        collectLists(s.onCast(), out);
        return out;
    }

    private static void collectLists(List<SkillAction> list, List<List<SkillAction>> out) {
        out.add(list);
        for (SkillAction a : list) {
            switch (a) {
                case SkillAction.Zone z -> collectLists(z.actions(), out);
                case SkillAction.Delay d -> collectLists(d.actions(), out);
                case SkillAction.Chain ch -> collectLists(ch.actions(), out);
                case SkillAction.Guard g -> collectLists(g.counter(), out);
                default -> {
                }
            }
        }
    }

    /** Actions of one skill form including nested and wrapped ones, without the weapon variants. */
    private static List<SkillAction> allOf(SkillDef s) {
        List<SkillAction> out = new ArrayList<>();
        for (List<SkillAction> l : lists(s)) {
            for (SkillAction a : l) {
                out.add(a);
                if (a instanceof SkillAction.When w) out.add(w.action());
                if (a instanceof SkillAction.ScaleByStacks sb) out.add(sb.action());
            }
        }
        return out;
    }

    private static List<String> concat(List<String> a, List<String> b) {
        List<String> out = new ArrayList<>(a);
        out.addAll(b);
        return out;
    }
}
