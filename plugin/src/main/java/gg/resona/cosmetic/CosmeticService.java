package gg.resona.cosmetic;

import gg.resona.ResonaPlugin;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.cosmetic.data.CollectionData;
import gg.resona.cosmetic.data.CompanionData;
import gg.resona.cosmetic.data.WardrobeData;
import gg.resona.cosmetic.model.CosmeticDef;
import gg.resona.cosmetic.model.DyeDef;
import gg.resona.cosmetic.model.MountDef;
import gg.resona.cosmetic.model.PetDef;
import gg.resona.cosmetic.model.Source;
import gg.resona.cosmetic.wardrobe.Appearance;
import gg.resona.cosmetic.wardrobe.AppearanceCatalog;
import gg.resona.cosmetic.wardrobe.WardrobeLogic;
import gg.resona.hud.HudService;
import gg.resona.hud.Toast;
import gg.resona.item.ItemService;
import gg.resona.item.RpgItemView;
import gg.resona.item.model.BindRule;
import gg.resona.profile.DataKey;
import gg.resona.profile.PlayerSession;
import gg.resona.progression.achievement.AchievementDef;
import gg.resona.progression.achievement.AchievementService;
import net.kyori.adventure.text.Component;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.UUID;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Cosmetic collection (외형·염료·펫·탈것). Account-wide ownership, per-character wardrobe and companions. Nothing here
 * changes stats. Main thread only. See {@code docs/modules/diversity_cosmetics.md}.
 */
public final class CosmeticService {

    public static final DataKey<CollectionData> COLLECTION = DataKey.account("cosmetic.collection", CollectionData.class, CollectionData::new);
    public static final DataKey<WardrobeData> WARDROBE = DataKey.character("cosmetic.wardrobe", WardrobeData.class, WardrobeData::new);
    public static final DataKey<CompanionData> COMPANION = DataKey.character("cosmetic.companion", CompanionData.class, CompanionData::new);

    /** Content snapshot: replaced as a whole on reload. */
    public record Content(Map<String, PetDef> pets, Map<String, MountDef> mounts, Map<String, DyeDef> dyes,
                          Map<String, CosmeticDef> byItem, AppearanceCatalog appearances) {
        static final Content EMPTY = new Content(Map.of(), Map.of(), Map.of(), Map.of(), AppearanceCatalog.EMPTY);
    }

    public enum Exchange {
        OK, OWNED, NOT_EXCHANGEABLE, NO_TOKENS, UNAVAILABLE;

        public String id() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    private final ResonaPlugin plugin;
    private volatile Content content = Content.EMPTY;
    private Consumer<PlayerSession> onChange = s -> {
    };
    private Consumer<PlayerSession> onWardrobe = s -> {
    };
    /** Looks waiting to be granted next tick (equip unlock runs inside item rendering, so it is deferred). */
    private final Map<UUID, Set<String>> pendingLooks = new HashMap<>();
    /** Appearance names collected but not yet announced (one toast per batch, held while a menu is open). */
    private final Map<UUID, List<String>> unannounced = new HashMap<>();

    CosmeticService(ResonaPlugin plugin) {
        this.plugin = plugin;
    }

    void onChange(Consumer<PlayerSession> c) {
        onChange = c;
    }

    void onWardrobe(Consumer<PlayerSession> c) {
        onWardrobe = c;
    }

    void content(Content c) {
        content = c;
    }

    public Content content() {
        return content;
    }

    public ResonaPlugin plugin() {
        return plugin;
    }

    /** The player's session with a loaded character, or null. */
    public @Nullable PlayerSession session(Player p) {
        PlayerSession s = plugin.sessions().active(p);
        return s != null && s.hasCharacter() && !s.isLoading() ? s : null;
    }

    // ------------------------------------------------------------------ lookups

    public @Nullable PetDef pet(String id) {
        return id == null ? null : content.pets().get(id);
    }

    public @Nullable MountDef mount(String id) {
        return id == null ? null : content.mounts().get(id);
    }

    public @Nullable DyeDef dye(String id) {
        return id == null ? null : content.dyes().get(id);
    }

    public AppearanceCatalog appearances() {
        return content.appearances();
    }

