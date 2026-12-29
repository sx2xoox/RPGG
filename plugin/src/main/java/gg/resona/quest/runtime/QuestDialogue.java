package gg.resona.quest.runtime;

import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.npc.DialogueService;
import gg.resona.npc.hook.ActionHook;
import gg.resona.npc.hook.ConditionProvider;
import gg.resona.npc.hook.DialogueExtension;
import gg.resona.npc.hook.NpcContext;
import gg.resona.npc.hook.QuestActionHook;
import gg.resona.npc.hook.QuestState;
import gg.resona.profile.PlayerSession;
import gg.resona.quest.data.ActiveQuest;
import gg.resona.quest.data.QuestData;
import gg.resona.quest.logic.Branches;
import gg.resona.quest.logic.Progression;
import gg.resona.quest.logic.QuestRules;
import gg.resona.quest.menu.BountyBoardScreen;
import gg.resona.quest.menu.QuestScenes;
import gg.resona.quest.menu.QuestUi;
import gg.resona.quest.model.Objective;
import gg.resona.quest.model.ObjectiveType;
import gg.resona.quest.model.QuestDef;
import gg.resona.quest.model.QuestType;
import gg.resona.quest.model.Stage;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * Everything the quest module plugs into NPC conversations: extra choices on greeting nodes (hand in, quest
 * scenes, new quests, progress talk), the {@code quest_accept} / {@code quest_turnin} actions, the
 * {@code quest_available} / {@code quest_active} / {@code quest_complete} conditions and the {@code bounty_board}
 * open target.
 */
public final class QuestDialogue implements DialogueExtension, QuestActionHook {

    private final QuestEngine engine;
    private final QuestText text;
    private final QuestScenes scenes;
    private final java.util.function.Supplier<BountyBoardScreen.Factory> boards;

    public QuestDialogue(QuestEngine engine, QuestText text, QuestScenes scenes, java.util.function.Supplier<BountyBoardScreen.Factory> boards) {
        this.engine = engine;
        this.text = text;
        this.scenes = scenes;
        this.boards = boards;
    }

    public void register(DialogueService ds) {
        ds.setQuestHook(this);
        ds.addExtension(this);
        ds.registerCondition("quest_available", condition(QuestDialogue::isAvailable, "quest.condition.available"));
        ds.registerCondition("quest_active", condition(QuestDialogue::isActive, "quest.condition.active"));
        ds.registerCondition("quest_complete", condition(QuestDialogue::isComplete, "quest.condition.complete"));
        ds.registerAction("bounty_board", new ActionHook() {
            @Override
            public boolean open(Player player, NpcContext context, Map<String, String> args, Runnable back) {
                PlayerSession s = engine.session(player);
                if (s == null) return false;
                boards.get().open(player, QuestType.DAILY_BOUNTY, back);
                return true;
            }
        });
    }

    public void unregister(DialogueService ds) {
        ds.setQuestHook(null);
        ds.removeExtension(this);
        ds.unregisterCondition("quest_available");
        ds.unregisterCondition("quest_active");
        ds.unregisterCondition("quest_complete");
        ds.unregisterAction("bounty_board");
    }

    @FunctionalInterface
    private interface StateTest {
        boolean test(QuestEngine engine, PlayerSession s, QuestDef d);
    }

    private static boolean isAvailable(QuestEngine e, PlayerSession s, QuestDef d) {
        return e.state(s, d) == QuestState.AVAILABLE;
    }

    private static boolean isActive(QuestEngine e, PlayerSession s, QuestDef d) {
        QuestState st = e.state(s, d);
        return st == QuestState.ACTIVE || st == QuestState.READY;
    }

    private static boolean isComplete(QuestEngine e, PlayerSession s, QuestDef d) {
        var c = e.peek(s).completed.get(d.id());
        return c != null && c.count > 0;
    }

    private ConditionProvider condition(StateTest test, String describeKey) {
        return new ConditionProvider() {
            @Override
            public boolean test(PlayerSession session, Map<String, String> args) {
                QuestDef d = engine.def(args.get("value")).orElse(null);
                return d != null && session.hasCharacter() && test.test(engine, session, d);
            }

            @Override
            public @Nullable Component describe(Map<String, String> args) {
                QuestDef d = engine.def(args.get("value")).orElse(null);
                return d == null ? null : Messages.get(describeKey, Text.ph("title", text.name(d)));
            }

            @Override
            public @Nullable String validate(Map<String, String> args) {
                String id = args.get("value");
                if (id == null) return "expected a quest id";
                return engine.known(id) ? null : "unknown quest '" + id + "'";
            }
        };
    }

    // ------------------------------------------------------------------ QuestActionHook

    @Override
    public QuestState state(PlayerSession session, String questId) {
        QuestDef d = engine.def(questId).orElse(null);
        return d == null || !session.hasCharacter() ? QuestState.LOCKED : engine.state(session, d);
    }

    @Override
    public boolean accept(PlayerSession session, String questId, String npcId) {
        QuestDef d = engine.def(questId).orElse(null);
        if (d == null) return false;
        QuestEngine.AcceptResult r = engine.accept(session, d, false);
        if (!r.ok()) session.player().sendMessage(text.accept(r, d));
        return r.ok();
    }

