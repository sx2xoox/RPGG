package gg.resona.clazz.balance;

import gg.resona.clazz.model.ClassDef;
import gg.resona.clazz.model.WeaponFamily;
import gg.resona.clazz.skill.Selector;
import gg.resona.clazz.skill.SkillAction;
import gg.resona.clazz.skill.SkillDef;
import gg.resona.clazz.talent.Condition;
import gg.resona.clazz.talent.TalentGraph;
import gg.resona.clazz.talent.TalentModifiers;
import gg.resona.combat.Element;
import gg.resona.core.balance.Balance;
import gg.resona.core.content.ContentContext;
import gg.resona.core.content.ContentIssues;
import gg.resona.item.content.AffixParser;
import gg.resona.item.model.AffixDef;
import gg.resona.item.model.AffixTier;
import gg.resona.stat.Stat;
import gg.resona.stat.StatSheet;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * The table behind a balance talk: every class, specialization and weapon with what the pieces give by themselves
 * (implicit affixes), the best element, the opening burst, the gain for the party and how much each can take. Only a
 * report, no bands: run with {@code RESONA_CLASS_REPORT=1}, read {@code build/reports/clazz-report.tsv}.
 */
@EnabledIfEnvironmentVariable(named = "RESONA_CLASS_REPORT", matches = "1")
class ClassReportTest {

    private static final int[] LEVELS = {10, 30, 60, 100};
    /** Length of the fight in which healing and shields count towards what a character can take. */
    private static final double FIGHT_SECONDS = 30;
    private static final List<String> HELPING = List.of("hymn_of_valor", "resonance_hymn", "keep_time", "rhythm_cheer", "gale_verse", "rhythm_circle");
    /** Defensive skills a damage build still finds room for. */
    private static final int DEFENSIVE_SLOTS = 2;

    private record Job(ClassDef c, WeaponFamily w, String spec, int level) {
    }

    @Test
    void report() throws Exception {
        BalanceTable t = BalanceTable.get();
        Map<String, AffixDef> implicits = implicits();
        List<Job> jobs = new ArrayList<>();
        for (int level : LEVELS) for (ClassDef c : t.content.classes.values()) for (WeaponFamily w : c.weapons().values()) {
            List<String> specs = new ArrayList<>();
            if (level >= ClassDef.SPEC_LEVEL) specs.addAll(c.specs().keySet());
            else specs.add(null);
            for (String s : specs) jobs.add(new Job(c, w, s, level));
        }
        String rows = jobs.parallelStream().map(j -> row(t, implicits, j)).collect(Collectors.joining("\n"));
        Path p = Path.of("build/reports/clazz-report.tsv");
        Files.createDirectories(p.getParent());
        Files.writeString(p, "class\tweapon\tspec\tlevel\tsingle\tarea\topening\tparty\tbest_element\tsingle_best\thp\tehp_phys\tehp_magic\tsustain_phys\tskills\tbar\tshares\tper_cast\thelping\n" + rows + "\n");
    }

