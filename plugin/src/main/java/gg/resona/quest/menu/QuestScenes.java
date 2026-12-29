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
import gg.resona.quest.logic.Branches;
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
import gg.resona.hud.dialogue.HudDialogues;
import gg.resona.quest.logic.RewardPlan;
import gg.resona.quest.model.QuestType;
import gg.resona.ui.screen.ChoiceScreen;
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
 * Quest conversations in the HUD dialogue box (the chest dialogue screen where the box cannot draw): offering a quest, talking while it runs, the scenes of talk
 * objectives (with stances), handing it in and picking a reward. Every click re-checks the quest state, so a screen
 * left open from before a change can never accept twice or pay twice.
 */
public final class QuestScenes {

    /** No NPC has this id: the scene is told by the narrator, not put in the NPC's mouth. */
    private static final String NARRATOR = "";

    private final QuestEngine engine;
    private final QuestText text;

    public QuestScenes(QuestEngine engine, QuestText text) {
        this.engine = engine;
        this.text = text;
    }

    // ------------------------------------------------------------------ building blocks

    /**
     * A scene spoken by the NPC (or the narrator). Inside an NPC conversation the box keeps that conversation's
     * anchor; opened on its own it follows the NPC entity without turning the camera.
     */
    private gg.resona.hud.dialogue.Scene.Builder screen(Player p, @Nullable String speakerId, String fallbackNpc) {
        String id = speakerId != null ? speakerId : fallbackNpc;
        NpcService npcs = engine.deps().npcs();
        NpcDef npc = npcs == null || id == null ? null : npcs.npc(id).orElse(null);
        gg.resona.hud.dialogue.Scene.Builder b = gg.resona.hud.dialogue.Scene.builder();
        if (npc != null) {
            b.speaker(Text.mm(npc.name())).portrait(npc, null);
            String place = !npc.place().isBlank() ? npc.place() : npc.role();
            if (!place.isBlank()) b.place(Messages.get("quest.scene.place", Text.ph("place", Text.mm(place))));
        } else {
            b.speaker(Messages.get("quest.scene.narrator")).portrait(gg.resona.npc.runtime.NpcPortraits.NARRATOR);
        }
        if (!HudDialogues.talking(p) && npcs != null && fallbackNpc != null) {
            org.bukkit.entity.Entity e = npcs.entity(fallbackNpc);
            if (e != null && e.isValid()) b.anchor(e, false);
        }
        return b;
    }

    private static void show(Player p, gg.resona.hud.dialogue.Scene.Builder b) {
        HudDialogues.present(p, b.build());
    }

    /** The quest card page after the lines (§6.6 of hud_dialogue.md): kind and title, first objective, reward sum. */
    private gg.resona.hud.dialogue.Scene.Card card(PlayerSession s, QuestDef d, @Nullable ActiveQuest a, boolean objective) {
        Component obj = null;
        if (objective) {
            List<Component> all = text.objectives(d, a);
            if (!all.isEmpty()) {
                obj = all.getFirst();
                if (all.size() > 1) obj = obj.append(Messages.get("hud.dialogue.card.more", Text.ph("count", all.size() - 1)));
            }
        }
        return new gg.resona.hud.dialogue.Scene.Card(cardKind(d.type()), text.plainTitle(d), obj, rewardSum(s, d, a));
    }

    private static String cardKind(QuestType t) {
        return switch (t) {
            case MAIN, TUTORIAL -> "main";
            case SIDE -> "side";
            case DAILY_BOUNTY -> "daily";
            case WEEKLY_BOUNTY -> "bounty";
        };
    }