    @Override
    public boolean turnIn(PlayerSession session, String questId, String npcId) {
        QuestDef d = engine.def(questId).orElse(null);
        if (d == null) return false;
        Player p = session.player();
        if (!d.rewards().choice().isEmpty() && engine.ready(session, questId)) {
            // the reward choice needs its own screen: end the conversation so it does not redraw over it
            DialogueService ds = engine.deps().dialogues();
            if (ds != null) ds.close(p);
            engine.plugin().getServer().getScheduler().runTask(engine.plugin(), () -> {
                if (p.isOnline()) scenes.chooseReward(p, d, npcId);
            });
            return false;
        }
        QuestEngine.TurnInResult r = engine.turnIn(session, questId, npcId, null);
        if (!r.ok()) p.sendMessage(text.turnIn(r, d));
        return r.ok();
    }

    @Override
    public @Nullable String validate(String questId) {
        return engine.known(questId) ? null : "unknown quest '" + questId + "'";
    }

    // ------------------------------------------------------------------ extension choices

    private record Entry(int rank, int order, DialogueExtension.Choice choice) {
    }

    @Override
    public List<DialogueExtension.Choice> choices(PlayerSession s, NpcContext ctx) {
        if (!s.hasCharacter()) return List.of();
        String npc = ctx.npcId();
        QuestData data = engine.peek(s);
        List<Entry> out = new ArrayList<>();
        // hand-ins first, then talk scenes, then new quests, then progress talk
        for (ActiveQuest a : data.active.values()) {
            QuestDef d = engine.def(a.quest).orElse(null);
            if (d == null || d.type().bounty()) continue;
            if (Progression.ready(d, a)) {
                if (npc.equals(d.turnIn())) out.add(new Entry(0, order(d), turnInChoice(d, npc)));
                continue;
            }
            Stage st = Progression.stage(d, a);
            for (int i = 0; i < st.objectives().size(); i++) {
                Objective o = st.objectives().get(i);
                if (o.type() == ObjectiveType.TALK && o.scene() != null && npc.equals(o.npc()) && Progression.open(st, a, i)) {
                    out.add(new Entry(1, order(d), talkChoice(d, o)));
                }
            }
            Branches.Origin from = engine.changeable(s, d);
            if (from != null && npc.equals(from.talk().npc())) out.add(new Entry(2, order(d), changeChoice(d)));
            if (npc.equals(d.turnIn()) && !d.progress().isEmpty()) out.add(new Entry(3, order(d), progressChoice(d, npc)));
        }
        for (QuestDef d : engine.quests()) {
            if (!npc.equals(d.giver()) || d.autoAccept() || data.active.containsKey(d.id())) continue;
            if (engine.state(s, d) != QuestState.AVAILABLE) continue;
            out.add(new Entry(2, order(d), offerChoice(s, d, npc)));
        }
        out.sort(Comparator.comparingInt(Entry::rank).thenComparingInt(Entry::order));
        List<DialogueExtension.Choice> list = new ArrayList<>(out.size());
        for (Entry e : out) list.add(e.choice());
        return list;
    }

    private static int order(QuestDef d) {
        int kind = d.type() == QuestType.MAIN ? 0 : d.type() == QuestType.TUTORIAL ? 1 : 2;
        return kind * 100_000 + d.chapter() * 1_000 + d.order();
    }

    private DialogueExtension.Choice turnInChoice(QuestDef d, String npc) {
        List<Component> tip = new ArrayList<>();
        tip.add(Messages.get("quest.choice.turnin_tip"));
        return new DialogueExtension.Choice(text.name(d), tip,
                QuestUi.icon(QuestUi.TURN_IN, Material.WRITABLE_BOOK, text.name(d), tip),
                p -> scenes.complete(p, d, npc));
    }

    private DialogueExtension.Choice talkChoice(QuestDef d, Objective o) {
        List<Component> tip = List.of(Messages.get("quest.choice.talk_tip", Text.ph("text", Text.mm(o.text()))));
        return new DialogueExtension.Choice(text.name(d), tip,
                QuestUi.icon(QuestUi.PROGRESS, Material.WRITABLE_BOOK, text.name(d), tip),
                p -> scenes.talk(p, d, o));
    }

    private DialogueExtension.Choice changeChoice(QuestDef d) {
        Component label = Messages.get("quest.choice.change", Text.ph("title", text.plainTitle(d)));
        List<Component> tip = List.of(Messages.get("quest.choice.change_tip"));
        return new DialogueExtension.Choice(label, tip, QuestUi.icon(QuestUi.PROGRESS, Material.BOOK, label, tip),
                p -> scenes.change(p, d));
    }

    private DialogueExtension.Choice offerChoice(PlayerSession s, QuestDef d, String npc) {
        List<Component> tip = new ArrayList<>();
        tip.add(Messages.get("quest.choice.offer_tip", Text.ph("kind", text.kind(d)), Text.ph("level", d.level())));
        if (!d.summary().isBlank()) tip.add(Messages.get("quest.choice.summary", Text.ph("text", Text.mm(d.summary()))));
        List<QuestRules.Block> blocks = engine.blocks(s, d);
        if (blocks.contains(QuestRules.Block.FULL)) tip.add(text.block(QuestRules.Block.FULL, d));
        boolean again = d.repeatable() && engine.peek(s).completed.containsKey(d.id());
        return new DialogueExtension.Choice(text.name(d), tip,
                QuestUi.icon(QuestUi.AVAILABLE, again ? Material.BOOK : Material.WRITABLE_BOOK, text.name(d), tip),
                p -> scenes.offer(p, d, npc));
    }

    private DialogueExtension.Choice progressChoice(QuestDef d, String npc) {
        List<Component> tip = List.of(Messages.get("quest.choice.progress_tip"));
        return new DialogueExtension.Choice(text.name(d), tip,
                QuestUi.icon(QuestUi.PROGRESS, Material.BOOK, text.name(d), tip),
                p -> scenes.progress(p, d, npc));
    }
}
