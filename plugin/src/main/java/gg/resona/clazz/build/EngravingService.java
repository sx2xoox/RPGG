package gg.resona.clazz.build;

import gg.resona.ResonaPlugin;
import gg.resona.clazz.ClassService;
import gg.resona.clazz.engine.SkillEngine;
import gg.resona.clazz.engine.SkillOverlay;
import gg.resona.clazz.model.ClassDef;
import gg.resona.clazz.skill.SkillDef;
import gg.resona.combat.Element;
import gg.resona.core.content.ContentRegistry;
import gg.resona.core.economy.Currency;
import gg.resona.core.economy.WalletService;
import gg.resona.core.text.Messages;
import gg.resona.item.ItemService;
import gg.resona.profile.PlayerSession;
import gg.resona.zone.WaystoneService;
import gg.resona.zone.ZoneService;
import gg.resona.zone.model.ZoneDef;
import gg.resona.zone.model.ZoneType;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

/**
 * Resonance engravings and crossing of the active characters (docs/modules/diversity_builds.md §1–2):
 * unlocks (account), worn engravings and the crossed skill (character), and the {@link SkillOverlay} the
 * skill engine consults. Engraved definitions are cached per (definition instance, engraving) and shared by
 * every caster; the cache is cleared on content reload. Main thread only. Published as a service.
 */
public final class EngravingService implements SkillOverlay {

    /** Requirements and cost of an unlock tier. */
    public record Tier(int rank, int mastery, Map<String, Integer> items, long gold) {
    }

    public record Config(List<Tier> tiers, long swapGoldBase, long swapGoldPerLevel, double shrineRadius,
                         CrossRules.Limits cross, int masteryLevelGap, int attributeLevel, long attributeGoldPerLevel) {
        public static final Config DEFAULT = new Config(List.of(
                new Tier(1, 0, Map.of("engraving_rubbing", 2), 300),
                new Tier(3, 150, Map.of("engraving_rubbing", 5), 1500),
                new Tier(5, 600, Map.of("engraving_rubbing_vivid", 1), 6000),
                new Tier(5, 2000, Map.of("engraving_rubbing_pristine", 1), 20000)),
                20, 4, 8, CrossRules.Limits.DEFAULT, 10, ClassDef.SPEC_LEVEL, 40);

        public Tier tier(int t) {
            return tiers.get(Math.clamp(t, 1, tiers.size()) - 1);
        }
    }

    public enum UnlockResult { OK, ALREADY, HIDDEN, MASTERY, ITEMS, GOLD }

    public enum ChangeResult { OK, SAME, PLACE, COMBAT, GOLD, LOCKED, RANK, LEVEL, INELIGIBLE, UNKNOWN }

    private final ResonaPlugin plugin;
    private final ContentRegistry<EngravingDef> registry;
    private final Function<String, SkillDef> skills;
    private final ClassService classes;
    private final ItemService items;
    private SkillEngine engine;
    private Config config = Config.DEFAULT;
    private Map<String, List<EngravingDef>> bySkill = Map.of();
    private Map<String, String> crossReject = Map.of();
    private final IdentityHashMap<SkillDef, Map<String, SkillDef>> cache = new IdentityHashMap<>();
    private final IdentityHashMap<SkillDef, SkillDef> borrowed = new IdentityHashMap<>();
    private final IdentityHashMap<SkillDef, Map<Element, SkillDef>> attributed = new IdentityHashMap<>();
    private Function<PlayerSession, Collection<String>> gearPatches = s -> List.of();

    public EngravingService(ResonaPlugin plugin, ContentRegistry<EngravingDef> registry, Function<String, SkillDef> skills,
                            ClassService classes, ItemService items) {
        this.plugin = plugin;
        this.registry = registry;
        this.skills = skills;
        this.classes = classes;
        this.items = items;
    }

    public void wire(SkillEngine engine) {
        this.engine = engine;
    }

    public void configure(Config c) {
        this.config = c == null ? Config.DEFAULT : c;
    }

    public Config config() {
        return config;
    }

