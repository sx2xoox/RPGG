package gg.resona.quest;

import gg.resona.npc.hook.QuestState;
import gg.resona.profile.DataKey;
import gg.resona.profile.PlayerSession;
import gg.resona.quest.api.PartyHook;
import gg.resona.quest.api.ReputationHook;
import gg.resona.quest.api.TitleHook;
import gg.resona.quest.data.CompletedQuest;
import gg.resona.quest.data.QuestData;
import gg.resona.quest.menu.BountyBoardScreen;
import gg.resona.quest.menu.JournalMenu;
import gg.resona.quest.menu.QuestScenes;
import gg.resona.quest.model.ObjectiveType;
import gg.resona.quest.model.QuestDef;
import gg.resona.quest.model.QuestType;
import gg.resona.quest.runtime.QuestEngine;
import gg.resona.quest.runtime.QuestText;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Public API of the quest module (main thread only). Obtain with {@code plugin.services().get(QuestService.class)}.
 *
 * <ul>
 *   <li>Definitions and per-character state: {@link #quest}, {@link #state}, {@link #completions}.</li>
 *   <li>Changes: {@link #accept}, {@link #turnIn}, {@link #abandon} (the same rules as NPC conversations).</li>
 *   <li>Screens: {@link #openJournal}, {@link #openBoard}.</li>
 *   <li>Hooks other modules fill in: {@link #setPartyHook} (social: shared kills), {@link #setReputationHook} and
 *       {@link #setTitleHook} (progression: quest reputation and titles; earned amounts are kept until then).</li>
 * </ul>
 * Objective progress comes only from {@code RpgActivityEvent}; fire one to make a new system count for quests.
 */
public final class QuestService {

    /** Character data {@code quest.progress}. */
    public static final DataKey<QuestData> DATA = QuestEngine.DATA;

    private final QuestEngine engine;
    private final QuestText text;
    private final QuestScenes scenes;
    private final BountyBoardScreen.Factory boards;
    private final Set<ObjectiveType> declared = EnumSet.noneOf(ObjectiveType.class);

    QuestService(QuestEngine engine, QuestText text, QuestScenes scenes, BountyBoardScreen.Factory boards) {
        this.engine = engine;
        this.text = text;
        this.scenes = scenes;
        this.boards = boards;
    }

    // ------------------------------------------------------------------ definitions

    public Optional<QuestDef> quest(String id) {
        return engine.def(id);
    }

    /** Story and side quests. */
    public Collection<QuestDef> quests() {
        return engine.quests();
    }

    /** Bounty pool entries (daily and weekly). */
    public Collection<QuestDef> bounties() {
        return engine.bounties();
    }

    // ------------------------------------------------------------------ state

    public QuestState state(Player p, String id) {
        PlayerSession s = engine.session(p);
        QuestDef d = engine.def(id).orElse(null);
        return s == null || d == null ? QuestState.LOCKED : engine.state(s, d);
    }

    public boolean isActive(Player p, String id) {
        PlayerSession s = engine.session(p);
        return s != null && engine.active(s, id) != null;
    }

    public int completions(Player p, String id) {
        PlayerSession s = engine.session(p);
        if (s == null) return 0;
        CompletedQuest c = engine.peek(s).completed.get(id);
        return c == null ? 0 : c.count;
    }

    /** Accepted quest ids in accept order. */
    public List<String> active(Player p) {
        PlayerSession s = engine.session(p);
        return s == null ? List.of() : new ArrayList<>(engine.peek(s).active.keySet());
    }

    // ------------------------------------------------------------------ changes

    /** Accepts a quest under the normal rules (requirements, board offers, the active limit). */
    public QuestEngine.AcceptResult accept(Player p, String id) {
        return accept(p, id, false);
    }

    /** {@code force} skips requirements and board offers (tutorial scripts, admin tools); the limit still applies. */
    public QuestEngine.AcceptResult accept(Player p, String id, boolean force) {
        QuestDef d = engine.def(id).orElse(null);
        if (d == null) return QuestEngine.AcceptResult.UNKNOWN;
        return engine.accept(engine.session(p), d, force);
    }

    /** Hands a finished quest in without an NPC (quests with a reward choice answer NEEDS_CHOICE). */
    public QuestEngine.TurnInResult turnIn(Player p, String id) {
        return engine.turnIn(engine.session(p), id, null, null);
    }

    public boolean abandon(Player p, String id) {
        return engine.abandon(engine.session(p), id, false);
    }

    /** Sets a quest flag ({@code quest.*}) the way quest rewards do. */
    public void setFlag(Player p, String key, int value) {
        PlayerSession s = engine.session(p);
        if (s != null) engine.setFlag(s, key, value);
    }

    // ------------------------------------------------------------------ screens

    public void openJournal(Player p) {
        openJournal(p, null);
    }

    /** Opens the journal; {@code back} (null = close button) runs from its back button. */
    public void openJournal(Player p, @Nullable Consumer<Player> back) {
        if (engine.session(p) == null) {
            p.sendMessage(gg.resona.core.text.Messages.get("quest.msg.no_character"));
            return;
        }
        new JournalMenu(p, engine, text, scenes, QuestType.Tab.MAIN, null, back).open();
    }

    /** Opens the bounty board (normally reached through the board NPC). */
    public void openBoard(Player p, @Nullable Runnable back) {
        boards.open(p, QuestType.DAILY_BOUNTY, back);
    }

    // ------------------------------------------------------------------ hooks

    public void setPartyHook(@Nullable PartyHook hook) {
        engine.party(hook);
    }

    public void setReputationHook(@Nullable ReputationHook hook) {
        engine.reputation(hook);
    }

    public void setTitleHook(@Nullable TitleHook hook) {
        engine.titles(hook);
    }

    /**
     * Declares that the calling module fires the activity of an objective type that no bundled module fires yet
     * ({@code CRAFT}, {@code GATHER}, {@code DUNGEON_CLEAR}). Quests using undeclared types load with a warning; call
     * this in {@code enable} so the next content validation stops warning.
     */
    public void declareActivity(ObjectiveType type) {
        declared.add(type);
    }

    /** Whether some module declared it fires this objective type's activity (see {@link #declareActivity}). */
    public boolean emits(ObjectiveType type) {
        return declared.contains(type);
    }
}