    public @Nullable CosmeticDef def(Kind kind, String id) {
        return switch (kind) {
            case PET -> pet(id);
            case MOUNT -> mount(id);
            case DYE -> dye(id);
            case APPEARANCE -> null;
        };
    }

    /** Content cosmetics of a kind in display order (order, rarity, id). Appearances are not content defs. */
    public List<? extends CosmeticDef> defs(Kind kind) {
        Collection<? extends CosmeticDef> c = switch (kind) {
            case PET -> content.pets().values();
            case MOUNT -> content.mounts().values();
            case DYE -> content.dyes().values();
            case APPEARANCE -> List.of();
        };
        List<CosmeticDef> out = new ArrayList<>(c);
        out.sort(Comparator.comparingInt(CosmeticDef::order).thenComparing(d -> d.rarity().ordinal()).thenComparing(CosmeticDef::id));
        return out;
    }

    /** The cosmetic an unlock item teaches, or null. */
    public @Nullable CosmeticDef byItem(String itemId) {
        return itemId == null ? null : content.byItem().get(itemId);
    }

    /** The look a trophy token teaches when used (head ornaments, duelists' weapons), or null for any other item. */
    public @Nullable Appearance trophy(String itemId) {
        Appearance a = appearances().ofItem(itemId);
        return a != null && isTrophy(a) ? a : null;
    }

    public boolean isTrophy(Appearance a) {
        return trophyDef(a) != null;
    }

    private @Nullable gg.resona.item.model.ItemDef trophyDef(Appearance a) {
        return plugin.services().find(gg.resona.item.ItemService.class).flatMap(i -> i.def(a.id()))
                .filter(d -> d.category() == gg.resona.item.model.ItemCategory.TOKEN).orElse(null);
    }

    /** Where a trophy comes from, in the token's own words. */
    public List<Component> trophyLore(Appearance a) {
        gg.resona.item.model.ItemDef d = trophyDef(a);
        List<Component> out = new ArrayList<>();
        if (d != null) for (String l : d.flavor()) out.add(Text.noItalic(Text.mm("<c:muted>" + Text.escape(l) + "</c:muted>")));
        return out;
    }

    // ------------------------------------------------------------------ ownership

    private static Set<String> set(CollectionData d, Kind k) {
        return switch (k) {
            case APPEARANCE -> d.appearances;
            case DYE -> d.dyes;
            case PET -> d.pets;
            case MOUNT -> d.mounts;
        };
    }

    public CollectionData peek(PlayerSession s) {
        return s.account().data().get(COLLECTION);
    }

    /** Owns a pet, mount or dye; for appearances {@code id} is an appearance id (owning any item of its group). */
    public boolean owns(PlayerSession s, Kind kind, String id) {
        CollectionData d = peek(s);
        if (kind == Kind.APPEARANCE) {
            Appearance a = appearances().get(id);
            return a != null && ownsAppearance(d, a);
        }
        return set(d, kind).contains(id);
    }

    public boolean ownsAppearance(PlayerSession s, Appearance a) {
        return ownsAppearance(peek(s), a);
    }

    static boolean ownsAppearance(CollectionData d, Appearance a) {
        for (String i : a.items()) if (d.appearances.contains(i)) return true;
        return false;
    }

    public boolean isFresh(PlayerSession s, Kind kind, String id) {
        return peek(s).fresh.contains(kind.id() + ":" + id);
    }

    /** Owned entries that still exist in content. */
    public int count(PlayerSession s, Kind kind) {
        CollectionData d = peek(s);
        if (kind == Kind.APPEARANCE) return WardrobeLogic.owned(appearances().all(), a -> ownsAppearance(d, a));
        int n = 0;
        for (String id : set(d, kind)) if (def(kind, id) != null) n++;
        return n;
    }

    public int total(Kind kind) {
        return kind == Kind.APPEARANCE ? appearances().size() : defs(kind).size();
    }

    /** Count for the {@code cosmetics} achievement metric. */
    int metric(PlayerSession s, @Nullable String param) {
        if (param == null) {
            int n = 0;
            for (Kind k : Kind.values()) n += count(s, k);
            return n;
        }
        Kind k = Kind.parse(param);
        return k == null ? 0 : count(s, k);
    }

