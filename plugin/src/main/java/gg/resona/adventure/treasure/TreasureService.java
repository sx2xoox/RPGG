package gg.resona.adventure.treasure;

import gg.resona.adventure.Adv;
import gg.resona.adventure.Sites;
import gg.resona.adventure.data.AdventureData;
import gg.resona.adventure.event.ActiveEvent;
import gg.resona.adventure.fx.Channels;
import gg.resona.adventure.fx.Displays;
import gg.resona.adventure.logic.Bearing;
import gg.resona.adventure.model.TreasureMapDef;
import gg.resona.core.balance.Balance.MobRank;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.core.util.Keys;
import gg.resona.hud.MarkerKind;
import gg.resona.hud.Toast;
import gg.resona.mob.MobView;
import gg.resona.mob.SpawnOptions;
import gg.resona.profile.PlayerSession;
import gg.resona.ui.screen.ConfirmScreen;
import gg.resona.ui.screen.Screen;
import gg.resona.ui.screen.Art;
import gg.resona.zone.model.PoiDef;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.persistence.PersistentDataType;
import org.jetbrains.annotations.Nullable;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Treasure maps: the map item carries its dig spot in its data ({@link MapData}). Holding it near the spot shows a
 * compass marker ({@code reveal-radius}) and, closer, a glimmer only its holder sees. Sneak + right-click within
 * {@code dig-radius} digs (a short hold-still). Each map can be dug once server-wide: its id goes into
 * {@code adventure_map_claims} before the chest appears, so copies of a duplicated map are worthless.
 * <p>The claim row stays {@code paid = 0} until the loot is in the digger's hands. A dig cut short (the digger logs out,
 * switches character, the server stops or crashes) leaves the row unpaid. With the chest already up ({@code stage = 1})
 * the next load of that character pays it into the inventory (mail on overflow). With the guardians still standing
 * ({@code stage = 0}) the next load hands the map back instead ({@code stage = -1}), so relogging never skips the
 * guardians; digging it again resumes the same claim. The digger's own map coming back after a rollback is recognised
 * by the character id and is never treated as a copy.
 */
public final class TreasureService {

    public static final NamespacedKey KEY = Keys.of("adv_map");
    public static final List<String> STEPS = List.of("""
            CREATE TABLE IF NOT EXISTS adventure_map_claims (
                uid VARCHAR(40) PRIMARY KEY,
                map VARCHAR(64) NOT NULL,
                player VARCHAR(36) NOT NULL,
                claimed_at BIGINT NOT NULL
            )""", """
            ALTER TABLE adventure_map_claims ADD COLUMN character_id BIGINT NOT NULL DEFAULT 0;
            ALTER TABLE adventure_map_claims ADD COLUMN paid INTEGER NOT NULL DEFAULT 1;
            ALTER TABLE adventure_map_claims ADD COLUMN level INTEGER NOT NULL DEFAULT 0
            """, """
            ALTER TABLE adventure_map_claims ADD COLUMN stage INTEGER NOT NULL DEFAULT 1;
            ALTER TABLE adventure_map_claims ADD COLUMN data VARCHAR(255) NOT NULL DEFAULT ''
            """);
    /** Claim outcomes. */
    private static final int NEW = 0, TAKEN = 1, SPENT = 2, PENDING = 3, RESUME = 4;
    private static final Particle.DustOptions GOLD = new Particle.DustOptions(Color.fromRGB(0xE8C15A), 1.1f);

    private final Adv adv;
    private final Sites sites;
    private final Channels channels = new Channels();
    private final Spots spots;
    private final Set<UUID> marked = new HashSet<>();
    private final Set<String> claiming = new HashSet<>();
    private final List<Dig> digs = new ArrayList<>();

    /** A dig in progress after the claim: guardians up, then the chest. */
    private static final class Dig {
        final String uid;
        final TreasureMapDef def;
        final UUID player;
        final long character;
        final Location at;
        final int level;
        final String tag;
        final List<UUID> guardians = new ArrayList<>();
        ItemDisplay chest;
        Interaction hitbox;
        long openUntil;

        Dig(String uid, TreasureMapDef def, UUID player, long character, Location at, int level) {
            this.uid = uid;
            this.def = def;
            this.player = player;
            this.character = character;
            this.at = at;
            this.level = level;
            this.tag = "tre:" + uid;
        }
    }

    public TreasureService(Adv adv, Sites sites) {
        this.adv = adv;
        this.sites = sites;
        this.spots = new Spots(adv);
    }

    /** Checked random dig spots (async chunk loads, validated on the main thread). */
    public Spots spots() {
        return spots;
    }

    // ------------------------------------------------------------------ map data

    /** Encoded in the item: {@code map|site|world|x|z|uid}. */
    public record MapData(String map, String site, String world, double x, double z, String uid) {
        public String encode() {
            return String.join("|", map, site, world, Long.toString(Math.round(x)), Long.toString(Math.round(z)), uid);
        }

