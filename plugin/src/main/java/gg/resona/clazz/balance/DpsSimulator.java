package gg.resona.clazz.balance;

import gg.resona.clazz.model.BasicGrowth;
import gg.resona.clazz.build.Attribute;
import gg.resona.clazz.model.ClassDef;
import gg.resona.clazz.model.SpecDef;
import gg.resona.clazz.model.WeaponFamily;
import gg.resona.clazz.skill.Delivery;
import gg.resona.clazz.skill.Selector;
import gg.resona.clazz.skill.SkillAction;
import gg.resona.clazz.skill.SkillDef;
import gg.resona.clazz.talent.Condition;
import gg.resona.clazz.talent.HitFilter;
import gg.resona.clazz.talent.TalentEffect;
import gg.resona.clazz.talent.TalentModifiers;
import gg.resona.clazz.talent.TalentNode;
import gg.resona.clazz.talent.TalentService;
import gg.resona.combat.Element;
import gg.resona.combat.status.StatusEffectDef;
import gg.resona.combat.status.StatusMechanic;
import gg.resona.core.balance.Balance;
import gg.resona.item.model.AffixDef;
import gg.resona.item.model.AffixTier;
import gg.resona.item.model.Rarity;
import gg.resona.item.roll.ItemBalance;
import gg.resona.stat.Stat;
import gg.resona.stat.StatAccumulator;
import gg.resona.stat.StatService;
import gg.resona.stat.StatSheet;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;

/**
 * Deterministic damage simulation of one character against same-level normal monsters, built on the real
 * content (skills, talents, specialization passives, status effects) and the real formulas
 * ({@code DamageFormula}, {@code StatService.finish}, cooldown and mana rules). Pure: no Bukkit types.
 *
 * <p>Model: a tick loop (0.05 s). The character casts the ready skill with the best expected damage per
 * busy second from its 5-slot bar (global cooldown, cast times, channels, mana and regeneration) and swings
 * or shoots its basic attack whenever it is not casting. Crits use their expected value; chances (status
 * procs, talent triggers) are dithered so results are exactly reproducible. Status effects (burn, bleed,
 * shock, chill → freeze, empower, haste) are tracked on one representative target; in the area scenario
 * every hit lands on a cluster of {@link Scenario#targets()} monsters according to the selector shape.
 * Limits: no movement, positioning, travel time beyond a fixed range, kills or target swaps; bleed ticks half
 * the time (targets move part of the fight); target health falls linearly over the fight for execute talents.
 */
public final class DpsSimulator {

    public static final double TICK = 0.05;
    public static final double GCD = 0.4;
    public static final double OPENING_SECONDS = 10;
    public static final double BOLT_MIN = 0.3;
    public static final double CDR_CAP = 0.40;
    public static final double BOW_DRAW = 1.0;
    /** Bleed only ticks while the target moves. */
    public static final double BLEED_UPTIME = 0.5;
    /** Attacks per second of one normal monster against the character (guard counters). */
    public static final double MOB_ATTACKS_PER_SECOND = 0.5;
    /** Bar-choice estimate: share of casts whose conditional part applies, typical stacks for scaled parts. */
    static final double ESTIMATE_WHEN = 0.6;
    static final int ESTIMATE_STACKS = 3;
    /** Control diminishing returns (combat.yml control-dr-window-seconds, StatusEffectEngine): 100% → 50% → 25% → immune. */
    static final double DR_WINDOW_SECONDS = 15;
    private static final double[] DR_FACTORS = {1.0, 0.5, 0.25, 0.0};
    private static final double MIN_CONTROL_SECONDS = 0.2;

    /** Fight setup. */
    public record Scenario(String id, int targets, double seconds) {
        public static final Scenario SINGLE = new Scenario("single", 1, 180);
        public static final Scenario AREA = new Scenario("area", 5, 180);
        /** Like {@link #AREA}, but basic attacks catch neighbours too, as in play. The class bands were set without that. */
        public static final Scenario GROUP = new Scenario("group", 5, 180);

        boolean sweeps() {
            return id.equals(GROUP.id);
        }

        public Scenario withSeconds(double s) {
            return new Scenario(id, targets, s);
        }
    }

    /**
     * Equipment of the character: average weapon damage before the family factor, main stat from gear and what else the
     * pieces give (implicit affixes; empty in the class bands, filled in by the full report).
     */
    public record Gear(double weaponAverage, double mainStat, Map<Stat, Double> extra) {

        public Gear(double weaponAverage, double mainStat) {
            this(weaponAverage, mainStat, Map.of());
        }

        public Gear with(Map<Stat, Double> extra) {
            return new Gear(weaponAverage, mainStat, extra);
        }

        /** Gear pieces assumed to carry the class's main-stat prefix (weapon, 4 armor, 2 jewels, relic). */
        public static final int MAIN_STAT_PIECES = 8;

        /**
         * Level-appropriate rare gear: item level = character level, average base roll, the main-stat prefix
         * at the middle of its highest available tier on every piece ({@code AffixRoller} rules).
         */
        public static Gear rare(int level, AffixDef mainPrefix) {
            double weapon = ItemBalance.weaponAverage(level, Rarity.RARE, 1.0);
            double per = 0;
            AffixTier t = mainPrefix == null ? null : mainPrefix.highestTier(level);
            if (t != null) per = (t.min() + t.max()) / 2 * ItemBalance.ascendedScale(level);
            return new Gear(weapon, per * MAIN_STAT_PIECES);
        }
    }

    /**
     * One character build.
     *
     * @param ranks   talent id → rank
     * @param attribute resonance attribute, null = none
     * @param bar     equipped skills (max 5) with their ranks, null = choose automatically
     */
    public record Build(ClassDef cls, WeaponFamily weapon, String spec, int level, Gear gear, Map<String, Integer> ranks,
                        Map<String, Integer> bar, Element attribute) {
        public Build(ClassDef cls, WeaponFamily weapon, String spec, int level, Gear gear, Map<String, Integer> ranks,
                     Map<String, Integer> bar) {
            this(cls, weapon, spec, level, gear, ranks, bar, null);
        }

        public Build with(Element attribute) {
            return new Build(cls, weapon, spec, level, gear, ranks, bar, attribute);
        }
    }