    /**
     * Grants a cosmetic. For appearances {@code id} is an item definition id. False when unknown or already owned.
     *
     * @param notify toast + chat line to the player
     */
    public boolean grant(PlayerSession s, Kind kind, String id, boolean notify) {
        Component name;
        if (kind == Kind.APPEARANCE) {
            Appearance a = appearances().ofItem(id);
            if (a == null) return false;
            CollectionData d = peek(s);
            boolean had = ownsAppearance(d, a);
            if (d.appearances.contains(id)) return false;
            s.account().get(COLLECTION).appearances.add(id);
            if (had) return true; // another item of a look already owned: recorded silently
            s.account().get(COLLECTION).fresh.add(kind.id() + ":" + a.id());
            name = Component.text(a.name());
        } else {
            CosmeticDef def = def(kind, id);
            if (def == null) return false;
            CollectionData d = s.account().get(COLLECTION);
            if (!set(d, kind).add(id)) return false;
            d.fresh.add(kind.id() + ":" + id);
            name = Component.text(def.name());
        }
        Player p = s.player();
        if (notify && p.isOnline()) {
            if (kind == Kind.APPEARANCE) {
                // several looks often arrive together (a set put on): one toast per batch, after any open menu closes
                List<String> batch = unannounced.computeIfAbsent(p.getUniqueId(), k -> new ArrayList<>());
                batch.add(net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(name));
                if (batch.size() == 1) plugin.getServer().getScheduler().runTaskLater(plugin, () -> announceLooks(p), 5L);
            } else {
                HudService hud = plugin.services().find(HudService.class).orElse(null);
                Component line = Messages.get("cosmetic.grant." + kind.id(), Text.ph("name", name));
                if (hud != null) hud.notify(p, Toast.of(Toast.Kind.ACHIEVE, line).withPriority(Toast.Priority.HIGH).withMillis(4500));
                Messages.send(p, "cosmetic.grant.chat", Text.ph("line", line));
                p.playSound(p.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.5f, 1.4f);
            }
        }
        onChange.accept(s);
        return true;
    }

    /** Removes a cosmetic (admin). For appearances {@code id} may be an appearance or item id (removes the whole group). */
    public boolean revoke(PlayerSession s, Kind kind, String id) {
        CollectionData d = s.account().get(COLLECTION);
        boolean had;
        if (kind == Kind.APPEARANCE) {
            Appearance a = appearances().get(id);
            if (a == null) a = appearances().ofItem(id);
            if (a == null) return false;
            had = d.appearances.removeAll(a.items());
            d.fresh.remove(kind.id() + ":" + a.id());
        } else {
            had = set(d, kind).remove(id);
            d.fresh.remove(kind.id() + ":" + id);
        }
        if (had) {
            if (kind == Kind.PET || kind == Kind.MOUNT) {
                CompanionData c = s.character().peek(COMPANION);
                if (kind == Kind.PET && id.equals(c.pet)) s.character().get(COMPANION).pet = null;
                if (kind == Kind.MOUNT && id.equals(c.mount)) s.character().get(COMPANION).mount = null;
            }
            onChange.accept(s);
            onWardrobe.accept(s);
        }
        return had;
    }

    /** Clears the whole collection and this character's choices (admin). */
    public void reset(PlayerSession s) {
        s.account().data().set(COLLECTION, new CollectionData());
        s.account().data().markDirty();
        s.character().data().set(WARDROBE, new WardrobeData());
        s.character().data().set(COMPANION, new CompanionData());
        s.character().data().markDirty();
        onChange.accept(s);
        onWardrobe.accept(s);
    }

    public void markSeen(PlayerSession s, Kind kind) {
        CollectionData d = peek(s);
        String prefix = kind.id() + ":";
        if (d.fresh.stream().noneMatch(f -> f.startsWith(prefix))) return;
        s.account().get(COLLECTION).fresh.removeIf(f -> f.startsWith(prefix));
    }

    /** Newest owned entries (fresh first, then insertion order from the end), at most {@code max}. */
    public List<String> recent(PlayerSession s, Kind kind, int max) {
        List<String> ids = new ArrayList<>();
        CollectionData d = peek(s);
        if (kind == Kind.APPEARANCE) {
            List<String> items = new ArrayList<>(d.appearances);
            for (int i = items.size() - 1; i >= 0 && ids.size() < max; i--) {
                Appearance a = appearances().ofItem(items.get(i));
                if (a != null && !ids.contains(a.name())) ids.add(a.name());
            }
            return ids;
        }
        List<String> owned = new ArrayList<>(set(d, kind));
        for (int i = owned.size() - 1; i >= 0 && ids.size() < max; i--) {
            CosmeticDef def = def(kind, owned.get(i));
            if (def != null) ids.add(def.name());
        }
        return ids;
    }

