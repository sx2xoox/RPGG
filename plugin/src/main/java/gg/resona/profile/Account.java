package gg.resona.profile;

import java.util.UUID;

/** Account-level record (one per Minecraft UUID). Main-thread only after load. */
public final class Account {
    private final UUID uuid;
    private String name;
    private final long createdAt;
    private long lastLogin;
    private int activeSlot;
    private int unlockedSlots;
    private final DataContainer data;

    public Account(UUID uuid, String name, long createdAt, long lastLogin, int activeSlot, int unlockedSlots, DataContainer data) {
        this.uuid = uuid;
        this.name = name;
        this.createdAt = createdAt;
        this.lastLogin = lastLogin;
        this.activeSlot = activeSlot;
        this.unlockedSlots = unlockedSlots;
        this.data = data;
    }

    public UUID uuid() {
        return uuid;
    }

    public String name() {
        return name;
    }

    public void name(String name) {
        this.name = name;
    }

    public long createdAt() {
        return createdAt;
    }

    public long lastLogin() {
        return lastLogin;
    }

    public void lastLogin(long t) {
        this.lastLogin = t;
    }

    /** -1 when no character is selected. */
    public int activeSlot() {
        return activeSlot;
    }

    public void activeSlot(int slot) {
        this.activeSlot = slot;
    }

    public int unlockedSlots() {
        return unlockedSlots;
    }

    public void unlockedSlots(int n) {
        this.unlockedSlots = n;
    }

    public DataContainer data() {
        return data;
    }

    public <T> T get(DataKey<T> key) {
        if (key.scope() != DataKey.Scope.ACCOUNT) throw new IllegalArgumentException(key.id() + " is character-scoped");
        data.markDirty();
        return data.get(key);
    }
}
