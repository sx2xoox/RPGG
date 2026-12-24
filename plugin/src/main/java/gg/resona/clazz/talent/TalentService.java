package gg.resona.clazz.talent;

import gg.resona.ResonaPlugin;
import gg.resona.clazz.ClassService;
import gg.resona.clazz.data.ClassKeys;
import gg.resona.clazz.data.SkillData;
import gg.resona.clazz.data.TalentData;
import gg.resona.clazz.engine.SkillEngine;
import gg.resona.clazz.engine.SkillModifiers;
import gg.resona.clazz.engine.SkillProgression;
import gg.resona.clazz.model.ClassDef;
import gg.resona.clazz.model.SpecDef;
import gg.resona.clazz.skill.SkillDef;
import gg.resona.core.content.ContentRegistry;
import gg.resona.core.event.Activity;
import gg.resona.core.event.RpgActivityEvent;
import gg.resona.core.text.Messages;
import gg.resona.core.economy.Currency;
import gg.resona.core.economy.WalletService;
import gg.resona.profile.PlayerSession;
import gg.resona.stat.Stat;
import gg.resona.stat.StatAccumulator;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Talent trees of the active character: points, learning, resets, and the compiled modifiers (talents +
 * specialization passive + active synergies) used by the skill engine, the stat pipeline and the combat
 * hooks. Main thread only. Published by the class module.
 */
public final class TalentService {

    /** Result of a talent reset. */
    public enum ResetResult { OK, NOTHING_TO_RESET, NOT_ENOUGH_GOLD }

    /** Reset pricing from {@code modules/clazz.yml} → {@code talents.reset}. */
    public record ResetPricing(long goldPerLevel, int maxMultiplier) {
    }

    private static final PlayerSession.Attachment<Cache> CACHE = new PlayerSession.Attachment<>("clazz.talent_cache", Cache.class);

    /** Compiled modifiers of one character and what they were built from. */
    private static final class Cache {
        final long version;
        final String spec;
        final long synergyMask;
        final TalentModifiers mods;
        final gg.resona.combat.Element attribute;

        Cache(long version, String spec, long synergyMask, gg.resona.combat.Element attribute, TalentModifiers mods) {
            this.attribute = attribute;
            this.version = version;
            this.spec = spec;
            this.synergyMask = synergyMask;
            this.mods = mods;
        }
    }

    private final ResonaPlugin plugin;
    private final ContentRegistry<TalentNode> registry;
    private final ClassService classes;
    private final SkillEngine engine;
    private final MarkTracker marks = new MarkTracker();
    private TalentGraph.Rules rules;
    private ResetPricing pricing;
    /** Bumped on content reloads and config changes: every cache is stale. */
    private long version = 1;
    private Map<String, List<TalentNode>> byClass = Map.of();

    public TalentService(ResonaPlugin plugin, ContentRegistry<TalentNode> registry, ClassService classes, SkillEngine engine,
                         TalentGraph.Rules rules, ResetPricing pricing) {
        this.plugin = plugin;
        this.registry = registry;
        this.classes = classes;
        this.engine = engine;
        this.rules = rules;
        this.pricing = pricing;
    }

    public void configure(TalentGraph.Rules rules, ResetPricing pricing) {
        this.rules = rules;
        this.pricing = pricing;
        version++;
    }

    public TalentGraph.Rules rules() {
        return rules;
    }

    /** Content reloaded: rebuild the per-class index and drop every compiled cache. */
    public void contentReloaded() {
        Map<String, List<TalentNode>> idx = new HashMap<>();
        for (TalentNode n : registry.all()) idx.computeIfAbsent(n.classId(), k -> new ArrayList<>()).add(n);
        Comparator<TalentNode> order = Comparator.comparingInt(TalentNode::tier).thenComparingInt(TalentNode::column)
                .thenComparing(TalentNode::id);
        for (List<TalentNode> l : idx.values()) l.sort(order);
        Map<String, List<TalentNode>> frozen = new HashMap<>();
        idx.forEach((k, v) -> frozen.put(k, List.copyOf(v)));
        byClass = frozen;
        version++;
    }

    public MarkTracker marks() {
        return marks;
    }

    // ------------------------------------------------------------------ definitions

    /** Every loaded talent node. */
    public java.util.Collection<TalentNode> all() {
        return registry.all();
    }

    public Optional<TalentNode> find(String id) {
        return id == null ? Optional.empty() : registry.find(id);
    }

    public List<TalentNode> classTree(String classId) {
        List<TalentNode> out = new ArrayList<>();
        for (TalentNode n : byClass.getOrDefault(classId, List.of())) if (n.isClassNode()) out.add(n);
        return out;
    }

    public List<TalentNode> specTree(String classId, String spec) {
        List<TalentNode> out = new ArrayList<>();
        for (TalentNode n : byClass.getOrDefault(classId, List.of())) if (n.isSpecNode() && n.spec().equals(spec)) out.add(n);
        return out;
    }

