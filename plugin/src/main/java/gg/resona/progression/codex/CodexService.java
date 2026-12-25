package gg.resona.progression.codex;

import gg.resona.core.balance.Balance.MobRank;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.hud.Toast;
import gg.resona.item.model.ItemCategory;
import gg.resona.item.model.ItemDef;
import gg.resona.mob.model.MobDef;
import gg.resona.profile.DataKey;
import gg.resona.profile.PlayerSession;
import gg.resona.progression.Ctx;
import gg.resona.progression.ProgressionConfig;
import gg.resona.progression.ProgressionContent;
import gg.resona.stat.Stat;
import gg.resona.stat.StatAccumulator;
import gg.resona.stat.StatProvider;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * The codex (도감), shared by every character of an account: monster kill milestones with their small permanent
 * bonuses ({@link StatProvider}), discovered items per category, discovered zones and points of interest, and lore
 * entries. Main thread only.
 */
public final class CodexService implements StatProvider {

    public static final DataKey<CodexData> DATA = DataKey.account("progression.codex", CodexData.class, CodexData::new);
    /** Milestone (1-based) from which the hunter's note of a monster is shown. */
    public static final int NOTE_TIER = 3;

    /** A lore unlock trigger, indexed by kind and value. */
    private record Trigger(LoreDef lore, int min, int eq) {
        Trigger(LoreDef lore, int min) {
            this(lore, min, 0);
        }

        boolean met(long v) {
            return eq > 0 ? v == eq : v >= min;
        }
    }

    private final Ctx ctx;
    private Map<LoreDef.UnlockKind, Map<String, List<Trigger>>> index = Map.of();
    private int indexGeneration = -1;
    private Map<ItemCategory, List<ItemDef>> itemsByCategory = Map.of();
    private int itemsGeneration = -1;
    private Consumer<PlayerSession> onChange = s -> {
    };

    public CodexService(Ctx ctx) {
        this.ctx = ctx;
    }

    public void onChange(Consumer<PlayerSession> listener) {
        this.onChange = listener;
    }

    private CodexData read(PlayerSession s) {
        return s.account().data().get(DATA);
    }

    private CodexData write(PlayerSession s) {
        return s.account().get(DATA);
    }

    // ------------------------------------------------------------------ monsters

    public long kills(PlayerSession s, String mob) {
        return read(s).kills.getOrDefault(mob, 0L);
    }

    public long[] milestones(@Nullable MobDef def) {
        return ctx.config().milestones(def == null ? MobRank.NORMAL : def.rank());
    }

    /** Milestones reached for a monster (0..4). */
    public int tier(PlayerSession s, MobDef def) {
        return CodexMath.tier(kills(s, def.id()), milestones(def));
    }

    /** Monster definitions shown in the codex (those with a codex category), by category then level. */
    public List<MobDef> monsters() {
        if (ctx.mobs == null) return List.of();
        return ctx.mobs.defs().stream()
                .filter(m -> m.codex() != null && !m.codex().isEmpty())
                // the pieces a boss comes apart into are not animals of their own, unless someone wrote about them
                .filter(m -> note(m.id()) != null || !gg.resona.mob.rule.RuleBook.bodies().contains(m.id()))
                .sorted(java.util.Comparator.comparing((MobDef m) -> m.codex()).thenComparingInt(m -> m.level().min()).thenComparing(MobDef::id))
                .toList();
    }

    public @Nullable MonsterNote note(String mob) {
        return ctx.content().notesByMob().get(mob);
    }

    /**
     * Admin/QA: sets the kill count of codex monsters directly ({@code mob} = an id or {@code all}), without lore
     * unlocks or toasts. Returns how many monsters were set.
     */
    public int setKills(PlayerSession s, String mob, long kills) {
        int n = 0;
        for (MobDef m : monsters()) {
            if (!mob.equals("all") && !m.id().equals(mob)) continue;
            write(s).kills.put(m.id(), Math.max(0L, kills));
            n++;
        }
        if (n > 0) {
            ctx.plugin.stats().markDirty(s);
            onChange.accept(s);
        }
        return n;
    }

