package gg.resona.profession.gather;

import gg.resona.ResonaPlugin;
import gg.resona.core.balance.Balance;
import gg.resona.core.economy.WalletService;
import gg.resona.core.event.Activity;
import gg.resona.core.event.RpgActivityEvent;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.core.util.Keys;
import gg.resona.core.util.Weighted;
import gg.resona.hud.HudService;
import gg.resona.hud.Toast;
import gg.resona.item.ItemService;
import gg.resona.item.loot.LootDrop;
import gg.resona.profession.ContentView;
import gg.resona.profession.ProfessionConfig;
import gg.resona.profession.menu.Ui;
import gg.resona.profession.model.FishEntry;
import gg.resona.profession.model.FishTableDef;
import gg.resona.profession.model.PerkEffect;
import gg.resona.profession.model.Profession;
import gg.resona.profession.progress.Mastery;
import gg.resona.profession.progress.Progress;
import gg.resona.profile.LevelService;
import gg.resona.profile.PlayerSession;
import gg.resona.zone.ZoneService;
import gg.resona.zone.model.ZoneDef;
import net.kyori.adventure.sound.Sound;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.FishHook;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Supplier;
import java.util.random.RandomGenerator;

/**
 * Fishing in RPG worlds: the zone's table replaces the vanilla catch (fish by fishing level, junk, rare treasure),
 * perks and crafted rods shorten the bite wait. Vanilla XP orbs are removed.
 */
public final class FishingController implements Listener {

    /** Marks a caught item entity: "<item id>:<amount>" until its owner picks it up (fires COLLECT then). */
    public static final NamespacedKey CATCH = Keys.of("profession_catch");

    /** What one catch gave. */
    public record Catch(Kind kind, FishEntry entry) {
        public enum Kind { FISH, JUNK, TREASURE, NOTHING }
    }

    private final ResonaPlugin plugin;
    private final Supplier<ProfessionConfig> config;
    private final Supplier<ContentView> view;
    private final ZoneService zones;
    private final ItemService items;
    private final HudService hud;
    private final Progress progress;

    public FishingController(ResonaPlugin plugin, Supplier<ProfessionConfig> config, Supplier<ContentView> view, ZoneService zones,
                             ItemService items, HudService hud, Progress progress) {
        this.plugin = plugin;
        this.config = config;
        this.view = view;
        this.zones = zones;
        this.items = items;
        this.hud = hud;
        this.progress = progress;
    }