    public List<TalentNode> synergies(String classId) {
        List<TalentNode> out = new ArrayList<>();
        for (TalentNode n : byClass.getOrDefault(classId, List.of())) if (n.synergy()) out.add(n);
        return out;
    }

    // ------------------------------------------------------------------ points

    public static TalentData data(PlayerSession s) {
        return s.character().get(ClassKeys.TALENTS).normalize();
    }

    public int rank(PlayerSession s, String id) {
        return s.hasCharacter() ? data(s).rank(id) : 0;
    }

    public int earned(PlayerSession s) {
        return TalentGraph.earned(rules, s.level(), data(s).bonusPoints);
    }

    public int spent(PlayerSession s) {
        return TalentGraph.spent(data(s).ranks, this::node, s.classId(), classes.specialization(s));
    }

    public int available(PlayerSession s) {
        if (!s.hasCharacter()) return 0;
        return earned(s) - spent(s);
    }

    /** Points spent in a tree ({@code spec == null}: class tree). */
    public int spentIn(PlayerSession s, String spec) {
        return TalentGraph.spentBelow(data(s).ranks, this::node, s.classId(), spec, Integer.MAX_VALUE);
    }

    private TalentNode node(String id) {
        return registry.find(id).orElse(null);
    }

    public TalentGraph.Check check(PlayerSession s, TalentNode n) {
        if (!s.hasCharacter()) return TalentGraph.Check.WRONG_CLASS;
        return TalentGraph.canRankUp(rules, n, data(s).ranks, this::node, s.classId(), classes.specialization(s), s.level(),
                available(s));
    }

    /** Buys one rank. */
    public TalentGraph.Check rankUp(PlayerSession s, TalentNode n) {
        TalentGraph.Check c = check(s, n);
        if (c != TalentGraph.Check.OK) return c;
        TalentData d = data(s);
        int next = d.rank(n.id()) + 1;
        d.ranks.put(n.id(), next);
        s.character().data().markDirty();
        changed(s);
        RpgActivityEvent.fire(s.player(), Activity.TALENT_LEARN, n.id(), 1,
                Map.of("class", n.classId(), "rank", Integer.toString(next), "tree", n.spec() == null ? "class" : n.spec()));
        return c;
    }

    /** Adds bonus talent points (quests, events, admin). Negative values remove bonus points down to 0. */
    public void grantPoints(PlayerSession s, int amount) {
        TalentData d = data(s);
        d.bonusPoints = Math.max(0, d.bonusPoints + amount);
        s.character().data().markDirty();
        ensureValid(s);
    }

    // ------------------------------------------------------------------ reset

    /** Gold cost of the next reset: first free, then {@code goldPerLevel × level × min(maxMultiplier, resets)}. */
    public long resetCost(PlayerSession s) {
        return SkillProgression.resetCost(data(s).resets, s.level(), pricing.goldPerLevel(), pricing.maxMultiplier());
    }

    /** Refunds every talent point. {@code charge} = pay the reset price (admin resets pass false). */
    public ResetResult reset(PlayerSession s, boolean charge) {
        TalentData d = data(s);
        if (d.ranks.isEmpty()) return ResetResult.NOTHING_TO_RESET;
        if (charge) {
            long cost = resetCost(s);
            WalletService wallet = plugin.services().find(WalletService.class).orElse(null);
            if (cost > 0 && (wallet == null || !wallet.withdraw(s, Currency.GOLD, cost, "talent_reset"))) {
                return ResetResult.NOT_ENOUGH_GOLD;
            }
            d.resets++;
        }
        d.ranks.clear();
        s.character().data().markDirty();
        changed(s);
        return ResetResult.OK;
    }

    /**
     * Drops ranks of other specializations and unknown talents, and fully refunds an illegal build (level
     * loss, content edits). Runs on character load, content reload and spec changes.
     */
    public void ensureValid(PlayerSession s) {
        if (!s.hasCharacter()) return;
        TalentData d = data(s);
        String spec = classes.specialization(s);
        boolean dirty = d.ranks.entrySet().removeIf(e -> {
            TalentNode n = node(e.getKey());
            return n == null || !TalentGraph.inPool(n, s.classId(), spec);
        });
        for (Map.Entry<String, Integer> e : d.ranks.entrySet()) {
            TalentNode n = node(e.getKey());
            if (n != null && e.getValue() > n.maxRank()) {
                e.setValue(n.maxRank());
                dirty = true;
            }
        }
        if (!TalentGraph.legal(rules, d.ranks, this::node, s.classId(), spec, s.level(), earned(s))) {
            d.ranks.clear();
            dirty = true;
            Messages.send(s.player(), "clazz.talents.refunded");
        }
        if (dirty) s.character().data().markDirty();
        changed(s);
    }

    /** Class change (admin): every talent rank is dropped; bonus points and the reset counter stay. */
    public void wipe(PlayerSession s) {
        TalentData d = data(s);
        d.ranks.clear();
        s.character().data().markDirty();
        changed(s);
    }

    /** Ranks, spec or learned skills changed: recompile modifiers and stats. */
    public void changed(PlayerSession s) {
        s.attach(CACHE, null);
        plugin.stats().markDirty(s);
    }

