package gg.resona.economy.bank;

import gg.resona.economy.EconomyConfig;
import gg.resona.economy.common.ItemCodec;
import org.bukkit.inventory.ItemStack;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Loaded contents of one storage (character or account-shared) while its window is open. Mirrors the database; only
 * changed on the main thread after a successful write.
 */
public final class BankView {

    public static final int PAGE_SIZE = 45;

    private final String owner;
    private final boolean shared;
    private final UUID account;
    private final long characterId;
    private int storedPages;
    private final Map<Integer, BankRepository.Row> rows = new HashMap<>();
    private final Map<Long, ItemStack> decoded = new HashMap<>();
    private long vault;
    private int page;

    public BankView(String owner, boolean shared, UUID account, long characterId, int storedPages, List<BankRepository.Row> rows, long vault) {
        this.owner = owner;
        this.shared = shared;
        this.account = account;
        this.characterId = characterId;
        this.storedPages = storedPages;
        this.vault = vault;
        for (BankRepository.Row r : rows) this.rows.put(key(r.page(), r.slot()), r);
    }

    public static String characterOwner(long characterId) {
        return "c:" + characterId;
    }

    public static String sharedOwner(UUID account) {
        return "a:" + account;
    }

    public static int key(int page, int slot) {
        return page * PAGE_SIZE + slot;
    }

    public String owner() {
        return owner;
    }

    public boolean shared() {
        return shared;
    }

    public UUID account() {
        return account;
    }

    public long characterId() {
        return characterId;
    }

    /** Pages bought and stored in the database (0 = never bought). */
    public int storedPages() {
        return storedPages;
    }

    public void storedPages(int n) {
        storedPages = n;
    }

    /** Usable pages: the base pages, bought pages, and any page that still holds items. */
    public int pages(EconomyConfig.Storage cfg) {
        int n = Math.max(cfg.basePages(), storedPages);
        for (int k : rows.keySet()) n = Math.max(n, k / PAGE_SIZE + 1);
        return Math.max(1, n);
    }

    public int page() {
        return page;
    }

    public void page(int p) {
        page = Math.max(0, p);
    }

    public BankRepository.Row row(int key) {
        return rows.get(key);
    }

    public Collection<BankRepository.Row> rows() {
        return rows.values();
    }

    public void put(BankRepository.Row r) {
        BankRepository.Row old = rows.put(key(r.page(), r.slot()), r);
        if (old != null) decoded.remove(old.id());
        decoded.remove(r.id());
    }

    public void remove(BankRepository.Row r) {
        rows.remove(key(r.page(), r.slot()));
        decoded.remove(r.id());
    }

    public void replaceAll(List<BankRepository.Row> fresh) {
        rows.clear();
        decoded.clear();
        for (BankRepository.Row r : fresh) rows.put(key(r.page(), r.slot()), r);
    }

    /** The stored stack (decoded once); empty when the bytes are unreadable. */
    public ItemStack item(BankRepository.Row r) {
        return decoded.computeIfAbsent(r.id(), id -> {
            ItemStack it = ItemCodec.decode(r.item(), "bank item " + id + " of " + owner);
            return it == null ? ItemStack.empty() : it;
        });
    }

    public long vault() {
        return vault;
    }

    public void vault(long v) {
        vault = v;
    }

    /** First empty slot of a page or -1. */
    public int firstEmpty(int page) {
        for (int s = 0; s < PAGE_SIZE; s++) if (!rows.containsKey(key(page, s))) return s;
        return -1;
    }
}
