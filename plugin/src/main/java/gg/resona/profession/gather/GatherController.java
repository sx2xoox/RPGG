package gg.resona.profession.gather;

import gg.resona.ResonaPlugin;
import gg.resona.combat.event.RpgPostDamageEvent;
import gg.resona.core.balance.Balance;
import gg.resona.core.event.Activity;
import gg.resona.core.event.CharacterLoadEvent;
import gg.resona.core.event.CharacterUnloadEvent;
import gg.resona.core.event.RpgActivityEvent;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.hud.HudService;
import gg.resona.hud.Toast;
import gg.resona.item.ItemService;
import gg.resona.profession.ContentView;
import gg.resona.profession.ProfessionConfig;
import gg.resona.profession.menu.Ui;
import gg.resona.profession.model.NodeDef;
import gg.resona.profession.model.PerkEffect;
import gg.resona.profession.model.Profession;
import gg.resona.profession.model.ProfessionDef;
import gg.resona.profession.model.Yield;
import gg.resona.profession.progress.Mastery;
import gg.resona.profession.progress.Progress;
import gg.resona.profile.LevelService;
import gg.resona.profile.PlayerSession;
import gg.resona.zone.ZoneService;
import gg.resona.zone.model.ZoneDef;
import io.papermc.paper.event.packet.PlayerChunkLoadEvent;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.event.world.ChunkUnloadEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Supplier;
import java.util.random.RandomGenerator;

/**
 * Node gathering: right-click a node to start a channel (cancelled by moving, damage, leaving reach), then yields,
 * XP and personal depletion. Also feeds the chunk scanner and sends the node looks and sparkles.
 */
public final class GatherController implements Listener {

    private final ResonaPlugin plugin;
    private final Supplier<ProfessionConfig> config;
    private final Supplier<ContentView> view;
    private final ZoneService zones;
    private final ItemService items;
    private final HudService hud;
    private final Progress progress;
    private final LevelService levels;
    private final NodeIndex index;
    private final Depletion depletion;
    private final NodeVisuals visuals;
    private final ChunkScanner scanner;
    private final Map<UUID, Channel> channels = new HashMap<>();
    private final Map<UUID, Long> lastClick = new HashMap<>();
    private BukkitTask ticker;
    private int tick;

    public GatherController(ResonaPlugin plugin, Supplier<ProfessionConfig> config, Supplier<ContentView> view, ZoneService zones,
                            ItemService items, HudService hud, Progress progress, NodeIndex index, Depletion depletion) {
        this.plugin = plugin;
        this.config = config;
        this.view = view;
        this.zones = zones;
        this.items = items;
        this.hud = hud;
        this.progress = progress;
        this.levels = plugin.levels();
        this.index = index;
        this.depletion = depletion;
        this.visuals = new NodeVisuals(index, depletion);
        this.scanner = new ChunkScanner(plugin, zones, index, view, () -> config.get().scan().band(),
                () -> config.get().scan().snapshotsPerTick(), this::chunkReady);
    }

    public void start() {
        scanner.start();
        scanner.rescanAll();
        ticker = Bukkit.getScheduler().runTaskTimer(plugin, this::onTick, 20L, 1L);
    }

    public void stop() {
        if (ticker != null) ticker.cancel();
        for (Channel c : new ArrayList<>(channels.values())) c.cancel(null);
        scanner.stop();
    }

    public ChunkScanner scanner() {
        return scanner;
    }

    public NodeIndex index() {
        return index;
    }

    public Depletion depletion() {
        return depletion;
    }

    public NodeVisuals visuals() {
        return visuals;
    }

    /** Content reloaded: everything is rescanned with the new generation. */
    public void contentReloaded() {
        for (Channel c : new ArrayList<>(channels.values())) c.cancel(null);
        scanner.rescanAll();
    }

    public boolean gathering(Player p) {
        return channels.containsKey(p.getUniqueId());
    }

