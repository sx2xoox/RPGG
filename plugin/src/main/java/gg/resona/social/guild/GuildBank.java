package gg.resona.social.guild;

import gg.resona.economy.common.ItemCodec;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Cached contents of a guild's bank (main thread). The database is the authority: every move is a conditional
 * statement ({@link GuildRepository#bankInsert}, {@code bankUpdate}/{@code bankDelete} on the row version); this cache
 * follows the committed result. Slots with a move in flight are {@linkplain #busy busy} and cannot be touched again
 * until it finishes.
 */
public final class GuildBank {

    public static final int TAB_SIZE = 45;

    /** {@code item} is null when the stored bytes are unreadable (kept, shown as damaged, never handed out). */
    public record Slot(int tab, int slot, ItemStack item, int version) {
    }

    private final long guildId;
    private final Map<Integer, Slot> slots = new HashMap<>();
    private final Set<Integer> busy = new HashSet<>();

    public GuildBank(long guildId) {
        this.guildId = guildId;
    }

    public long guildId() {
        return guildId;
    }

    public static int key(int tab, int slot) {
        return tab * TAB_SIZE + slot;
    }

    public void load(Iterable<GuildRepository.BankRow> rows) {
        slots.clear();
        for (GuildRepository.BankRow r : rows) {
            ItemStack it = ItemCodec.decode(r.item(), "guild " + guildId + " bank " + r.tab() + "/" + r.slot());
            slots.put(key(r.tab(), r.slot()), new Slot(r.tab(), r.slot(), it, r.version()));
        }
    }

    public Slot get(int tab, int slot) {
        return slots.get(key(tab, slot));
    }

    public void put(Slot s) {
        slots.put(key(s.tab(), s.slot()), s);
    }

    public void remove(int tab, int slot) {
        slots.remove(key(tab, slot));
    }

    public int count() {
        return slots.size();
    }

    public int count(int tab) {
        int n = 0;
        for (Slot s : slots.values()) if (s.tab() == tab) n++;
        return n;
    }

    public boolean busy(int tab, int slot) {
        return busy.contains(key(tab, slot));
    }

    public boolean lock(int tab, int slot) {
        return busy.add(key(tab, slot));
    }

    public void unlock(int tab, int slot) {
        busy.remove(key(tab, slot));
    }

    /**
     * How many items one withdrawal hands out: the whole stack (or one item) cut down to today's remaining allowance
     * (the daily limit counts items, not stacks). 0 = nothing may be taken.
     */
    public static int withdrawAmount(int stack, boolean one, int allowance) {
        if (stack <= 0 || allowance <= 0) return 0;
        return Math.min(one ? 1 : stack, allowance);
    }

    /** First empty, idle slot of a tab, or -1. */
    public int firstEmpty(int tab) {
        for (int i = 0; i < TAB_SIZE; i++) if (!slots.containsKey(key(tab, i)) && !busy(tab, i)) return i;
        return -1;
    }

    /** A partial stack of the tab the whole {@code item} fits on, or null. */
    public Slot mergeTarget(int tab, ItemStack item) {
        if (item.getMaxStackSize() <= 1) return null;
        for (int i = 0; i < TAB_SIZE; i++) {
            Slot s = slots.get(key(tab, i));
            if (s == null || busy(tab, i) || s.item() == null) continue;
            if (s.item().isSimilar(item) && s.item().getAmount() + item.getAmount() <= s.item().getMaxStackSize()) return s;
        }
        return null;
    }
}
