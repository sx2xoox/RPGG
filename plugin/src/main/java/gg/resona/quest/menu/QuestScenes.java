package gg.resona.quest.menu;

import gg.resona.clazz.ClassService;
import gg.resona.clazz.model.ClassDef;
import gg.resona.core.event.Activity;
import gg.resona.core.event.RpgActivityEvent;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.item.ItemService;
import gg.resona.item.model.ItemDef;
import gg.resona.npc.DialogueService;
import gg.resona.npc.NpcService;
import gg.resona.npc.model.NpcDef;
import gg.resona.profile.PlayerSession;
import gg.resona.quest.data.ActiveQuest;
import gg.resona.quest.logic.ObjectiveMatcher;
import gg.resona.quest.logic.Progression;
import gg.resona.quest.model.Objective;
import gg.resona.quest.model.QuestDef;
import gg.resona.quest.model.RewardItem;
import gg.resona.quest.model.Scene;
import gg.resona.quest.model.SceneChoice;
import gg.resona.quest.model.Stage;
import gg.resona.quest.runtime.QuestEngine;
import gg.resona.quest.runtime.QuestText;
import gg.resona.ui.screen.ChoiceScreen;
import gg.resona.ui.screen.DialogueScreen;
import gg.resona.ui.screen.Screen;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Quest conversations on the dialogue screen: offering a quest, talking while it runs, the scenes of talk
 * objectives (with stances), handing it in and picking a reward. Every click re-checks the quest state, so a screen
 * left open from before a change can never accept twice or pay twice.
 */
public final class QuestScenes {

    private final QuestEngine engine;
    private final QuestText text;

    public QuestScenes(QuestEngine engine, QuestText text) {
        this.engine = engine;
        this.text = text;
    }

    // ------------------------------------------------------------------ building blocks

    private DialogueScreen.Builder screen(Player p, @Nullable String speakerId, String fallbackNpc) {
        String id = speakerId != null ? speakerId : fallbackNpc;
        NpcService npcs = engine.deps().npcs();
        NpcDef npc = npcs == null || id == null ? null : npcs.npc(id).orElse(null);
        DialogueScreen.Builder b = DialogueScreen.builder(p).frame(Screen.Frame.INVENTORY);
        if (npc != null) {
            b.speaker(Text.mm(npc.name())).portrait(gg.resona.npc.runtime.NpcPortraits.resolve(npc, null));
            String place = !npc.place().isBlank() ? npc.place() : npc.role();
            if (!place.isBlank()) b.role(Messages.get("quest.scene.place", Text.ph("place", Text.mm(place))));
        } else {
            b.speaker(Messages.get("quest.scene.narrator")).portrait(gg.resona.npc.runtime.NpcPortraits.NARRATOR);
        }
        return b;
    }

    private TagResolver[] placeholders(Player p, PlayerSession s) {
        ClassService cs = engine.deps().classes();
        String cls = s.classId() == null ? "" : cs == null ? s.classId() : cs.find(s.classId()).map(ClassDef::name).orElse(s.classId());
        return new TagResolver[]{Text.ph("player", p.getName()), Text.ph("class", Text.mm(cls))};
    }

    private Component body(Player p, PlayerSession s, List<String> lines, List<Component> extra) {
        TagResolver[] ph = placeholders(p, s);
        Component out = Component.empty();
        boolean first = true;
        for (String l : lines) {
            if (!first) out = out.append(Component.newline());
            out = out.append(Text.mm(l, ph));
            first = false;
        }
        if (!extra.isEmpty()) {
            if (!first) out = out.append(Component.newline()).append(Component.newline());
            for (int i = 0; i < extra.size(); i++) {
                if (i > 0) out = out.append(Component.newline());
                out = out.append(extra.get(i));
            }
        }
        return out;
    }

    private static DialogueScreen.Response response(Component label, List<Component> tip, Consumer<Player> onPick) {
        return new DialogueScreen.Response(label, tip, null, onPick);
    }

    private void backToNpc(Player p, String npcId) {
        DialogueService ds = engine.deps().dialogues();
        if (ds != null && npcId != null) ds.open(p, npcId);
    }

    private @Nullable PlayerSession session(Player p) {
        return engine.session(p);
    }

    // ------------------------------------------------------------------ offer