    // ------------------------------------------------------------------ identification

    /** The node at a block (main thread), or null. Promoted nodes count only once their chunk is indexed. */
    public NodeDef identify(Block b) {
        ContentView v = view.get();
        if (!zones.isRpgWorld(b.getWorld())) return null;
        ZoneDef zone = zones.zoneAt(b.getLocation().add(0.5, 0, 0.5));
        if (zone == null) return null;
        List<NodeDef> cands = v.candidates(zone.id(), b.getType());
        if (cands.isEmpty()) return null;
        NodeDef def = NodeSelector.select(cands, ChunkScanner.salt(b.getWorld()), b.getX(), b.getY(), b.getZ(), (dx, dy, dz) -> {
            int ny = b.getY() + dy;
            if (ny < b.getWorld().getMinHeight() || ny >= b.getWorld().getMaxHeight()) return null;
            return b.getRelative(dx, dy, dz).getType().isOccluding();
        });
        if (def == null) return null;
        if (def.promoted()) {
            NodeIndex.ChunkNodes c = index.get(NodeIndex.ChunkKey.of(b.getWorld().getUID(), b.getX(), b.getZ()));
            if (c == null || c.at(b.getX(), b.getY(), b.getZ()) != def) return null;
        }
        return def;
    }

    // ------------------------------------------------------------------ interaction

    @EventHandler(priority = EventPriority.LOW)
    public void onInteract(PlayerInteractEvent e) {
        if (gg.resona.hud.dialogue.HudDialogues.talking(e.getPlayer())) return; // the HUD dialogue box takes clicks
        Block b = e.getClickedBlock();
        if (b == null) return;
        Action a = e.getAction();
        if (a != Action.RIGHT_CLICK_BLOCK && a != Action.LEFT_CLICK_BLOCK) return;
        Player p = e.getPlayer();
        if (builder(p, e.getItem())) return;
        PlayerSession s = plugin.sessions().active(p);
        if (s == null) return;
        long character = s.character().id();
        boolean fake = depletion.get(character, NodeVisuals.key(b), System.currentTimeMillis()) != null;
        NodeDef def = identify(b);
        if (def == null && !fake) return;
        // the client may show the real block after any click on a fake one
        Bukkit.getScheduler().runTask(plugin, () -> {
            visuals.refresh(p, character, b);
            visuals.refresh(p, character, b.getRelative(e.getBlockFace()));
        });
        if (a != Action.RIGHT_CLICK_BLOCK || def == null) return;
        e.setCancelled(true);
        if (e.getHand() != EquipmentSlot.HAND) return;
        long now = System.currentTimeMillis();
        Long last = lastClick.put(p.getUniqueId(), now);
        if (last != null && now - last < config.get().gather().clickCooldownMs()) return;
        start(p, s, b, def);
    }

    /**
     * World builders (creative + {@code resona.zone.bypass}) keep vanilla clicks while sneaking or holding a block,
     * so placing against logs, grass and stone in the fields is not turned into gathering (same rule as stations).
     */
    private static boolean builder(Player p, ItemStack held) {
        if (p.getGameMode() != org.bukkit.GameMode.CREATIVE || !p.hasPermission("resona.zone.bypass")) return false;
        return p.isSneaking() || (held != null && held.getType().isBlock() && !held.getType().isAir());
    }

