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
