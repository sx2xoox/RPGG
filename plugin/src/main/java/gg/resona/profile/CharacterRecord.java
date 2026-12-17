package gg.resona.profile;

import java.util.UUID;

/**
 * A playable character. Level/xp/class are columns (queried by selection screens and leaderboards);
 * everything else lives in {@link #data()}.
 */
public final class CharacterRecord {
    private final long id;
    private final UUID account;
    private final int slot;
    private String classId;
    private int level;
    private long xp;
    private int paragon;
    private long paragonXp;
    private long playtimeSeconds;
    private final long createdAt;
    private long version;
    private final DataContainer data;

    public CharacterRecord(long id, UUID account, int slot, String classId, int level, long xp, int paragon, long paragonXp,
                           long playtimeSeconds, long createdAt, long version, DataContainer data) {
        this.id = id;
        this.account = account;
        this.slot = slot;
        this.classId = classId;
        this.level = level;
        this.xp = xp;
        this.paragon = paragon;
        this.paragonXp = paragonXp;
        this.playtimeSeconds = playtimeSeconds;
        this.createdAt = createdAt;
        this.version = version;
        this.data = data;
    }

    public long id() { return id; }
    public UUID account() { return account; }
    public int slot() { return slot; }
    public String classId() { return classId; }
    public void classId(String c) { this.classId = c; data.markDirty(); }
    public int level() { return level; }
    public void level(int l) { this.level = l; data.markDirty(); }
    public long xp() { return xp; }
    public void xp(long x) { this.xp = x; data.markDirty(); }
    public int paragon() { return paragon; }
    public void paragon(int p) { this.paragon = p; data.markDirty(); }
    public long paragonXp() { return paragonXp; }
    public void paragonXp(long x) { this.paragonXp = x; data.markDirty(); }
    public long playtimeSeconds() { return playtimeSeconds; }
    public void addPlaytime(long s) { this.playtimeSeconds += s; }
    public long createdAt() { return createdAt; }
    public long version() { return version; }
    public void version(long v) { this.version = v; }
    public DataContainer data() { return data; }

    /** Returns the section, marking the container dirty (callers usually mutate the result). */
    public <T> T get(DataKey<T> key) {
        if (key.scope() != DataKey.Scope.CHARACTER) throw new IllegalArgumentException(key.id() + " is account-scoped");
        data.markDirty();
        return data.get(key);
    }

    /** Read access that does not mark dirty. */
    public <T> T peek(DataKey<T> key) {
        return data.get(key);
    }
}