        public static @Nullable MapData decode(String s) {
            if (s == null) return null;
            String[] p = s.split("\\|");
            if (p.length != 6) return null;
            try {
                return new MapData(p[0], p[1], p[2], Double.parseDouble(p[3]), Double.parseDouble(p[4]), p[5]);
            } catch (NumberFormatException e) {
                return null;
            }
        }
    }

    public @Nullable MapData read(ItemStack stack) {
        if (stack == null || stack.isEmpty() || !stack.hasItemMeta()) return null;
        return MapData.decode(stack.getItemMeta().getPersistentDataContainer().get(KEY, PersistentDataType.STRING));
    }

    // ------------------------------------------------------------------ creating maps

    /** Map that fits a zone and level (falls back to any map of the zone). */
    public @Nullable TreasureMapDef mapFor(String zone, int level) {
        List<TreasureMapDef> fit = new ArrayList<>(), any = new ArrayList<>();
        for (TreasureMapDef d : adv.maps.all()) {
            if (!d.zone().equals(zone)) continue;
            any.add(d);
            if (level >= d.levelMin() && level <= d.levelMax()) fit.add(d);
        }
        List<TreasureMapDef> from = fit.isEmpty() ? any : fit;
        return from.isEmpty() ? null : from.get(ThreadLocalRandom.current().nextInt(from.size()));
    }

    /** A new map item pointing at one of its sites, or null if no site resolves right now. */
    public @Nullable ItemStack create(TreasureMapDef def) {
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        int fixed = def.sites().size();
        int total = fixed + def.randomSites();
        for (int attempt = 0; attempt < 8; attempt++) {
            int pick = rng.nextInt(Math.max(1, total));
            String site;
            Location at;
            if (pick < fixed) {
                TreasureMapDef.DigSite s = def.sites().get(pick);
                site = s.id();
                at = settle("map." + def.id() + "." + s.id(), sites.resolve(s.ref(), "map." + def.id() + "." + s.id()));
            } else {
                site = "random";
                at = spots.take(def.zone());
                if (at == null && fixed > 0) {
                    // no checked random spot yet for this zone: use an authored site instead of an unchecked one
                    TreasureMapDef.DigSite s = def.sites().get(rng.nextInt(fixed));
                    site = s.id();
                    at = settle("map." + def.id() + "." + s.id(), sites.resolve(s.ref(), "map." + def.id() + "." + s.id()));
                }
            }
            if (at == null) continue;
            ItemStack stack = adv.items().create(def.item(), 1);
            if (stack == null || stack.isEmpty()) return null;
            MapData data = new MapData(def.id(), site, at.getWorld().getName(), at.getX(), at.getZ(), UUID.randomUUID().toString());
            stack.editMeta(m -> m.getPersistentDataContainer().set(KEY, PersistentDataType.STRING, data.encode()));
            return stack;
        }
        return null;
    }

    // ------------------------------------------------------------------ authored dig sites against the built world

    /** Per fixed site: the offset to flat dry ground found by {@link #judge} (0,0 when the authored spot is fine). */
    private final Map<String, double[]> settled = new HashMap<>();
    private final Map<String, String> siteReport = new java.util.LinkedHashMap<>();

    /** The authored spot moved onto flat dry ground when it was checked (its chunk loaded), else as authored. */
    private @Nullable Location settle(String key, @Nullable Location at) {
        if (at == null) return null;
        double[] off = settled.get(key);
        if (off != null) return at.clone().add(off[0], 0, off[1]);
        if (!at.getWorld().isChunkLoaded(at.getBlockX() >> 4, at.getBlockZ() >> 4)) return at;
        return judge(key, at);
    }

    private Location judge(String key, Location at) {
        if (sites.marker(key) != null) {
            settled.put(key, new double[2]);
            siteReport.put(key, "marker");
            return at;
        }
        if (Spots.dry(at.getWorld(), at.getX(), at.getZ()) != null) {
            settled.put(key, new double[2]);
            siteReport.put(key, "ok");
            return at;
        }
        Location n = Spots.nudge(at, 8);
        if (n != null) {
            double dx = Math.floor(n.getX()) - Math.floor(at.getX()), dz = Math.floor(n.getZ()) - Math.floor(at.getZ());
            settled.put(key, new double[]{dx, dz});
            siteReport.put(key, "moved " + (int) dx + "," + (int) dz);
            adv.plugin.getLogger().warning("Adventure: dig site " + key + " was on water, a slope or a build; moved by "
                    + (int) dx + "," + (int) dz);
            return at.clone().add(dx, 0, dz);
        }
        settled.put(key, new double[2]);
        siteReport.put(key, "unfit");
        adv.plugin.getLogger().warning("Adventure: dig site " + key + " has no flat dry ground within 8 blocks");
        return at;
    }