    /** Counts a kill. Returns the milestones newly reached (empty when none). */
    public int onKill(PlayerSession s, String mob) {
        MobDef def = ctx.mobs == null ? null : ctx.mobs.def(mob).orElse(null);
        if (def == null || def.codex() == null || def.codex().isEmpty()) return 0;
        long[] ms = milestones(def);
        long before = kills(s, mob);
        long after = before + 1;
        write(s).kills.put(mob, after);
        int t0 = CodexMath.tier(before, ms);
        int t1 = CodexMath.tier(after, ms);
        for (Trigger t : triggers(LoreDef.UnlockKind.KILL, mob)) {
            if (after >= t.min()) unlockLore(s, t.lore().id(), true);
        }
        if (t1 > t0) {
            ctx.plugin.stats().markDirty(s);
            Player p = s.player();
            if (ctx.hud != null) {
                ctx.hud.notify(p, Toast.of(Toast.Kind.LEVEL, Messages.get("progression.codex.toast.milestone",
                                Text.ph("mob", def.name()), Text.ph("tier", t1), Text.ph("max", ms.length)))
                        .withPriority(t1 >= ms.length ? Toast.Priority.HIGH : Toast.Priority.NORMAL).withKey("codex:" + mob));
            }
            p.playSound(p.getLocation(), Sound.ITEM_BOOK_PAGE_TURN, 0.8f, 1.1f);
            onChange.accept(s);
        }
        return t1 - t0;
    }

    /** Monsters with at least one milestone. */
    public int monstersSeen(PlayerSession s) {
        int n = 0;
        for (MobDef m : monsters()) if (tier(s, m) > 0) n++;
        return n;
    }

    /** Monsters with every milestone. */
    public int monstersComplete(PlayerSession s) {
        int n = 0;
        for (MobDef m : monsters()) if (tier(s, m) >= milestones(m).length) n++;
        return n;
    }

    /** Sum of milestones, optionally of one codex category. */
    public int monsterTiers(PlayerSession s, @Nullable String category) {
        int n = 0;
        for (MobDef m : monsters()) {
            if (category != null && !category.isEmpty() && !category.equalsIgnoreCase(m.codex())) continue;
            n += tier(s, m);
        }
        return n;
    }

    /** Milestones per codex category (bonus input). */
    public Map<String, Integer> tiersByCategory(PlayerSession s) {
        Map<String, Integer> out = new HashMap<>();
        for (MobDef m : monsters()) {
            int t = tier(s, m);
            if (t > 0) out.merge(m.codex().toLowerCase(Locale.ROOT), t, Integer::sum);
        }
        return out;
    }

    public Map<Stat, Double> bonuses(PlayerSession s) {
        return CodexMath.bonuses(tiersByCategory(s), ctx.config().bonuses());
    }

    @Override
    public void contribute(PlayerSession s, StatAccumulator acc) {
        if (!s.hasCharacter()) return;
        for (Map.Entry<Stat, Double> e : bonuses(s).entrySet()) acc.add(e.getKey(), e.getValue());
    }

    // ------------------------------------------------------------------ items

    /** Item definitions of a codex category (config {@code codex.item-categories}), by rarity then id. */
    public List<ItemDef> items(ItemCategory c) {
        rebuildItems();
        return itemsByCategory.getOrDefault(c, List.of());
    }

    public List<ItemCategory> itemCategories() {
        return ctx.config().itemCategories();
    }

    public boolean discovered(PlayerSession s, String itemId) {
        return read(s).items.contains(itemId);
    }

    /** Discovered item definitions in a category (null = every codex category). */
    public int itemsFound(PlayerSession s, @Nullable ItemCategory c) {
        rebuildItems();
        Set<String> have = read(s).items;
        int n = 0;
        for (Map.Entry<ItemCategory, List<ItemDef>> e : itemsByCategory.entrySet()) {
            if (c != null && e.getKey() != c) continue;
            for (ItemDef d : e.getValue()) if (have.contains(d.id())) n++;
        }
        return n;
    }

    public int itemsTotal(@Nullable ItemCategory c) {
        rebuildItems();
        if (c != null) return itemsByCategory.getOrDefault(c, List.of()).size();
        int n = 0;
        for (List<ItemDef> l : itemsByCategory.values()) n += l.size();
        return n;
    }

    /** Records a newly held item definition. True when it was new to the codex. */
    public boolean discoverItem(PlayerSession s, String itemId, boolean notify) {
        if (itemId == null || ctx.items == null) return false;
        ItemDef d = ctx.items.def(itemId).orElse(null);
        if (d == null) return false;
        for (Trigger t : triggers(LoreDef.UnlockKind.ITEM, itemId)) unlockLore(s, t.lore().id(), notify);
        if (!itemCategories().contains(d.category()) || read(s).items.contains(itemId)) return false;
        write(s).items.add(itemId);
        if (notify && ctx.hud != null) {
            ctx.hud.notify(s.player(), Toast.of(Toast.Kind.INFO, Messages.get("progression.codex.toast.item",
                    Text.ph("item", Text.mm(d.rarity() == null ? Text.escape(d.name()) : "<c:" + d.rarity().paletteTag() + ">" + Text.escape(d.name()) + "</c:" + d.rarity().paletteTag() + ">"))))
                    .withPriority(Toast.Priority.LOW).withKey("codex:item"));
        }
        onChange.accept(s);
        return true;
    }