    /**
     * Simulation output.
     *
     * @param opening damage per second over the first ten seconds
     * @param party   what a party member standing by gains on average: shared damage buffs and marks on the target
     */
    public record Result(double dps, double seconds, Map<String, Double> bySource, Map<String, Integer> bar,
                         Map<String, Integer> casts, double opening, double party) {
    }

    private final Map<String, SkillDef> skills;
    private final Map<String, TalentNode> talents;
    private final Map<String, StatusEffectDef> statuses;

    public DpsSimulator(Map<String, SkillDef> skills, Map<String, TalentNode> talents, Map<String, StatusEffectDef> statuses) {
        this.skills = skills;
        this.talents = talents;
        this.statuses = statuses;
    }

    // ------------------------------------------------------------------ build helpers

    /** Skills a character of the build can use at its level: base skills, ultimate (50+) and spec skills. */
    public List<SkillDef> available(ClassDef c, String spec, int level) {
        List<SkillDef> out = new ArrayList<>();
        List<String> ids = new ArrayList<>(c.skills());
        if (c.ultimate() != null) ids.add(c.ultimate());
        SpecDef sp = spec == null ? null : c.specs().get(spec);
        if (sp != null && level >= ClassDef.SPEC_LEVEL) ids.addAll(sp.skills());
        for (String id : ids) {
            SkillDef d = skills.get(id);
            if (d != null && d.level() <= level) out.add(d);
        }
        return out;
    }

    /** Highest rank the level allows ({@code SkillProgression} rules with the default step of 8). */
    public static int maxRankAt(SkillDef d, int level) {
        int step = d.rankStep() > 0 ? d.rankStep() : 8;
        if (level < d.level()) return 0;
        return Math.min(5, 1 + (level - d.level()) / step);
    }

    /**
     * Picks the 5 skills with the highest sustained damage and spends the level's skill points on them
     * (costs 1,1,2,2,3; starting skills' first rank is free), best skill first.
     */
    public Map<String, Integer> autoBar(Build b, TalentModifiers mods) {
        List<SkillDef> avail = available(b.cls(), b.spec(), b.level());
        StatSheet sheet = sheet(b, mods);
        Map<SkillDef, Double> value = new HashMap<>();
        for (SkillDef d : avail) {
            int r = maxRankAt(d, b.level());
            double per = estimate(d, r, Scenario.SINGLE, mods) * mods.power(d.id(), d.tags());
            double cd = Math.max(busy(d, r), d.cooldown().at(r) * mods.cooldownFactor(d.id(), d.tags())
                    * (1 - Math.clamp(sheet.get(Stat.COOLDOWN_REDUCTION), 0, CDR_CAP)));
            value.put(d, per / Math.max(GCD, cd));
        }
        List<SkillDef> order = new ArrayList<>(avail);
        order.sort(Comparator.comparingDouble((SkillDef d) -> -value.get(d)).thenComparing(SkillDef::id));
        Map<String, Integer> bar = new LinkedHashMap<>();
        int points = Math.max(0, b.level() - 1) * Balance.SKILL_POINTS_PER_LEVEL;
        int[] cost = {1, 1, 2, 2, 3};
        for (SkillDef d : order) {
            if (bar.size() >= 5) break;
            if (value.get(d) <= 0) continue;
            boolean free = b.cls().startingSkills().contains(d.id());
            int r = 0;
            int max = maxRankAt(d, b.level());
            while (r < max) {
                int c = (r == 0 && free) ? 0 : cost[r];
                if (c > points) break;
                points -= c;
                r++;
            }
            if (r > 0) bar.put(d.id(), r);
        }
        return bar;
    }

    /** Compiled modifiers of a build (talents, spec passive, synergies whose skills are on the bar or learned). */
    public TalentModifiers modifiers(Build b, Map<String, Integer> learned) {
        List<TalentNode> syn = new ArrayList<>();
        for (TalentNode n : talents.values()) {
            if (!n.synergy() || !n.classId().equals(b.cls().id())) continue;
            boolean all = true;
            for (String s : n.skills()) if (learned.getOrDefault(s, 0) < 1) all = false;
            if (all) syn.add(n);
        }
        String spec = b.level() >= ClassDef.SPEC_LEVEL ? b.spec() : null;
        return TalentModifiers.compile(TalentService.entries(b.cls(), spec, b.ranks(), syn, talents), b.attribute());
    }

    /** Final stats: growth, all stat points in the main stat, gear main stat, weapon, talents. */
    public static StatSheet sheet(Build b, TalentModifiers mods) {
        StatAccumulator acc = new StatAccumulator();
        int L = b.level();
        for (Map.Entry<Stat, Double> e : b.cls().growth().entrySet()) acc.add(e.getKey(), e.getValue() * L);
        acc.add(b.cls().mainStat(), Balance.STAT_POINTS_PER_LEVEL * (L - 1) + b.gear().mainStat());
        double avg = b.gear().weaponAverage() * b.weapon().type().damageFactor();
        acc.add(Stat.WEAPON_DAMAGE_MIN, avg * (1 - Balance.WEAPON_SPREAD));
        acc.add(Stat.WEAPON_DAMAGE_MAX, avg * (1 + Balance.WEAPON_SPREAD));
        for (Map.Entry<Stat, Double> e : b.gear().extra().entrySet()) acc.add(e.getKey(), e.getValue());
        for (Map.Entry<Stat, Double> e : mods.stats().entrySet()) acc.add(e.getKey(), e.getValue());
        return StatService.finish(L, acc);
    }

    // ------------------------------------------------------------------ run

    public Result run(Build b, Scenario sc) {
        Map<String, Integer> learnedForSynergy = new HashMap<>();
        TalentModifiers pre = modifiers(b, Map.of());
        Map<String, Integer> bar = b.bar() != null ? b.bar() : autoBar(b, pre);
        // synergies follow learned skills: assume every available skill is learned once points allow (bar counts)
        for (SkillDef d : available(b.cls(), b.spec(), b.level())) learnedForSynergy.put(d.id(), 1);
        TalentModifiers mods = modifiers(b, learnedForSynergy);
        if (b.bar() == null) bar = autoBar(b, mods);
        return new Run(b, sc, mods, bar).simulate();
    }