    /**
     * Checks every authored dig site against the built world (async chunk loads, judged on the main thread) and
     * reports to {@code to} when given. Runs once after enable; {@code /rpgadv sites} runs it again.
     */
    public void checkSites(@Nullable org.bukkit.command.CommandSender to) {
        for (TreasureMapDef def : adv.maps.all()) {
            for (TreasureMapDef.DigSite site : def.sites()) {
                String key = "map." + def.id() + "." + site.id();
                Location at = sites.resolve(site.ref(), key);
                if (at == null) {
                    siteReport.put(key, "unresolved");
                    if (to != null) to.sendMessage(Text.mm("<c:warning>" + key + " unresolved"));
                    continue;
                }
                World w = at.getWorld();
                // A plugin ticket per chunk keeps the area loaded until it is judged: an async load alone can be
                // unloaded again before the main-thread check runs (every site then read as "unfit").
                List<long[]> held = new ArrayList<>();
                List<java.util.concurrent.CompletableFuture<?>> loads = new ArrayList<>();
                for (int cx = (at.getBlockX() - 12) >> 4; cx <= (at.getBlockX() + 12) >> 4; cx++) {
                    for (int cz = (at.getBlockZ() - 12) >> 4; cz <= (at.getBlockZ() + 12) >> 4; cz++) {
                        w.addPluginChunkTicket(cx, cz, adv.plugin);
                        held.add(new long[]{cx, cz});
                        loads.add(w.getChunkAtAsync(cx, cz));
                    }
                }
                java.util.concurrent.CompletableFuture.allOf(loads.toArray(java.util.concurrent.CompletableFuture[]::new))
                        .whenComplete((v, err) -> {
                            Runnable check = () -> {
                                try {
                                    settled.remove(key);
                                    if (err != null) siteReport.put(key, "not loaded");
                                    else judge(key, at);
                                    if (to != null) to.sendMessage(Text.mm("<c:muted>" + key + " " + siteReport.get(key)));
                                } finally {
                                    for (long[] c : held) w.removePluginChunkTicket((int) c[0], (int) c[1], adv.plugin);
                                }
                            };
                            if (Bukkit.isPrimaryThread()) check.run();
                            else Bukkit.getScheduler().runTask(adv.plugin, check);
                        });
            }
        }
    }

    /** Admin: dig site check results since enable. */
    public Map<String, String> siteReport() {
        return siteReport;
    }

    /** Gives a fitting map of {@code zone} (event reward, drop, fishing, chain). */
    public boolean give(Player p, String zone, String source) {
        TreasureMapDef def = mapFor(zone, adv.levelAt(p.getLocation()));
        if (def == null) return false;
        ItemStack map = create(def);
        if (map == null) return false;
        adv.items().give(p, map);
        adv.toast(p, Toast.Kind.LOOT, Messages.get("adventure.treasure.found." + source), "adv:map");
        p.playSound(Sound.sound(org.bukkit.Sound.ITEM_BOOK_PAGE_TURN, Sound.Source.PLAYER, 1f, 0.9f));
        return true;
    }

    public void onKill(Player killer, MobView v) {
        double c = switch (v.rank()) {
            case NORMAL -> adv.config.mapNormal();
            case ELITE -> adv.config.mapElite();
            case CHAMPION -> adv.config.mapChampion();
            case BOSS, WORLD_BOSS -> adv.config.mapBoss();
        };
        if (v.minion() || v.tag() != null && v.tag().startsWith("tre:")) return;
        if (ThreadLocalRandom.current().nextDouble() < c) {
            String zone = adv.zoneId(v.entity().getLocation());
            if (zone != null) give(killer, zone, "kill");
        }
    }

    public void onFish(Player p) {
        if (ThreadLocalRandom.current().nextDouble() >= adv.config.mapFishing()) return;
        String zone = adv.zoneId(p.getLocation());
        if (zone != null) give(p, zone, "fishing");
    }

    /** Map definition whose item this is (a blank map bought or looted without a dig spot yet), or null. */
    public @Nullable TreasureMapDef blankDef(ItemStack stack) {
        if (stack == null || stack.isEmpty() || read(stack) != null) return null;
        String id = adv.items().defId(stack).orElse(null);
        if (id == null) return null;
        for (TreasureMapDef d : adv.maps.all()) if (d.item().equals(id)) return d;
        return null;
    }

    /** Unfolds a blank map in the main hand: one of the stack becomes a map with its own dig spot. */
    public void unfold(Player p, ItemStack stack, TreasureMapDef def) {
        ItemStack map = create(def);
        if (map == null) {
            p.sendActionBar(Messages.get("adventure.treasure.read.blank_fail"));
            return;
        }
        if (stack.getAmount() > 1) stack.setAmount(stack.getAmount() - 1);
        else p.getInventory().setItemInMainHand(null);
        adv.items().give(p, map);
        p.playSound(Sound.sound(org.bukkit.Sound.ITEM_BOOK_PAGE_TURN, Sound.Source.PLAYER, 1f, 0.8f));
        openReading(p, map);
    }

    // ------------------------------------------------------------------ reading

