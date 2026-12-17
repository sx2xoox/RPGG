package gg.resona.npc.runtime;

import gg.resona.clazz.ClassService;
import gg.resona.core.economy.Currency;
import gg.resona.core.economy.WalletService;
import gg.resona.item.ItemService;
import gg.resona.npc.data.NpcCharacterData;
import gg.resona.npc.hook.ConditionProvider;
import gg.resona.npc.hook.QuestActionHook;
import gg.resona.npc.hook.QuestState;
import gg.resona.npc.logic.Facts;
import gg.resona.npc.logic.Flags;
import gg.resona.profile.PlayerSession;
import gg.resona.zone.ZoneService;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.util.HashMap;
import java.util.Map;

/**
 * {@link Facts} over live services for one character. Item counts are computed once per instance (one render or
 * click), so a node with several item conditions scans the inventory once per item id.
 */
final class RuntimeFacts implements Facts {

    private final PlayerSession s;
    private final NpcCharacterData data;
    private final Services services;
    private final Hooks hooks;
    /** The NPC being talked to and whether the character had met it before this conversation. */
    private final String currentNpc;
    private final boolean metBefore;
    private final Map<String, Integer> items = new HashMap<>();

    /** Optional services, looked up per use (modules may be disabled). */
    interface Services {
        ClassService classes();

        ItemService items();

        WalletService wallet();

        ZoneService zones();
    }

    RuntimeFacts(PlayerSession s, NpcCharacterData data, Services services, Hooks hooks, String currentNpc, boolean metBefore) {
        this.s = s;
        this.data = data;
        this.services = services;
        this.hooks = hooks;
        this.currentNpc = currentNpc;
        this.metBefore = metBefore;
    }

    @Override
    public int level() {
        return s.level();
    }

    @Override
    public String classId() {
        return s.classId();
    }

    @Override
    public String spec() {
        ClassService c = services.classes();
        return c == null ? null : c.specialization(s);
    }

    @Override
    public int flag(String key) {
        return Flags.get(data, key);
    }

    @Override
    public boolean met(String npc) {
        if (npc.equals(currentNpc)) return metBefore;
        return data.met.contains(npc);
    }

    @Override
    public int itemCount(String item) {
        return items.computeIfAbsent(item, this::count);
    }

    private int count(String item) {
        ItemService is = services.items();
        if (is == null) return 0;
        PlayerInventory inv = s.player().getInventory();
        int n = 0;
        for (ItemStack st : inv.getStorageContents()) n += match(is, st, item);
        n += match(is, inv.getItemInOffHand(), item);
        return n;
    }

    private static int match(ItemService is, ItemStack st, String item) {
        if (st == null || st.isEmpty()) return 0;
        return is.defId(st).filter(item::equals).isPresent() ? st.getAmount() : 0;
    }

    @Override
    public long balance(Currency currency) {
        WalletService w = services.wallet();
        return w == null ? 0 : w.balance(s, currency);
    }

    @Override
    public boolean discovered(String zone) {
        ZoneService z = services.zones();
        return z != null && z.hasDiscovered(s, zone);
    }

    @Override
    public QuestState quest(String quest) {
        QuestActionHook q = hooks.quest();
        return q == null ? null : q.state(s, quest);
    }

    @Override
    public Boolean custom(String type, Map<String, String> args) {
        ConditionProvider p = hooks.condition(type);
        return p == null ? null : p.test(s, args);
    }
}