    /** Rough damage of one cast in weapon-damage coefficients (priority and bar choice). Pure. */
    double estimate(SkillDef d, int rank, Scenario sc, TalentModifiers mods) {
        double sum = estimate(d.actions(), d, rank, sc, 1, d.delivery());
        sum += estimate(d.onCast(), d, rank, sc, 1, new Delivery.Instant());
        if (d.delivery() instanceof Delivery.Dash dash) sum += estimate(dash.pathActions(), d, rank, sc, Math.min(sc.targets(), 3), new Delivery.Instant());
        if (d.delivery() instanceof Delivery.Blink bl) sum += estimate(bl.departActions(), d, rank, sc, 1, new Delivery.Instant());
        double repeats = switch (d.delivery()) {
            case Delivery.Channel ch -> (int) Math.ceil(ch.duration().at(rank) * 20 / ch.interval());
            case Delivery.Projectile p -> p.volleys() * projectileHits(p, sc) * (1 + p.ramp() * (p.volleys() - 1) / 2) * (p.returns() ? 2 : 1);
            default -> 1;
        };
        return sum * repeats;
    }

    private double estimate(List<SkillAction> actions, SkillDef d, int rank, Scenario sc, int primaryHits, Delivery del) {
        double sum = 0;
        for (SkillAction a : actions) {
            switch (a) {
                case SkillAction.Damage dm -> sum += dm.coefficient().at(rank) * targets(dm.selector(), sc, primaryHits);
                case SkillAction.Status st -> {
                    StatusEffectDef def = statuses.get(st.effect());
                    if (def == null) break;
                    double dur = st.duration().at(rank) > 0 ? st.duration().at(rank) : def.durationTicks() / 20.0;
                    double p = st.chance().at(rank);
                    int stacks = st.stacksFrom() != null ? ESTIMATE_STACKS : st.stacks();
                    double base = switch (def.mechanic()) {
                        case BURN -> def.magnitude() * dur * Math.min(def.maxStacks(), stacks);
                        case BLEED -> def.magnitude() * dur * Math.min(def.maxStacks(), stacks) * BLEED_UPTIME;
                        case SHOCK -> def.magnitude() * Math.min(def.maxStacks(), stacks) * dur * 1.5;
                        case EMPOWER -> def.magnitude() * dur * 1.5;
                        default -> 0;
                    };
                    int n = def.harmful() ? targets(st.selector(), sc, primaryHits) : 1;
                    sum += base * p * n;
                }
                case SkillAction.Zone z -> {
                    int pulses = z.trigger() == SkillAction.Zone.Trigger.PULSE
                            ? (int) Math.ceil(z.duration().at(rank) * 20 / z.interval()) : Math.max(1, Math.min(z.maxTriggers(), 1));
                    sum += pulses * estimate(z.actions(), d, rank, sc, primaryHits, del);
                }
                case SkillAction.Delay dl -> sum += estimate(dl.actions(), d, rank, sc, primaryHits, del);
                case SkillAction.When w -> sum += ESTIMATE_WHEN * estimate(List.of(w.action()), d, rank, sc, primaryHits, del);
                case SkillAction.ScaleByStacks sb -> sum += (1 + sb.perStack() * Math.min(sb.max(), ESTIMATE_STACKS))
                        * estimate(List.of(sb.action()), d, rank, sc, primaryHits, del);
                case SkillAction.Guard g -> sum += Math.min(g.maxCounters(), g.duration().at(rank) * MOB_ATTACKS_PER_SECOND * sc.targets())
                        * estimate(g.counter(), d, rank, sc, 1, del);
                case SkillAction.Chain ch when ch.allies() -> sum += estimate(ch.actions(), d, rank, sc, 1, del);
                case SkillAction.Chain ch -> {
                    int hops = sc.targets() <= 1 ? 1 : Math.min(sc.targets(), (int) Math.round(ch.jumps().at(rank)));
                    double f = 0;
                    for (int i = 0; i < hops; i++) f += Math.pow(ch.falloff(), i);
                    sum += f * estimate(ch.actions(), d, rank, new Scenario(sc.id(), 1, sc.seconds()), 1, del);
                }
                case SkillAction.Dart dt -> sum += estimate(dt.actions(), d, rank, sc, 1, del);
                // the share of what else lands in the window: about one coefficient a second
                case SkillAction.Rewind rw -> sum += rw.share().at(rank) * rw.ticks() / 20.0 * 1.5 + estimate(rw.actions(), d, rank, sc, 1, del);
                case SkillAction.Hasten h -> sum += h.seconds().at(rank) * 0.5;
                default -> {
                }
            }
        }
        return sum;
    }

    /** Monsters an action hits in a scenario. */
    static int targets(Selector s, Scenario sc, int primaryHits) {
        return switch (s.target()) {
            case SELF -> 0;
            case PRIMARY -> Math.min(sc.targets(), Math.max(1, primaryHits));
            case AREA -> {
                if (sc.targets() <= 1) yield 1;
                int n = switch (s.shape()) {
                    case CIRCLE -> s.radius() >= 3 ? sc.targets() : s.radius() >= 2 ? 3 : 2;
                    case CONE -> s.angle() >= 90 ? 4 : 3;
                    case LINE -> s.width() >= 2.5 ? 4 : 3;
                };
                yield Math.min(Math.min(sc.targets(), s.max()), n);
            }
        };
    }

    /** Projectiles of one volley that land on the primary target (single) or distinct targets (area). */
    static int projectileHits(Delivery.Projectile p, Scenario sc) {
        if (sc.targets() <= 1) return p.spread() <= 8 ? p.count() : 1;
        return Math.min(sc.targets(), p.count());
    }

    /** Busy time of a cast in seconds (cast time, channel, dash or leap). */
    static double busy(SkillDef d, int rank) {
        double t = d.castTime().at(rank);
        return switch (d.delivery()) {
            case Delivery.Channel ch -> t + ch.duration().at(rank);
            case Delivery.Dash dash -> t + dash.ticks() / 20.0;
            case Delivery.Leap l -> t + l.ticks() / 20.0;
            default -> t;
        };
    }

    // ------------------------------------------------------------------ simulation state

    /** How long a lone target takes to turn round after a flanking step. */
    static final double BEHIND_SECONDS = 1.0;