    /**
     * The clue for a map: "from <landmark>, <direction>, about N steps", worked out from where the spot really is,
     * then the site's story line when it has one (hand-written lines carry no terrain claims, §3.2).
     */
    public Component hint(MapData d) {
        Component where = bearing(d);
        TreasureMapDef def = adv.maps.find(d.map()).orElse(null);
        if (def != null) {
            for (TreasureMapDef.DigSite s : def.sites()) {
                if (s.id().equals(d.site()) && s.hint() != null) {
                    return where.append(Component.newline()).append(Messages.get("adventure.treasure.hint.story", Text.ph("line", Text.mm(s.hint()))));
                }
            }
        }
        return where;
    }

    private Component bearing(MapData d) {
        PoiDef best = null;
        double bestD = Double.MAX_VALUE;
        for (PoiDef p : adv.zones().pois()) {
            if (p.hidden() || !d.world().equals(p.world() == null ? d.world() : p.world())) continue;
            double dd = (p.x() - d.x()) * (p.x() - d.x()) + (p.z() - d.z()) * (p.z() - d.z());
            if (dd < bestD) {
                bestD = dd;
                best = p;
            }
        }
        if (best == null) return Messages.get("adventure.treasure.hint.lost");
        String dir = Bearing.point(d.x() - best.x(), d.z() - best.z());
        if (dir.equals("here")) return Messages.get("adventure.treasure.hint.at", Text.ph("place", Text.mm(best.name())));
        return Messages.get("adventure.treasure.hint.from", Text.ph("place", Text.mm(best.name())),
                Text.ph("dir", Messages.get("adventure.dir." + dir)), Text.ph("steps", Bearing.roughSteps(Math.sqrt(bestD))));
    }

    public void openReading(Player p, ItemStack stack) {
        MapData d = read(stack);
        if (d == null) return;
        TreasureMapDef def = adv.maps.find(d.map()).orElse(null);
        Component zone = def == null ? Component.empty()
                : adv.zones().zone(def.zone()).map(z -> adv.zones().displayName(z)).orElse(Component.text(def.zone()));
        ItemStack icon = stack.clone();
        icon.setAmount(1);
        ConfirmScreen.builder(p)
                .frame(Screen.Frame.INVENTORY)
                .title(Messages.get("adventure.treasure.read.title"))
                .icon(icon)
                .heading(Messages.get("adventure.treasure.read.heading", Text.ph("zone", zone)))
                .body(hint(d))
                .note(Messages.get("adventure.treasure.read.note"))
                .confirm(Messages.get("adventure.treasure.read.ok"), Art.Style.PRIMARY, Player::closeInventory)
                .cancel(Messages.get("adventure.treasure.read.close"), Player::closeInventory)
                .build()
                .show();
    }

    // ------------------------------------------------------------------ digging

    /** Sneak + right-click with a map in hand. True when the click was about the map. */
    public boolean tryDig(Player p, ItemStack stack) {
        MapData d = read(stack);
        if (d == null) return false;
        if (!p.getWorld().getName().equals(d.world())) {
            p.sendActionBar(Messages.get("adventure.treasure.dig.nothing"));
            return true;
        }
        double dx = p.getX() - d.x(), dz = p.getZ() - d.z();
        if (dx * dx + dz * dz > adv.config.digRadius() * adv.config.digRadius()) {
            p.sendActionBar(Messages.get("adventure.treasure.dig.nothing"));
            return true;
        }
        if (claiming.contains(d.uid()) || channels.busy(p)) return true;
        Location spot = new Location(p.getWorld(), d.x() + 0.5, p.getY(), d.z() + 0.5);
        channels.start(p, d.uid(), spot, adv.config.digRadius() + 1.5, Math.round(adv.config.digSeconds() * 1000),
                Messages.get("adventure.treasure.dig.label"), who -> claim(who, d));
        p.playSound(Sound.sound(org.bukkit.Sound.ITEM_SHOVEL_FLATTEN, Sound.Source.PLAYER, 1f, 0.8f));
        return true;
    }