    /**
     * Hidden engravings forced by gear (mythic relics). The function must be cheap (a cached list); the
     * builds module rebuilds it when stats are recomputed.
     */
    public void gearPatches(Function<PlayerSession, Collection<String>> source) {
        this.gearPatches = source == null ? s -> List.of() : source;
    }

    /** Rebuilds indexes after a content load. */
    public void contentReloaded(Collection<SkillDef> allSkills, Collection<ClassDef> allClasses) {
        Map<String, List<EngravingDef>> idx = new HashMap<>();
        for (EngravingDef e : registry.all()) idx.computeIfAbsent(e.skill(), k -> new ArrayList<>()).add(e);
        idx.values().forEach(l -> l.sort(Comparator.comparingInt(EngravingDef::tier).thenComparing(EngravingDef::id)));
        bySkill = Map.copyOf(idx);
        Map<String, String> ult = new HashMap<>();
        for (ClassDef c : allClasses) if (c.ultimate() != null) ult.put(c.id(), c.ultimate());
        Map<String, String> rej = new HashMap<>();
        for (SkillDef d : allSkills) {
            String r = CrossRules.reject(d, ult.get(d.classId()));
            if (r != null) rej.put(d.id(), r);
        }
        crossReject = Map.copyOf(rej);
        cache.clear();
        borrowed.clear();
        attributed.clear();
    }

    // ------------------------------------------------------------------ lookups

    public Optional<EngravingDef> def(String id) {
        return id == null ? Optional.empty() : registry.find(id);
    }

    /** Listed (non-hidden) engravings of a skill, tier order. */
    public List<EngravingDef> engravings(String skill) {
        List<EngravingDef> all = bySkill.getOrDefault(skill, List.of());
        List<EngravingDef> out = new ArrayList<>(all.size());
        for (EngravingDef e : all) if (!e.hidden()) out.add(e);
        return out;
    }

    public Optional<ClassDef> classDef(String id) {
        return classes.find(id);
    }

    public Collection<EngravingDef> all() {
        return registry.all();
    }

    public static BuildData.Chosen chosen(PlayerSession s) {
        return s.character().data().get(BuildData.CHARACTER).normalize();
    }

    public static BuildData.Unlocks unlocks(PlayerSession s) {
        return s.account().data().get(BuildData.ACCOUNT).normalize();
    }

    public boolean unlocked(PlayerSession s, EngravingDef e) {
        return !e.hidden() && unlocks(s).unlocked.contains(e.id());
    }

    /** Engraving worn on a skill (null = none or no longer valid). */
    public EngravingDef worn(PlayerSession s, String skill) {
        if (!s.hasCharacter()) return null;
        String id = chosen(s).engraved.get(skill);
        if (id == null) return null;
        EngravingDef e = registry.find(id).orElse(null);
        if (e == null || e.hidden() || !e.skill().equals(skill)) return null;
        return e;
    }

    /** The engraving as it reads and works with the weapon the character fights with (null stays null). */
    public EngravingDef shown(PlayerSession s, EngravingDef e) {
        return e == null || e.variants().isEmpty() || engine == null ? e : e.forFamily(engine.family(s));
    }

    /** Skill rank required to wear an engraving. */
    public int requiredRank(EngravingDef e) {
        return config.tier(e.tier()).rank();
    }

    public int rank(PlayerSession s, String skill) {
        return engine == null ? 0 : engine.rankOf(s, SkillEngine.data(s), skill);
    }

    // ------------------------------------------------------------------ overlay

    @Override
    public SkillDef apply(PlayerSession s, SkillDef resolved) {
        if (resolved == null || !s.hasCharacter()) return resolved;
        SkillDef out = resolved;
        boolean own = false; // an engraving or relic that names an element wins over the attribute for that skill
        EngravingDef e = shown(s, worn(s, resolved.id()));
        if (e != null && unlocks(s).unlocked.contains(e.id()) && rank(s, resolved.id()) >= requiredRank(e)) {
            out = engraved(out, e);
            own = namesElement(e);
        }
        if (!resolved.classId().equals(s.classId())) out = borrowed.computeIfAbsent(out, d -> EngravingApplier.borrowed(d, config.cross().power()));
        Collection<String> patches = gearPatches.apply(s);
        if (!patches.isEmpty()) {
            for (String pid : patches) {
                EngravingDef p = shown(s, registry.find(pid).orElse(null));
                if (p != null && p.skill().equals(resolved.id())) {
                    out = engraved(out, p);
                    own |= namesElement(p);
                }
            }
        }
        Element el = own ? null : attribute(s);
        return el == null ? out : attributed(out, el);
    }

