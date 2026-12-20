package gg.resona.profile;

import gg.resona.ResonaPlugin;
import gg.resona.core.event.CharacterLoadEvent;
import gg.resona.core.event.CharacterUnloadEvent;
import gg.resona.core.text.Messages;
import gg.resona.data.Database;
import gg.resona.stat.StatService;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.logging.Level;

/**
 * Owns the account/character lifecycle:
 * <ol>
 *   <li>Async pre-login: wait for any pending save of this UUID, then load account, character list
 *       and the active character (blocking is fine on that thread).</li>
 *   <li>Join: create the {@link PlayerSession}; apply the active character or fire
 *       {@link AccountReadyEvent} with {@code needsCharacter=true}.</li>
 *   <li>Quit/switch/shutdown: fire {@link CharacterUnloadEvent}, snapshot vanilla state, encode JSON
 *       on the main thread, write on the DB thread.</li>
 * </ol>
 * Anti-dupe: the player's inventory is captured and then cleared before a character is detached,
 * and an account cannot log in while its previous save is still pending.
 */
public final class ProfileService implements Listener {

    public static final DataKey<VanillaState> VANILLA = DataKey.character("core.vanilla", VanillaState.class, VanillaState::new);
    public static final DataKey<AttributePoints> ATTRIBUTES = DataKey.character("core.attributes", AttributePoints.class, AttributePoints::new);

    private record Preloaded(Account account, List<CharacterSummary> characters, CharacterRecord active) {
    }

    private final ResonaPlugin plugin;
    private final Database db;
    private final ProfileRepository repo;
    private final SessionRegistry sessions;
    private final StatService stats;
    private final Map<UUID, Preloaded> preloaded = new ConcurrentHashMap<>();
    private final Map<UUID, CompletableFuture<?>> pendingSaves = new ConcurrentHashMap<>();
    private final int defaultSlots;
    private final int maxSlots;

    public ProfileService(ResonaPlugin plugin, Database db, SessionRegistry sessions, StatService stats) {
        this.plugin = plugin;
        this.db = db;
        this.repo = new ProfileRepository(db);
        this.sessions = sessions;
        this.stats = stats;
        this.defaultSlots = plugin.getConfig().getInt("characters.default-slots", 3);
        this.maxSlots = plugin.getConfig().getInt("characters.max-slots", 6);
    }

    public void start() throws SQLException {
        db.migrate("core_profiles", ProfileRepository.MIGRATIONS);
        long autosaveTicks = plugin.getConfig().getLong("characters.autosave-minutes", 5) * 60 * 20;
        Bukkit.getScheduler().runTaskTimer(plugin, this::autosave, autosaveTicks, autosaveTicks);
        Bukkit.getScheduler().runTaskTimer(plugin, this::tickPlaytime, 20 * 60, 20 * 60);
    }

    public int maxSlots() {
        return maxSlots;
    }