    /** The table for water at a location: the top zone's, else the first containing zone that has one. */
    public FishTableDef table(Location loc) {
        ContentView v = view.get();
        for (ZoneDef z : zones.stack(loc)) {
            FishTableDef t = v.fishTable(z.id());
            if (t != null) return t;
        }
        return null;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onFish(PlayerFishEvent e) {
        Player p = e.getPlayer();
        if (!zones.isRpgWorld(p.getWorld())) return;
        PlayerSession s = plugin.sessions().active(p);
        FishHook hook = e.getHook();
        switch (e.getState()) {
            case FISHING -> {
                if (s == null) {
                    e.setCancelled(true);
                    return;
                }
                ProfessionConfig.Fishing f = config.get().fishing();
                double rod = rodBonus(p);
                double factor = Math.max(0.2, (1 - rod) * (1 - progress.mastery(s, Profession.FISHING).get(PerkEffect.BITE_SPEED, 0.6)));
                int min = Math.max(1, (int) Math.round(f.waitMin() * factor));
                int max = Math.max(min, (int) Math.round(f.waitMax() * factor));
                hook.setWaitTime(min, max);
            }
            case CAUGHT_FISH -> {
                e.setExpToDrop(0);
                if (s == null) {
                    e.setCancelled(true);
                    return;
                }
                FishTableDef table = table(hook.getLocation());
                if (table == null) {
                    e.setCancelled(true);
                    hook.remove();
                    hud.notify(p, Toast.of(Toast.Kind.WARN, Messages.get("profession.fishing.no_fish")).withKey("profession.fishing").withMillis(2000));
                    return;
                }
                catchFish(e, p, s, table, hook);
            }
            default -> {
            }
        }
    }

    private void catchFish(PlayerFishEvent e, Player p, PlayerSession s, FishTableDef table, FishHook hook) {
        int level = progress.level(s, Profession.FISHING);
        Mastery m = progress.mastery(s, Profession.FISHING);
        RandomGenerator rng = ThreadLocalRandom.current();
        Catch c = roll(table, level, m, rng);
        List<ItemStack> extra = new ArrayList<>();
        ItemStack main = null;
        long gold = 0;
        if (c.kind() == Catch.Kind.TREASURE && c.entry().table() != null) {
            int zoneLevel = Math.max(1, zones.levelAt(hook.getLocation()));
            for (LootDrop d : items.roll(c.entry().table(), items.lootContext(p, Math.max(zoneLevel, table.level())))) {
                switch (d) {
                    case LootDrop.ItemDrop i -> {
                        if (main == null) main = i.stack();
                        else extra.add(i.stack());
                    }
                    case LootDrop.CurrencyDrop cd -> {
                        plugin.services().find(WalletService.class).ifPresent(w -> w.deposit(s, cd.currency(), cd.amount(), "fishing:" + table.id()));
                        gold += cd.currency() == gg.resona.core.economy.Currency.GOLD ? cd.amount() : 0;
                    }
                }
            }
        } else if (c.entry() != null && c.entry().item() != null && items.def(c.entry().item()).isPresent()) {
            FishEntry f = c.entry();
            int amount = f.min() + (f.max() > f.min() ? rng.nextInt(f.max() - f.min() + 1) : 0);
            if (c.kind() == Catch.Kind.FISH && rng.nextDouble() < m.get(PerkEffect.YIELD_DOUBLE, 1)) amount *= 2;
            main = items.create(f.item(), amount);
        }

        if (!(e.getCaught() instanceof Item caught) || main == null) {
            e.setCancelled(true);
            hook.remove();
            if (main != null) extra.addFirst(main);
            if (!extra.isEmpty()) items.give(p, extra.toArray(ItemStack[]::new));
            if (main == null && gold == 0) {
                hud.notify(p, Toast.of(Toast.Kind.WARN, Messages.get("profession.fishing.escaped")).withKey("profession.fishing").withMillis(2000));
                return;
            }
        } else {
            String defId = items.defId(main).orElse("");
            int amount = main.getAmount();
            caught.setItemStack(main);
            caught.setOwner(p.getUniqueId());
            caught.getPersistentDataContainer().set(CATCH, PersistentDataType.STRING, defId + ":" + amount);
            if (!extra.isEmpty()) items.give(p, extra.toArray(ItemStack[]::new));
        }

        int xpBase = c.entry() != null ? c.entry().xp() : 0;
        if (c.kind() == Catch.Kind.TREASURE && xpBase == 0) xpBase = 60 * table.tier();
        long xp = progress.award(s, Profession.FISHING, xpBase, Math.max(table.level(), c.entry() == null ? 1 : c.entry().level()));
        String itemId = main != null ? items.defId(main).orElse(null) : null;
        String key = switch (c.kind()) {
            case TREASURE -> "profession.fishing.treasure";
            case JUNK -> "profession.fishing.junk";
            default -> "profession.fishing.caught";
        };
        hud.notify(p, Toast.of(c.kind() == Catch.Kind.TREASURE ? Toast.Kind.ACHIEVE : Toast.Kind.LOOT, Messages.get(key,
                        Text.ph("item", itemId == null ? Messages.get("profession.fishing.gold") : Ui.itemName(items, itemId)),
                        Text.ph("xp", xp)))
                .withKey("profession.fishing").withMillis(2500));
        if (c.kind() == Catch.Kind.TREASURE) {
            p.playSound(Sound.sound(org.bukkit.Sound.ENTITY_PLAYER_LEVELUP, Sound.Source.PLAYER, 0.5f, 1.8f));
        }
        if (c.kind() == Catch.Kind.FISH) {
            int zoneLevel = Math.max(1, zones.levelAt(hook.getLocation()));
            long charXp = Math.round(Balance.mobXp(zoneLevel, Balance.MobRank.NORMAL) * config.get().fishing().characterXp()
                    * Balance.levelDiffXpFactor(zoneLevel, s.level()));
            if (charXp > 0) plugin.levels().grant(s, charXp, LevelService.Source.PROFESSION);
        }
        ZoneDef zone = zones.zoneAt(hook.getLocation());
        RpgActivityEvent.fire(p, Activity.GATHER, table.id(), 1, Map.of("profession", Profession.FISHING.id(),
                "zone", zone == null ? "" : zone.id(), "catch", c.kind().name().toLowerCase(java.util.Locale.ROOT),
                "item", itemId == null ? "" : itemId));
        for (ItemStack st : extra) items.defId(st).ifPresent(id -> RpgActivityEvent.fire(p, Activity.COLLECT, id, st.getAmount()));
    }

    /** Pure catch roll: treasure, then junk, then a fish of the player's level. */
    public static Catch roll(FishTableDef table, int level, Mastery m, RandomGenerator rng) {
        double treasure = table.treasureChance() * (1 + m.get(PerkEffect.RARE_FIND, 5));
        if (!table.treasure().isEmpty() && rng.nextDouble() < treasure) {
            return new Catch(Catch.Kind.TREASURE, pick(table.treasure(), Integer.MAX_VALUE, rng));
        }
        double junk = table.junkChance() * Math.max(0.25, 1 - 0.0075 * level);
        FishEntry fish = pick(table.fish(), level, rng);
        if (fish == null || (!table.junk().isEmpty() && rng.nextDouble() < junk)) {
            FishEntry j = pick(table.junk(), Integer.MAX_VALUE, rng);
            return j == null ? new Catch(Catch.Kind.NOTHING, null) : new Catch(Catch.Kind.JUNK, j);
        }
        return new Catch(Catch.Kind.FISH, fish);
    }

    private static FishEntry pick(List<FishEntry> entries, int level, RandomGenerator rng) {
        Weighted.Builder<FishEntry> b = Weighted.builder();
        for (FishEntry f : entries) if (f.level() <= level) b.add(f, f.weight());
        Weighted<FishEntry> w = b.build();
        return w.isEmpty() ? null : w.pick(rng);
    }

    private double rodBonus(Player p) {
        Map<String, Double> rods = config.get().fishing().rods();
        for (ItemStack st : new ItemStack[]{p.getInventory().getItemInMainHand(), p.getInventory().getItemInOffHand()}) {
            if (st == null || st.getType() != org.bukkit.Material.FISHING_ROD) continue;
            String id = items.defId(st).orElse(null);
            if (id != null) return rods.getOrDefault(id, 0.0);
        }
        return 0;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPickup(EntityPickupItemEvent e) {
        Item it = e.getItem();
        String tag = it.getPersistentDataContainer().get(CATCH, PersistentDataType.STRING);
        if (tag == null) return;
        it.getPersistentDataContainer().remove(CATCH);
        if (!(e.getEntity() instanceof Player p)) return;
        int sep = tag.lastIndexOf(':');
        if (sep <= 0) return;
        try {
            RpgActivityEvent.fire(p, Activity.COLLECT, tag.substring(0, sep), Integer.parseInt(tag.substring(sep + 1)));
        } catch (NumberFormatException ignored) {
            // malformed tag from an older build: nothing to report
        }
    }
}
