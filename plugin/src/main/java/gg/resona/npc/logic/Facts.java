package gg.resona.npc.logic;

import gg.resona.core.economy.Currency;
import gg.resona.npc.hook.QuestState;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

/** What dialogue conditions can ask about a character. Implemented over live services at runtime and by tests. */
public interface Facts {

    int level();

    @Nullable String classId();

    /** Specialization id, null when none chosen. */
    @Nullable String spec();

    /** Flag value, 0 when unset. */
    int flag(String key);

    /** Talked to this NPC in an earlier conversation. */
    boolean met(String npc);

    /** Custom items of this definition id in the inventory. */
    int itemCount(String item);

    long balance(Currency currency);

    boolean discovered(String zone);

    /** Quest state, null when no quest hook is registered. */
    @Nullable QuestState quest(String quest);

    /** Provider-backed condition, null when no provider exists for the type. */
    @Nullable Boolean custom(String type, Map<String, String> args);
}
