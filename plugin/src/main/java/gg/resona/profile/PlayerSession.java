package gg.resona.profile;

import gg.resona.stat.Stat;
import gg.resona.stat.StatSheet;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Runtime state of an online player. Created on join, destroyed on quit. Main-thread only.
 *
 * <p>Holds the current health/mana pools (the real ones; vanilla health is only a display proxy),
 * the computed {@link StatSheet}, combat timer and per-module attachments for runtime-only state.
 */
public final class PlayerSession {

    /** Typed attachment key for module runtime state (not persisted). */
    public record Attachment<T>(String id, Class<T> type) {
    }

    private final Player player;
    private final Account account;
    CharacterRecord character; // package-private for ProfileService
    private final StatSheet stats = new StatSheet();
    private double health = 1;
    private double mana = 1;
    private long combatUntil;
    private long joinedAt = System.currentTimeMillis();
    private long lastPlaytimeTick = System.currentTimeMillis();
    private boolean loading;
    private final Map<String, Object> attachments = new HashMap<>();

    public PlayerSession(Player player, Account account) {
        this.player = player;
        this.account = account;
    }

    public Player player() {
        return player;
    }

    public UUID uuid() {
        return player.getUniqueId();
    }

    public boolean isOnline() {
        return player.isOnline();
    }

    public Account account() {
        return account;
    }

    public CharacterRecord character() {
        if (character == null) throw new IllegalStateException("No character selected for " + player.getName());
        return character;
    }

    public boolean hasCharacter() {
        return character != null && !loading;
    }

    void character(CharacterRecord c) {
        this.character = c;
    }

    public boolean isLoading() {
        return loading;
    }

    void loading(boolean l) {
        this.loading = l;
    }

    public <T> T get(DataKey<T> key) {
        return key.scope() == DataKey.Scope.ACCOUNT ? account.get(key) : character().get(key);
    }

    public int level() {
        return character == null ? 1 : character.level();
    }

    public String classId() {
        return character == null ? null : character.classId();
    }

    public StatSheet stats() {
        return stats;
    }

    public double stat(Stat s) {
        return stats.get(s);
    }

    // ------------------------------------------------------------------ resources

    public double health() {
        return health;
    }

    public double maxHealth() {
        return Math.max(1, stats.get(Stat.MAX_HEALTH));
    }

    public void setHealth(double v) {
        this.health = Math.clamp(v, 0, maxHealth());
    }

    public double mana() {
        return mana;
    }

    public double maxMana() {
        return Math.max(0, stats.get(Stat.MAX_MANA));
    }

    public void setMana(double v) {
        this.mana = Math.clamp(v, 0, maxMana());
    }

    public boolean isDead() {
        return health <= 0;
    }

    // ------------------------------------------------------------------ combat

    public void tagCombat(long millis) {
        combatUntil = Math.max(combatUntil, System.currentTimeMillis() + millis);
    }

    public boolean inCombat() {
        return System.currentTimeMillis() < combatUntil;
    }

    public long joinedAt() {
        return joinedAt;
    }

    long consumePlaytimeSeconds() {
        long now = System.currentTimeMillis();
        long s = (now - lastPlaytimeTick) / 1000;
        lastPlaytimeTick += s * 1000;
        return s;
    }

    // ------------------------------------------------------------------ attachments

    public <T> T attachment(Attachment<T> key) {
        return key.type().cast(attachments.get(key.id()));
    }

    public <T> T attachment(Attachment<T> key, java.util.function.Supplier<T> create) {
        Object o = attachments.get(key.id());
        if (o == null) {
            o = create.get();
            attachments.put(key.id(), o);
        }
        return key.type().cast(o);
    }

    public <T> void attach(Attachment<T> key, T value) {
        if (value == null) attachments.remove(key.id());
        else attachments.put(key.id(), value);
    }

    /** Clears character-scoped runtime attachments (on character switch). */
    void clearAttachments() {
        attachments.clear();
    }
}