    /**
     * Shows the collected-looks toast: one line for one look, "name and N more" for a batch. Waits while the player
     * has a menu open (the toast would cover it) and runs again when it closes ({@link #menuClosed}).
     */
    void announceLooks(Player p) {
        if (!p.isOnline()) {
            unannounced.remove(p.getUniqueId());
            return;
        }
        if (menuOpen(p)) return;
        List<String> batch = unannounced.remove(p.getUniqueId());
        if (batch == null || batch.isEmpty()) return;
        HudService hud = plugin.services().find(HudService.class).orElse(null);
        Component line = batch.size() == 1
                ? Messages.get("cosmetic.grant.appearance", Text.ph("name", batch.getFirst()))
                : Messages.get("cosmetic.grant.appearance_many", Text.ph("name", batch.getFirst()), Text.ph("more", batch.size() - 1));
        if (hud != null) hud.notify(p, Toast.of(Toast.Kind.LOOT, line).withPriority(Toast.Priority.LOW).withMillis(3000));
        else p.sendMessage(line);
    }

    /** A container closed: announce looks that waited for it. */
    void menuClosed(Player p) {
        if (unannounced.containsKey(p.getUniqueId())) {
            plugin.getServer().getScheduler().runTaskLater(plugin, () -> announceLooks(p), 2L);
        }
    }

    private static boolean menuOpen(Player p) {
        var type = p.getOpenInventory().getType();
        return type != org.bukkit.event.inventory.InventoryType.CRAFTING && type != org.bukkit.event.inventory.InventoryType.CREATIVE;
    }

    void forget(UUID player) {
        pendingLooks.remove(player);
        unannounced.remove(player);
    }

    // ------------------------------------------------------------------ automatic sources

    /**
     * Character load: grants starter cosmetics and achievement rewards already earned (retroactive, also after new
     * content). Looks are not seeded from the codex: a codex entry only proves the item was held once (§2).
     */
    void sync(PlayerSession s) {
        for (Kind k : List.of(Kind.DYE, Kind.PET, Kind.MOUNT)) {
            for (CosmeticDef def : defs(k)) {
                if (set(peek(s), k).contains(def.id())) continue;
                for (Source src : def.sources()) {
                    if (src.type() == Source.Type.STARTER) {
                        grant(s, k, def.id(), false);
                        break;
                    }
                    if (src.type() == Source.Type.ACHIEVEMENT && achievementTier(s, src.ref()) >= src.number()) {
                        grant(s, k, def.id(), true);
                        break;
                    }
                }
            }
        }
    }

    private int achievementTier(PlayerSession s, String id) {
        AchievementService a = plugin.services().find(AchievementService.class).orElse(null);
        if (a == null) return 0;
        AchievementDef def = a.def(id);
        return def == null ? 0 : a.tier(s, def);
    }

    /** An achievement tier unlocked: grant cosmetics with a matching achievement source. */
    void onAchievement(PlayerSession s, String id, long tier) {
        for (Kind k : List.of(Kind.DYE, Kind.PET, Kind.MOUNT)) {
            for (CosmeticDef def : defs(k)) {
                for (Source src : def.sources()) {
                    if (src.type() == Source.Type.ACHIEVEMENT && id.equals(src.ref()) && tier >= src.number()) {
                        grant(s, k, def.id(), true);
                        break;
                    }
                }
            }
        }
    }

    /**
     * Whether wearing {@code v} teaches its look to the account {@code account}: gear that never binds (rolled base
     * gear) teaches when worn; gear that binds (sets, legendaries: bind on equip) teaches only once it is bound to
     * this account. Holding, buying or passing an item around teaches nothing (§2 해금).
     */
    public static boolean teachesLook(RpgItemView v, UUID account) {
        return teachesLook(v.bindRule(), v.boundTo().orElse(null), account);
    }