    private void claim(Player p, MapData d) {
        TreasureMapDef def = adv.maps.find(d.map()).orElse(null);
        PlayerSession ses = adv.session(p);
        if (def == null || ses == null || !claiming.add(d.uid())) return;
        UUID who = p.getUniqueId();
        long character = ses.character().id();
        Location ground = digSpot(p, d);
        int level = Math.max(adv.levelAt(ground), def.levelMin());
        boolean digging = live("tre:" + d.uid());
        adv.plugin.database().transaction(c -> {
            try (PreparedStatement q = c.prepareStatement("SELECT character_id, paid, stage FROM adventure_map_claims WHERE uid = ?")) {
                q.setString(1, d.uid());
                try (ResultSet rs = q.executeQuery()) {
                    if (rs.next()) {
                        if (rs.getLong(1) != character) return TAKEN;
                        if (rs.getInt(2) != 0) return SPENT;
                        // guardians were never beaten (logout, crash): the same digger digs the same claim again
                        if (rs.getInt(3) <= 0 && !digging) {
                            try (PreparedStatement up = c.prepareStatement("UPDATE adventure_map_claims SET stage = 0 WHERE uid = ?")) {
                                up.setString(1, d.uid());
                                up.executeUpdate();
                            }
                            return RESUME;
                        }
                        return PENDING;
                    }
                }
            }
            try (PreparedStatement ins = c.prepareStatement("INSERT INTO adventure_map_claims (uid, map, player, claimed_at, "
                    + "character_id, paid, level, stage, data) VALUES (?, ?, ?, ?, ?, 0, ?, 0, ?)")) {
                ins.setString(1, d.uid());
                ins.setString(2, d.map());
                ins.setString(3, who.toString());
                ins.setLong(4, System.currentTimeMillis());
                ins.setLong(5, character);
                ins.setInt(6, level);
                ins.setString(7, d.encode());
                ins.executeUpdate();
            }
            return NEW;
        }).whenComplete((res, err) -> Bukkit.getScheduler().runTask(adv.plugin, () -> {
            claiming.remove(d.uid());
            Player pl = Bukkit.getPlayer(who);
            if (err != null) {
                adv.plugin.getLogger().warning("Adventure: map claim failed for " + d.uid() + ": " + err);
                if (pl != null) pl.sendActionBar(Messages.get("adventure.treasure.dig.error"));
                return;
            }
            int r = res == null ? TAKEN : res;
            if ((r == NEW || r == RESUME) && (pl == null || !sameCharacter(pl, character) || !removeMap(pl, d.uid()))) {
                // gone mid-claim, or the map left the inventory: the claim waits unpaid for the next load
                return;
            }
            if (pl == null) return;
            switch (r) {
                case NEW, RESUME -> unearth(pl, def, d, character, ground, level);
                case SPENT -> {
                    // the digger's own map came back (a rollback): its chest was already paid out
                    removeMap(pl, d.uid());
                    Messages.send(pl, "adventure.treasure.dig.spent");
                }
                case PENDING -> pl.sendActionBar(Messages.get("adventure.treasure.dig.pending"));
                default -> {
                    removeMap(pl, d.uid());
                    Messages.send(pl, "adventure.treasure.dig.claimed");
                }
            }
        }));
    }

    private boolean sameCharacter(Player p, long character) {
        PlayerSession s = adv.session(p);
        return s != null && s.hasCharacter() && s.character().id() == character;
    }

    /**
     * Where the chest comes up: standable ground in the spot's column near the digger's height (caves and
     * overhangs keep the dig at the digger's level), then the column's top, then the digger's feet.
     */
    private Location digSpot(Player p, MapData d) {
        Location g = Spots.standNear(p.getWorld(), d.x() + 0.5, d.z() + 0.5, p.getY(), 4, 6);
        if (g == null) g = ActiveEvent.ground(p.getWorld(), d.x() + 0.5, d.z() + 0.5);
        if (g == null || Math.abs(g.getY() - p.getY()) > 8) g = Spots.standNear(p.getWorld(), p.getX(), p.getZ(), p.getY(), 2, 3);
        return g != null ? g : p.getLocation().getBlock().getLocation().add(0.5, 0, 0.5);
    }

    private boolean removeMap(Player p, String uid) {
        PlayerInventory inv = p.getInventory();
        for (int i = 0; i < inv.getSize(); i++) {
            ItemStack it = inv.getItem(i);
            MapData d = read(it);
            if (d == null || !d.uid().equals(uid)) continue;
            if (it.getAmount() > 1) it.setAmount(it.getAmount() - 1);
            else inv.setItem(i, null);
            return true;
        }
        return false;
    }

    private void unearth(Player p, TreasureMapDef def, MapData d, long character, Location ground, int level) {
        Dig dig = new Dig(d.uid(), def, p.getUniqueId(), character, ground, level);
        digs.add(dig);
        ground.getWorld().spawnParticle(Particle.BLOCK, ground.clone().add(0, 0.3, 0), 40, 0.6, 0.2, 0.6, 0,
                ground.clone().add(0, -1, 0).getBlock().getBlockData());
        ground.getWorld().playSound(Sound.sound(org.bukkit.Sound.BLOCK_ROOTED_DIRT_BREAK, Sound.Source.BLOCK, 1.2f, 0.8f),
                ground.getX(), ground.getY(), ground.getZ());
        TreasureMapDef.Guardians g = def.guardians();
        if (!g.mobs().isEmpty() && ThreadLocalRandom.current().nextDouble() < g.chance()) {
            for (int i = 0; i < g.count(); i++) {
                String id = g.mobs().get(ThreadLocalRandom.current().nextInt(g.mobs().size()));
                Location at = ground.clone().add(ThreadLocalRandom.current().nextDouble(-3, 3), 0, ThreadLocalRandom.current().nextDouble(-3, 3));
                Location gl = Spots.standNear(at.getWorld(), at.getX(), at.getZ(), ground.getY(), 3, 4);
                SpawnOptions opt = SpawnOptions.builder().tag(dig.tag).zone(adv.mobs().zoneAt(ground)).home(ground).leash(24)
                        .rank(i == 0 ? MobRank.ELITE : MobRank.NORMAL).build();
                adv.mobs().spawn(id, gl == null ? ground : gl, level, opt).ifPresent(v -> dig.guardians.add(v.entity().getUniqueId()));
            }
            if (!dig.guardians.isEmpty()) {
                adv.toast(p, Toast.Kind.WARN, Messages.get("adventure.treasure.dig.guardians"), "adv:map");
                return;
            }
        }
        chest(dig);
    }

