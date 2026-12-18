package gg.resona.clazz;

import gg.resona.ResonaPlugin;
import gg.resona.clazz.data.ClassKeys;
import gg.resona.clazz.data.ClassSettings;
import gg.resona.clazz.data.SkillData;
import gg.resona.clazz.engine.Loadout;
import gg.resona.clazz.engine.SkillDescriber;
import gg.resona.clazz.engine.SkillEngine;
import gg.resona.clazz.engine.SkillProgression;
import gg.resona.clazz.engine.TargetFinder;
import gg.resona.clazz.menu.SkillMenu;
import gg.resona.clazz.model.ClassDef;
import gg.resona.clazz.skill.SkillDef;
import gg.resona.core.content.ContentRegistry;
import gg.resona.core.economy.Currency;
import gg.resona.core.economy.WalletService;
import gg.resona.core.text.Messages;
import gg.resona.profile.PlayerSession;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Skills of the active character: learning and rank-ups with skill points, the 5-slot bar, casting,
 * skill resets and the HUD-facing bar state. Main thread only. Published by the class module.
 */
public final class SkillService {

    /** Result of a skill reset. */
    public enum ResetResult { OK, NOTHING_TO_RESET, NOT_ENOUGH_GOLD }

    /** Reset pricing from {@code modules/clazz.yml} → {@code skills.reset}. */
    public record ResetPricing(long goldPerLevel, int maxMultiplier) {
    }

    private final ResonaPlugin plugin;
    private final ClassService classes;
    private final ContentRegistry<SkillDef> registry;
    private final SkillEngine engine;
    private final TargetFinder targets;
    private SkillProgression progression;
    private ResetPricing pricing;
    private volatile boolean hudProvidesSkillBar;

    public SkillService(ResonaPlugin plugin, ClassService classes, ContentRegistry<SkillDef> registry, SkillEngine engine,
                        TargetFinder targets, SkillProgression progression, ResetPricing pricing) {
        this.plugin = plugin;
        this.classes = classes;
        this.registry = registry;
        this.engine = engine;
        this.targets = targets;
        this.progression = progression;
        this.pricing = pricing;
    }

    public void configure(SkillProgression progression, ResetPricing pricing) {
        this.progression = progression;
        this.pricing = pricing;
    }

    public SkillProgression progression() {
        return progression;
    }

    // ------------------------------------------------------------------ definitions

    public Optional<SkillDef> skill(String id) {
        return registry.find(id);
    }

    public List<SkillDef> all() {
        return List.copyOf(registry.all());
    }

    /** Skills the character can learn: its class's base skills in order, then its specialization's skills. */
    public List<SkillDef> learnable(PlayerSession s) {
        if (!s.hasCharacter()) return List.of();
        ClassDef c = classes.find(s.classId()).orElse(null);
        if (c == null) return List.of();
        List<SkillDef> out = new ArrayList<>();
        for (String id : c.skills()) registry.find(id).ifPresent(out::add);
        if (c.ultimate() != null) registry.find(c.ultimate()).ifPresent(out::add);
        String spec = classes.specialization(s);
        if (spec != null && c.specs().containsKey(spec)) {
            for (String id : c.specs().get(spec).skills()) registry.find(id).ifPresent(out::add);
        }
        return out;
    }

    public boolean canLearn(PlayerSession s, SkillDef def) {
        if (!s.hasCharacter() || !def.classId().equals(s.classId())) return false;
        if (def.isBase()) {
            return classes.find(s.classId()).map(c -> c.skills().contains(def.id()) || def.id().equals(c.ultimate())).orElse(false);
        }
        return def.spec().equals(classes.specialization(s));
    }

    // ------------------------------------------------------------------ ranks & points

    public int rank(PlayerSession s, String skill) {
        return s.hasCharacter() ? engine.rankOf(s, SkillEngine.data(s), skill) : 0;
    }