    // ------------------------------------------------------------------ login

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPreLogin(AsyncPlayerPreLoginEvent e) {
        if (e.getLoginResult() != AsyncPlayerPreLoginEvent.Result.ALLOWED) return;
        UUID uuid = e.getUniqueId();
        try {
            CompletableFuture<?> pending = pendingSaves.get(uuid);
            if (pending != null) pending.get(15, TimeUnit.SECONDS);
            Preloaded p = db.runSync(c -> {
                Account a = repo.loadOrCreateAccount(c, uuid, e.getName(), defaultSlots);
                List<CharacterSummary> list = repo.listCharacters(c, uuid);
                CharacterRecord active = a.activeSlot() >= 0 ? repo.loadCharacter(c, uuid, a.activeSlot()) : null;
                return new Preloaded(a, list, active);
            });
            preloaded.put(uuid, p);
        } catch (Exception ex) {
            plugin.getLogger().log(Level.SEVERE, "Failed to load profile for " + e.getName(), ex);
            e.disallow(AsyncPlayerPreLoginEvent.Result.KICK_OTHER, Messages.get("core.profile_load_failed"));
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onJoin(PlayerJoinEvent e) {
        Player player = e.getPlayer();
        Preloaded p = preloaded.remove(player.getUniqueId());
        if (p == null) {
            player.kick(Messages.get("core.profile_load_failed"));
            return;
        }
        p.account().name(player.getName());
        PlayerSession session = new PlayerSession(player, p.account());
        sessions.put(session);
        if (p.active() != null) {
            attach(session, p.active(), false);
        } else {
            enterLimbo(player);
            new AccountReadyEvent(session, p.characters(), true).callEvent();
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent e) {
        PlayerSession s = sessions.get(e.getPlayer());
        if (s == null) return;
        detach(s, CharacterUnloadEvent.Reason.QUIT, true);
        saveAccount(s.account());
        sessions.remove(s.uuid());
    }

    // ------------------------------------------------------------------ public API

    public void listCharacters(Player player, Consumer<List<CharacterSummary>> callback) {
        UUID uuid = player.getUniqueId();
        db.async(c -> repo.listCharacters(c, uuid)).thenAccept(list -> plugin.sync(() -> {
            if (player.isOnline()) callback.accept(list);
        }));
    }

    /** Creates a character in a free slot and selects it. Callback receives null on failure. */
    public void createCharacter(Player player, int slot, String classId, Consumer<CharacterRecord> callback) {
        PlayerSession s = sessions.get(player);
        if (s == null || s.isLoading()) return;
        if (slot < 0 || slot >= s.account().unlockedSlots()) {
            callback.accept(null);
            return;
        }
        s.loading(true);
        UUID uuid = player.getUniqueId();
        if (s.character != null) detach(s, CharacterUnloadEvent.Reason.SWITCH, false);
        CompletableFuture<?> pending = pendingSaves.getOrDefault(uuid, CompletableFuture.completedFuture(null));
        pending.thenCompose(x -> db.transaction(c -> {
            for (CharacterSummary cs : repo.listCharacters(c, uuid)) {
                if (cs.slot() == slot) return null;
            }
            return repo.createCharacter(c, uuid, slot, classId);
        })).whenComplete((rec, err) -> plugin.sync(() -> {
            s.loading(false);
            if (!player.isOnline()) return;
            if (err != null || rec == null) {
                callback.accept(null);
                return;
            }
            s.account().activeSlot(slot);
            saveAccount(s.account());
            attach(s, rec, true);
            callback.accept(rec);
        }));
    }

    /** Saves the current character (if any) and loads the one in {@code slot}. */
    public void selectCharacter(Player player, int slot, Consumer<Boolean> callback) {
        PlayerSession s = sessions.get(player);
        if (s == null || s.isLoading()) return;
        if (s.character != null && s.character.slot() == slot) {
            callback.accept(true);
            return;
        }
        if (s.character != null && s.inCombat()) {
            Messages.send(player, "core.switch_in_combat");
            callback.accept(false);
            return;
        }
        s.loading(true);
        UUID uuid = player.getUniqueId();
        if (s.character != null) detach(s, CharacterUnloadEvent.Reason.SWITCH, false);
        CompletableFuture<?> pending = pendingSaves.getOrDefault(uuid, CompletableFuture.completedFuture(null));
        pending.thenCompose(x -> db.async(c -> repo.loadCharacter(c, uuid, slot))).whenComplete((rec, err) -> plugin.sync(() -> {
            s.loading(false);
            if (!player.isOnline()) return;
            if (err != null || rec == null) {
                enterLimbo(player);
                callback.accept(false);
                return;
            }
            s.account().activeSlot(slot);
            saveAccount(s.account());
            attach(s, rec, false);
            callback.accept(true);
        }));
    }

    /** Returns the player to character selection (logout to menu). */
    public void returnToSelection(Player player) {
        PlayerSession s = sessions.get(player);
        if (s == null || s.character == null || s.isLoading()) return;
        detach(s, CharacterUnloadEvent.Reason.SWITCH, false);
        s.account().activeSlot(-1);
        saveAccount(s.account());
        enterLimbo(player);
        listCharacters(player, list -> new AccountReadyEvent(s, list, true).callEvent());
    }

    public void deleteCharacter(Player player, long characterId, Consumer<Boolean> callback) {
        PlayerSession s = sessions.get(player);
        if (s == null || (s.character != null && s.character.id() == characterId)) {
            callback.accept(false);
            return;
        }
        UUID uuid = player.getUniqueId();
        db.async(c -> {
            for (CharacterSummary cs : repo.listCharacters(c, uuid)) {
                if (cs.id() == characterId) {
                    repo.softDeleteCharacter(c, characterId);
                    return true;
                }
            }
            return false;
        }).whenComplete((ok, err) -> plugin.sync(() -> callback.accept(err == null && Boolean.TRUE.equals(ok))));
    }

    /** Immediate async save of a player's character and account (e.g. after a trade). */
    public CompletableFuture<?> saveNow(PlayerSession s) {
        if (!s.hasCharacter()) return CompletableFuture.completedFuture(null);
        captureVanilla(s);
        return queueSave(s.uuid(), snapshot(s.character()));
    }

    /**
     * Immediate async save of the account document (settings, account-wide progress). The returned future completes
     * when the write has finished, so commands that must not report success early ({@code save-all}) can wait for it.
     */
    public CompletableFuture<?> saveAccountNow(PlayerSession s) {
        return saveAccount(s.account());
    }

    // ------------------------------------------------------------------ internals

    private void attach(PlayerSession s, CharacterRecord rec, boolean firstTime) {
        Player player = s.player();
        s.clearAttachments();
        s.character(rec);
        VanillaState vs = rec.peek(VANILLA);
        PlayerInventory inv = player.getInventory();
        inv.clear();
        if (vs.inventory != null) {
            try {
                ItemStack[] items = ItemStack.deserializeItemsFromBytes(Base64.getDecoder().decode(vs.inventory));
                ItemStack[] contents = new ItemStack[inv.getSize()];
                System.arraycopy(items, 0, contents, 0, Math.min(items.length, contents.length));
                inv.setContents(contents);
            } catch (Exception ex) {
                plugin.getLogger().log(Level.SEVERE, "Inventory of character " + rec.id() + " could not be restored", ex);
            }
        }
        inv.setHeldItemSlot(Math.clamp(vs.heldSlot, 0, 8));
        if (player.getGameMode() == GameMode.SPECTATOR) player.setGameMode(GameMode.ADVENTURE);
        player.setInvisible(false);
        player.setInvulnerable(false);
        Location loc = null;
        if (vs.hasLocation) {
            World w = Bukkit.getWorld(vs.world);
            if (w != null) loc = new Location(w, vs.x, vs.y, vs.z, vs.yaw, vs.pitch);
        }
        if (loc == null) loc = plugin.spawnLocation();
        player.teleportAsync(loc);
        stats.recompute(s);
        s.setHealth(s.maxHealth() * Math.clamp(vs.healthFraction, 0.05, 1.0));
        s.setMana(s.maxMana() * Math.clamp(vs.manaFraction, 0, 1.0));
        player.updateInventory();
        new CharacterLoadEvent(s, firstTime).callEvent();
    }

    /**
     * Detaches the active character. Inventory is captured and cleared on the main thread before the
     * async write so nothing can be duplicated across characters.
     */
    private CompletableFuture<?> detach(PlayerSession s, CharacterUnloadEvent.Reason reason, boolean quitting) {
        if (s.character == null) return CompletableFuture.completedFuture(null);
        new CharacterUnloadEvent(s, reason).callEvent();
        s.character().addPlaytime(s.consumePlaytimeSeconds());
        captureVanilla(s);
        ProfileRepository.CharacterSnapshot snap = snapshot(s.character());
        if (!quitting) s.player().getInventory().clear();
        CompletableFuture<?> save = queueSave(s.uuid(), snap);
        s.character(null);
        s.clearAttachments();
        s.stats().clear();
        return save;
    }

    private void captureVanilla(PlayerSession s) {
        Player p = s.player();
        VanillaState vs = s.character().get(VANILLA);
        ItemStack[] contents = p.getInventory().getContents();
        List<ItemStack> list = new ArrayList<>(contents.length);
        for (ItemStack it : contents) list.add(it == null ? ItemStack.empty() : it);
        vs.inventory = Base64.getEncoder().encodeToString(ItemStack.serializeItemsAsBytes(list));
        vs.heldSlot = p.getInventory().getHeldItemSlot();
        if (plugin.isPersistentWorld(p.getWorld())) {
            Location l = p.getLocation();
            vs.world = l.getWorld().getName();
            vs.x = l.getX();
            vs.y = l.getY();
            vs.z = l.getZ();
            vs.yaw = l.getYaw();
            vs.pitch = l.getPitch();
            vs.hasLocation = true;
        }
        vs.healthFraction = s.maxHealth() > 0 ? s.health() / s.maxHealth() : 1;
        vs.manaFraction = s.maxMana() > 0 ? s.mana() / s.maxMana() : 1;
    }

    private ProfileRepository.CharacterSnapshot snapshot(CharacterRecord r) {
        return new ProfileRepository.CharacterSnapshot(r.id(), r.classId(), r.level(), r.xp(), r.paragon(), r.paragonXp(),
                r.playtimeSeconds(), r.version(), r.data().encode());
    }

    private CompletableFuture<?> queueSave(UUID uuid, ProfileRepository.CharacterSnapshot snap) {
        // Version is bumped optimistically on the main thread so consecutive saves chain correctly.
        PlayerSession s = sessions.get(uuid);
        if (s != null && s.character != null && s.character.id() == snap.id()) s.character.version(snap.expectedVersion() + 1);
        CompletableFuture<?> prev = pendingSaves.getOrDefault(uuid, CompletableFuture.completedFuture(null));
        CompletableFuture<Boolean> next = prev.handle((x, err) -> null).thenCompose(x -> db.async(c -> repo.saveCharacter(c, snap)));
        next.whenComplete((ok, err) -> {
            if (err != null) {
                plugin.getLogger().log(Level.SEVERE, "Saving character " + snap.id() + " failed", err);
            } else if (!ok) {
                plugin.getLogger().severe("Character " + snap.id() + " was modified concurrently (version "
                        + snap.expectedVersion() + "); this save was rejected to prevent duplication.");
            }
            pendingSaves.remove(uuid, next);
        });
        pendingSaves.put(uuid, next);
        return next;
    }

    /**
     * Queues an account write behind this account's earlier saves and registers it in {@link #pendingSaves},
     * so a quick relogin (pre-login waits on that map) and shutdown both wait for the account document too,
     * not just the character document. Without this, on a pooled database the account write could land
     * after the next login had already read the stale row and then overwrite its newer state.
     */
    private CompletableFuture<?> saveAccount(Account a) {
        String json = a.data().encode();
        CompletableFuture<?> prev = pendingSaves.getOrDefault(a.uuid(), CompletableFuture.completedFuture(null));
        CompletableFuture<?> next = prev.handle((x, err) -> null).thenCompose(x -> db.async(c -> {
            repo.saveAccount(c, a, json);
            return null;
        }));
        next.whenComplete((ok, err) -> {
            if (err != null) plugin.getLogger().log(Level.SEVERE, "Saving account " + a.uuid() + " failed", err);
            pendingSaves.remove(a.uuid(), next);
        });
        pendingSaves.put(a.uuid(), next);
        return next;
    }

    private void enterLimbo(Player player) {
        player.getInventory().clear();
        player.teleportAsync(plugin.limboLocation());
        player.setInvulnerable(true);
    }

    private void autosave() {
        for (PlayerSession s : sessions.all()) {
            if (!s.hasCharacter()) continue;
            s.character().addPlaytime(s.consumePlaytimeSeconds());
            saveNow(s);
            saveAccount(s.account());
        }
    }

    private void tickPlaytime() {
        for (PlayerSession s : sessions.all()) {
            if (s.hasCharacter()) s.character().addPlaytime(s.consumePlaytimeSeconds());
        }
    }

    /** Synchronously detaches every session. Called from plugin disable before the DB shuts down. */
    public void shutdown() {
        List<CompletableFuture<?>> saves = new ArrayList<>(pendingSaves.values());
        for (PlayerSession s : new ArrayList<>(sessions.all())) {
            try {
                saves.add(detach(s, CharacterUnloadEvent.Reason.SHUTDOWN, true));
                saves.add(saveAccount(s.account()));
            } catch (Exception ex) {
                plugin.getLogger().log(Level.SEVERE, "Failed to save " + s.player().getName() + " on shutdown", ex);
            }
        }
        try {
            CompletableFuture.allOf(saves.toArray(CompletableFuture[]::new)).get(20, TimeUnit.SECONDS);
        } catch (Exception ex) {
            plugin.getLogger().log(Level.SEVERE, "Pending save did not complete on shutdown", ex);
        }
    }

    public void kickAll(Component reason) {
        for (Player p : Bukkit.getOnlinePlayers()) p.kick(reason);
    }
}