    private static boolean namesElement(EngravingDef e) {
        for (EngravingChange c : e.changes()) if (c instanceof EngravingChange.ElementSwap x && x.element() != null) return true;
        return false;
    }

    /** Cached copy of a definition in an attribute. */
    public SkillDef attributed(SkillDef def, Element el) {
        return attributed.computeIfAbsent(def, k -> new HashMap<>()).computeIfAbsent(el, k -> Attribute.convert(def, el, List.of(
                Messages.raw("clazz.attribute.desc").replace("{element}", Messages.raw(el.langKey())).replace("{color}", el.paletteName()))));
    }

    /** What the skill would be with an engraving, in the character's attribute (menu preview). */
    public SkillDef preview(PlayerSession s, SkillDef def, EngravingDef listed) {
        EngravingDef e = shown(s, listed);
        SkillDef d = engraved(def, e);
        Element el = namesElement(e) ? null : attribute(s);
        return el == null ? d : attributed(d, el);
    }

    @Override
    public Element attribute(PlayerSession s) {
        if (s == null || !s.hasCharacter() || s.level() < config.attributeLevel()) return null;
        return Attribute.parse(chosen(s).attribute);
    }

    @Override
    public int attributeLevel() {
        return config.attributeLevel();
    }

    public long attributeCost(PlayerSession s) {
        return chosen(s).attribute == null ? 0 : config.attributeGoldPerLevel() * s.level();
    }

    /** Chooses the resonance attribute; null goes back to every attack's own element. */
    public ChangeResult setAttribute(PlayerSession s, Element el, boolean free) {
        BuildData.Chosen c = chosen(s);
        String id = el == null || !el.isMagic() ? null : el.id();
        if (java.util.Objects.equals(id, c.attribute)) return ChangeResult.SAME;
        if (s.level() < config.attributeLevel()) return ChangeResult.LEVEL;
        if (!free) {
            if (s.inCombat()) return ChangeResult.COMBAT;
            if (!atShrine(s)) return ChangeResult.PLACE;
            long cost = attributeCost(s);
            if (cost > 0 && !pay(s, cost, "resonance_attribute")) return ChangeResult.GOLD;
        }
        if (engine != null) {
            var st = engine.state(s);
            if (st.cast() != null) engine.endCast(s, st, false);
        }
        c.attribute = id;
        s.character().data().markDirty();
        plugin.stats().markDirty(s);
        return ChangeResult.OK;
    }

    /** Cached engraved copy of a definition. */
    public SkillDef engraved(SkillDef def, EngravingDef e) {
        return cache.computeIfAbsent(def, k -> new HashMap<>()).computeIfAbsent(e.id(),
                k -> EngravingApplier.apply(def, e, this::descLines));
    }

    private List<String> descLines(EngravingDef e) {
        List<String> out = new ArrayList<>();
        out.add(Messages.raw(e.hidden() ? "clazz.engrave.desc_gear" : "clazz.engrave.desc_head").replace("{name}", e.name()));
        out.addAll(e.description());
        return out;
    }

    @Override
    public String crossSkill(PlayerSession s) {
        if (!s.hasCharacter() || s.level() < config.cross().unlockLevel()) return null;
        String id = chosen(s).cross;
        if (id == null || crossReject.containsKey(id)) return null;
        SkillDef d = skills.apply(id);
        if (d == null || d.classId().equals(s.classId())) return null;
        return id;
    }

    @Override
    public int crossRank(PlayerSession s) {
        return CrossRules.rank(s.level(), config.cross().unlockLevel());
    }

    @Override
    public double powerFactor(PlayerSession s, SkillDef skill) {
        return skill != null && s.hasCharacter() && !skill.classId().equals(s.classId()) ? config.cross().power() : 1;
    }