    private Set<String> known(PlayerSession s) {
        Set<String> ids = new HashSet<>();
        for (SkillDef d : learnable(s)) ids.add(d.id());
        String cross = engine.overlay().crossSkill(s);
        if (cross != null && registry.find(cross).isPresent()) ids.add(cross);
        return ids;
    }

    public int earnedPoints(PlayerSession s) {
        return SkillProgression.earned(s.level(), SkillEngine.data(s).bonusPoints);
    }

    public int spentPoints(PlayerSession s) {
        SkillData d = SkillEngine.data(s);
        return progression.spent(d.ranks, d.free, known(s));
    }

    public int availablePoints(PlayerSession s) {
        if (!s.hasCharacter()) return 0;
        return earnedPoints(s) - spentPoints(s);
    }

    public SkillProgression.RankUp canRankUp(PlayerSession s, SkillDef def) {
        return progression.canRankUp(rank(s, def.id()), def.level(), def.rankStep(), s.level(), availablePoints(s));
    }

    public int requiredLevel(SkillDef def, int rank) {
        return progression.requiredLevel(def.level(), def.rankStep(), rank);
    }

    /** Learns or ranks up a skill. Newly learned skills go into the first empty bar slot. */
    public SkillProgression.RankUp rankUp(PlayerSession s, SkillDef def) {
        if (!canLearn(s, def)) return SkillProgression.RankUp.LEVEL;
        SkillProgression.RankUp r = canRankUp(s, def);
        if (r != SkillProgression.RankUp.OK) return r;
        SkillData d = SkillEngine.data(s);
        int next = d.rank(def.id()) + 1;
        d.ranks.put(def.id(), next);
        if (next == 1) {
            List<String> bar = sanitized(s, d);
            int free = Loadout.firstEmpty(bar);
            if (free >= 0) bar.set(free, def.id());
            d.loadout = bar;
        }
        s.character().data().markDirty();
        return r;
    }

    /** Adds bonus skill points (quests, events, admin). Negative values remove bonus points down to 0. */
    public void grantPoints(PlayerSession s, int amount) {
        SkillData d = SkillEngine.data(s);
        d.bonusPoints = Math.max(0, d.bonusPoints + amount);
        s.character().data().markDirty();
        ensureValid(s);
    }

    // ------------------------------------------------------------------ bar

    private List<String> sanitized(PlayerSession s, SkillData d) {
        Set<String> known = known(s);
        return Loadout.sanitize(d.loadout, id -> known.contains(id) && engine.rankOf(s, d, id) > 0);
    }

    /** The 5 bar slots ({@code ""} = empty). */
    public List<String> loadout(PlayerSession s) {
        if (!s.hasCharacter()) return List.of("", "", "", "", "");
        return List.copyOf(sanitized(s, SkillEngine.data(s)));
    }

    /** Puts a learned skill into a bar slot (swapping if it is equipped elsewhere). */
    public boolean equip(PlayerSession s, int slot, String skill) {
        SkillData d = SkillEngine.data(s);
        Set<String> known = known(s);
        List<String> next = Loadout.assign(sanitized(s, d), slot, skill, id -> known.contains(id) && engine.rankOf(s, d, id) > 0);
        if (next == null) return false;
        CastGuard.cancelIfCasting(engine, s, skill);
        d.loadout = next;
        s.character().data().markDirty();
        return true;
    }

    public boolean unequip(PlayerSession s, int slot) {
        SkillData d = SkillEngine.data(s);
        Set<String> known = known(s);
        List<String> next = Loadout.clear(sanitized(s, d), slot, id -> known.contains(id) && engine.rankOf(s, d, id) > 0);
        if (next == null) return false;
        d.loadout = next;
        s.character().data().markDirty();
        return true;
    }

    // ------------------------------------------------------------------ reset

    public long resetCost(PlayerSession s) {
        return SkillProgression.resetCost(SkillEngine.data(s).resets, s.level(), pricing.goldPerLevel(), pricing.maxMultiplier());
    }

