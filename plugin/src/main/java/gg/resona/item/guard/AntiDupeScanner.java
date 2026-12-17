package gg.resona.item.guard;

import gg.resona.ResonaPlugin;
import gg.resona.item.ItemService;
import gg.resona.item.equip.AccessorySlot;
import gg.resona.item.equip.EquipmentManager;
import gg.resona.profile.PlayerSession;
import org.bukkit.GameMode;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Background duplicate-UID detection. A cycle starts every {@code interval-seconds}; online players are scanned
 * a few per tick within a time budget (inventory incl. armor/off-hand, cursor, ender chest, accessory slots).
 * Because a cycle spans several ticks, an item legitimately moved between players mid-cycle could be seen
 * twice, so every suspect UID is re-verified by an immediate synchronous rescan of the players involved
 * before it is reported (and optionally confiscated, keeping one copy). Creative-mode players are skipped.
 */
public final class AntiDupeScanner {

    public enum Where { INVENTORY, CURSOR, ENDER, ACCESSORY }

    public record Place(UUID player, String name, Where where, int slot, AccessorySlot accessory) {
        public String describe() {
            return name + ":" + where.name().toLowerCase(java.util.Locale.ROOT)
                    + (where == Where.ACCESSORY ? "/" + accessory.key() : where == Where.CURSOR ? "" : "#" + slot);
        }
    }

    private final ResonaPlugin plugin;
    private final ItemService items;
    private final EquipmentManager equipment;
    private boolean enabled = true;
    private long intervalMs = 120_000;
    private int playersPerTick = 4;
    private long budgetNanos = 1_500_000;
    private boolean confiscate;

    private final ArrayDeque<UUID> cycle = new ArrayDeque<>();
    private final Map<String, List<Place>> seen = new HashMap<>();
    private boolean inCycle;
    private long nextCycleAt;
    private long duplicatesFound;

    public AntiDupeScanner(ResonaPlugin plugin, ItemService items, EquipmentManager equipment) {
        this.plugin = plugin;
        this.items = items;
        this.equipment = equipment;
    }

    public void configure(ConfigurationSection c) {
        if (c == null) return;
        enabled = c.getBoolean("enabled", enabled);
        intervalMs = Math.max(10, c.getLong("interval-seconds", intervalMs / 1000)) * 1000;
        playersPerTick = Math.max(1, c.getInt("players-per-tick", playersPerTick));
        budgetNanos = Math.max(100_000, (long) (c.getDouble("budget-ms", budgetNanos / 1e6) * 1e6));
        confiscate = c.getBoolean("confiscate", confiscate);
        nextCycleAt = System.currentTimeMillis() + intervalMs;
    }

    public long duplicatesFound() {
        return duplicatesFound;
    }

    /** Runs every tick. */
    public void tick() {
        if (!enabled) return;
        if (cycle.isEmpty()) {
            if (inCycle) finishCycle();
            if (System.currentTimeMillis() >= nextCycleAt) startCycle();
            return;
        }
        long start = System.nanoTime();
        int n = 0;
        while (!cycle.isEmpty() && n < playersPerTick && System.nanoTime() - start < budgetNanos) {
            Player p = plugin.getServer().getPlayer(cycle.poll());
            if (p != null) scan(p, seen);
            n++;
        }
    }

    private void startCycle() {
        nextCycleAt = System.currentTimeMillis() + intervalMs;
        seen.clear();
        for (Player p : plugin.getServer().getOnlinePlayers()) cycle.add(p.getUniqueId());
        inCycle = !cycle.isEmpty();
    }

    private void finishCycle() {
        inCycle = false;
        List<String> suspects = new ArrayList<>();
        Set<UUID> involved = new LinkedHashSet<>();
        for (Map.Entry<String, List<Place>> e : seen.entrySet()) {
            if (e.getValue().size() < 2) continue;
            suspects.add(e.getKey());
            for (Place pl : e.getValue()) involved.add(pl.player());
        }
        seen.clear();
        if (suspects.isEmpty()) return;
        Map<String, List<Place>> fresh = rescan(involved);
        for (String uid : suspects) {
            List<Place> places = fresh.getOrDefault(uid, List.of());
            if (places.size() > 1) report(uid, places);
        }
    }

