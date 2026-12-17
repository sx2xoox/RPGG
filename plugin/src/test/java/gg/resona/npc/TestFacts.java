package gg.resona.npc;

import gg.resona.core.economy.Currency;
import gg.resona.npc.hook.QuestState;
import gg.resona.npc.logic.Facts;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Mutable {@link Facts} for condition tests. */
final class TestFacts implements Facts {
    int level = 1;
    String classId;
    String spec;
    final Map<String, Integer> flags = new HashMap<>();
    final Set<String> met = new HashSet<>();
    final Map<String, Integer> items = new HashMap<>();
    final Map<Currency, Long> wallet = new EnumMap<>(Currency.class);
    final Set<String> discovered = new HashSet<>();
    final Map<String, QuestState> quests = new HashMap<>();
    boolean questHook;
    final Map<String, Boolean> custom = new HashMap<>();

    @Override
    public int level() {
        return level;
    }

    @Override
    public String classId() {
        return classId;
    }

    @Override
    public String spec() {
        return spec;
    }

    @Override
    public int flag(String key) {
        return flags.getOrDefault(key, 0);
    }

    @Override
    public boolean met(String npc) {
        return met.contains(npc);
    }

    @Override
    public int itemCount(String item) {
        return items.getOrDefault(item, 0);
    }

    @Override
    public long balance(Currency currency) {
        return wallet.getOrDefault(currency, 0L);
    }

    @Override
    public boolean discovered(String zone) {
        return discovered.contains(zone);
    }

    @Override
    public QuestState quest(String quest) {
        if (!questHook) return null;
        return quests.getOrDefault(quest, QuestState.LOCKED);
    }

    @Override
    public Boolean custom(String type, Map<String, String> args) {
        return custom.get(type);
    }
}