    private static String row(BalanceTable t, Map<String, AffixDef> implicits, Job j) {
        ClassDef c = j.c();
        String armor = c.armor().id();
        Map<Stat, Double> extra = new HashMap<>();
        add(extra, implicits.get("implicit_" + j.w().type().id()), j.level(), 1);
        add(extra, implicits.get("implicit_" + armor), j.level(), 4);
        for (String id : List.of("ring", "amulet", "relic")) add(extra, implicits.get("implicit_" + id), j.level(), 1);
        DpsSimulator.Gear gear = t.gear(c, j.level()).with(extra);

        DpsSimulator.Result[] res = new DpsSimulator.Result[2];
        DpsSimulator.Build single = null;
        Element element = null;
        double withElement = 0;
        for (int k = 0; k < 2; k++) {
            DpsSimulator.Scenario sc = k == 0 ? DpsSimulator.Scenario.SINGLE : DpsSimulator.Scenario.GROUP;
            // the greedy planner may stop early for one weapon: each gets the better of the class's plans
            for (WeaponFamily other : c.weapons().values()) {
                Map<String, Integer> ranks = TalentPlanner.plan(t.sim, c, other, j.spec(), j.level(), gear, t.content.talents.values(),
                        TalentGraph.Rules.DEFAULT, sc);
                DpsSimulator.Build b = new DpsSimulator.Build(c, j.w(), j.spec(), j.level(), gear, ranks, null);
                DpsSimulator.Result r = t.sim.run(b, sc);
                if (res[k] == null || r.dps() > res[k].dps()) {
                    res[k] = r;
                    if (k == 0) single = b;
                }
            }
        }
        for (Element e : Element.values()) {
            if (!e.isMagic() || j.level() < ClassDef.SPEC_LEVEL) continue;
            double d = t.sim.run(single.with(e), DpsSimulator.Scenario.SINGLE).dps();
            if (d > withElement) {
                withElement = d;
                element = e;
            }
        }

        // what the character can take: no defensive talents, the specialization's own passive included
        DpsSimulator.Build plain = new DpsSimulator.Build(c, j.w(), j.spec(), j.level(), gear, Map.of(), null);
        TalentModifiers mods = t.sim.modifiers(plain, Map.of());
        Map<Stat, Double> worn = new HashMap<>(extra);
        double armorValue = 0;
        for (double slot : new double[]{0.18, 0.32, 0.26, 0.14}) armorValue += Balance.armorValue(j.level(), slot) * Balance.rarityMultiplier(2);
        worn.merge(Stat.ARMOR, armorValue, Double::sum);
        worn.merge(Stat.MAX_HEALTH, 4 * AFFIX_HEALTH[tier(j.level())], Double::sum);
        StatSheet s = DpsSimulator.sheet(new DpsSimulator.Build(c, j.w(), j.spec(), j.level(), gear.with(worn), Map.of(), null), mods);
        double hp = s.get(Stat.MAX_HEALTH);
        double through = (1 - s.get(Stat.DAMAGE_REDUCTION)) * (1 - s.get(Stat.DODGE_CHANCE)) * (1 - mods.takenReduction(new Quiet()));
        double phys = hp / (through * (1 - Balance.armorReduction(s.get(Stat.ARMOR), j.level())));
        double magic = hp / (through * (1 - Balance.resistReduction(4 * AFFIX_RESIST[tier(j.level())], j.level())));
        double support = (s.get(Stat.WEAPON_DAMAGE_MIN) + s.get(Stat.WEAPON_DAMAGE_MAX)) / 2 * Balance.mainStatMultiplier(s.get(c.mainStat()));

        Map<String, double[]> kept = new LinkedHashMap<>();
        for (SkillDef raw : t.sim.available(c, j.spec(), j.level())) {
            if (raw.id().equals(c.ultimate())) continue;
            SkillDef d = raw.forFamily(j.w().type());
            int r = DpsSimulator.maxRankAt(d, j.level());
            double[] got = new double[2]; // health per cast, seconds × damage removed per cast
            collect(d.actions(), r, support, hp, got);
            collect(d.onCast(), r, support, hp, got);
            double cd = Math.max(1, d.cooldown().at(r) * mods.cooldownFactor(d.id(), d.tags()) * (1 - s.get(Stat.COOLDOWN_REDUCTION)));
            double heal = got[0] * (1 + s.get(Stat.HEALING_PERCENT)) / cd / hp, less = Math.min(0.8, got[1] / cd);
            if (heal > 0.002 || less > 0.01) kept.put(d.id(), new double[]{heal, less, heal * cd});
        }
        List<Map.Entry<String, double[]>> best = new ArrayList<>(kept.entrySet());
        best.sort((a, b) -> Double.compare(worth(b.getValue()), worth(a.getValue())));
        double heal = s.get(Stat.LIFE_STEAL) * res[0].dps() / hp, less = 1;
        StringBuilder names = new StringBuilder();
        for (var e : best.subList(0, Math.min(DEFENSIVE_SLOTS, best.size()))) {
            heal += e.getValue()[0];
            less *= 1 - e.getValue()[1];
            names.append(String.format("%s(%.1f%%/s,-%.0f%%) ", e.getKey(), e.getValue()[0] * 100, e.getValue()[1] * 100));
        }
        StringBuilder casts = new StringBuilder();
        for (var e : best) if (e.getValue()[0] > 0.002) casts.append(String.format("%s=%.0f ", e.getKey(), e.getValue()[2] * 100));
        double sustained = phys * (1 + heal * FIGHT_SECONDS) / less;

        // a supporter's bar: its own skills first, then what hits hardest
        String helping = "-";
        if (j.spec() != null && c.specs().get(j.spec()).archetype() == gg.resona.clazz.model.SpecDef.Archetype.SUPPORT) {
            Map<String, Integer> bar = new LinkedHashMap<>();
            for (SkillDef d : t.sim.available(c, j.spec(), j.level())) if (HELPING.contains(d.id())) bar.put(d.id(), DpsSimulator.maxRankAt(d, j.level()));
            for (var e : res[0].bar().entrySet()) if (bar.size() < 5) bar.putIfAbsent(e.getKey(), e.getValue());
            DpsSimulator.Result h = t.sim.run(new DpsSimulator.Build(c, j.w(), j.spec(), j.level(), gear, single.ranks(), bar), DpsSimulator.Scenario.SINGLE);
            helping = String.format("dps %.1f party %.3f %s", h.dps(), h.party(), bar.keySet());
        }

        Map<String, Double> shares = new TreeMap<>(res[0].bySource());
        double all = shares.values().stream().mapToDouble(Double::doubleValue).sum();
        String share = shares.entrySet().stream().sorted((a, b) -> Double.compare(b.getValue(), a.getValue()))
                .map(e -> String.format("%s %.0f%%", e.getKey(), e.getValue() / all * 100)).collect(Collectors.joining(", "));
        return String.format("%s\t%s\t%s\t%d\t%.1f\t%.1f\t%.1f\t%.3f\t%s\t%.1f\t%.0f\t%.0f\t%.0f\t%.0f\t%s\t%s\t%s\t%s\t%s", c.id(), j.w().type().id(),
                j.spec() == null ? "-" : j.spec(), j.level(), res[0].dps(), res[1].dps(), res[0].opening(), res[0].party(),
                element == null ? "-" : element.id(), withElement, hp, phys, magic, sustained, names, res[0].bar().keySet(), share, casts, helping);
    }