    /** Immediate scan of the given online players, in a stable order. */
    private Map<String, List<Place>> rescan(Set<UUID> players) {
        Map<String, List<Place>> fresh = new HashMap<>();
        List<Player> list = new ArrayList<>();
        for (UUID id : players) {
            Player p = plugin.getServer().getPlayer(id);
            if (p != null) list.add(p);
        }
        list.sort(Comparator.comparing(Player::getUniqueId));
        for (Player p : list) scan(p, fresh);
        return fresh;
    }

    /** Synchronous scan of every online player for one UID (admin command). */
    public List<Place> locate(String uid) {
        Set<UUID> all = new LinkedHashSet<>();
        for (Player p : plugin.getServer().getOnlinePlayers()) all.add(p.getUniqueId());
        return rescan(all).getOrDefault(uid, List.of());
    }

    private void report(String uid, List<Place> places) {
        duplicatesFound++;
        StringBuilder sb = new StringBuilder();
        for (Place pl : places) sb.append(' ').append(pl.describe());
        String def = defOf(places.getFirst());
        plugin.getLogger().warning("[audit] Duplicate item uid " + uid + " (" + def + ") in " + places.size() + " places:" + sb);
        if (!confiscate) return;
        for (int i = 1; i < places.size(); i++) confiscate(places.get(i), uid);
    }

    private String defOf(Place pl) {
        Player p = plugin.getServer().getPlayer(pl.player());
        if (p == null) return "?";
        ItemStack it = stackAt(p, pl);
        return it == null ? "accessory" : items.defId(it).orElse("?");
    }

    private ItemStack stackAt(Player p, Place pl) {
        return switch (pl.where()) {
            case INVENTORY -> p.getInventory().getItem(pl.slot());
            case CURSOR -> p.getItemOnCursor();
            case ENDER -> p.getEnderChest().getItem(pl.slot());
            case ACCESSORY -> null;
        };
    }

    private void confiscate(Place pl, String uid) {
        Player p = plugin.getServer().getPlayer(pl.player());
        if (p == null) return;
        PlayerSession s = plugin.sessions().active(p);
        if (pl.where() == Where.ACCESSORY) {
            if (s == null) return;
            ItemStack it = equipment.accessory(s, pl.accessory());
            if (it == null || !uid.equals(items.uid(it).orElse(null))) return;
            equipment.confiscateAccessory(s, pl.accessory());
            logConfiscated(p, pl, it);
            return;
        }
        ItemStack it = stackAt(p, pl);
        if (it == null || !uid.equals(items.uid(it).orElse(null))) return;
        switch (pl.where()) {
            case INVENTORY -> p.getInventory().setItem(pl.slot(), null);
            case CURSOR -> p.setItemOnCursor(null);
            case ENDER -> p.getEnderChest().setItem(pl.slot(), null);
            default -> {
            }
        }
        if (s != null) plugin.stats().markDirty(s);
        logConfiscated(p, pl, it);
    }

    private void logConfiscated(Player p, Place pl, ItemStack it) {
        plugin.getLogger().warning("[audit] Confiscated duplicate from " + pl.describe() + " (" + p.getUniqueId() + "): "
                + Base64.getEncoder().encodeToString(it.serializeAsBytes()));
    }

    private void scan(Player p, Map<String, List<Place>> into) {
        if (p.getGameMode() == GameMode.CREATIVE) return;
        PlayerSession s = plugin.sessions().active(p);
        if (s == null) return;
        ItemStack[] inv = p.getInventory().getContents();
        for (int i = 0; i < inv.length; i++) add(into, inv[i], new Place(p.getUniqueId(), p.getName(), Where.INVENTORY, i, null));
        add(into, p.getItemOnCursor(), new Place(p.getUniqueId(), p.getName(), Where.CURSOR, -1, null));
        ItemStack[] ender = p.getEnderChest().getContents();
        for (int i = 0; i < ender.length; i++) add(into, ender[i], new Place(p.getUniqueId(), p.getName(), Where.ENDER, i, null));
        for (Map.Entry<AccessorySlot, String> e : equipment.accessoryUids(s).entrySet()) {
            into.computeIfAbsent(e.getValue(), k -> new ArrayList<>(2))
                    .add(new Place(p.getUniqueId(), p.getName(), Where.ACCESSORY, -1, e.getKey()));
        }
    }

    private void add(Map<String, List<Place>> into, ItemStack it, Place place) {
        if (it == null || it.isEmpty()) return;
        items.uid(it).ifPresent(uid -> into.computeIfAbsent(uid, k -> new ArrayList<>(2)).add(place));
    }
}