    /** Records every custom item in the player's inventory (character load, codex open). Returns new entries. */
    public int scanInventory(PlayerSession s) {
        if (ctx.items == null) return 0;
        int n = 0;
        for (ItemStack st : s.player().getInventory().getContents()) {
            if (st == null || st.isEmpty()) continue;
            String id = ctx.items.defId(st).orElse(null);
            if (id != null && discoverItem(s, id, false)) n++;
        }
        return n;
    }

    private void rebuildItems() {
        int gen = ctx.content().generation();
        if (gen == itemsGeneration && !itemsByCategory.isEmpty()) return;
        Map<ItemCategory, List<ItemDef>> m = new EnumMap<>(ItemCategory.class);
        if (ctx.items != null) {
            List<ItemCategory> cats = itemCategories();
            for (ItemDef d : ctx.items.defs()) {
                if (cats.contains(d.category())) m.computeIfAbsent(d.category(), k -> new ArrayList<>()).add(d);
            }
            for (List<ItemDef> l : m.values()) {
                l.sort(java.util.Comparator.comparingInt((ItemDef d) -> d.rarity() == null ? 0 : d.rarity().ordinal())
                        .thenComparingInt(ItemDef::requiredLevel).thenComparing(ItemDef::id));
            }
        }
        itemsByCategory = m;
        itemsGeneration = gen;
    }

    // ------------------------------------------------------------------ places

    public Set<String> zones(PlayerSession s) {
        return java.util.Collections.unmodifiableSet(read(s).zones);
    }

    public Set<String> pois(PlayerSession s) {
        return java.util.Collections.unmodifiableSet(read(s).pois);
    }

    public boolean discoverZone(PlayerSession s, String zone, boolean notify) {
        if (zone == null || ctx.zones == null) return false;
        String id = ctx.zones.canonical(zone);
        if (id == null) return false;
        boolean added = !read(s).zones.contains(id) && write(s).zones.add(id);
        for (Trigger t : triggers(LoreDef.UnlockKind.ZONE, id)) unlockLore(s, t.lore().id(), notify);
        if (added) onChange.accept(s);
        return added;
    }

    public boolean discoverPoi(PlayerSession s, String poi, @Nullable String codexLore, boolean notify) {
        if (poi == null) return false;
        boolean added = !read(s).pois.contains(poi) && write(s).pois.add(poi);
        if (codexLore != null && !codexLore.isEmpty()) unlockLore(s, codexLore, notify);
        for (Trigger t : triggers(LoreDef.UnlockKind.POI, poi)) unlockLore(s, t.lore().id(), notify);
        if (added) onChange.accept(s);
        return added;
    }

    // ------------------------------------------------------------------ lore

    public boolean loreUnlocked(PlayerSession s, String id) {
        return read(s).lore.contains(id);
    }

    public boolean loreRead(PlayerSession s, String id) {
        return read(s).read.contains(id);
    }

    /** Unlocked lore entries that still exist in content. */
    /** Number of lore entries in the content. */
    public int loreTotal() {
        return ctx.content().loreMap().size();
    }

    public int loreCount(PlayerSession s) {
        int n = 0;
        for (String id : read(s).lore) if (ctx.content().loreMap().containsKey(id)) n++;
        return n;
    }

    public void markRead(PlayerSession s, String id) {
        if (!read(s).read.contains(id)) write(s).read.add(id);
    }

    /** Unlocks a lore entry. True when it was new. */
    public boolean unlockLore(PlayerSession s, String id, boolean notify) {
        LoreDef l = ctx.content().loreMap().get(id);
        if (l == null || read(s).lore.contains(id)) return false;
        write(s).lore.add(id);
        if (notify) {
            Player p = s.player();
            if (ctx.hud != null) {
                ctx.hud.notify(p, Toast.of(Toast.Kind.INFO, Messages.get("progression.codex.toast.lore", Text.ph("title", Text.mm(l.title()))))
                        .withPriority(Toast.Priority.NORMAL));
            }
            Messages.send(p, "progression.codex.lore_chat", Text.ph("title", Text.mm(l.title())));
            p.playSound(p.getLocation(), Sound.ITEM_BOOK_PUT, 0.8f, 1.0f);
        }
        onChange.accept(s);
        return true;
    }