    @Override
    public double cooldownScale(PlayerSession s, SkillDef skill) {
        if (skill == null || !s.hasCharacter() || skill.classId().equals(s.classId())) return 1;
        return config.cross().cooldownScale(skill.cooldown().at(crossRank(s)));
    }

    /** Reason a skill cannot be crossed (CrossRules key), or null. */
    public String crossRejection(String skill) {
        return crossReject.get(skill);
    }

    /** Base skills of another class this character could cross, class order then skill order. */
    public Map<ClassDef, List<SkillDef>> crossCandidates(PlayerSession s) {
        Map<ClassDef, List<SkillDef>> out = new LinkedHashMap<>();
        for (ClassDef c : classes.playable()) {
            if (c.id().equals(s.classId())) continue;
            List<SkillDef> list = new ArrayList<>();
            for (String id : c.skills()) {
                SkillDef d = skills.apply(id);
                if (d != null && !crossReject.containsKey(id)) list.add(d);
            }
            if (!list.isEmpty()) out.put(c, list);
        }
        return out;
    }

    // ------------------------------------------------------------------ changes

    /** Where engravings and the crossed skill may be changed: towns, dungeon entries, near an active waystone. */
    public boolean atShrine(PlayerSession s) {
        Player p = s.player();
        Location loc = p.getLocation();
        ZoneService zones = plugin.services().find(ZoneService.class).orElse(null);
        if (zones != null) {
            ZoneDef z = zones.zoneAt(loc);
            if (z != null && (z.type() == ZoneType.SAFE_TOWN || z.type() == ZoneType.DUNGEON_ENTRY)) return true;
        }
        WaystoneService ways = plugin.services().find(WaystoneService.class).orElse(null);
        if (ways != null) {
            double r2 = config.shrineRadius() * config.shrineRadius();
            for (String id : ways.activated(s)) {
                Optional<Location> core = ways.core(id);
                if (core.isPresent() && core.get().getWorld() == loc.getWorld() && core.get().distanceSquared(loc) <= r2) return true;
            }
        }
        return zones == null && ways == null;
    }

    public long swapCost(PlayerSession s, String skill) {
        return chosen(s).engraved.containsKey(skill) ? config.swapGoldBase() + config.swapGoldPerLevel() * s.level() : 0;
    }

    public long crossCost(PlayerSession s) {
        return config.cross().swapGoldPerLevel() * s.level();
    }

    /** Wears {@code engraving} on its skill, or removes the skill's engraving when null. */
    public ChangeResult wear(PlayerSession s, String skill, EngravingDef engraving, boolean free) {
        BuildData.Chosen c = chosen(s);
        String current = c.engraved.get(skill);
        if (engraving == null ? current == null : engraving.id().equals(current)) return ChangeResult.SAME;
        if (engraving != null) {
            if (!engraving.skill().equals(skill) || engraving.hidden()) return ChangeResult.UNKNOWN;
            if (!unlocked(s, engraving)) return ChangeResult.LOCKED;
            if (rank(s, skill) < requiredRank(engraving)) return ChangeResult.RANK;
        }
        if (!free) {
            if (s.inCombat()) return ChangeResult.COMBAT;
            if (!atShrine(s)) return ChangeResult.PLACE;
            long cost = swapCost(s, skill);
            if (cost > 0 && !pay(s, cost, "engraving_swap")) return ChangeResult.GOLD;
        }
        cancelIfCasting(s, skill);
        if (engraving == null) c.engraved.remove(skill);
        else c.engraved.put(skill, engraving.id());
        s.character().data().markDirty();
        return ChangeResult.OK;
    }

