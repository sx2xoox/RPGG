package gg.resona.mob.rule;

import gg.resona.mob.runtime.ActiveMob;
import gg.resona.mob.runtime.MobEngine;

import java.util.Map;
import java.util.Set;
import java.util.function.BiFunction;

/** Which boss fights by which {@link Rule}, and the attacks each rule knows. */
public final class RuleBook {

    private record Entry(BiFunction<MobEngine, ActiveMob, Rule> make, Set<String> scripts, Set<String> bodies) {
        Entry(BiFunction<MobEngine, ActiveMob, Rule> make, Set<String> scripts) {
            this(make, scripts, Set.of());
        }
    }

    private static final Map<String, Entry> RULES = Map.ofEntries(
            Map.entry("bandit_king_bran", new Entry(BranRule::new, Set.of("crate", "knives", "wheel", "hook", "flurry"))),
            Map.entry("cog_queen_clocara", new Entry(ClocaraRule::new, Set.of("stabs", "threads", "eggs"))),
            Map.entry("mirror_queen_isera", new Entry(IseraRule::new, Set.of("lance", "petals"))),
            Map.entry("silent_king_orvin", new Entry(OrvinRule::new, Set.of("charge", "hooves", "oath", "dead"))),
            Map.entry("bog_matron_hessa", new Entry(HessaRule::new, Set.of("ladle", "embers", "swaddle"))),
            Map.entry("devourer_amur", new Entry(AmurRule::new, Set.of("inhale", "rubble", "blackout", "split"),
                    Set.of("amur_biter", "amur_digger", "amur_spitter", "amur_hider"))),
            Map.entry("archbishop_serban", new Entry(SerbanRule::new, Set.of("snuff", "pipes", "hands", "vesper", "dark"),
                    Set.of("serban_ear", "serban_hush", "serban_bless", "serban_snuff", "serban_hollow"))),
            Map.entry("herald_of_silence", new Entry(HeraldRule::new, Set.of("fold", "rampart", "toll", "stones", "scatter"))),
            Map.entry("sawmill_ox", new Entry(OxRule::new, Set.of("run", "sled", "logs", "furnace"))),
            Map.entry("ferry_crane", new Entry(CraneRule::new, Set.of("lance", "wing", "fare"))),
            Map.entry("pit_catcher", new Entry(CatcherRule::new, Set.of("slam", "toss", "apart"),
                    Set.of("pit_catcher_left", "pit_catcher_right", "pit_catcher_stump", "pit_catcher_palm", "pit_catcher_fist"))),
            Map.entry("rift_millstone", new Entry(MillRule::new, Set.of("roll", "burst"), Set.of("rift_millstone_dust"))),
            Map.entry("rift_winch", new Entry(WinchRule::new, Set.of("chains", "hook"))),
            Map.entry("rift_mirror_tailor", new Entry(TailorRule::new, Set.of("measure", "pattern", "seam", "mirrors"), Set.of("tailor_reflection"))),
            Map.entry("rift_crypt_warden", new Entry(WardenRule::new, Set.of("roll", "lids", "dig"))),
            Map.entry("rift_sluice_root", new Entry(SluiceRule::new, Set.of("roots", "flood", "gate", "drink"))),
            Map.entry("rift_choir_conductor", new Entry(ConductorRule::new, Set.of("bars"))),
            Map.entry("rift_tongueless_bell", new Entry(BellRule::new, Set.of("leap"), Set.of("rift_tongueless_bell_shut"))),
            Map.entry("rift_veil_fold", new Entry(VeilRule::new, Set.of("curtain", "tear"), Set.of("rift_veil_fold_half", "rift_veil_fold_other"))),
            Map.entry("velkar", new Entry(VelkarRule::new, Set.of("hands", "shards", "peal"), Set.of("velkar_handless", "velkar_hand"))),
            Map.entry("plowbadger", new Entry(BadgerRule::new, Set.of("furrow", "paws", "clods", "crossing", "twin"))),
            Map.entry("nailback", new Entry(NailbackRule::new, Set.of("board", "shield", "nails", "butt", "wheel", "ball"), Set.of("nailback_bare", "nailback_ball"))),
            Map.entry("emptyshadow", new Entry(ShadowRule::new, Set.of("fade", "leap", "claws", "twin", "run"))),
            Map.entry("soundowl", new Entry(OwlRule::new, Set.of("stoop", "clap", "quills", "shake"), Set.of("soundowl_bell"))),
            Map.entry("coldember", new Entry(EmberRule::new, Set.of("bite", "blast", "tail", "boil", "embers"))),
            Map.entry("spareleg", new Entry(BridgeRule::new, Set.of("circle", "jaws", "legs", "drop"),
                    Set.of("spareleg_seg", "spareleg_bare", "spareleg_torn", "spareleg_tail"))),
            Map.entry("undercloud", new Entry(CloudRule::new, Set.of("under", "wing", "tail", "spire", "pass"))),
            Map.entry("gudrun", new Entry(DuelRule::new, Set.of("line", "cleave", "hinge", "gate"))),
            Map.entry("rinomaren", new Entry(DuelRule::new, Set.of("shot", "back", "snare", "daggers"))),
            Map.entry("isolde", new Entry(DuelRule::new, Set.of("recite", "blink", "two"))),
            Map.entry("ottma", new Entry(DuelRule::new, Set.of("tolls", "swing", "ring", "slam"))),
            Map.entry("camillo", new Entry(DuelRule::new, Set.of("haul", "round", "anchor", "both"))),
            Map.entry("ransha", new Entry(DuelRule::new, Set.of("echo", "turn", "throw", "steps"))),
            Map.entry("dune_whale", new Entry(WhaleRule::new, Set.of("dive", "wave", "arcs"), Set.of("dune_whale_ridge", "dune_whale_back")))
    );

    private RuleBook() {
    }

    /** Null for a boss without a rule of its own. */
    public static Rule of(MobEngine engine, ActiveMob m) {
        Entry e = RULES.get(m.def.id());
        return e == null ? null : e.make().apply(engine, m);
    }

    public static boolean knows(String mobId, String script) {
        Entry e = RULES.get(mobId);
        return e != null && e.scripts().contains(script);
    }

    /** Mobs a rule brings in itself, beyond what abilities summon. */
    public static Set<String> bodies() {
        return RULES.values().stream().flatMap(e -> e.bodies().stream()).collect(java.util.stream.Collectors.toSet());
    }

    public static Set<String> bosses() {
        return RULES.keySet();
    }
}