    private final class Run implements Condition.View {
        final Build b;
        final Scenario sc;
        final TalentModifiers mods;
        final Map<String, Integer> bar;
        final StatSheet sheet;
        final double armor;
        final double resist;
        final double distance;
        double t;
        double mana;
        double busyUntil;
        double gcdUntil;
        double basicReady;
        int basics;
        double total;
        /** Damage taken so far by the first target alone. */
        double onOne;
        final Map<String, Double> ready = new HashMap<>();
        final Map<String, Double> bySource = new LinkedHashMap<>();
        final Map<String, Integer> casts = new LinkedHashMap<>();
        final Map<String, Double> value = new HashMap<>();
        final Map<String, Effect> target = new HashMap<>();
        final Map<String, Double> self = new HashMap<>();
        final Map<String, Integer> selfCount = new HashMap<>();
        final Set<String> shared = new java.util.HashSet<>();
        /** Buffs handed to the allies alone: when each runs out and how many stacks it holds. */
        final Map<String, double[]> given = new HashMap<>();
        boolean songToAllies;
        int drLevel;
        double drResetAt;
        String prevSkill;
        String castPrev;
        final Map<String, Double> marks = new HashMap<>();
        final Map<String, Double> icd = new HashMap<>();
        final Map<String, Double> dither = new HashMap<>();
        final PriorityQueue<Event> events = new PriorityQueue<>(Comparator.comparingDouble(Event::at).thenComparingLong(Event::seq));
        long seq;
        double effectReady;
        double behindUntil = -1;
        double burstReady;
        /** Set while the attribute itself deals damage: no talents, no effects of its own. */
        boolean raw;

        Run(Build b, Scenario sc, TalentModifiers mods, Map<String, Integer> bar) {
            this.b = b;
            this.sc = sc;
            this.mods = mods;
            this.bar = bar;
            this.sheet = sheet(b, mods);
            this.armor = Balance.mobArmor(b.level(), 1);
            this.resist = Balance.resistMatching(armor, b.level());
            this.distance = switch (b.weapon().basic()) {
                case MELEE -> 3;
                case SWING -> b.weapon().swingAttack().tip() != null
                        ? (b.weapon().swingAttack().tip().from() + b.weapon().swingAttack().reach()) / 2
                        : b.weapon().swingAttack().reach() * 0.7;
                default -> 12;
            };
            this.mana = sheet.get(Stat.MAX_MANA);
            for (Map.Entry<String, Integer> e : bar.entrySet()) {
                SkillDef d = skills.get(e.getKey());
                if (d != null) d = Attribute.convert(d.forFamily(b.weapon().type()), b.attribute(), null);
                if (d == null) continue;
                double per = estimate(d, e.getValue(), sc, mods) * mods.power(d.id(), d.tags());
                value.put(d.id(), per / Math.max(GCD, busy(d, e.getValue())));
            }
        }

        Result simulate() {
            int steps = (int) Math.round(sc.seconds() / TICK);
            double regen = sheet.get(Stat.MANA_REGEN);
            double maxMana = sheet.get(Stat.MAX_MANA);
            double opening = 0, party = 0;
            for (int i = 0; i < steps; i++) {
                t = i * TICK;
                if (t <= OPENING_SECONDS) opening = total;
                party += (1 + sharedEmpower()) * (1 + taken()) - 1;
                while (!events.isEmpty() && events.peek().at() <= t + 1e-9) events.poll().run().run();
                tickStatuses();
                mana = Math.min(maxMana, mana + regen * TICK);
                if (t + 1e-9 >= busyUntil) {
                    if (t + 1e-9 >= gcdUntil) castBest();
                    if (t + 1e-9 >= busyUntil && t + 1e-9 >= basicReady) basic();
                }
            }
            double dps = total / sc.seconds();
            return new Result(dps, sc.seconds(), bySource, bar, casts, opening / OPENING_SECONDS, party / steps);
        }

        void castBest() {
            SkillDef best = null;
            int bestRank = 0;
            double bestValue = 0;
            for (Map.Entry<String, Integer> e : bar.entrySet()) {
                SkillDef d = skills.get(e.getKey());
                if (d != null) d = Attribute.convert(d.forFamily(b.weapon().type()), b.attribute(), null);
                if (d == null) continue;
                int r = e.getValue();
                if (t + 1e-9 < ready.getOrDefault(d.id(), 0.0)) continue;
                double cost = Math.max(0, d.cost().at(r)) * mods.costFactor(d.id(), d.tags());
                if (mana + 1e-9 < cost) continue;
                double v = value.getOrDefault(d.id(), 0.0);
                if (v > bestValue) {
                    bestValue = v;
                    best = d;
                    bestRank = r;
                }
            }
            if (best == null) return;
            SkillDef d = best;
            int r = bestRank;
            double castTime = d.castTime().at(r);
            double fireAt = t + castTime;
            busyUntil = t + busy(d, r);
            gcdUntil = Math.max(t + castTime, t) + GCD;
            double cost = Math.max(0, d.cost().at(r)) * mods.costFactor(d.id(), d.tags());
            mana -= cost;
            double cd = d.cooldown().at(r) * mods.cooldownFactor(d.id(), d.tags())
                    * (1 - Math.clamp(sheet.get(Stat.COOLDOWN_REDUCTION), 0, CDR_CAP));
            ready.put(d.id(), fireAt + cd);
            casts.merge(d.id(), 1, Integer::sum);
            castPrev = prevSkill;
            prevSkill = d.id();
            double power = mods.power(d.id(), d.tags());
            if (castTime > 0) at(fireAt, () -> deliver(d, r, power));
            else deliver(d, r, power);
        }