    private void chest(Dig dig) {
        Location at = dig.at.clone();
        at.setYaw(ThreadLocalRandom.current().nextFloat() * 360);
        dig.chest = Displays.item(at.clone().add(0, 0.45, 0), Displays.model("adventure/treasure_chest", Material.CHEST), 0.95f, dig.tag);
        Displays.animate(dig.chest, new org.joml.Vector3f(), at.getYaw(), 0.95f, 1);
        dig.hitbox = Displays.hitbox(at, 0.95f, 0.9f, dig.tag);
        dig.openUntil = System.currentTimeMillis() + 120_000;
        setStage(dig.uid, 1);
        at.getWorld().spawnParticle(Particle.DUST, at.clone().add(0, 0.8, 0), 40, 0.4, 0.4, 0.4, 0, GOLD);
        at.getWorld().playSound(Sound.sound(org.bukkit.Sound.BLOCK_CHEST_LOCKED, Sound.Source.BLOCK, 1f, 0.7f),
                at.getX(), at.getY(), at.getZ());
        Player p = Bukkit.getPlayer(dig.player);
        if (p != null) p.sendActionBar(Messages.get("adventure.treasure.dig.chest"));
    }

    /** Right-click on a chest hitbox. True when it was one of ours. */
    public boolean onInteract(Player p, Entity e) {
        for (Iterator<Dig> it = digs.iterator(); it.hasNext(); ) {
            Dig dig = it.next();
            if (!e.equals(dig.hitbox)) continue;
            if (!p.getUniqueId().equals(dig.player)) {
                p.sendActionBar(Messages.get("adventure.treasure.chest.not_yours"));
                return true;
            }
            it.remove();
            open(p, dig);
            return true;
        }
        return false;
    }

    private void open(Player p, Dig dig) {
        Location at = dig.at.clone().add(0, 0.6, 0);
        Displays.remove(dig.chest);
        Displays.remove(dig.hitbox);
        at.getWorld().spawnParticle(Particle.DUST, at, 50, 0.5, 0.5, 0.5, 0, GOLD);
        at.getWorld().playSound(Sound.sound(org.bukkit.Sound.BLOCK_CHEST_OPEN, Sound.Source.BLOCK, 1f, 0.9f),
                at.getX(), at.getY(), at.getZ());
        adv.items().rollAndDrop(dig.def.loot(), p, at, dig.level);
        markPaid(dig.uid);
        PlayerSession s = adv.session(p);
        Map<String, String> ctx = new HashMap<>();
        ctx.put("map", dig.def.id());
        ctx.put("zone", dig.def.zone());
        if (s != null) {
            AdventureData d = adv.data(s);
            d.treasures++;
            d.treasureMaps.add(dig.def.id());
            TreasureMapDef.Chain chain = dig.def.chain();
            if (!chain.hidden().isEmpty() && ThreadLocalRandom.current().nextDouble() < chain.chance()) {
                String poi = chain.hidden().get(ThreadLocalRandom.current().nextInt(chain.hidden().size()));
                adv.zones().poi(poi).ifPresent(hp -> {
                    d.chains++;
                    ctx.put("chain", poi);
                    double ddx = hp.x() - dig.at.getX(), ddz = hp.z() - dig.at.getZ();
                    String dir = Bearing.point(ddx, ddz);
                    Messages.send(p, "adventure.treasure.chain", Text.ph("dir", Messages.get("adventure.dir." + dir)),
                            Text.ph("steps", Bearing.roughSteps(Math.sqrt(ddx * ddx + ddz * ddz))));
                });
            }
        }
        Messages.send(p, "adventure.treasure.opened", Text.ph("map", adv.items().def(dig.def.item())
                .map(i -> Text.mm(i.name())).orElse(Component.text(dig.def.id()))));
        Adv.activity(p, "treasure:" + dig.def.id(), ctx);
        if (ctx.containsKey("chain")) Adv.activity(p, "treasure_chain:" + ctx.get("chain"), ctx);
    }

    // ------------------------------------------------------------------ ticking

    /** Every 4 ticks. */
    public void fastTick(long now) {
        channels.tick(now);
    }