    public void onQuest(PlayerSession s, String quest) {
        for (Trigger t : triggers(LoreDef.UnlockKind.QUEST, quest)) unlockLore(s, t.lore().id(), true);
    }

    public void onTalk(PlayerSession s, String npc) {
        for (Trigger t : triggers(LoreDef.UnlockKind.TALK, npc)) unlockLore(s, t.lore().id(), true);
    }

    /** Unlocks flag lore whose flag reached its minimum. */
    public void checkFlags(PlayerSession s, boolean notify) {
        if (ctx.dialogue == null) return;
        for (Map.Entry<String, List<Trigger>> e : index().getOrDefault(LoreDef.UnlockKind.FLAG, Map.of()).entrySet()) {
            int v = -1;
            for (Trigger t : e.getValue()) {
                if (read(s).lore.contains(t.lore().id())) continue;
                if (v < 0) v = Math.max(0, ctx.dialogue.flag(s, e.getKey()));
                if (t.met(v)) unlockLore(s, t.lore().id(), notify);
            }
        }
    }

    /**
     * Catches up on everything that happened while the codex could not see it (character load): zones and points of
     * interest the zone module remembers, flags, finished quests, met NPCs and the inventory. Shows one summary line
     * instead of a toast per entry.
     */
    public void sync(PlayerSession s, @Nullable Predicate<String> questDone) {
        int lore = read(s).lore.size();
        if (ctx.zones != null) {
            for (String z : ctx.zones.discoveredZones(s)) discoverZone(s, z, false);
            for (String poi : ctx.zones.discoveredPois(s)) {
                String codex = ctx.zones.poi(poi).map(gg.resona.zone.model.PoiDef::codex).orElse(null);
                discoverPoi(s, poi, codex, false);
            }
        }
        checkFlags(s, false);
        if (questDone != null) {
            for (Map.Entry<String, List<Trigger>> e : index().getOrDefault(LoreDef.UnlockKind.QUEST, Map.of()).entrySet()) {
                if (questDone.test(e.getKey())) for (Trigger t : e.getValue()) unlockLore(s, t.lore().id(), false);
            }
        }
        if (ctx.dialogue != null) {
            for (Map.Entry<String, List<Trigger>> e : index().getOrDefault(LoreDef.UnlockKind.TALK, Map.of()).entrySet()) {
                if (ctx.dialogue.hasMet(s, e.getKey())) for (Trigger t : e.getValue()) unlockLore(s, t.lore().id(), false);
            }
        }
        for (Map.Entry<String, List<Trigger>> e : index().getOrDefault(LoreDef.UnlockKind.KILL, Map.of()).entrySet()) {
            long k = kills(s, e.getKey());
            for (Trigger t : e.getValue()) if (k >= t.min()) unlockLore(s, t.lore().id(), false);
        }
        scanInventory(s);
        int added = read(s).lore.size() - lore;
        if (added > 0) Messages.send(s.player(), "progression.codex.lore_sync", Text.ph("count", added));
    }

    private List<Trigger> triggers(LoreDef.UnlockKind kind, String value) {
        Map<String, List<Trigger>> m = index().get(kind);
        if (m == null) return List.of();
        return m.getOrDefault(value, List.of());
    }

    private Map<LoreDef.UnlockKind, Map<String, List<Trigger>>> index() {
        ProgressionContent c = ctx.content();
        if (c.generation() == indexGeneration) return index;
        Map<LoreDef.UnlockKind, Map<String, List<Trigger>>> m = new EnumMap<>(LoreDef.UnlockKind.class);
        for (LoreDef l : c.lore()) {
            for (LoreDef.Unlock u : l.unlocks()) {
                m.computeIfAbsent(u.kind(), k -> new HashMap<>()).computeIfAbsent(u.value(), k -> new ArrayList<>())
                        .add(new Trigger(l, u.kind() == LoreDef.UnlockKind.FLAG || u.kind() == LoreDef.UnlockKind.KILL ? u.min() : 1,
                                u.kind() == LoreDef.UnlockKind.FLAG ? u.eq() : 0));
            }
        }
        index = m;
        indexGeneration = c.generation();
        return m;
    }

    /** Admin: wipes the whole codex of the account. */
    public void reset(PlayerSession s) {
        s.account().data().set(DATA, new CodexData());
        s.account().data().markDirty();
        ctx.plugin.stats().markDirty(s);
        onChange.accept(s);
    }

    ProgressionConfig config() {
        return ctx.config();
    }
}