        void deliver(SkillDef d, int r, double power) {
            run(d.onCast(), d, r, power, 1);
            switch (d.delivery()) {
                case Delivery.Instant i -> run(d.actions(), d, r, power, 1);
                case Delivery.Projectile p -> {
                    double travel = Math.min(1.5, distance / (p.speed() * 20));
                    int hits = projectileHits(p, sc);
                    for (int v = 0; v < p.volleys(); v++) {
                        double when = t + v * p.volleyInterval() / 20.0 + travel;
                        double grown = power * (1 + p.ramp() * v);
                        for (int pass = 0; pass < (p.returns() ? 2 : 1); pass++) at(when + pass * 0.5, () -> {
                            for (int k = 0; k < hits; k++) {
                                int pierced = p.detonate() ? 1 : p.pierce() < 0 ? sc.targets() : Math.min(sc.targets(), 1 + p.pierce());
                                if (sc.targets() > 1 && hits > 1) pierced = 1;
                                for (int j = 0; j < pierced; j++) run(d.actions(), d, r, grown, 1);
                            }
                        });
                    }
                }
                case Delivery.Channel ch -> {
                    int pulses = (int) Math.ceil(ch.duration().at(r) * 20 / ch.interval());
                    for (int k = 0; k < pulses; k++) at(t + k * ch.interval() / 20.0, () -> run(d.actions(), d, r, power, 1));
                }
                case Delivery.Dash dash -> {
                    run(dash.pathActions(), d, r, power, Math.min(sc.targets(), 3));
                    at(t + dash.ticks() / 20.0, () -> run(d.actions(), d, r, power, 1));
                }
                case Delivery.Leap l -> at(t + l.ticks() / 20.0, () -> run(d.actions(), d, r, power, 1));
                case Delivery.Flank fl -> {
                    behindUntil = t + BEHIND_SECONDS;
                    run(d.actions(), d, r, power, 1);
                }
                case Delivery.Blink bl -> {
                    run(bl.departActions(), d, r, power, 1);
                    run(d.actions(), d, r, power, 1);
                }
            }
        }

        void run(List<SkillAction> actions, SkillDef d, int r, double power, int primaryHits) {
            for (SkillAction a : actions) {
                switch (a) {
                    case SkillAction.Damage dm -> {
                        int n = targets(dm.selector(), sc, primaryHits);
                        if (n <= 0) continue;
                        double coef = dm.coefficient().at(r) * power;
                        HitFilter.Kind kind = dm.dot() ? HitFilter.Kind.DOT : HitFilter.Kind.SKILL;
                        boolean canCrit = dm.canCrit() != null ? dm.canCrit() : !dm.dot();
                        damage(d.id(), d.tags(), kind, dm.element(), coef, canCrit, dm.selector().isArea(), n, dm.ignoreArmor());
                        mark(d.id());
                    }
                    case SkillAction.Status st -> {
                        StatusEffectDef def = statuses.get(st.effect());
                        if (def == null) continue;
                        if (!dithered(d.id() + "/" + st.effect(), st.chance().at(r))) continue;
                        double dur = st.duration().at(r) > 0 ? st.duration().at(r) : def.durationTicks() / 20.0;
                        int stacks = st.stacks();
                        if (st.stacksFrom() != null) {
                            stacks = st.stacksFrom().ofCaster() ? selfStacks(st.stacksFrom().effect()) : stacks(st.stacksFrom().effect());
                            if (stacks <= 0) continue;
                        }
                        if (def.harmful()) {
                            int n = targets(st.selector(), sc, primaryHits);
                            if (n <= 0) continue;
                            applyTarget(def, dur, stacks, n, d.id());
                            mark(d.id());
                        } else if (selfReceives(st.selector())) {
                            if (st.selector().isArea() || songToAllies) shared.add(def.id());
                            addSelf(def, dur, stacks);
                        } else if (st.selector().isArea()) {
                            double[] g = given.computeIfAbsent(def.id(), k -> new double[2]);
                            g[1] = Math.min(Math.max(1, def.maxStacks()), (g[0] > t ? g[1] : 0) + Math.max(1, stacks));
                            double cap = def.maxDurationTicks() > 0 ? def.maxDurationTicks() / 20.0 : Double.MAX_VALUE;
                            g[0] = Math.max(g[0], t + Math.min(cap, dur));
                        }
                    }
                    case SkillAction.RestoreMana m -> mana = Math.min(sheet.get(Stat.MAX_MANA),
                            mana + m.flat().at(r) + sheet.get(Stat.MAX_MANA) * m.percent().at(r));
                    case SkillAction.Zone z -> {
                        if (z.trigger() == SkillAction.Zone.Trigger.PULSE) {
                            int pulses = (int) Math.ceil(z.duration().at(r) * 20 / z.interval());
                            for (int k = 0; k < pulses; k++) at(t + k * z.interval() / 20.0, () -> run(z.actions(), d, r, power, primaryHits));
                        } else {
                            at(t + Math.max(z.armTicks(), 10) / 20.0, () -> run(z.actions(), d, r, power, primaryHits));
                        }
                    }
                    case SkillAction.Delay dl -> at(t + dl.ticks() / 20.0, () -> run(dl.actions(), d, r, power, primaryHits));
                    case SkillAction.When w -> {
                        if (holds(w.condition(), d)) run(List.of(w.action()), d, r, power, primaryHits);
                    }
                    case SkillAction.ScaleByStacks sb -> {
                        int st = sb.ofCaster() ? selfStacks(sb.effect()) : stacks(sb.effect());
                        run(List.of(sb.action()), d, r, power * (1 + sb.perStack() * Math.clamp(st, 0, Math.max(0, sb.max()))), primaryHits);
                    }
                    case SkillAction.RemoveStatus rs -> {
                        if (rs.selector().target() == Selector.Target.SELF) {
                            if (rs.stacks() <= 0 || selfStacks(rs.effect()) <= rs.stacks()) { self.remove(rs.effect()); selfCount.remove(rs.effect()); }
                            else selfCount.merge(rs.effect(), -rs.stacks(), Integer::sum);
                        } else {
                            Effect e = target.get(rs.effect());
                            if (e != null) { if (rs.stacks() <= 0 || e.stacks <= rs.stacks()) target.remove(rs.effect()); else e.stacks -= rs.stacks(); }
                        }
                    }
                    case SkillAction.Guard g -> {
                        double n = guardCounters(g, r);
                        for (int k = 0; k < Math.ceil(n - 1e-9); k++) {
                            double share = Math.min(1, n - k);
                            at(t + 0.4 * (k + 1), () -> run(g.counter(), d, r, power * share, 1));
                        }
                    }
                    case SkillAction.Chain ch when ch.allies() -> {
                        songToAllies = true;
                        run(ch.actions(), d, r, power, 1);
                        songToAllies = false;
                    }
                    case SkillAction.Chain ch -> {
                        int hops = sc.targets() <= 1 ? 1 : Math.min(sc.targets(), (int) Math.round(ch.jumps().at(r)));
                        for (int k = 0; k < hops; k++) {
                            double p = power * Math.pow(ch.falloff(), k);
                            double when = t + k * ch.jumpDelay() / 20.0;
                            if (k == 0) run(ch.actions(), d, r, p, 1);
                            else at(when, () -> run(ch.actions(), d, r, p, 1));
                        }
                    }
                    case SkillAction.Dart dt -> run(dt.actions(), d, r, power, 1);
                    case SkillAction.Hasten h -> ready.replaceAll((id, when) -> id.equals(d.id()) ? when : Math.max(t, when - h.seconds().at(r)));
                    case SkillAction.Rewind rw -> {
                        double before = onOne;
                        at(t + rw.ticks() / 20.0, () -> {
                            double back = (onOne - before) * rw.share().at(r);
                            total += back;
                            bySource.merge(d.id(), back, Double::sum);
                            run(rw.actions(), d, r, power, 1);
                        });
                    }
                    default -> {
                    }
                }
            }
        }

