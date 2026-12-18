package gg.resona.item.drop;

import gg.resona.ResonaPlugin;
import gg.resona.core.economy.Currency;
import gg.resona.core.economy.WalletService;
import gg.resona.core.event.Activity;
import gg.resona.core.event.RpgActivityEvent;
import gg.resona.core.text.Glyphs;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.core.util.Formats;
import gg.resona.core.util.ItemBuilder;
import gg.resona.core.util.Keys;
import gg.resona.item.ItemService;
import gg.resona.item.LootOwnershipHook;
import gg.resona.item.RpgItemView;
import gg.resona.item.loot.LootDrop;
import gg.resona.item.model.Rarity;
import gg.resona.profile.PlayerSession;
import gg.resona.stat.Stat;
import gg.resona.ui.screen.text.FontMetrics;
import gg.resona.ui.screen.text.Span;
import gg.resona.ui.world.PlateLayout;
import gg.resona.ui.world.PlateStyle;
import gg.resona.ui.world.WorldPlate;
import io.papermc.paper.datacomponent.DataComponentTypes;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.ItemMergeEvent;
import org.bukkit.event.inventory.InventoryPickupItemEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;
import org.bukkit.util.Vector;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Owned ground loot. Drops are pickable only by the owner (or players the {@link LootOwnershipHook} allows)
 * for the ownership window, then by anyone; they despawn after their lifetime. Uncommon+ drops glow in the
 * rarity color (scoreboard team), Rare+ gear carries a floating name label, Legendary+ shows a light beam
 * and plays a bell cue. Currency drops are piles that deposit straight into the wallet on pickup.
 * Loot entities are non-persistent: they never accumulate on disk.
 */
public final class GroundDrops implements Listener {

    public static final NamespacedKey OWNER = Keys.of("drop_owner");
    public static final NamespacedKey FREE_AT = Keys.of("drop_free_at");
    public static final NamespacedKey LOOT = Keys.of("drop_loot");
    public static final NamespacedKey CURRENCY = Keys.of("drop_currency");
    public static final NamespacedKey AMOUNT = Keys.of("drop_amount");
    private static final NamespacedKey NONCE = Keys.of("drop_nonce");

    private record Tracked(Item item, WorldPlate label, Rarity rarity, boolean beam, long expiresAt) {
    }

    private final ResonaPlugin plugin;
    private final ItemService items;
    private final Map<UUID, Tracked> tracked = new LinkedHashMap<>();
    private final Map<Rarity, Team> teams = new EnumMap<>(Rarity.class);
    private final Map<UUID, Long> lastDenied = new HashMap<>();
    private int ownerSeconds = 60;
    private int lifetimeSeconds = 300;
    private int overflowOwnerSeconds = 600;
    private int maxTracked = 3000;
    private Rarity glowMin = Rarity.UNCOMMON;
    private Rarity labelMin = Rarity.RARE;
    private Rarity beamMin = Rarity.LEGENDARY;

    public GroundDrops(ResonaPlugin plugin, ItemService items) {
        this.plugin = plugin;
        this.items = items;
    }

    public void configure(ConfigurationSection c) {
        if (c == null) return;
        ownerSeconds = Math.max(0, c.getInt("owner-seconds", ownerSeconds));
        lifetimeSeconds = Math.max(30, c.getInt("lifetime-seconds", lifetimeSeconds));
        overflowOwnerSeconds = Math.max(0, c.getInt("overflow-owner-seconds", overflowOwnerSeconds));
        maxTracked = Math.max(100, c.getInt("max-tracked", maxTracked));
        glowMin = rarity(c.getString("glow-min-rarity"), glowMin);
        labelMin = rarity(c.getString("label-min-rarity"), labelMin);
        beamMin = rarity(c.getString("beam-min-rarity"), beamMin);
    }

    private Rarity rarity(String raw, Rarity def) {
        Rarity r = Rarity.parseOrNull(raw);
        if (raw != null && r == null) plugin.getLogger().warning("modules/item.yml: unknown rarity '" + raw + "'");
        return r == null ? def : r;
    }

