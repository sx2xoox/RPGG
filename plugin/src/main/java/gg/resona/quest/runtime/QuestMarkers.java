package gg.resona.quest.runtime;

import gg.resona.npc.hook.QuestMarker;
import gg.resona.npc.hook.QuestMarkerProvider;
import gg.resona.npc.hook.QuestState;
import gg.resona.profile.PlayerSession;
import gg.resona.quest.data.ActiveQuest;
import gg.resona.quest.data.BountyBoard;
import gg.resona.quest.data.QuestData;
import gg.resona.quest.logic.Progression;
import gg.resona.quest.model.Objective;
import gg.resona.quest.model.ObjectiveType;
import gg.resona.quest.model.QuestDef;
import gg.resona.quest.model.QuestType;
import gg.resona.quest.model.Stage;

import java.util.HashMap;
import java.util.Map;

/**
 * Markers over NPC heads. The NPC module asks once a second per NPC in range, so the answers for all NPCs are built
 * at once per character and kept until the character's quests change or {@code marker-cache-ms} passes (dialogue
 * flags set by other modules can make a quest available without a quest change).
 */
public final class QuestMarkers implements QuestMarkerProvider {

    static final class Cache {
        long version = -1;
        long builtAt;
        Map<String, QuestMarker> map = Map.of();
        long ownVersion;
    }

    static final PlayerSession.Attachment<Cache> CACHE = new PlayerSession.Attachment<>("quest.markers", Cache.class);

    private final QuestEngine engine;
    private volatile long globalVersion;

    public QuestMarkers(QuestEngine engine) {
        this.engine = engine;
    }

    /** Content reload: every cache is stale. */
    public void invalidateAll() {
        globalVersion++;
    }

    void invalidate(PlayerSession s) {
        s.attachment(CACHE, Cache::new).ownVersion++;
    }

    @Override
    public QuestMarker marker(PlayerSession s, String npcId) {
        if (s == null || !s.hasCharacter()) return QuestMarker.NONE;
        Cache c = s.attachment(CACHE, Cache::new);
        long now = System.currentTimeMillis();
        long version = globalVersion * 1_000_003L + c.ownVersion;
        if (c.version != version || now - c.builtAt > engine.config().markerCacheMillis()) {
            c.map = build(s, now);
            c.version = version;
            c.builtAt = now;
        }
        return c.map.getOrDefault(npcId, QuestMarker.NONE);
    }

    private Map<String, QuestMarker> build(PlayerSession s, long now) {
        Map<String, QuestMarker> out = new HashMap<>();
        QuestData data = engine.peek(s);
        for (ActiveQuest a : data.active.values()) {
            QuestDef d = engine.def(a.quest).orElse(null);
            if (d == null) continue;
            if (Progression.ready(d, a)) {
                if (d.turnIn() != null) put(out, d.turnIn(), QuestMarker.of(QuestMarker.TURN_IN, d.type().mainStory()));
                continue;
            }
            if (d.turnIn() != null && !d.type().bounty()) put(out, d.turnIn(), QuestMarker.of(QuestMarker.IN_PROGRESS, d.type().mainStory()));
            Stage st = Progression.stage(d, a);
            for (int i = 0; i < st.objectives().size(); i++) {
                Objective o = st.objectives().get(i);
                if (o.type() == ObjectiveType.TALK && o.npc() != null && Progression.open(st, a, i)) put(out, o.npc(), QuestMarker.of(QuestMarker.TURN_IN, d.type().mainStory()));
            }
        }
        for (QuestDef d : engine.quests()) {
            if (d.giver() == null || d.autoAccept() || data.active.containsKey(d.id())) continue;
            if (engine.state(s, d) != QuestState.AVAILABLE) continue;
            boolean again = d.repeatable() && data.completed.containsKey(d.id());
            put(out, d.giver(), again ? QuestMarker.REPEATABLE
                    : QuestMarker.of(QuestMarker.AVAILABLE, d.type().mainStory()));
        }
        String board = engine.config().boardNpc();
        if (board != null && !engine.bounties().isEmpty() && openOffers(data, now)) put(out, board, QuestMarker.REPEATABLE);
        return out;
    }

    /** True when either board has an offer the character has not taken (a board of a past period will roll new ones). */
    private boolean openOffers(QuestData data, long now) {
        for (QuestType kind : QuestEngine.BOUNTY_KINDS) {
            BountyBoard b = engine.boards().board(data, kind);
            if (b.period != engine.boards().period(kind, now)) return true;
            for (String id : b.offers) if (!b.done.contains(id) && !data.active.containsKey(id)) return true;
        }
        return false;
    }

    private static void put(Map<String, QuestMarker> out, String npc, QuestMarker m) {
        out.merge(npc, m, QuestMarker::max);
    }
}