    /** The giver explains the quest; the player takes it or leaves it for later. */
    public void offer(Player p, QuestDef d, String npcId) {
        PlayerSession s = session(p);
        if (s == null) return;
        List<Component> tip = new ArrayList<>();
        tip.addAll(text.objectives(d, null));
        List<Component> rewards = text.rewards(s, d, null, true);
        if (!rewards.isEmpty()) {
            tip.add(Component.empty());
            tip.add(Messages.get("quest.scene.rewards_head"));
            tip.addAll(rewards);
        }
        if (d.timeLimit() > 0) tip.add(Messages.get("quest.scene.time_limit", Text.ph("time", gg.resona.core.util.Formats.duration(d.timeLimit()))));
        List<String> lines = d.offer().isEmpty() ? List.of(d.summary()) : d.offer().lines();
        DialogueScreen.Builder b = screen(p, d.offer().npc(), npcId).text(body(p, s, lines, List.of()));
        b.response(response(Messages.get("quest.scene.accept"), tip, pl -> {
            PlayerSession ps = session(pl);
            if (ps == null) return;
            QuestEngine.AcceptResult r = engine.accept(ps, d, false);
            if (!r.ok()) pl.sendMessage(text.accept(r, d));
        }));
        b.response(response(Messages.get("quest.scene.later"), List.of(), pl -> backToNpc(pl, npcId)));
        b.onClose(pl -> {
        });
        b.build().show();
    }

    // ------------------------------------------------------------------ progress

    /** What the NPC says while the quest runs, with the current objectives. */
    public void progress(Player p, QuestDef d, String npcId) {
        PlayerSession s = session(p);
        if (s == null) return;
        ActiveQuest a = engine.active(s, d.id());
        List<String> lines = d.progress().isEmpty() ? List.of() : d.progress().lines();
        List<Component> obj = a == null ? List.of() : text.objectives(d, a);
        if (lines.isEmpty() && obj.isEmpty()) return;
        DialogueScreen.Builder b = screen(p, d.progress().npc(), npcId).text(body(p, s, lines, obj));
        b.response(response(Messages.get("quest.scene.ok"), List.of(), pl -> backToNpc(pl, npcId)));
        b.build().show();
    }

    // ------------------------------------------------------------------ talk objectives

    /** The scene of an open talk objective. Finishing it (or picking a stance) completes the objective. */
    public void talk(Player p, QuestDef d, Objective o) {
        PlayerSession s = session(p);
        Scene scene = o.scene();
        if (s == null || scene == null) return;
        String npcId = o.npc();
        DialogueScreen.Builder b = screen(p, scene.npc(), npcId).text(body(p, s, scene.lines(), List.of()));
        if (scene.choices().isEmpty()) {
            b.response(response(Messages.get("quest.scene.done"), List.of(), pl -> finishTalk(pl, d, o, null)));
        } else {
            for (SceneChoice c : scene.choices()) {
                List<Component> tip = c.tooltip().isBlank() ? List.of() : List.of(Text.mm(c.tooltip()));
                b.response(response(Text.mm(c.label()), tip, pl -> finishTalk(pl, d, o, c)));
            }
        }
        b.build().show();
    }

    private boolean talkOpen(PlayerSession s, QuestDef d, Objective o) {
        ActiveQuest a = engine.active(s, d.id());
        if (a == null) return false;
        Stage st = Progression.stage(d, a);
        int i = st.objectives().indexOf(o);
        return i >= 0 && Progression.open(st, a, i);
    }

    private void finishTalk(Player p, QuestDef d, Objective o, @Nullable SceneChoice c) {
        PlayerSession s = session(p);
        if (s == null || !talkOpen(s, d, o)) return;
        if (c != null) engine.applyStance(s, d, c);
        RpgActivityEvent.fire(p, Activity.TALK, o.npc(), 1, Map.of(ObjectiveMatcher.SCENE_CONTEXT, d.id() + "/" + o.id(), "dialogue", "quest"));
        if (c != null && !c.reply().isEmpty()) {
            DialogueScreen.Builder b = screen(p, o.scene() == null ? null : o.scene().npc(), o.npc()).text(body(p, s, c.reply(), List.of()));
            b.build().show();
        }
    }

    // ------------------------------------------------------------------ turn-in