    /** Once a second: markers and glimmer for map holders, guardians, chest expiry. */
    public void tick(long now) {
        spots.tick();
        double reveal = adv.config.revealRadius(), sparkle = adv.config.sparkleRadius();
        for (Player p : Bukkit.getOnlinePlayers()) {
            MapData d = read(p.getInventory().getItemInMainHand());
            if (d == null) d = read(p.getInventory().getItemInOffHand());
            boolean show = false;
            if (d != null && p.getWorld().getName().equals(d.world())) {
                double dx = p.getX() - d.x(), dz = p.getZ() - d.z();
                double dist2 = dx * dx + dz * dz;
                if (dist2 <= reveal * reveal) {
                    show = true;
                    Location spot = new Location(p.getWorld(), d.x() + 0.5, p.getY(), d.z() + 0.5);
                    Location g = Spots.standNear(p.getWorld(), spot.getX(), spot.getZ(), p.getY(), 4, 6);
                    if (g == null) g = ActiveEvent.ground(p.getWorld(), spot.getX(), spot.getZ());
                    if (g != null) spot = g;
                    adv.hud().setMarker(p, "adv:map", MarkerKind.TREASURE, spot);
                    if (dist2 <= sparkle * sparkle) {
                        p.spawnParticle(Particle.DUST, spot.clone().add(0, 0.2, 0), 6, 0.35, 0.1, 0.35, 0, GOLD);
                        p.spawnParticle(Particle.WAX_ON, spot.clone().add(0, 0.4, 0), 2, 0.3, 0.2, 0.3, 0);
                    }
                }
            }
            if (show) marked.add(p.getUniqueId());
            else if (marked.remove(p.getUniqueId())) adv.hud().removeMarker(p, "adv:map");
        }
        for (Iterator<Dig> it = digs.iterator(); it.hasNext(); ) {
            Dig dig = it.next();
            if (dig.chest == null) {
                dig.guardians.removeIf(id -> {
                    Entity e = Bukkit.getEntity(id);
                    return e == null || !e.isValid() || (e instanceof LivingEntity le && le.isDead());
                });
                if (dig.guardians.isEmpty()) chest(dig);
                continue;
            }
            if (now > dig.openUntil) {
                // unopened after two minutes: opens for the digger when they are near, else waits
                Player p = Bukkit.getPlayer(dig.player);
                if (p != null && p.getWorld() == dig.at.getWorld() && p.getLocation().distanceSquared(dig.at) < 32 * 32) {
                    it.remove();
                    open(p, dig);
                } else {
                    dig.openUntil = now + 60_000;
                }
            } else {
                dig.at.getWorld().spawnParticle(Particle.DUST, dig.at.clone().add(0, 1.1, 0), 2, 0.2, 0.2, 0.2, 0, GOLD);
            }
        }
    }

    /**
     * Module disable: chests and guardians are removed. Their claims stay unpaid, so the digger is paid on the next
     * load of the character (the profile shutdown has already saved inventories by the time modules disable, which
     * is why nothing is handed out here).
     */
    public void cleanup() {
        channels.clear();
        for (Dig dig : List.copyOf(digs)) drop(dig);
        digs.clear();
        for (UUID id : marked) {
            Player p = Bukkit.getPlayer(id);
            if (p != null) adv.hud().removeMarker(p, "adv:map");
        }
        marked.clear();
    }

    private void drop(Dig dig) {
        Displays.remove(dig.chest);
        Displays.remove(dig.hitbox);
        adv.mobs().despawnTagged(dig.tag);
    }

    /** A character unloads (quit, switch, shutdown): its digs go away and their claims wait unpaid for the next load. */
    public void onUnload(PlayerSession s) {
        long character = s.hasCharacter() ? s.character().id() : -1;
        for (Iterator<Dig> it = digs.iterator(); it.hasNext(); ) {
            Dig dig = it.next();
            if (!dig.player.equals(s.uuid()) || dig.character != character) continue;
            drop(dig);
            it.remove();
        }
        channels.cancel(s.player(), false);
        if (marked.remove(s.uuid())) adv.hud().removeMarker(s.player(), "adv:map");
    }

    private void setStage(String uid, int stage) {
        adv.plugin.database().async(c -> {
            try (PreparedStatement up = c.prepareStatement("UPDATE adventure_map_claims SET stage = ? WHERE uid = ?")) {
                up.setInt(1, stage);
                up.setString(2, uid);
                return up.executeUpdate();
            }
        });
    }

    private void markPaid(String uid) {
        adv.plugin.database().async(c -> {
            try (PreparedStatement up = c.prepareStatement("UPDATE adventure_map_claims SET paid = 1 WHERE uid = ?")) {
                up.setString(1, uid);
                return up.executeUpdate();
            }
        }).exceptionally(err -> {
            adv.plugin.getLogger().warning("Adventure: cannot mark map " + uid + " paid: " + err);
            return 0;
        });
    }

    private record Unpaid(String uid, String map, int level, int stage, String data) {
    }