    // ------------------------------------------------------------------ modifiers

    /** Compiled modifiers of the active character (cached; synergies follow learned skills automatically). */
    public TalentModifiers modifiers(PlayerSession s) {
        if (s == null || !s.hasCharacter() || s.isLoading()) return TalentModifiers.NONE;
        String spec = classes.specialization(s);
        List<TalentNode> syn = synergies(s.classId());
        SkillData skills = SkillEngine.data(s);
        long mask = 0;
        for (int i = 0; i < syn.size() && i < 63; i++) if (active(syn.get(i), skills)) mask |= 1L << i;
        gg.resona.combat.Element attribute = engine.attribute(s);
        Cache c = s.attachment(CACHE);
        if (c != null && c.version == version && c.synergyMask == mask && c.attribute == attribute && java.util.Objects.equals(c.spec, spec)) return c.mods;
        TalentModifiers mods = TalentModifiers.compile(entries(s.classId(), spec, data(s).ranks, syn, mask), attribute);
        s.attach(CACHE, new Cache(version, spec, mask, attribute, mods));
        return mods;
    }

    /** True when every skill of a synergy is learned. */
    public boolean synergyActive(PlayerSession s, TalentNode n) {
        return n.synergy() && s.hasCharacter() && active(n, SkillEngine.data(s));
    }

    private static boolean active(TalentNode n, SkillData skills) {
        for (String id : n.skills()) if (skills.rank(id) < 1) return false;
        return true;
    }

    /** Effect entries of a build (pure inputs; also used by the balance simulator through {@link #entries(ClassDef, String, Map, List, Map)}). */
    private List<TalentModifiers.Entry> entries(String classId, String spec, Map<String, Integer> ranks, List<TalentNode> syn,
                                                long mask) {
        ClassDef c = classes.find(classId).orElse(null);
        Map<String, TalentNode> nodes = new HashMap<>();
        for (TalentNode n : byClass.getOrDefault(classId, List.of())) nodes.put(n.id(), n);
        List<TalentNode> activeSyn = new ArrayList<>();
        for (int i = 0; i < syn.size() && i < 63; i++) if ((mask & (1L << i)) != 0) activeSyn.add(syn.get(i));
        return entries(c, spec, ranks, activeSyn, nodes);
    }

    /**
     * Effect entries of a build: ranked talents of the class tree and the spec tree, the spec passive and
     * the given active synergies. Pure.
     */
    public static List<TalentModifiers.Entry> entries(ClassDef c, String spec, Map<String, Integer> ranks,
                                                      List<TalentNode> activeSynergies, Map<String, TalentNode> nodes) {
        List<TalentModifiers.Entry> out = new ArrayList<>();
        if (c == null) return out;
        for (Map.Entry<String, Integer> e : ranks.entrySet()) {
            TalentNode n = nodes.get(e.getKey());
            if (n == null || !TalentGraph.inPool(n, c.id(), spec)) continue;
            int r = Math.clamp(e.getValue() == null ? 0 : e.getValue(), 0, n.maxRank());
            for (TalentEffect fx : n.effects()) out.add(new TalentModifiers.Entry(fx, r, n.id()));
        }
        SpecDef sp = spec == null ? null : c.specs().get(spec);
        if (sp != null) for (TalentEffect fx : sp.passive()) out.add(new TalentModifiers.Entry(fx, 1, "spec:" + sp.id()));
        for (TalentNode n : activeSynergies) for (TalentEffect fx : n.effects()) out.add(new TalentModifiers.Entry(fx, 1, n.id()));
        return out;
    }

    /** Stat contribution of talents, the spec passive and synergies. */
    public void contribute(PlayerSession s, StatAccumulator acc) {
        for (Map.Entry<Stat, Double> e : modifiers(s).stats().entrySet()) acc.add(e.getKey(), e.getValue());
    }

    /** The skill engine hook backed by this service. */
    public SkillModifiers skillModifiers() {
        return new SkillModifiers() {
            @Override
            public double power(PlayerSession s, SkillDef skill) {
                return modifiers(s).power(skill.id(), skill.tags());
            }

            @Override
            public double cooldownFactor(PlayerSession s, SkillDef skill) {
                return modifiers(s).cooldownFactor(skill.id(), skill.tags());
            }

            @Override
            public double costFactor(PlayerSession s, SkillDef skill) {
                return modifiers(s).costFactor(skill.id(), skill.tags());
            }

            @Override
            public void skillHit(Player caster, SkillDef skill, LivingEntity target) {
                PlayerSession s = plugin.sessions().active(caster);
                if (s == null) return;
                if (modifiers(s).markSkills().contains(skill.id())) {
                    marks.mark(caster.getUniqueId(), target.getUniqueId(), skill.id(), System.currentTimeMillis());
                }
            }
        };
    }

    /** Character unloaded: forget its marks. */
    public void unload(PlayerSession s) {
        marks.forgetCaster(s.uuid());
        s.attach(CACHE, null);
    }
}