        void basic() {
            WeaponFamily w = b.weapon();
            Element own = b.attribute() == null ? Element.PHYSICAL : b.attribute();
            double as = Math.clamp(sheet.get(Stat.ATTACK_SPEED_PERCENT), -0.5, 1.0);
            gg.resona.clazz.model.SpecDef spec = b.spec() == null ? null : b.cls().specs().get(b.spec());
            BasicGrowth.Tier tier = BasicGrowth.of(spec, b.level());
            double grown = 1 + tier.damage();
            switch (w.basic()) {
                case MELEE -> {
                    double haste = selfStacks("haste") > 0 ? statusMagnitude("haste") : 0;
                    double swing = w.swing() > 0 ? w.swing() : 0.25;
                    basicReady = t + swing / (1 + Math.min(1.0, as + haste));
                    damage(null, Set.of(), HitFilter.Kind.BASIC, own, grown, true, false, 1, false);
                }
                case BOW -> {
                    basicReady = t + BOW_DRAW;
                    damage(null, Set.of(), HitFilter.Kind.BASIC, own, grown, true, false, 1, false);
                }
                case BOLT -> {
                    WeaponFamily.Bolt bolt = w.bolt();
                    basicReady = t + Math.max(BOLT_MIN, bolt.cooldown() / (1 + as));
                    damage(null, Set.of(), HitFilter.Kind.BASIC, b.attribute() == null ? bolt.element() : own, grown * bolt.coefficient() * (bolt.returns() ? 2 : 1),
                            true, false, !sc.sweeps() ? 1 : bolt.pierce() < 0 ? Math.min(sc.targets(), 3) : Math.min(sc.targets(), 1 + bolt.pierce()), false);
                }
                case SWING -> {
                    // single target at the best distance (whip tip); combo bonus averaged over the chain
                    WeaponFamily.Swing sw = w.swingAttack();
                    basicReady = t + Math.max(BOLT_MIN, sw.cooldown() / (1 + as));
                    double coef = sw.tip() != null ? sw.tip().coefficient() : sw.coefficient();
                    coef *= sw.meanStrikeFactor();
                    if (sw.combo() != null) {
                        double comboCoef = Double.isNaN(sw.combo().coefficient()) ? coef : sw.combo().coefficient();
                        double bolt = sw.combo().bolt() == null ? 0 : sw.combo().bolt().coefficient();
                        coef = (coef * (sw.combo().every() - 1) + comboCoef + bolt) / sw.combo().every();
                    }
                    damage(null, Set.of(), HitFilter.Kind.BASIC, own, grown * coef, true, false, 1, false);
                    // a sweeping weapon also catches the neighbours, for a share
                    int others = !sc.sweeps() ? 0 : Math.min(sc.targets(), Math.min(sw.maxTargets(), sw.angle() >= 90 ? 4 : 3)) - 1;
                    if (others > 0 && sw.secondaryFactor() > 0) damage(null, Set.of(), HitFilter.Kind.BASIC, own,
                            grown * coef * sw.secondaryFactor(), true, false, others, false);
                }
            }
            if (tier.step() > 0 && ++basics % BasicGrowth.FINISHER_EVERY == 0) {
                var f = spec.basic();
                boolean area = f.radius() > 0;
                damage(null, Set.of(), HitFilter.Kind.BASIC, b.attribute() == null ? f.element() : own, grown * f.coefficient() * tier.finisherPower(), true, area,
                        area ? sc.targets() : 1, false);
            }
        }

        /** Expected damage of a hit on {@code n} targets (representative target state). */
        void damage(String skill, Set<String> tags, HitFilter.Kind kind, Element el, double coef, boolean canCrit, boolean area,
                    int n, boolean ignoreArmor) {
            double weapon = (sheet.get(Stat.WEAPON_DAMAGE_MIN) + sheet.get(Stat.WEAPON_DAMAGE_MAX)) / 2;
            double main = Balance.mainStatMultiplier(sheet.get(b.cls().mainStat()));
            double amp = sheet.get(Stat.DAMAGE_PERCENT);
            amp += sheet.get(Stat.WEAPON_DAMAGE_PERCENT) + gg.resona.combat.engine.DamageFormula.elementBonus(sheet, el);
            if (kind == HitFilter.Kind.SKILL) amp += sheet.get(Stat.SKILL_DAMAGE_PERCENT);
            double ampMult = Math.max(0.1, 1 + amp);
            double mitigation = 0;
            if (!ignoreArmor) {
                double pen = Math.clamp(sheet.get(Stat.ARMOR_PENETRATION), 0, 1);
                mitigation = el == Element.PHYSICAL ? Balance.armorReduction(armor * (1 - pen), b.level())
                        : Balance.resistReduction(resist * (1 - pen), b.level());
            }
            TalentModifiers.Hit hit = new TalentModifiers.Hit(skill, tags, kind, el, area);
            double talent = raw ? 1 : mods.damage(hit, this);
            Element carried = b.level() >= ClassDef.SPEC_LEVEL && !raw ? Attribute.carried(b.attribute(), el) : null;
            if (carried != null) talent *= 1 + Attribute.bonus(el, this::stacks, kind == HitFilter.Kind.DOT, mods.attributePower(),
                    b.attribute() != null);
            double critMult = 1;
            double cc = 0;
            if (canCrit && kind != HitFilter.Kind.DOT) {
                cc = Math.clamp(sheet.get(Stat.CRIT_CHANCE), 0, 1);
                double cd = Math.max(1, sheet.get(Stat.CRIT_DAMAGE));
                double bonus = raw ? 0 : mods.critBonus(hit, this);
                critMult = 1 + cc * (cd + bonus - 1);
            }
            double dealt = 1 + selfEmpower();
            double taken = 1 + taken();
            double amount = weapon * coef * main * ampMult * critMult * (1 - mitigation) * dealt * taken * talent;
            double sum = amount * n;
            total += sum;
            onOne += amount;
            String src = skill == null ? "basic" : kind == HitFilter.Kind.DOT ? skill + ":dot" : skill;
            bySource.merge(src, sum, Double::sum);
            if (raw) return;
            for (int k = 0; k < n; k++) triggers(hit, cc);
            if (carried != null && kind != HitFilter.Kind.DOT) attributeHit(el);
        }