    /** {@link #teachesLook(RpgItemView, UUID)} on plain values: effective bind rule and current owner (null = unbound). */
    public static boolean teachesLook(BindRule rule, @Nullable UUID boundTo, UUID account) {
        if (rule == BindRule.NONE) return true;
        return account.equals(boundTo);
    }

    /**
     * The character's usable equipped gear (held weapon, worn armor) as the item renderer sees it: looks not yet
     * owned that this gear teaches are granted on the next tick. Called from {@code LookProvider} whenever the
     * equipment tooltip context is built (equip, bind, level-up, load), so no separate inventory scan is needed.
     */
    public void noteEquipped(PlayerSession s, List<RpgItemView> equipped) {
        if (equipped.isEmpty() || !s.hasCharacter()) return;
        CollectionData d = peek(s);
        Set<String> want = null;
        for (RpgItemView v : equipped) {
            String id = v.defId();
            if (d.appearances.contains(id) || appearances().ofItem(id) == null || !teachesLook(v, s.account().uuid())) continue;
            if (want == null) want = new LinkedHashSet<>();
            want.add(id);
        }
        if (want == null) return;
        UUID uid = s.player().getUniqueId();
        Set<String> pending = pendingLooks.get(uid);
        if (pending != null) {
            pending.addAll(want);
            return;
        }
        pendingLooks.put(uid, want);
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            Set<String> ids = pendingLooks.remove(uid);
            if (ids == null || session(s.player()) != s) return;
            for (String id : ids) grant(s, Kind.APPEARANCE, id, true);
        });
    }

    // ------------------------------------------------------------------ token exchange

    public Exchange exchange(PlayerSession s, Kind kind, String id) {
        CosmeticDef def = def(kind, id);
        if (def == null) return Exchange.UNAVAILABLE;
        if (owns(s, kind, id)) return Exchange.OWNED;
        int cost = def.tokenCost();
        if (cost <= 0) return Exchange.NOT_EXCHANGEABLE;
        AchievementService a = plugin.services().find(AchievementService.class).orElse(null);
        if (a == null) return Exchange.UNAVAILABLE;
        if (!a.spendTokens(s, cost, "cosmetic:" + kind.id() + ":" + id)) return Exchange.NO_TOKENS;
        grant(s, kind, id, true);
        return Exchange.OK;
    }

    public int tokens(PlayerSession s) {
        return plugin.services().find(AchievementService.class).map(a -> a.tokens(s)).orElse(0);
    }

    // ------------------------------------------------------------------ wardrobe

    public WardrobeData wardrobe(PlayerSession s) {
        return s.character().peek(WARDROBE);
    }

    /** Sets the look of a kind: an owned appearance id, {@link WardrobeData#HIDDEN} for helmets, or null = own look. */
    public boolean setLook(PlayerSession s, String kind, @Nullable String choice) {
        if (choice != null) {
            if (!WardrobeLogic.validChoice(kind, choice, appearances())) return false;
            if (!WardrobeData.HIDDEN.equals(choice) && !ownsAppearance(s, appearances().get(choice))) return false;
        }
        WardrobeData w = s.character().get(WARDROBE);
        if (choice == null) w.looks.remove(kind);
        else w.looks.put(kind, choice);
        onWardrobe.accept(s);
        onChange.accept(s);
        return true;
    }

    /** Sets the dye of an armor slot key (helmet/chest/legs/boots), or clears it with null. */
    public boolean setDye(PlayerSession s, String slot, @Nullable String dyeId) {
        if (dyeId != null && (dye(dyeId) == null || !owns(s, Kind.DYE, dyeId))) return false;
        WardrobeData w = s.character().get(WARDROBE);
        if (dyeId == null) w.dyes.remove(slot);
        else w.dyes.put(slot, dyeId);
        onWardrobe.accept(s);
        onChange.accept(s);
        return true;
    }

    /** Re-renders the wearer's items (looks are part of the render signature). */
    void rerender(PlayerSession s) {
        ItemService items = plugin.services().find(ItemService.class).orElse(null);
        if (items != null && s.player().isOnline()) items.refreshTooltips(s.player());
    }

    /** Ordered map of every dye (display order). */
    public Map<String, DyeDef> dyesOrdered() {
        Map<String, DyeDef> out = new LinkedHashMap<>();
        for (CosmeticDef d : defs(Kind.DYE)) out.put(d.id(), (DyeDef) d);
        return out;
    }
}