    private void start(Player p, PlayerSession s, Block b, NodeDef def) {
        Channel running = channels.get(p.getUniqueId());
        if (running != null) {
            if (running.block.equals(b)) return;
            running.cancel(null);
        }
        if (p.isDead()) return;
        int level = progress.level(s, def.profession());
        if (level < def.level()) {
            warn(p, "profession.gather.need_level", Text.ph("profession", Ui.profession(def.profession())), Text.ph("level", def.level()));
            return;
        }
        long now = System.currentTimeMillis();
        Depletion.Entry dep = depletion.get(s.character().id(), NodeVisuals.key(b), now);
        if (dep != null) {
            long secs = Math.max(1, (dep.until() - now + 999) / 1000);
            warn(p, "profession.gather.depleted", Text.ph("time", gg.resona.core.util.Formats.duration(secs)));
            return;
        }
        ProfessionConfig.Gather g = config.get().gather();
        Mastery m = progress.mastery(s, def.profession());
        double speed = Math.min(g.maxLevelSpeed(), g.levelSpeed() * Math.max(0, level - def.level()));
        double factor = Math.max(0.2, (1 - speed) * (1 - m.get(PerkEffect.GATHER_SPEED, 0.6)));
        int ticks = Math.max(5, (int) Math.round(def.gatherSeconds() * 20 * factor));
        Channel c = new Channel(p, s.character().id(), b, def, ticks, visuals.view(s.character().id(), b, now));
        channels.put(p.getUniqueId(), c);
        c.begin();
    }

    private void warn(Player p, String key, net.kyori.adventure.text.minimessage.tag.resolver.TagResolver... r) {
        hud.notify(p, Toast.of(Toast.Kind.WARN, Messages.get(key, r)).withKey("profession.gather.warn").withMillis(1800));
        p.playSound(Sound.sound(org.bukkit.Sound.BLOCK_NOTE_BLOCK_BASS, Sound.Source.PLAYER, 0.5f, 0.7f));
    }

    // ------------------------------------------------------------------ cancel triggers