        /** The attribute's own effect ({@code AttributeListener}); mana counts, the ward does not. */
        void attributeHit(Element el) {
            Attribute.Effect fx = Attribute.effect(el);
            if (mods.attributeBurst() > 0 && t + 1e-9 >= burstReady && Attribute.full(el, this::stacks)) {
                burstReady = t + Attribute.BURST_COOLDOWN;
                strike(el, mods.attributeBurst(), sc.targets());
            }
            if (t + 1e-9 < effectReady) return;
            effectReady = t + fx.cooldown();
            StatusEffectDef def = statuses.get(fx.status());
            if (def != null) applyTarget(def, fx.seconds(), 1, 1, null);
            double strength = 1 + mods.attributePower();
            if (fx.arc() > 0) {
                int others = Math.min(sc.targets() - 1, fx.arcs());
                strike(el, fx.arc() * strength * (others > 0 ? 1 : 0.5), Math.max(1, others));
            }
            mana = Math.min(sheet.get(Stat.MAX_MANA), mana + sheet.get(Stat.MAX_MANA) * fx.mana() * strength);
        }

        void strike(Element el, double coef, int n) {
            raw = true;
            try {
                damage(null, Set.of(), HitFilter.Kind.BASIC, el, coef, true, n > 1, n, false);
            } finally {
                raw = false;
            }
        }

        void triggers(TalentModifiers.Hit hit, double critChance) {
            for (TalentModifiers.Armed a : mods.triggers()) {
                TalentEffect.Trigger tr = a.trigger();
                if (hit.kind() == HitFilter.Kind.DOT && !tr.filter().kinds().contains(HitFilter.Kind.DOT)) continue;
                if (!tr.filter().matchesHit(hit.skill(), hit.tags(), hit.kind(), hit.element(), hit.area())) continue;
                if (!tr.when().test(this)) continue;
                if (tr.on() == TalentEffect.On.KILL) continue;
                if (t + 1e-9 < icd.getOrDefault(a.id(), 0.0)) continue;
                double p = a.chance() * (tr.on() == TalentEffect.On.CRIT ? critChance : 1);
                if (!dithered("trigger/" + a.id(), p)) continue;
                if (tr.cooldown() > 0) icd.put(a.id(), t + tr.cooldown());
                switch (tr.outcome()) {
                    case TalentEffect.Mana m -> mana = Math.min(sheet.get(Stat.MAX_MANA), mana + a.value());
                    case TalentEffect.Refund f -> {
                        for (String s : f.skills()) ready.computeIfPresent(s, (k, v) -> Math.max(t, v - a.value()));
                    }
                    case TalentEffect.Apply ap -> {
                        StatusEffectDef def = statuses.get(Attribute.STATUS.equals(ap.effect()) ? Attribute.status(hit.element()) : ap.effect());
                        if (def == null) break;
                        double dur = ap.seconds() > 0 ? ap.seconds() : def.durationTicks() / 20.0;
                        if (ap.self()) addSelf(def, dur, ap.stacks());
                        else applyTarget(def, dur, ap.stacks(), 1, hit.skill());
                    }
                    case TalentEffect.Consume c -> target.remove(c.effect());
                    case TalentEffect.Heal h -> {
                    }
                }
            }
        }

        void applyTarget(StatusEffectDef def, double dur, int stacks, int n, String skill) {
            Effect e = target.get(def.id());
            double cap = def.maxDurationTicks() > 0 ? def.maxDurationTicks() / 20.0 : Double.MAX_VALUE;
            if (def.mechanic().diminished()) {
                // the target shares one window for stun, freeze and bind, like the live engine
                if (t >= drResetAt) drLevel = 0;
                dur = Math.floor(Math.min(cap, dur) * 20 * DR_FACTORS[Math.min(drLevel, DR_FACTORS.length - 1)]) / 20.0;
                if (dur < MIN_CONTROL_SECONDS) return;
                drLevel++;
                drResetAt = t + DR_WINDOW_SECONDS;
            }
            if (e == null || e.until <= t) {
                e = new Effect(def, Math.min(def.maxStacks(), Math.max(1, stacks)), t + Math.min(cap, dur), t + def.tickInterval() / 20.0,
                        n, skill);
                target.put(def.id(), e);
            } else {
                e.stacks = Math.min(def.maxStacks(), e.stacks + Math.max(1, stacks));
                switch (def.refresh()) {
                    case REFRESH -> e.until = Math.max(e.until, t + Math.min(cap, dur));
                    case EXTEND -> e.until = Math.min(t + cap, e.until + dur);
                    case KEEP -> {
                    }
                }
                e.count = Math.max(e.count, n);
                if (skill != null) e.skill = skill;
            }
            if (def.convertAt() > 0 && e.stacks >= def.convertAt() && def.convertInto() != null) {
                target.remove(def.id());
                StatusEffectDef into = statuses.get(def.convertInto());
                if (into != null) applyTarget(into, def.convertDurationTicks() / 20.0, 1, n, skill);
            }
        }