    /**
     * Refunds every point. Starting skills stay at rank 1 and equipped. {@code charge} = pay the reset price
     * (admin resets pass false and do not count as a used reset).
     */
    public ResetResult reset(PlayerSession s, boolean charge) {
        SkillData d = SkillEngine.data(s);
        if (spentPoints(s) == 0 && d.ranks.keySet().stream().allMatch(d.free::contains)) return ResetResult.NOTHING_TO_RESET;
        if (charge) {
            long cost = resetCost(s);
            WalletService wallet = plugin.services().find(WalletService.class).orElse(null);
            if (cost > 0 && (wallet == null || !wallet.withdraw(s, Currency.GOLD, cost, "skill_reset"))) return ResetResult.NOT_ENOUGH_GOLD;
            d.resets++;
        }
        refundAll(s, d);
        return ResetResult.OK;
    }

    private void refundAll(PlayerSession s, SkillData d) {
        engine.endCast(s, engine.state(s), false);
        d.ranks.keySet().removeIf(id -> !d.free.contains(id));
        d.ranks.replaceAll((k, v) -> 1);
        d.loadout = sanitized(s, d);
        s.character().data().markDirty();
    }

    /** Repairs data after level loss, class change or content edits: overspent points are fully refunded. */
    public void ensureValid(PlayerSession s) {
        if (!s.hasCharacter()) return;
        SkillData d = SkillEngine.data(s);
        if (availablePoints(s) < 0) {
            refundAll(s, d);
            Messages.send(s.player(), "clazz.skills.refunded");
        }
        List<String> bar = sanitized(s, d);
        if (!bar.equals(d.loadout)) {
            d.loadout = bar;
            s.character().data().markDirty();
        }
    }

    /**
     * Forgets every skill of a specialization (spec change): ranks are refunded and the skills leave the
     * bar. Returns the number of skills removed.
     */
    public int forgetSpecSkills(PlayerSession s, String spec) {
        if (spec == null || !s.hasCharacter()) return 0;
        SkillData d = SkillEngine.data(s);
        var st = engine.state(s);
        if (st.cast() != null && spec.equals(st.cast().skill.spec())) engine.endCast(s, st, false);
        int before = d.ranks.size();
        d.ranks.keySet().removeIf(id -> registry.find(id).map(def -> spec.equals(def.spec())).orElse(false));
        int removed = before - d.ranks.size();
        d.loadout = sanitized(s, d);
        s.character().data().markDirty();
        return removed;
    }

    /** Grants a class's starting skills at rank 1 for free and equips them in order. */
    public void grantStartingSkills(PlayerSession s, ClassDef c) {
        SkillData d = SkillEngine.data(s);
        for (String id : c.startingSkills()) {
            if (registry.find(id).isEmpty()) continue;
            d.free.add(id);
            d.ranks.putIfAbsent(id, 1);
        }
        List<String> bar = sanitized(s, d);
        for (String id : c.startingSkills()) {
            if (bar.contains(id) || d.rank(id) < 1) continue;
            int slot = Loadout.firstEmpty(bar);
            if (slot < 0) break;
            bar.set(slot, id);
        }
        d.loadout = bar;
        s.character().data().markDirty();
    }

    /**
     * Wipes learned skills, the bar and cooldowns (class change). Bonus points (quest and event rewards)
     * and the paid-reset counter belong to the character, not the class, and are kept.
     */
    public void wipe(PlayerSession s) {
        engine.endCast(s, engine.state(s), false);
        SkillData old = SkillEngine.data(s);
        SkillData fresh = new SkillData();
        fresh.bonusPoints = old.bonusPoints;
        fresh.resets = old.resets;
        s.character().data().set(ClassKeys.SKILLS, fresh);
        engine.resetCooldowns(s);
    }

    // ------------------------------------------------------------------ casting & HUD