    private static double worth(double[] v) {
        return (1 + v[0] * FIGHT_SECONDS) / (1 - v[1]);
    }

    /** Healing, shields and damage removed that one cast gives the caster. */
    private static void collect(List<SkillAction> actions, int r, double support, double hp, double[] out) {
        for (SkillAction a : actions) {
            switch (a) {
                case SkillAction.Heal h when own(h.selector()) -> out[0] += h.coefficient().at(r) * support + h.percent().at(r) * hp;
                case SkillAction.Shield h when own(h.selector()) -> out[0] += h.coefficient().at(r) * support + h.percent().at(r) * hp;
                case SkillAction.Status st when own(st.selector()) -> {
                    if (st.effect().equals("fortify")) out[1] += 0.25 * st.duration().at(r);
                    if (st.effect().equals("regen")) out[0] += 0.02 * st.duration().at(r) * hp;
                }
                case SkillAction.Guard g -> out[1] += g.reduction() * g.duration().at(r);
                case SkillAction.Zone z -> {
                    double[] one = new double[2];
                    collect(z.actions(), r, support, hp, one);
                    double seconds = z.duration().at(r);
                    if (z.trigger() == SkillAction.Zone.Trigger.PULSE) {
                        out[0] += one[0] * Math.ceil(seconds * 20 / z.interval());
                        out[1] += Math.min(one[1] * Math.ceil(seconds * 20 / z.interval()), 0.25 * seconds);
                    }
                }
                case SkillAction.Chain ch when ch.allies() -> {
                    // alone, the song comes back to the same person
                    int jumps = (int) Math.round(ch.jumps().at(r));
                    for (int k = 0; k < jumps; k++) collect(ch.actions(), r, support * Math.pow(ch.falloff(), k), hp * Math.pow(ch.falloff(), k), out);
                }
                case SkillAction.Delay d -> collect(d.actions(), r, support, hp, out);
                case SkillAction.ScaleByStacks sb -> collect(List.of(sb.action()), r, support * (1 + sb.perStack() * 3), hp * (1 + sb.perStack() * 3), out);
                default -> {
                }
            }
        }
    }

    private static boolean own(Selector s) {
        return switch (s.target()) {
            case SELF, PRIMARY -> true;
            case AREA -> s.includeSelf() && s.who() != Selector.Who.ENEMIES;
        };
    }

    // tier averages of the health and resistance suffixes, content/affixes/suffixes.yml
    private static final double[] AFFIX_HEALTH = {48, 128, 280, 480, 700};
    private static final double[] AFFIX_RESIST = {36, 96, 210, 360, 525};

    private static int tier(int level) {
        return level >= 80 ? 4 : level >= 55 ? 3 : level >= 30 ? 2 : level >= 12 ? 1 : 0;
    }

    private static void add(Map<Stat, Double> into, AffixDef a, int level, int pieces) {
        AffixTier t = a == null ? null : a.highestTier(level);
        if (t == null) throw new IllegalStateException("implicit missing");
        into.merge(a.stat(), (t.min() + t.max()) / 2 * pieces, Double::sum);
    }

    private static Map<String, AffixDef> implicits() throws Exception {
        YamlConfiguration y = new YamlConfiguration();
        y.loadFromString(Files.readString(Path.of("src/main/resources/content/affixes/implicits.yml")));
        ContentContext ctx = new ContentContext(new ContentIssues());
        Map<String, AffixDef> out = new HashMap<>();
        for (String id : y.getKeys(false)) out.put(id, new AffixParser().parse(id, y.getConfigurationSection(id), ctx));
        return out;
    }

    private static final class Quiet implements Condition.View {
        public int targetStacks(String status) {
            return 0;
        }

        public double targetHealthFraction() {
            return 1;
        }

        public boolean targetElite() {
            return false;
        }

        public boolean marked(String skill, double seconds) {
            return false;
        }

        public double distance() {
            return 3;
        }

        public boolean selfHas(String status) {
            return false;
        }

        public double selfHealthFraction() {
            return 1;
        }
    }
}