    /** Sets (or clears with null) the crossed skill. */
    public ChangeResult setCross(PlayerSession s, String skill, boolean free) {
        BuildData.Chosen c = chosen(s);
        if (skill != null && skill.equals(c.cross)) return ChangeResult.SAME;
        if (s.level() < config.cross().unlockLevel()) return ChangeResult.LEVEL;
        if (skill != null) {
            SkillDef d = skills.apply(skill);
            if (d == null) return ChangeResult.UNKNOWN;
            if (d.classId().equals(s.classId()) || crossReject.containsKey(skill)) return ChangeResult.INELIGIBLE;
        }
        if (!free) {
            if (s.inCombat()) return ChangeResult.COMBAT;
            if (!atShrine(s)) return ChangeResult.PLACE;
            long cost = c.cross == null ? 0 : crossCost(s);
            if (cost > 0 && !pay(s, cost, "resonance_cross")) return ChangeResult.GOLD;
        }
        if (c.cross != null) cancelIfCasting(s, c.cross);
        c.cross = skill;
        c.crossChangedAt = System.currentTimeMillis();
        s.character().data().markDirty();
        return ChangeResult.OK;
    }

    /** Unlocks an engraving for the account, paying mastery-gated items and gold. {@code free} skips costs (admin). */
    public UnlockResult unlock(PlayerSession s, EngravingDef e, boolean free) {
        if (e.hidden()) return UnlockResult.HIDDEN;
        BuildData.Unlocks u = unlocks(s);
        if (u.unlocked.contains(e.id())) return UnlockResult.ALREADY;
        if (!free) {
            Tier t = config.tier(e.tier());
            if (u.mastery(e.skill()) < t.mastery()) return UnlockResult.MASTERY;
            for (Map.Entry<String, Integer> en : t.items().entrySet()) {
                if (count(s.player(), en.getKey()) < en.getValue()) return UnlockResult.ITEMS;
            }
            WalletService wallet = plugin.services().find(WalletService.class).orElse(null);
            if (t.gold() > 0 && (wallet == null || !wallet.has(s, Currency.GOLD, t.gold()))) return UnlockResult.GOLD;
            for (Map.Entry<String, Integer> en : t.items().entrySet()) take(s.player(), en.getKey(), en.getValue());
            if (t.gold() > 0 && !wallet.withdraw(s, Currency.GOLD, t.gold(), "engraving_unlock")) return UnlockResult.GOLD;
        }
        u.unlocked.add(e.id());
        s.account().data().markDirty();
        return UnlockResult.OK;
    }

    public boolean lock(PlayerSession s, EngravingDef e) {
        boolean removed = unlocks(s).unlocked.remove(e.id());
        if (removed) s.account().data().markDirty();
        return removed;
    }

    public void addMastery(PlayerSession s, String skill, int amount) {
        if (amount == 0 || skill == null) return;
        BuildData.Unlocks u = unlocks(s);
        u.mastery.merge(skill, amount, (a, b) -> Math.max(0, a + b));
        s.account().data().markDirty();
    }

    // ------------------------------------------------------------------ helpers

    public boolean hasGold(PlayerSession s, long gold) {
        WalletService wallet = plugin.services().find(WalletService.class).orElse(null);
        return wallet != null && wallet.has(s, Currency.GOLD, gold);
    }

    private boolean pay(PlayerSession s, long cost, String reason) {
        WalletService wallet = plugin.services().find(WalletService.class).orElse(null);
        return wallet != null && wallet.withdraw(s, Currency.GOLD, cost, reason);
    }

    private void cancelIfCasting(PlayerSession s, String skill) {
        if (engine == null) return;
        var st = engine.state(s);
        if (st.cast() != null && st.cast().skill.id().equals(skill)) engine.endCast(s, st, false);
    }

    /** Number of stackable items of a definition in the player's inventory. */
    public int count(Player p, String defId) {
        int n = 0;
        for (ItemStack it : p.getInventory().getStorageContents()) {
            if (it != null && defId.equals(items.defId(it).orElse(null))) n += it.getAmount();
        }
        return n;
    }

    private void take(Player p, String defId, int amount) {
        PlayerInventory inv = p.getInventory();
        ItemStack[] contents = inv.getStorageContents();
        int left = amount;
        for (int i = 0; i < contents.length && left > 0; i++) {
            ItemStack it = contents[i];
            if (it == null || !defId.equals(items.defId(it).orElse(null))) continue;
            int take = Math.min(left, it.getAmount());
            it.setAmount(it.getAmount() - take);
            left -= take;
            inv.setItem(i, it.getAmount() <= 0 ? null : it);
        }
        items.inventoryChanged(p);
    }
}