    /** "경험치 120 · 80 골드 · 물건 2개" in one line (item rewards counted, not listed). */
    private @Nullable Component rewardSum(PlayerSession s, QuestDef d, @Nullable ActiveQuest a) {
        RewardPlan.Payout pay = RewardPlan.payout(d.rewards(), engine.payoutLevel(d, a), gg.resona.core.balance.Balance::xpToNext);
        List<Component> parts = new ArrayList<>();
        if (pay.xp() > 0) parts.add(Messages.get("hud.dialogue.card.xp", Text.ph("amount", gg.resona.core.util.Formats.integer(pay.xp()))));
        if (pay.gold() > 0) parts.add(Messages.get("hud.dialogue.card.gold", Text.ph("amount", gg.resona.core.util.Formats.integer(pay.gold()))));
        if (pay.tokens() > 0) parts.add(Messages.get("hud.dialogue.card.tokens", Text.ph("amount", gg.resona.core.util.Formats.integer(pay.tokens()))));
        int items = d.rewards().items().size() + (d.rewards().choice().isEmpty() ? 0 : 1);
        if (items > 0) parts.add(Messages.get("hud.dialogue.card.items", Text.ph("count", items)));
        if (parts.isEmpty()) return null;
        Component out = parts.getFirst();
        for (int i = 1; i < parts.size(); i++) out = out.append(Messages.get("hud.dialogue.card.sep")).append(parts.get(i));
        return out;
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

    private static gg.resona.hud.dialogue.Scene.Choice response(Component label, List<Component> tip, Consumer<Player> onPick) {
        return gg.resona.hud.dialogue.Scene.Choice.of(label, tip, onPick);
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
        gg.resona.hud.dialogue.Scene.Builder b = screen(p, d.offer().npc(), npcId).text(body(p, s, lines, List.of())).card(card(s, d, null, true));
        b.choice(response(Messages.get("quest.scene.accept"), tip, pl -> {
            PlayerSession ps = session(pl);
            if (ps == null) return;
            QuestEngine.AcceptResult r = engine.accept(ps, d, false);
            if (!r.ok()) pl.sendMessage(text.accept(r, d));
        }));
        b.choice(response(Messages.get("quest.scene.later"), List.of(), pl -> backToNpc(pl, npcId)));
        show(p, b);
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
        gg.resona.hud.dialogue.Scene.Builder b = screen(p, d.progress().npc(), npcId).text(body(p, s, lines, obj));
        b.choice(response(Messages.get("quest.scene.ok"), List.of(), pl -> backToNpc(pl, npcId)));
        show(p, b);
    }

    // ------------------------------------------------------------------ talk objectives

    /** The scene of an open talk objective. Finishing it (or picking a stance) completes the objective. */
    public void talk(Player p, QuestDef d, Objective o) {
        talk(p, d, o, false);
    }

    /** {@code again}: the player went back to the choices; only the question itself is repeated. */
    private void talk(Player p, QuestDef d, Objective o, boolean again) {
        PlayerSession s = session(p);
        Scene scene = o.scene();
        if (s == null || scene == null) return;
        String npcId = o.npc();
        gg.resona.hud.dialogue.Scene.Builder b = screen(p, scene.npc(), npcId).text(body(p, s, again && !scene.lines().isEmpty() ? List.of(scene.lines().getLast()) : scene.lines(), List.of()));
        if (scene.choices().isEmpty()) {
            b.choice(response(Messages.get("quest.scene.done"), List.of(), pl -> finishTalk(pl, d, o, null)));
        } else {
            for (SceneChoice c : scene.choices()) {
                b.choice(stance(s, d, c, pl -> pick(pl, d, npcId, c, q -> finishTalk(q, d, o, c), q -> talk(q, d, o, true))));
            }
        }
        show(p, b);
    }

    /** A stance option; one that leads to gathering or crafting shows the character's level next to the needed one. */
    private gg.resona.hud.dialogue.Scene.Choice stance(PlayerSession s, QuestDef d, SceneChoice c, Consumer<Player> onPick) {
        List<QuestEngine.SkillNeed> needs = engine.skillNeeds(s, d, c);
        List<Component> tip = new ArrayList<>();
        if (!c.tooltip().isBlank()) tip.add(Text.mm(c.tooltip()));
        Component line = null;
        for (QuestEngine.SkillNeed n : needs) {
            Component one = Messages.get(n.met() ? "quest.skill.met" : "quest.skill.short", skill(n));
            line = line == null ? one : line.append(Messages.get("quest.skill.sep")).append(one);
        }
        if (line == null) return response(Text.mm(c.label()), tip, onPick);
        tip.add(line);
        // the box has one line for the highlighted choice: the levels matter more there than the summary
        return response(Text.mm(c.label()), tip, onPick).withDescription(line);
    }

    private static TagResolver[] skill(QuestEngine.SkillNeed n) {
        return new TagResolver[]{Text.ph("skill", Messages.get("profession.name." + n.profession().id())),
                Text.ph("have", n.have()), Text.ph("need", n.need())};
    }

    /** Runs the pick; when the character's profession levels are too low it first says so and asks again. */
    private void pick(Player p, QuestDef d, String npcId, SceneChoice c, Consumer<Player> go, Consumer<Player> back) {
        PlayerSession s = session(p);
        if (s == null) return;
        List<Component> lines = new ArrayList<>();
        for (QuestEngine.SkillNeed n : engine.skillNeeds(s, d, c)) {
            if (!n.met()) lines.add(Messages.get("quest.skill.lack", skill(n)));
        }
        if (lines.isEmpty()) {
            go.accept(p);
            return;
        }
        lines.addFirst(Messages.get("quest.skill.warn"));
        gg.resona.hud.dialogue.Scene.Builder b = screen(p, NARRATOR, npcId).text(body(p, s, List.of(), lines));
        b.choice(response(Messages.get("quest.skill.other"), List.of(), back));
        b.choice(response(Messages.get("quest.skill.anyway"), List.of(Messages.get("quest.skill.anyway_tip")), go));
        show(p, b);
    }

    // ------------------------------------------------------------------ changing a choice

    /** Offers the other ways of a running branch (gathering / crafting or something else) at the NPC who asked. */
    public void change(Player p, QuestDef d) {
        PlayerSession s = session(p);
        Branches.Origin from = s == null ? null : engine.changeable(s, d);
        if (from == null || from.talk().scene() == null) return;
        Scene scene = from.talk().scene();
        String npcId = from.talk().npc();
        SceneChoice now = Branches.chosen(scene.choices(), k -> engine.flag(s, k));
        gg.resona.hud.dialogue.Scene.Builder b = screen(p, NARRATOR, npcId).text(body(p, s, List.of(),
                List.of(Messages.get("quest.skill.change_text"), Messages.get("quest.skill.change_lose"))));
        for (SceneChoice c : scene.choices()) {
            if (c.equals(now)) continue;
            b.choice(stance(s, d, c, pl -> pick(pl, d, npcId, c, q -> finishChange(q, d, from.talk(), c), q -> change(q, d))));
        }
        b.choice(response(Messages.get("quest.skill.keep"), List.of(), pl -> backToNpc(pl, npcId)));
        show(p, b);
    }

    private void finishChange(Player p, QuestDef d, Objective o, SceneChoice c) {
        PlayerSession s = session(p);
        if (s == null || !engine.changeChoice(s, d, c)) return;
        if (!c.reply().isEmpty()) {
            show(p, screen(p, o.scene() == null ? null : o.scene().npc(), o.npc()).text(body(p, s, c.reply(), List.of())));
        }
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
        if (c != null) engine.applyStance(s, d, o.scene(), c);
        RpgActivityEvent.fire(p, Activity.TALK, o.npc(), 1, Map.of(ObjectiveMatcher.SCENE_CONTEXT, d.id() + "/" + o.id(), "dialogue", "quest"));
        if (c != null && !c.reply().isEmpty()) {
            show(p, screen(p, o.scene() == null ? null : o.scene().npc(), o.npc()).text(body(p, s, c.reply(), List.of())));
        }
    }

    // ------------------------------------------------------------------ turn-in

    /** The turn-in NPC reacts; the player takes the reward (or picks one). */
    public void complete(Player p, QuestDef d, String npcId) {
        PlayerSession s = session(p);
        if (s == null) return;
        Scene scene = d.complete();
        List<String> lines = scene.isEmpty() ? List.of(Messages.raw("quest.scene.complete_default")) : scene.lines();
        ActiveQuest active = engine.active(s, d.id());
        gg.resona.hud.dialogue.Scene.Builder b = screen(p, scene.npc(), npcId).text(body(p, s, lines, List.of())).card(card(s, d, active, false));
        List<Component> tip = text.rewards(s, d, active, true);
        if (!scene.choices().isEmpty()) {
            for (SceneChoice c : scene.choices()) {
                List<Component> t = new ArrayList<>();
                if (!c.tooltip().isBlank()) t.add(Text.mm(c.tooltip()));
                b.choice(response(Text.mm(c.label()), t, pl -> stanceThenClaim(pl, d, npcId, c)));
            }
        } else {
            b.choice(response(claimLabel(d), tip, pl -> claim(pl, d, npcId)));
        }
        show(p, b);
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
        gg.resona.hud.dialogue.Scene.Builder b = screen(p, d.complete().npc(), npcId).text(body(p, s, c.reply(), List.of()));
        b.choice(response(claimLabel(d), text.rewards(s, d, engine.active(s, d.id()), true), pl -> claim(pl, d, npcId, c)));
        show(p, b);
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
        HudDialogues.close(p, "picked"); // item choice is a chest screen; back reopens the hand-in scene in the box
        new ChoiceScreen(p, Screen.Frame.INVENTORY, Messages.get("quest.choice.title"),
                Messages.get("quest.choice.intro", Text.ph("title", text.plainTitle(d))), opts, back).page(0).show();
    }
}
