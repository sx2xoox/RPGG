package gg.resona.npc;

import gg.resona.core.content.ContentRegistry;
import gg.resona.npc.data.NpcCharacterData;
import gg.resona.npc.hook.ActionHook;
import gg.resona.npc.hook.ConditionProvider;
import gg.resona.npc.hook.DialogueExtension;
import gg.resona.npc.hook.QuestActionHook;
import gg.resona.npc.logic.Flags;
import gg.resona.npc.model.DialogueDef;
import gg.resona.npc.runtime.DialogueRunner;
import gg.resona.npc.runtime.Hooks;
import gg.resona.npc.runtime.NpcRuntime;
import gg.resona.profile.DataKey;
import gg.resona.profile.PlayerSession;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

/**
 * Conversations with NPCs and the hooks other modules plug into them. Main thread only.
 *
 * <ul>
 *   <li>{@link #registerAction}: an {@code open: <name>} target (economy registers {@code shop}, {@code bank},
 *       {@code market}; social {@code guild}; dungeon {@code rift} ...). The hook opens its menu and gets a
 *       {@code back} runnable that returns to the conversation.</li>
 *   <li>{@link #registerCondition}: a {@code custom: {type: <name>, ...}} condition (reputation, profession ...).</li>
 *   <li>{@link #setQuestHook}: quest state for {@code quest:} conditions and the {@code quest_accept} /
 *       {@code quest_turnin} actions.</li>
 *   <li>{@link #addExtension}: extra responses on nodes marked {@code extensions: true} (quest offers).</li>
 * </ul>
 * Content that names a hook which is not registered still loads; the choice shows locked ("이용할 수 없음").
 */
public final class DialogueService {

    /** Per-character dialogue flags and the NPCs the character has met. */
    public static final DataKey<NpcCharacterData> DATA = DialogueRunner.DATA;

    private final ContentRegistry<DialogueDef> dialogues;
    private final Hooks hooks;
    private final DialogueRunner runner;
    private final NpcRuntime runtime;
    private final Runnable revalidate;

    DialogueService(ContentRegistry<DialogueDef> dialogues, Hooks hooks, DialogueRunner runner, NpcRuntime runtime, Runnable revalidate) {
        this.dialogues = dialogues;
        this.hooks = hooks;
        this.runner = runner;
        this.runtime = runtime;
        this.revalidate = revalidate;
    }

    // ------------------------------------------------------------------ hooks

    /** Registers an {@code open:} target. Throws if the name is taken by another hook or a built-in. */
    public void registerAction(String name, ActionHook hook) {
        hooks.action(name, hook);
    }

    public void unregisterAction(String name) {
        hooks.removeAction(name);
    }

    /** Registers a {@code custom:} condition type. Throws if the type is taken. */
    public void registerCondition(String type, ConditionProvider provider) {
        hooks.condition(type, provider);
    }

    public void unregisterCondition(String type) {
        hooks.removeCondition(type);
    }

    public void setQuestHook(@Nullable QuestActionHook hook) {
        hooks.quest(hook);
    }

    public void addExtension(DialogueExtension extension) {
        hooks.extension(extension);
    }

    public void removeExtension(DialogueExtension extension) {
        hooks.removeExtension(extension);
    }

    /**
     * Re-runs content validation so references to hooks registered after load (quest ids, custom condition
     * arguments) are checked. Optional: unknown reserved names never fail validation.
     */
    public void revalidate() {
        revalidate.run();
    }

    // ------------------------------------------------------------------ conversations

    /** Opens the NPC's own dialogue as if the player had clicked it (no distance check). */
    public boolean open(Player p, String npcId) {
        return runner.start(p, npcId, null, null, null);
    }

    /** Opens a specific dialogue (null = the NPC's own) at a node (null = its start entries). */
    public boolean open(Player p, String npcId, @Nullable String dialogueId, @Nullable String node) {
        return runner.start(p, npcId, dialogueId, node, null);
    }

    public void close(Player p) {
        runner.end(p.getUniqueId());
    }

    public boolean talking(Player p) {
        return runner.talking(p);
    }

    public Optional<DialogueDef> dialogue(String id) {
        return dialogues.find(id);
    }

    // ------------------------------------------------------------------ flags

    public int flag(PlayerSession s, String key) {
        return Flags.get(s.character().peek(DATA), key);
    }

    /** Sets a flag (0 removes it). Values are clamped to 0..{@value Flags#MAX}. */
    public void setFlag(PlayerSession s, String key, int value) {
        Flags.set(s.character().get(DATA), key, value);
    }

    public boolean hasMet(PlayerSession s, String npcId) {
        return s.character().peek(DATA).met.contains(npcId);
    }

    /** Nods the NPC (e.g. after a quest turn-in elsewhere). */
    public void nod(String npcId) {
        runtime.nod(npcId);
    }
}