        void tickStatuses() {
            if (target.isEmpty()) return;
            List<Effect> list = new ArrayList<>(target.values());
            for (Effect e : list) {
                if (e.until <= t) {
                    target.remove(e.def.id());
                    continue;
                }
                if (t + 1e-9 < e.nextTick) continue;
                double seconds = e.def.tickInterval() / 20.0;
                e.nextTick = t + seconds;
                StatusMechanic m = e.def.mechanic();
                if (m == StatusMechanic.BURN || m == StatusMechanic.BLEED) {
                    double uptime = m == StatusMechanic.BLEED ? BLEED_UPTIME : 1;
                    damage(e.skill, e.skill == null ? Set.of() : tagsOf(e.skill), HitFilter.Kind.DOT, e.def.element(),
                            e.def.magnitude() * seconds * e.stacks * uptime, false, e.count > 1, e.count, false);
                }
            }
        }

        Set<String> tagsOf(String skill) {
            SkillDef d = skills.get(skill);
            return d == null ? Set.of() : d.tags();
        }

        void mark(String skill) {
            if (mods.markSkills().contains(skill)) marks.put(skill, t);
        }

        boolean dithered(String key, double p) {
            if (p >= 1) return true;
            if (p <= 0) return false;
            double acc = dither.getOrDefault(key, 0.0) + p;
            if (acc >= 1) {
                dither.put(key, acc - 1);
                return true;
            }
            dither.put(key, acc);
            return false;
        }

        void at(double when, Runnable r) {
            events.add(new Event(when, seq++, r));
        }

        int stacks(String status) {
            Effect e = target.get(status);
            if (e != null && e.until > t) return e.stacks;
            StatusEffectDef def = statuses.get(status);
            if (def == null || def.convertAt() <= 0 || def.convertInto() == null) return 0;
            Effect full = target.get(def.convertInto());
            return full != null && full.until > t ? def.convertAt() : 0;
        }

        boolean selfReceives(Selector s) {
            return switch (s.target()) {
                case SELF -> true;
                case PRIMARY -> s.includeSelf();
                case AREA -> s.includeSelf() && s.who() != Selector.Who.ENEMIES;
            };
        }

        void addSelf(StatusEffectDef def, double dur, int stacks) {
            boolean active = self.getOrDefault(def.id(), 0.0) > t;
            int now = active ? selfCount.getOrDefault(def.id(), 1) : 0;
            selfCount.put(def.id(), Math.min(Math.max(1, def.maxStacks()), now + Math.max(1, stacks)));
            double cap = def.maxDurationTicks() > 0 ? def.maxDurationTicks() / 20.0 : Double.MAX_VALUE;
            self.merge(def.id(), t + Math.min(cap, dur), Math::max);
        }

        /** Extra damage the target takes from anyone. */
        double taken() {
            return statusMagnitude("shock") * stacks("shock") + statusMagnitude("brand") * stacks("brand");
        }

        /** The part of the damage buffs that allies around the character get too. */
        double sharedEmpower() {
            double sum = 0;
            for (String id : shared) {
                StatusEffectDef d = statuses.get(id);
                if (d != null && d.mechanic() == StatusMechanic.EMPOWER) sum += d.magnitude() * selfStacks(id);
            }
            for (Map.Entry<String, double[]> e : given.entrySet()) {
                StatusEffectDef d = statuses.get(e.getKey());
                if (d != null && d.mechanic() == StatusMechanic.EMPOWER && e.getValue()[0] > t) sum += d.magnitude() * e.getValue()[1];
            }
            return sum;
        }

        double selfEmpower() {
            double sum = 0;
            for (Map.Entry<String, Double> e : self.entrySet()) {
                if (e.getValue() <= t) continue;
                StatusEffectDef d = statuses.get(e.getKey());
                if (d != null && d.mechanic() == StatusMechanic.EMPOWER) sum += d.magnitude() * selfStacks(e.getKey());
            }
            return sum;
        }

        boolean holds(SkillAction.Condition c, SkillDef d) {
            return switch (c) {
                case SkillAction.Condition.HasStatus hs -> (hs.ofCaster() ? selfStacks(hs.effect()) : stacks(hs.effect())) >= hs.minStacks();
                case SkillAction.Condition.PreviousSkill ps -> ((castPrev != null && castPrev.equals(d.id())) == ps.same());
                case SkillAction.Condition.CasterWithin cw -> true;
                case SkillAction.Condition.Behind b -> t <= behindUntil;
            };
        }

        /** Expected counters of a guard: monster hits during the stance, capped (fraction = partial chance). */
        double guardCounters(SkillAction.Guard g, int r) {
            return Math.min(g.maxCounters(), g.duration().at(r) * MOB_ATTACKS_PER_SECOND * sc.targets());
        }

        int selfStacks(String status) {
            Double until = self.get(status);
            if (until != null && until > t) return selfCount.getOrDefault(status, 1);
            return until != null && until > t ? 1 : 0;
        }

        double statusMagnitude(String status) {
            StatusEffectDef d = statuses.get(status);
            return d == null ? 0 : d.magnitude();
        }

        // ------------------------------------------------------------------ Condition.View

        @Override
        public int targetStacks(String status) {
            return Attribute.stacks(status, b.attribute(), this::stacks);
        }

        @Override
        public double targetHealthFraction() {
            return Math.clamp(1 - t / sc.seconds(), 0, 1);
        }

        @Override
        public boolean targetElite() {
            return false;
        }

        @Override
        public boolean marked(String skill, double seconds) {
            Double at = marks.get(skill);
            return at != null && t - at <= seconds;
        }

        @Override
        public double distance() {
            return distance;
        }

        @Override
        public boolean blades() {
            return b.weapon().type() == gg.resona.item.model.WeaponType.DAGGERS;
        }

        @Override
        public boolean selfHas(String status) {
            return selfStacks(status) > 0;
        }

        @Override
        public double selfHealthFraction() {
            return 1;
        }
    }

    private static final class Effect {
        final StatusEffectDef def;
        int stacks;
        double until;
        double nextTick;
        int count;
        String skill;

        Effect(StatusEffectDef def, int stacks, double until, double nextTick, int count, String skill) {
            this.def = def;
            this.stacks = stacks;
            this.until = until;
            this.nextTick = nextTick;
            this.count = count;
            this.skill = skill;
        }
    }

    private record Event(double at, long seq, Runnable run) {
    }
}
