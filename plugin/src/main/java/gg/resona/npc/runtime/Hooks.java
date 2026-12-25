package gg.resona.npc.runtime;

import gg.resona.core.action.ActionRegistry;
import gg.resona.npc.hook.ActionHook;
import gg.resona.npc.hook.ConditionProvider;
import gg.resona.npc.hook.DialogueExtension;
import gg.resona.npc.hook.QuestActionHook;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/** Integration points other modules register into (conditions, open targets, quest hook, extra choices). */
public final class Hooks {

    /** Built-in condition keywords (never provider types). */
    public static final Set<String> BUILTIN_CONDITIONS = Set.of("all", "any", "not", "level", "class", "spec", "flag",
            "not_flag", "met", "not_met", "item", "currency", "gold", "shard", "bounty_token", "rift_crystal", "discovered", "quest");
    /** Condition types owned by modules that may not be installed: no content error when their provider is missing. */
    public static final Set<String> RESERVED_CONDITIONS = Set.of("reputation", "profession", "achievement", "title",
            "guild", "codex", "season", "paragon");
    /** Open targets the npc module implements itself (when the owning service is present). */
    public static final Set<String> BUILTIN_OPEN = Set.of("forge", "spec_change", "skill_reset", "skills", "talents", "equipment");
    /** Open targets owned by modules that may not be installed. */
    public static final Set<String> RESERVED_OPEN = Set.of("shop", "bank", "market", "mail", "guild", "rift", "bounty_board",
            "reputation_shop", "profession", "codex", "wardrobe", "tutorial", "commission_board", "arena_desk", "duel");

    private final Map<String, ConditionProvider> conditions = new ConcurrentHashMap<>();
    private final Map<String, ActionHook> actions = new ConcurrentHashMap<>();
    /** Shared core action registry ({@code shop:<id>}, {@code bank} ...), consulted for names without a hook. */
    private volatile ActionRegistry registry;
    private final List<DialogueExtension> extensions = new CopyOnWriteArrayList<>();
    private volatile QuestActionHook quest;

    public void condition(String type, ConditionProvider p) {
        if (BUILTIN_CONDITIONS.contains(type)) throw new IllegalArgumentException("built-in condition type: " + type);
        if (conditions.putIfAbsent(type, p) != null) throw new IllegalStateException("condition type already registered: " + type);
    }

    public void action(String name, ActionHook hook) {
        if (actions.putIfAbsent(name, hook) != null) throw new IllegalStateException("open target already registered: " + name);
    }

    void builtinAction(String name, ActionHook hook) {
        actions.put(name, hook);
    }

    void registry(ActionRegistry r) {
        this.registry = r;
    }

    public void removeAction(String name) {
        actions.remove(name);
    }

    public void removeCondition(String type) {
        conditions.remove(type);
    }

    public void quest(QuestActionHook q) {
        this.quest = q;
    }

    public void extension(DialogueExtension e) {
        extensions.add(e);
    }

    public void removeExtension(DialogueExtension e) {
        extensions.remove(e);
    }

    public ConditionProvider condition(String type) {
        return conditions.get(type);
    }

    /** The registered hook, else an adapter onto a core {@link ActionRegistry} prefix of that name, else null. */
    public ActionHook action(String name) {
        ActionHook h = actions.get(name);
        if (h != null) return h;
        ActionRegistry r = registry;
        return r != null && r.hasPrefix(name) ? new RegistryAction(r, name) : null;
    }

    public QuestActionHook quest() {
        return quest;
    }

    public List<DialogueExtension> extensions() {
        return extensions;
    }
}