    public void start() {
        Scoreboard sb = Bukkit.getScoreboardManager().getMainScoreboard();
        for (Rarity r : Rarity.VALUES) {
            String name = "resona_drop_" + r.id();
            Team t = sb.getTeam(name);
            if (t == null) t = sb.registerNewTeam(name);
            t.color(r.glowColor());
            for (String entry : t.getEntries()) t.removeEntry(entry);
            teams.put(r, t);
        }
        Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 10L, 10L);
    }

    public void shutdown() {
        for (Tracked t : tracked.values()) {
            if (t.label() != null) t.label().remove();
            if (t.item().isValid()) t.item().remove();
            Team team = teams.get(t.rarity());
            if (team != null) team.removeEntry(t.item().getUniqueId().toString());
        }
        tracked.clear();
    }

    public int trackedCount() {
        return tracked.size();
    }

    // ------------------------------------------------------------------ spawning

    public void spawnLoot(Player looter, Location at, List<LootDrop> drops) {
        if (at.getWorld() == null || drops.isEmpty()) return;
        UUID owner = looter == null ? null : looter.getUniqueId();
        for (LootDrop d : drops) {
            switch (d) {
                case LootDrop.ItemDrop it -> spawnItem(at, it.stack(), owner);
                case LootDrop.CurrencyDrop c -> spawnCurrency(at, c.currency(), c.amount(), owner);
            }
        }
    }

    private void spawnItem(Location at, ItemStack stack, UUID owner) {
        World w = at.getWorld();
        long now = System.currentTimeMillis();
        Optional<RpgItemView> view = items.read(stack);
        Rarity rarity = view.map(RpgItemView::rarity).orElse(Rarity.COMMON);
        Item item = w.dropItem(at, stack, e -> {
            setupLootEntity(e, owner, now + ownerSeconds * 1000L, true);
            e.setVelocity(popVelocity());
        });
        boolean gear = view.isPresent() && view.get().isGear();
        if (rarity.atLeast(glowMin) && (gear || rarity.ordinal() > 0)) {
            item.setGlowing(true);
            teams.get(rarity).addEntry(item.getUniqueId().toString());
        }
        WorldPlate label = null;
        if (gear && rarity.atLeast(labelMin)) label = spawnLabel(item, stack, rarity);
        boolean beam = gear && rarity.atLeast(beamMin);
        if (beam) dropCue(at, rarity);
        else if (gear && rarity.atLeast(Rarity.RARE)) {
            w.playSound(Sound.sound(org.bukkit.Sound.BLOCK_AMETHYST_BLOCK_CHIME, Sound.Source.NEUTRAL, 0.8f, rarity == Rarity.EPIC ? 1.2f : 1.6f),
                    at.getX(), at.getY(), at.getZ());
        }
        tracked.put(item.getUniqueId(), new Tracked(item, label, rarity, beam, now + lifetimeSeconds * 1000L));
        trimTracked();
    }

    private void setupLootEntity(Item e, UUID owner, long freeAt, boolean loot) {
        e.setCanMobPickup(false);
        e.setPickupDelay(10);
        e.setPersistent(false);
        PersistentDataContainer pdc = e.getPersistentDataContainer();
        pdc.set(Keys.TRANSIENT, PersistentDataType.BYTE, (byte) 1);
        if (owner != null) {
            pdc.set(OWNER, PersistentDataType.STRING, owner.toString());
            pdc.set(FREE_AT, PersistentDataType.LONG, freeAt);
        }
        if (loot) pdc.set(LOOT, PersistentDataType.BYTE, (byte) 1);
    }

    private Vector popVelocity() {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        double angle = r.nextDouble(Math.PI * 2);
        double speed = 0.06 + r.nextDouble(0.08);
        return new Vector(Math.cos(angle) * speed, 0.22 + r.nextDouble(0.08), Math.sin(angle) * speed);
    }

    /**
     * Name plate over a dropped item (docs/modules/npc_presentation.md §5): one short glyph plate with rarity gems and the
     * item name in the body font and its own colour, 0.75x, visible within 16 blocks. Set items take the set gem, so the
     * gems match the set-coloured name (a set item's rarity is still legendary or higher).
     * <p>
     * Labels of drops lying close together stack: a label rises one tier above every label within
     * {@link #LABEL_STACK_RADIUS} blocks, so two drops in a line never hide each other's names (critic1/g2b/39).
     */
    private WorldPlate spawnLabel(Item item, ItemStack stack, Rarity rarity) {
        Component name = stack.getData(DataComponentTypes.ITEM_NAME);
        if (name == null || !WorldPlate.available()) return null;
        FontMetrics fm = FontMetrics.bundled();
        boolean set = items.read(stack).map(RpgItemView::isSetItem).orElse(false);
        String gem = PlateStyle.rarityGem(set ? "set" : rarity.id());
        PlateLayout.Spec spec = new PlateLayout.Spec(PlateStyle.Size.SHORT,
                PlateLayout.Row.body(fm, Span.of(name, rarity.color())), null, Glyphs.has(gem) ? gem : null, 0);
        PlateLayout.Result r = PlateLayout.layout(spec, n -> Glyphs.get(n).width());
        float step = WorldPlate.height(PlateStyle.Size.SHORT, LABEL_SCALE)
                + PlateStyle.GEM_RISE * PlateStyle.PX * LABEL_SCALE + LABEL_STACK_GAP;
        int tier = labelTier(item.getLocation(), step);
        return WorldPlate.spawn(item.getLocation(), item, "drop", r,
                WorldPlate.Placement.billboard(LABEL_SCALE, LABEL_BASE + tier * step, LABEL_FORWARD, 16f, true), null);
    }

    private static final float LABEL_SCALE = 0.75f;
    /**
     * Toward the viewer, so the label sits in front of the item's own light beam column (Legendary+): the beam rises
     * through the label's middle and its dust covered the name (screens/npc/plates/fix1/r3/19).
     */
    private static final float LABEL_FORWARD = 0.3f;
    private static final float LABEL_BASE = 0.55f;
    private static final float LABEL_STACK_GAP = 0.06f;
    private static final double LABEL_STACK_RADIUS = 3.0;
    private static final int LABEL_TIERS = 4;

    /** Lowest label tier not used by another live label within the stack radius (wraps after {@link #LABEL_TIERS}). */
    private int labelTier(Location at, float step) {
        boolean[] used = new boolean[LABEL_TIERS];
        int near = 0;
        for (Tracked t : tracked.values()) {
            WorldPlate l = t.label();
            if (l == null || !l.valid() || !t.item().isValid() || t.item().getWorld() != at.getWorld()) continue;
            Location o = t.item().getLocation();
            double dx = o.getX() - at.getX(), dz = o.getZ() - at.getZ();
            if (dx * dx + dz * dz > LABEL_STACK_RADIUS * LABEL_STACK_RADIUS || Math.abs(o.getY() - at.getY()) > 3) continue;
            int k = Math.round((l.placement().base() - LABEL_BASE) / step);
            if (k >= 0 && k < LABEL_TIERS) used[k] = true;
            near++;
        }
        for (int k = 0; k < LABEL_TIERS; k++) if (!used[k]) return k;
        return near % LABEL_TIERS;
    }

    private void dropCue(Location at, Rarity rarity) {
        World w = at.getWorld();
        boolean mythic = rarity == Rarity.MYTHIC;
        w.playSound(Sound.sound(org.bukkit.Sound.BLOCK_BELL_USE, Sound.Source.NEUTRAL, 1.0f, mythic ? 0.7f : 1.25f),
                at.getX(), at.getY(), at.getZ());
        w.playSound(Sound.sound(mythic ? org.bukkit.Sound.BLOCK_BELL_RESONATE : org.bukkit.Sound.BLOCK_AMETHYST_BLOCK_RESONATE,
                Sound.Source.NEUTRAL, 0.9f, 1.0f), at.getX(), at.getY(), at.getZ());
    }

    private void spawnCurrency(Location at, Currency currency, long amount, UUID owner) {
        if (amount <= 0) return;
        String size = amount < 50 ? "small" : amount < 1000 ? "medium" : "large";
        Component label = Messages.item("item.drop.currency_name", Text.ph("amount", Formats.integer(amount)),
                Text.ph("currency", Messages.get("currency." + currency.id())));
        ItemStack pile = ItemBuilder.of(currency == Currency.GOLD ? Material.GOLD_NUGGET : Material.PRISMARINE_CRYSTALS)
                .model("currency/" + currency.id() + "_" + size)
                .name(label)
                .pdc(NONCE, PersistentDataType.STRING, UUID.randomUUID().toString())
                .menuItem()
                .build();
        long now = System.currentTimeMillis();
        at.getWorld().dropItem(at, pile, e -> {
            setupLootEntity(e, owner, now + ownerSeconds * 1000L, false);
            e.getPersistentDataContainer().set(CURRENCY, PersistentDataType.STRING, currency.id());
            e.getPersistentDataContainer().set(AMOUNT, PersistentDataType.LONG, amount);
            e.customName(label);
            e.setCustomNameVisible(true);
            e.setVelocity(popVelocity());
        });
    }

    /** Overflow from {@link ItemService#give}: persistent, owner-only for the overflow window, no cosmetics. */
    public void dropOverflow(Player owner, ItemStack stack) {
        Location at = owner.getLocation();
        long freeAt = System.currentTimeMillis() + overflowOwnerSeconds * 1000L;
        at.getWorld().dropItem(at, stack, e -> {
            e.setCanMobPickup(false);
            e.setPickupDelay(20);
            e.getPersistentDataContainer().set(OWNER, PersistentDataType.STRING, owner.getUniqueId().toString());
            e.getPersistentDataContainer().set(FREE_AT, PersistentDataType.LONG, freeAt);
        });
        plugin.getLogger().info("[audit] overflow drop for " + owner.getName() + ": "
                + items.defId(stack).orElse(stack.getType().getKey().asString()) + " x" + stack.getAmount()
                + items.uid(stack).map(u -> " uid " + u).orElse(""));
    }

    // ------------------------------------------------------------------ upkeep

    private void tick() {
        if (tracked.isEmpty()) return;
        long now = System.currentTimeMillis();
        for (Iterator<Tracked> it = tracked.values().iterator(); it.hasNext(); ) {
            Tracked t = it.next();
            if (!t.item().isValid()) {
                cleanup(t);
                it.remove();
                continue;
            }
            if (now >= t.expiresAt()) {
                t.item().remove();
                cleanup(t);
                it.remove();
                continue;
            }
            if (t.beam()) beam(t);
        }
    }

    private void beam(Tracked t) {
        Location l = t.item().getLocation();
        Color c = Color.fromRGB(t.rarity().color().value());
        Particle.DustOptions dust = new Particle.DustOptions(c, 1.3f);
        World w = l.getWorld();
        for (double y = 0.3; y <= 3.2; y += 0.36) {
            w.spawnParticle(Particle.DUST, l.getX(), l.getY() + y, l.getZ(), 1, 0.02, 0.0, 0.02, 0, dust);
        }
        w.spawnParticle(Particle.END_ROD, l.getX(), l.getY() + 3.3, l.getZ(), 1, 0.08, 0.05, 0.08, 0.01);
    }

    private void cleanup(Tracked t) {
        if (t.label() != null) t.label().remove();
        Team team = teams.get(t.rarity());
        if (team != null) team.removeEntry(t.item().getUniqueId().toString());
    }

    private void trimTracked() {
        Iterator<Tracked> it = tracked.values().iterator();
        while (tracked.size() > maxTracked && it.hasNext()) {
            Tracked t = it.next();
            t.item().remove();
            cleanup(t);
            it.remove();
        }
    }

    // ------------------------------------------------------------------ pickup rules

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onPickup(EntityPickupItemEvent e) {
        Item item = e.getItem();
        PersistentDataContainer pdc = item.getPersistentDataContainer();
        boolean managed = pdc.has(OWNER) || pdc.has(CURRENCY) || pdc.has(LOOT);
        if (!(e.getEntity() instanceof Player p)) {
            if (managed || items.isCustom(item.getItemStack())) e.setCancelled(true);
            return;
        }
        PlayerSession s = plugin.sessions().active(p);
        if (s == null) {
            if (managed || items.isCustom(item.getItemStack())) e.setCancelled(true);
            return;
        }
        String owner = pdc.get(OWNER, PersistentDataType.STRING);
        Long freeAt = pdc.get(FREE_AT, PersistentDataType.LONG);
        if (owner != null && freeAt != null && System.currentTimeMillis() < freeAt && !owner.equals(p.getUniqueId().toString())) {
            LootOwnershipHook hook = items.lootOwnershipHook();
            boolean shared = false;
            if (hook != null) {
                try {
                    shared = hook.canPickUp(UUID.fromString(owner), p);
                } catch (RuntimeException ex) {
                    plugin.getLogger().log(java.util.logging.Level.SEVERE, "Loot ownership hook failed", ex);
                }
            }
            if (!shared) {
                e.setCancelled(true);
                denied(p, "item.msg.pickup_owned");
                return;
            }
        }
        String currency = pdc.get(CURRENCY, PersistentDataType.STRING);
        if (currency != null) {
            e.setCancelled(true);
            // Never pick up money before it can be credited: no wallet or no character keeps the pile on the ground.
            WalletService wallet = plugin.services().find(WalletService.class).orElse(null);
            if (wallet == null || !s.hasCharacter()) return;
            Long amount = pdc.get(AMOUNT, PersistentDataType.LONG);
            Currency c;
            try {
                c = Currency.parse(currency);
            } catch (IllegalArgumentException ex) {
                item.remove();
                return;
            }
            item.remove();
            if (amount == null || amount <= 0) return;
            long total = c == Currency.GOLD ? Math.round(amount * (1 + Math.max(0, s.stat(Stat.GOLD_BONUS)))) : amount;
            wallet.deposit(s, c, total, "loot");
            p.playSound(Sound.sound(org.bukkit.Sound.ENTITY_EXPERIENCE_ORB_PICKUP, Sound.Source.PLAYER, 0.35f, 1.7f));
            return;
        }
        Optional<RpgItemView> view = items.read(item.getItemStack());
        if (view.isPresent() && view.get().boundTo().isPresent() && !view.get().boundTo().get().equals(s.account().uuid())) {
            e.setCancelled(true);
            denied(p, "item.msg.pickup_bound");
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPickupDone(EntityPickupItemEvent e) {
        if (!(e.getEntity() instanceof Player p)) return;
        Item item = e.getItem();
        if (e.getRemaining() == 0) {
            // Fully picked up: remove the floating label now instead of letting it hover until the next upkeep tick.
            Tracked t = tracked.remove(item.getUniqueId());
            if (t != null) cleanup(t);
        }
        if (!item.getPersistentDataContainer().has(LOOT)) return;
        ItemStack stack = item.getItemStack();
        Optional<String> def = items.defId(stack);
        if (def.isEmpty()) return;
        int amount = stack.getAmount() - e.getRemaining();
        if (amount <= 0) return;
        String id = def.get();
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (p.isOnline()) RpgActivityEvent.fire(p, Activity.COLLECT, id, amount, Map.of("source", "loot"));
        });
    }

    private void denied(Player p, String key) {
        long now = System.currentTimeMillis();
        Long last = lastDenied.get(p.getUniqueId());
        if (last != null && now - last < 3000) return;
        lastDenied.put(p.getUniqueId(), now);
        p.sendActionBar(Messages.get(key));
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onMerge(ItemMergeEvent e) {
        PersistentDataContainer a = e.getEntity().getPersistentDataContainer();
        PersistentDataContainer b = e.getTarget().getPersistentDataContainer();
        if (a.has(CURRENCY) || b.has(CURRENCY) || tracked.containsKey(e.getEntity().getUniqueId())
                || tracked.containsKey(e.getTarget().getUniqueId())) {
            e.setCancelled(true);
            return;
        }
        String oa = a.get(OWNER, PersistentDataType.STRING), ob = b.get(OWNER, PersistentDataType.STRING);
        if (!java.util.Objects.equals(oa, ob) || a.has(LOOT) != b.has(LOOT)) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onHopper(InventoryPickupItemEvent e) {
        PersistentDataContainer pdc = e.getItem().getPersistentDataContainer();
        if (pdc.has(OWNER) || pdc.has(CURRENCY) || pdc.has(LOOT)) e.setCancelled(true);
    }

    public void forget(UUID player) {
        lastDenied.remove(player);
    }
}