    /** The turn-in NPC reacts; the player takes the reward (or picks one). */
    public void complete(Player p, QuestDef d, String npcId) {
        PlayerSession s = session(p);
        if (s == null) return;
        Scene scene = d.complete();
        List<String> lines = scene.isEmpty() ? List.of(Messages.raw("quest.scene.complete_default")) : scene.lines();
        DialogueScreen.Builder b = screen(p, scene.npc(), npcId).text(body(p, s, lines, List.of()));
        List<Component> tip = text.rewards(s, d, engine.active(s, d.id()), true);
        if (!scene.choices().isEmpty()) {
            for (SceneChoice c : scene.choices()) {
                List<Component> t = new ArrayList<>();
                if (!c.tooltip().isBlank()) t.add(Text.mm(c.tooltip()));
                b.response(response(Text.mm(c.label()), t, pl -> stanceThenClaim(pl, d, npcId, c)));
            }
        } else {
            b.response(response(claimLabel(d), tip, pl -> claim(pl, d, npcId)));
        }
        b.build().show();
    }

    private Component claimLabel(QuestDef d) {
        return Messages.get(d.rewards().choice().isEmpty() ? "quest.scene.claim" : "quest.scene.choose");
    }

    /**
     * The player answered the hand-in scene. The stance's flags and reputation ride along with the turn-in and are
     * applied only when it succeeds: backing out of the reward choice (or failing the hand-in) and answering again
     * must not pay the stance twice.
     */
    private void stanceThenClaim(Player p, QuestDef d, String npcId, SceneChoice c) {
        PlayerSession s = session(p);
        if (s == null || !engine.ready(s, d.id())) return;
        if (c.reply().isEmpty()) {
            claim(p, d, npcId, c);
            return;
        }
        DialogueScreen.Builder b = screen(p, d.complete().npc(), npcId).text(body(p, s, c.reply(), List.of()));
        b.response(response(claimLabel(d), text.rewards(s, d, engine.active(s, d.id()), true), pl -> claim(pl, d, npcId, c)));
        b.build().show();
    }

    /** Hands the quest in, asking for the reward first when it offers a choice. */
    public void claim(Player p, QuestDef d, @Nullable String npcId) {
        claim(p, d, npcId, null);
    }

    private void claim(Player p, QuestDef d, @Nullable String npcId, @Nullable SceneChoice stance) {
        PlayerSession s = session(p);
        if (s == null) return;
        if (!d.rewards().choice().isEmpty()) {
            chooseReward(p, d, npcId, stance);
            return;
        }
        QuestEngine.TurnInResult r = engine.turnIn(s, d.id(), npcId, null, stance);
        if (!r.ok()) p.sendMessage(text.turnIn(r, d));
    }

    /** Reward choice: only gear the character's class can use, each shown as the exact item it would get. */
    public void chooseReward(Player p, QuestDef d, @Nullable String npcId) {
        chooseReward(p, d, npcId, null);
    }

    private void chooseReward(Player p, QuestDef d, @Nullable String npcId, @Nullable SceneChoice stance) {
        PlayerSession s = session(p);
        if (s == null) return;
        ActiveQuest a = engine.active(s, d.id());
        if (a == null || !engine.ready(s, d.id())) {
            p.sendMessage(text.turnIn(a == null ? QuestEngine.TurnInResult.NOT_ACTIVE : QuestEngine.TurnInResult.NOT_READY, d));
            return;
        }
        ItemService items = engine.deps().items();
        int level = engine.payoutLevel(d, a);
        List<ChoiceScreen.Option> opts = new ArrayList<>();
        for (RewardItem r : engine.choices(s, d)) {
            ItemStack real = engine.reward(s, d, r, level);
            if (real == null) continue;
            ItemDef def = items == null ? null : items.def(r.item()).orElse(null);
            Component label = def == null ? Text.mm(Text.escape(r.item())) : Text.mm(def.name());
            ItemStack icon = QuestUi.display(real, items, p, List.of(Messages.get("quest.choice.pick_hint")));
            opts.add(new ChoiceScreen.Option(icon, label, null, List.of(Messages.get("quest.choice.pick_hint")), pl -> {
                PlayerSession ps = session(pl);
                if (ps == null) return;
                QuestEngine.TurnInResult res = engine.turnIn(ps, d.id(), npcId, r, stance);
                if (!res.ok()) pl.sendMessage(text.turnIn(res, d));
            }));
        }
        if (opts.isEmpty()) {
            p.sendMessage(text.turnIn(QuestEngine.TurnInResult.BAD_CHOICE, d));
            return;
        }
        Consumer<Player> back = npcId == null ? null : pl -> complete(pl, d, npcId);
        new ChoiceScreen(p, Screen.Frame.INVENTORY, Messages.get("quest.choice.title"),
                Messages.get("quest.choice.intro", Text.ph("title", text.plainTitle(d))), opts, back).page(0).show();
    }
}
