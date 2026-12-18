package gg.resona.social.trade;

import org.bukkit.inventory.ItemStack;

import java.util.UUID;

/**
 * One running trade between two players (side 0 = who sent the request). Offers reference the players' own inventory
 * slots: nothing leaves an inventory until the swap, so cancelling, a crash or a disconnect returns nothing because
 * nothing moved.
 */
public final class Trade {

    /** An offered stack: inventory storage slot 0–35, a copy of the stack as offered and its item uid (if any). */
    public record Offer(int slot, ItemStack snapshot, String uid) {
    }

    private final long id;
    private final UUID[] players;
    private final String[] names;
    private final long[] characters;
    private final TradeState<Offer> state;
    private final TradeMenu[] menus = new TradeMenu[2];
    private final boolean[] input = new boolean[2];
    private final long[] inputSince = {0, 0};
    private final long[] detachedSince = {0, 0};
    private long lastActivity;

    public Trade(long id, UUID a, String nameA, long charA, UUID b, String nameB, long charB, TradeState<Offer> state, long now) {
        this.id = id;
        this.players = new UUID[]{a, b};
        this.names = new String[]{nameA, nameB};
        this.characters = new long[]{charA, charB};
        this.state = state;
        this.lastActivity = now;
    }

    public long id() {
        return id;
    }

    public UUID player(int side) {
        return players[side];
    }

    public String name(int side) {
        return names[side];
    }

    public long character(int side) {
        return characters[side];
    }

    public int side(UUID u) {
        if (players[0].equals(u)) return 0;
        if (players[1].equals(u)) return 1;
        return -1;
    }

    public TradeState<Offer> state() {
        return state;
    }

    public TradeMenu menu(int side) {
        return menus[side];
    }

    public void menu(int side, TradeMenu m) {
        menus[side] = m;
    }

    public boolean input(int side) {
        return input[side];
    }

    public void input(int side, boolean on) {
        input[side] = on;
    }

    /** When the side opened the gold input (0 = not open). */
    public long inputSince(int side) {
        return inputSince[side];
    }

    public void inputSince(int side, long at) {
        inputSince[side] = at;
    }

    public long detachedSince(int side) {
        return detachedSince[side];
    }

    public void detachedSince(int side, long at) {
        detachedSince[side] = at;
    }

    public long lastActivity() {
        return lastActivity;
    }

    public void touch(long now) {
        lastActivity = now;
    }

    /** Whether the slot is already offered by that side. */
    public int offerIndex(int side, int slot) {
        var l = state.items(side);
        for (int i = 0; i < l.size(); i++) if (l.get(i).slot() == slot) return i;
        return -1;
    }
}