    @EventHandler(priority = EventPriority.MONITOR)
    public void onRpgDamage(RpgPostDamageEvent e) {
        if (!e.result().applied()) return;
        if (e.result().request().target().entity() instanceof Player p) cancel(p, "profession.gather.cancel.damage");
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent e) {
        if (e.getEntity() instanceof Player p && e.getFinalDamage() > 0) cancel(p, "profession.gather.cancel.damage");
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDeath(PlayerDeathEvent e) {
        cancel(e.getPlayer(), null);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onWorld(PlayerChangedWorldEvent e) {
        cancel(e.getPlayer(), null);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent e) {
        cancel(e.getPlayer(), null);
        lastClick.remove(e.getPlayer().getUniqueId());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onUnload(CharacterUnloadEvent e) {
        Player p = e.session().player();
        cancel(p, null);
        if (e.reason() == CharacterUnloadEvent.Reason.SWITCH && e.session().hasCharacter() && p.isOnline()) {
            visuals.sendDepleted(p, e.session().character().id(), false);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onLoad(CharacterLoadEvent e) {
        Player p = e.session().player();
        if (p.isOnline() && e.session().hasCharacter()) visuals.sendDepleted(p, e.session().character().id(), true);
    }

    public void cancel(Player p, String reasonKey) {
        Channel c = channels.get(p.getUniqueId());
        if (c != null) c.cancel(reasonKey);
    }

    // ------------------------------------------------------------------ chunks

    @EventHandler(priority = EventPriority.MONITOR)
    public void onChunkLoad(ChunkLoadEvent e) {
        scanner.request(e.getWorld(), e.getChunk().getX(), e.getChunk().getZ());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onChunkUnload(ChunkUnloadEvent e) {
        NodeIndex.ChunkKey key = new NodeIndex.ChunkKey(e.getWorld().getUID(), e.getChunk().getX(), e.getChunk().getZ());
        index.remove(key);
        scanner.forget(key);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerChunk(PlayerChunkLoadEvent e) {
        PlayerSession s = plugin.sessions().active(e.getPlayer());
        NodeIndex.ChunkKey key = new NodeIndex.ChunkKey(e.getWorld().getUID(), e.getChunk().getX(), e.getChunk().getZ());
        if (!index.ready(key) && (s == null || depletion.of(s.character().id()).isEmpty())) return;
        visuals.sendChunk(e.getPlayer(), s == null ? 0 : s.character().id(), e.getWorld(), key);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) {
        changed(e.getBlock());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent e) {
        changed(e.getBlock());
    }

    private void changed(Block b) {
        NodeIndex.ChunkKey key = NodeIndex.ChunkKey.of(b.getWorld().getUID(), b.getX(), b.getZ());
        if (index.ready(key)) scanner.request(b.getWorld(), key.x(), key.z());
    }

    private void chunkReady(World w, NodeIndex.ChunkKey key) {
        if (!w.isChunkLoaded(key.x(), key.z())) return;
        for (Player p : w.getChunkAt(key.x(), key.z()).getPlayersSeeingChunk()) {
            PlayerSession s = plugin.sessions().active(p);
            visuals.sendChunk(p, s == null ? 0 : s.character().id(), w, key);
        }
    }

    // ------------------------------------------------------------------ ticker (expiry + sparkles)

    private void onTick() {
        tick++;
        for (Channel c : new ArrayList<>(channels.values())) c.step();
        ProfessionConfig.Gather g = config.get().gather();
        if (tick % 20 == 0) {
            long now = System.currentTimeMillis();
            for (PlayerSession s : plugin.sessions().all()) {
                if (!s.isOnline() || !s.hasCharacter()) continue;
                for (Depletion.Key k : depletion.expire(s.character().id(), now)) {
                    Player p = s.player();
                    World w = Bukkit.getWorld(k.world());
                    if (w == null || w != p.getWorld()) continue;
                    int x = k.x(), z = k.z();
                    if (!w.isChunkLoaded(x >> 4, z >> 4)) continue;
                    visuals.refresh(p, s.character().id(), w.getBlockAt(x, k.y(), z));
                }
            }
            if (tick % 1200 == 0) depletion.prune(now);
        }
        if (g.sparkleMax() > 0 && g.sparkleRadius() > 0 && tick % g.sparkleInterval() == 0) sparkles(g);
    }

    private void sparkles(ProfessionConfig.Gather g) {
        long now = System.currentTimeMillis();
        int r = g.sparkleRadius();
        double r2 = r * (double) r;
        ContentView v = view.get();
        for (PlayerSession s : plugin.sessions().all()) {
            if (!s.isOnline() || !s.hasCharacter()) continue;
            Player p = s.player();
            World w = p.getWorld();
            if (!zones.isRpgWorld(w)) continue;
            Location at = p.getLocation();
            int shown = 0;
            int pcx = at.getBlockX() >> 4, pcz = at.getBlockZ() >> 4;
            int cr = (r >> 4) + 1;
            outer:
            for (int cx = pcx - cr; cx <= pcx + cr; cx++) {
                for (int cz = pcz - cr; cz <= pcz + cr; cz++) {
                    NodeIndex.ChunkNodes c = index.get(new NodeIndex.ChunkKey(w.getUID(), cx, cz));
                    if (c == null || c.size() == 0) continue;
                    for (Map.Entry<Integer, NodeDef> e : c.all().entrySet()) {
                        NodeDef d = e.getValue();
                        if (!d.sparkle()) continue;
                        int k = e.getKey();
                        int x = (cx << 4) + NodeIndex.unpackLocalX(k), y = NodeIndex.unpackY(k), z = (cz << 4) + NodeIndex.unpackLocalZ(k);
                        double dx = x + 0.5 - at.getX(), dy = y + 0.5 - at.getY(), dz = z + 0.5 - at.getZ();
                        if (dx * dx + dy * dy + dz * dz > r2) continue;
                        if (depletion.get(s.character().id(), Depletion.Key.of(w.getUID(), x, y, z), now) != null) continue;
                        if (progress.level(s, d.profession()) < d.level()) continue;
                        ProfessionDef pd = v.profession(d.profession());
                        int rgb = pd == null ? 0xF2C46D : pd.sparkle();
                        p.spawnParticle(Particle.DUST, x + 0.5, y + 1.05, z + 0.5, 2, 0.25, 0.08, 0.25, 0,
                                new Particle.DustOptions(Color.fromRGB(rgb), 0.8f));
                        if (++shown >= g.sparkleMax()) break outer;
                    }
                }
            }
        }
    }

    // ------------------------------------------------------------------ channel

    private final class Channel {
        final Player player;
        final long character;
        final Block block;
        final NodeDef def;
        final int total;
        final Location start;
        final BlockData look;
        int done;

        Channel(Player player, long character, Block block, NodeDef def, int total, BlockData look) {
            this.player = player;
            this.character = character;
            this.block = block;
            this.def = def;
            this.total = total;
            this.start = player.getLocation();
            this.look = look;
        }

        void begin() {
            show();
            hit();
        }

        void step() {
            PlayerSession s = plugin.sessions().active(player);
            if (!player.isOnline() || s == null || s.character().id() != character || player.isDead()) {
                cancel(null);
                return;
            }
            ProfessionConfig.Gather g = config.get().gather();
            Location now = player.getLocation();
            if (now.getWorld() != start.getWorld() || now.distanceSquared(start) > g.moveTolerance() * g.moveTolerance()) {
                cancel("profession.gather.cancel.moved");
                return;
            }
            Location centre = block.getLocation().add(0.5, 0.5, 0.5);
            if (player.getEyeLocation().distanceSquared(centre) > g.reach() * g.reach()) {
                cancel("profession.gather.cancel.far");
                return;
            }
            if (!def.blocks().contains(block.getType())) {
                cancel("profession.gather.cancel.gone");
                return;
            }
            done++;
            if (done % 4 == 0) show();
            if (done % 5 == 0) hit();
            if (done >= total) complete(s);
        }

        void show() {
            double f = Math.min(1, done / (double) total);
            hud.notify(player, Toast.of(Toast.Kind.INFO, Messages.get("profession.gather.progress",
                            Text.ph("profession", Ui.profession(def.profession())), Text.ph("node", nodeName(def)),
                            Text.ph("bar", Ui.bar(f, 10)), Text.ph("percent", Math.round(f * 100) + "%")))
                    .withKey("profession.gather").withMillis(700));
        }

        void hit() {
            Location c = block.getLocation().add(0.5, 0.5, 0.5);
            Vector toward = player.getEyeLocation().toVector().subtract(c.toVector());
            if (toward.lengthSquared() > 0) c.add(toward.normalize().multiply(0.55));
            block.getWorld().spawnParticle(Particle.BLOCK, c, 6, 0.15, 0.15, 0.15, 0, look);
            block.getWorld().playSound(c, look.getSoundGroup().getHitSound(), 0.6f, 0.9f);
            player.swingMainHand();
        }

        void cancel(String reasonKey) {
            channels.remove(player.getUniqueId(), this);
            if (reasonKey != null && player.isOnline()) {
                hud.notify(player, Toast.of(Toast.Kind.WARN, Messages.get(reasonKey)).withKey("profession.gather").withMillis(1500));
            }
        }

        void complete(PlayerSession s) {
            channels.remove(player.getUniqueId(), this);
            finish(player, s, block, def, look);
        }
    }

    private Component nodeName(NodeDef def) {
        for (Yield y : def.yields()) if (!y.rare() && y.chance() >= 1) return Ui.itemName(items, y.items().getFirst());
        return Component.text(def.id());
    }

    private void finish(Player p, PlayerSession s, Block b, NodeDef def, BlockData look) {
        long now = System.currentTimeMillis();
        long character = s.character().id();
        Depletion.Key key = NodeVisuals.key(b);
        if (depletion.get(character, key, now) != null) return; // emptied meanwhile (second channel)
        Mastery m = progress.mastery(s, def.profession());
        long respawn = Math.max(5_000L, Math.round(def.respawnSeconds() * 1000 * (1 - m.get(PerkEffect.NODE_RESPAWN, 0.6))));
        BlockData depletedLook = visuals.depletedLook(def, b);
        depletion.deplete(character, key, new Depletion.Entry(def.id(), now + respawn, depletedLook));
        p.sendBlockChange(b.getLocation(), depletedLook);
        b.getWorld().spawnParticle(Particle.BLOCK, b.getLocation().add(0.5, 0.5, 0.5), 14, 0.25, 0.25, 0.25, 0, look);
        b.getWorld().playSound(b.getLocation().add(0.5, 0.5, 0.5), look.getSoundGroup().getBreakSound(), 0.9f, 1f);

        Map<String, Integer> got = roll(def, m, ThreadLocalRandom.current());
        List<ItemStack> stacks = new ArrayList<>();
        List<Component> parts = new ArrayList<>();
        for (Map.Entry<String, Integer> e : got.entrySet()) {
            if (items.def(e.getKey()).isEmpty()) continue;
            int left = e.getValue();
            while (left > 0) {
                ItemStack st = items.create(e.getKey(), left);
                if (st.getAmount() <= 0) break;
                left -= st.getAmount();
                stacks.add(st);
            }
            parts.add(Messages.get("profession.gather.loot_part", Text.ph("item", Ui.itemName(items, e.getKey())), Text.ph("count", e.getValue())));
        }
        if (!stacks.isEmpty()) items.give(p, stacks.toArray(ItemStack[]::new));
        long xp = progress.award(s, def.profession(), def.xp(), def.level());
        hud.notify(p, Toast.of(Toast.Kind.LOOT, Messages.get("profession.gather.done",
                        Text.ph("items", Component.join(JoinConfiguration.separator(Messages.get("profession.ui.separator")), parts)),
                        Text.ph("profession", Ui.profession(def.profession())), Text.ph("xp", xp)))
                .withKey("profession.gather").withMillis(2500));
        p.playSound(Sound.sound(org.bukkit.Sound.ENTITY_ITEM_PICKUP, Sound.Source.PLAYER, 0.5f, 1.2f));

        int zoneLevel = Math.max(1, zones.levelAt(b.getLocation()));
        long charXp = Math.round(Balance.mobXp(zoneLevel, Balance.MobRank.NORMAL) * config.get().gather().characterXp()
                * Balance.levelDiffXpFactor(zoneLevel, s.level()));
        if (charXp > 0) levels.grant(s, charXp, LevelService.Source.PROFESSION);

        ZoneDef zone = zones.zoneAt(b.getLocation());
        RpgActivityEvent.fire(p, Activity.GATHER, def.id(), 1, Map.of("profession", def.profession().id(),
                "zone", zone == null ? "" : zone.id(), "tier", String.valueOf(def.tier())));
        for (Map.Entry<String, Integer> e : got.entrySet()) RpgActivityEvent.fire(p, Activity.COLLECT, e.getKey(), e.getValue());
    }

    /** Rolls the yields of a node: item id → amount (insertion order = yield order). */
    public static Map<String, Integer> roll(NodeDef def, Mastery m, RandomGenerator rng) {
        Map<String, Integer> out = new LinkedHashMap<>();
        double doubleChance = m.get(PerkEffect.YIELD_DOUBLE, 1);
        double rareMult = 1 + m.get(PerkEffect.RARE_FIND, 5);
        for (Yield y : def.yields()) {
            double chance = y.rare() ? Math.min(1, y.chance() * rareMult) : y.chance();
            if (rng.nextDouble() >= chance) continue;
            int amount = y.min() + (y.max() > y.min() ? rng.nextInt(y.max() - y.min() + 1) : 0);
            if (!y.rare() && rng.nextDouble() < doubleChance) amount *= 2;
            String item = y.items().size() == 1 ? y.items().getFirst() : y.items().get(rng.nextInt(y.items().size()));
            out.merge(item, amount, Integer::sum);
        }
        return out;
    }
}