    /** Casts the skill in bar slot {@code slot} (0-based). Returns true when the cast started. */
    public boolean cast(PlayerSession s, int slot) {
        return engine.cast(s, slot) == null;
    }

    /** Stance, per-slot cooldown/mana and cast bar for HUD rendering. Null without an active character. */
    public SkillBarState getSkillBarState(PlayerSession s) {
        if (s == null || !s.hasCharacter() || s.isLoading()) return null;
        return engine.barState(s);
    }

    public boolean isInStance(PlayerSession s) {
        return s.hasCharacter() && engine.state(s).inStance();
    }

    /**
     * Called by the HUD module once it draws the skill bar and cast feedback itself; disables the action
     * bar fallback.
     */
    public void setHudProvidesSkillBar(boolean provides) {
        this.hudProvidesSkillBar = provides;
        engine.hudShowsFeedback(provides);
    }

    public boolean hudProvidesSkillBar() {
        return hudProvidesSkillBar;
    }

    public long cooldownMillis(PlayerSession s, SkillDef def, int rank) {
        return engine.cooldownMillis(s, def, rank);
    }

    public void resetCooldowns(PlayerSession s) {
        engine.resetCooldowns(s);
    }

    public void addCastRule(CastRule rule) {
        engine.addCastRule(rule);
    }

    public void removeCastRule(CastRule rule) {
        engine.removeCastRule(rule);
    }

    public void addAllyRule(AllyRule rule) {
        targets.addAllyRule(rule);
    }

    public void removeAllyRule(AllyRule rule) {
        targets.removeAllyRule(rule);
    }

    /**
     * The definition the character would cast now: the {@code by_weapon} variant of the held weapon family
     * (else the chosen one). Tooltips must use it, or a sickle/twin-fan user reads the whip/war-fan numbers.
     */
    public SkillDef resolved(PlayerSession s, SkillDef def) {
        return engine.resolve(s, def);
    }

    /** Tooltip lines (cost, cooldown, effects) of a skill at a rank for the given character. */
    public List<Component> describe(PlayerSession s, SkillDef base, int rank, boolean showNext) {
        SkillDef def = resolved(s, base);
        int r = Math.max(1, rank);
        List<Component> out = new ArrayList<>(SkillDescriber.header(def, rank, showNext, engine.cooldownMillis(s, def, r),
                engine.cooldownMillis(s, def, Math.min(5, r + 1)),
                engine.modifiers().costFactor(s, def)));
        out.addAll(SkillDescriber.effects(def, rank, showNext, id -> Messages.raw("combat.effect." + id + ".name")));
        return out;
    }

    // ------------------------------------------------------------------ settings & menu

    public ClassSettings settings(PlayerSession s) {
        return s.account().get(ClassKeys.SETTINGS);
    }

    public void saveSettings(PlayerSession s) {
        s.account().data().markDirty();
    }

    /** Opens the skill menu. {@code back} runs on the back button (null = just close). */
    public void openSkillMenu(Player player, Runnable back) {
        PlayerSession s = plugin.sessions().active(player);
        if (s == null) return;
        ensureValid(s);
        new SkillMenu(player, s, this, classes, back).open();
    }

    public SkillEngine engine() {
        return engine;
    }

    private gg.resona.clazz.build.EngravingService builds;

    /** Engravings and crossing (docs/modules/diversity_builds.md); null until the class module wires it. */
    public gg.resona.clazz.build.EngravingService builds() {
        return builds;
    }

    public void builds(gg.resona.clazz.build.EngravingService b) {
        this.builds = b;
    }

    /** Ends a channel of a skill that is being moved on the bar (slot indexes change). */
    private static final class CastGuard {
        static void cancelIfCasting(SkillEngine engine, PlayerSession s, String skill) {
            var st = engine.state(s);
            if (st.cast() != null && st.cast().skill.id().equals(skill)) engine.endCast(s, st, false);
        }
    }
}