    /**
     * A character loads: chests it dug up and never opened (logout, shutdown or crash with the chest up) are paid into
     * the inventory now, overflow to mail. Each row flips to paid in the same transaction that reads it, so two loads
     * can never pay twice. Digs whose guardians were still standing give the map back once ({@code stage -1}).
     */
    public void onLoad(PlayerSession s) {
        if (!s.hasCharacter()) return;
        long character = s.character().id();
        UUID who = s.uuid();
        adv.plugin.database().transaction(c -> {
            List<Unpaid> out = new ArrayList<>();
            try (PreparedStatement q = c.prepareStatement(
                    "SELECT uid, map, level, stage, data FROM adventure_map_claims WHERE character_id = ? AND paid = 0")) {
                q.setLong(1, character);
                try (ResultSet rs = q.executeQuery()) {
                    while (rs.next()) out.add(new Unpaid(rs.getString(1), rs.getString(2), rs.getInt(3), rs.getInt(4), rs.getString(5)));
                }
            }
            List<Unpaid> mine = new ArrayList<>();
            for (Unpaid u : out) {
                boolean chestUp = u.stage() > 0 || u.data() == null || u.data().isEmpty();
                if (!chestUp && u.stage() < 0) continue; // the map is already back in the bag
                try (PreparedStatement up = c.prepareStatement(chestUp
                        ? "UPDATE adventure_map_claims SET paid = 1 WHERE uid = ? AND paid = 0"
                        : "UPDATE adventure_map_claims SET stage = -1 WHERE uid = ? AND paid = 0 AND stage = 0")) {
                    up.setString(1, u.uid());
                    if (up.executeUpdate() == 1) mine.add(u);
                }
            }
            return mine;
        }).whenComplete((list, err) -> Bukkit.getScheduler().runTask(adv.plugin, () -> {
            if (err != null) {
                adv.plugin.getLogger().warning("Adventure: unpaid map lookup failed: " + err);
                return;
            }
            if (list == null || list.isEmpty()) return;
            Player p = Bukkit.getPlayer(who);
            if (p == null || !sameCharacter(p, character)) {
                unpay(list); // left again before the lookup came back: try at the next load
                return;
            }
            for (Unpaid u : list) {
                if (u.stage() > 0 || u.data() == null || u.data().isEmpty()) payLate(p, u);
                else mapBack(p, u);
            }
        }));
    }

    /** The guardians were never beaten: the map comes back so the dig can be resumed. */
    private void mapBack(Player p, Unpaid u) {
        TreasureMapDef def = adv.maps.find(u.map()).orElse(null);
        MapData data = MapData.decode(u.data());
        if (def == null || data == null) return;
        ItemStack stack = adv.items().create(def.item(), 1);
        if (stack == null || stack.isEmpty()) return;
        stack.editMeta(m -> m.getPersistentDataContainer().set(KEY, PersistentDataType.STRING, data.encode()));
        adv.items().give(p, stack);
        Messages.send(p, "adventure.treasure.map_back");
    }

    private void unpay(List<Unpaid> list) {
        adv.plugin.database().async(c -> {
            for (Unpaid u : list) {
                boolean chestUp = u.stage() > 0 || u.data() == null || u.data().isEmpty();
                try (PreparedStatement up = c.prepareStatement(chestUp
                        ? "UPDATE adventure_map_claims SET paid = 0 WHERE uid = ?"
                        : "UPDATE adventure_map_claims SET stage = 0 WHERE uid = ?")) {
                    up.setString(1, u.uid());
                    up.executeUpdate();
                }
            }
            return null;
        });
    }

    private void payLate(Player p, Unpaid u) {
        TreasureMapDef def = adv.maps.find(u.map()).orElse(null);
        if (def == null) return;
        int level = Math.max(1, u.level() > 0 ? u.level() : def.levelMin());
        PlayerSession s = adv.session(p);
        List<ItemStack> stacks = new ArrayList<>();
        for (gg.resona.item.loot.LootDrop drop : adv.items().roll(def.loot(), adv.items().lootContext(p, level))) {
            switch (drop) {
                case gg.resona.item.loot.LootDrop.ItemDrop i -> stacks.add(i.stack());
                case gg.resona.item.loot.LootDrop.CurrencyDrop cd -> {
                    if (s != null) adv.wallet().deposit(s, cd.currency(), cd.amount(), "treasure:" + def.id());
                }
            }
        }
        if (!stacks.isEmpty()) adv.items().give(p, stacks.toArray(ItemStack[]::new));
        if (s != null) {
            AdventureData d = adv.data(s);
            d.treasures++;
            d.treasureMaps.add(def.id());
        }
        Component name = adv.items().def(def.item()).map(i -> Text.mm(i.name())).orElse(Component.text(def.id()));
        Messages.send(p, "adventure.treasure.paid_late", Text.ph("map", name));
        Map<String, String> ctx = new HashMap<>();
        ctx.put("map", def.id());
        ctx.put("zone", def.zone());
        Adv.activity(p, "treasure:" + def.id(), ctx);
    }

    public void onPlayerDamaged(Player p) {
        channels.cancel(p, true);
    }

    /** Whether an owner tag belongs to a live dig (entity sweep). */
    public boolean live(String owner) {
        for (Dig d : digs) if (d.tag.equals(owner)) return true;
        return false;
    }

    public int pendingDigs() {
        return digs.size();
    }
}
