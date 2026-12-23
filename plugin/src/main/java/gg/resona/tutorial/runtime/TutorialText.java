package gg.resona.tutorial.runtime;

import gg.resona.core.content.ContentRegistry;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.npc.NpcService;
import gg.resona.npc.model.NpcDef;
import gg.resona.profile.PlayerSession;
import gg.resona.profile.ProfileService;
import gg.resona.quest.QuestService;
import gg.resona.quest.model.QuestDef;
import gg.resona.tutorial.data.TutorialData;
import gg.resona.tutorial.logic.TutorialMachine;
import gg.resona.tutorial.model.Objective;
import gg.resona.tutorial.model.ObjectiveKind;
import gg.resona.tutorial.model.StepId;
import gg.resona.tutorial.model.TourStop;
import net.kyori.adventure.text.Component;

/** Player-facing lines for steps and objectives (lang {@code tutorial.*} and stop content). */
public final class TutorialText {

    private final Hooks hooks;
    private final ContentRegistry<TourStop> stops;

    TutorialText(Hooks hooks, ContentRegistry<TourStop> stops) {
        this.hooks = hooks;
        this.stops = stops;
    }

    static Component stepName(StepId step) {
        return Messages.get(step.langKey());
    }

    static Component stepHint(StepId step) {
        return Messages.get("tutorial.step." + step.id() + ".hint");
    }

    static Component stepText(StepId step) {
        return Messages.get("tutorial.step." + step.id() + ".text");
    }

    /** "3/6" position of the current step in the plan. */
    static Component position(TutorialMachine m, StepId step) {
        return Messages.get("tutorial.position", Text.ph("pos", m.plan().position(step)), Text.ph("total", m.plan().size()));
    }

    /** One objective line without a check mark, e.g. "훈련용 허수아비 공격 2/5". */
    public Component objective(PlayerSession s, TutorialMachine m, TutorialData d, Objective o) {
        int count = m.count(d, o);
        return switch (o.kind()) {
            case TALK, WAYSTONE -> {
                TourStop stop = o.stopId() == null ? null : stops.find(o.stopId()).orElse(null);
                if (stop != null) yield Text.mm(stop.objective());
                yield Messages.get("tutorial.objective." + (o.kind() == ObjectiveKind.TALK ? "talk" : "waystone"),
                        Text.ph("npc", npcName(o.target())));
            }
            case DUMMY_HITS, DODGE -> Messages.get("tutorial.objective." + o.id(), Text.ph("count", count), Text.ph("required", o.required()));
            case SKILL -> {
                String[] keys = gg.resona.client.ClientLinks.skillKeys(s.uuid());
                yield keys == null
                        ? Messages.get("tutorial.objective.skill_vanilla", Text.ph("slot", o.target()),
                        Text.ph("key", Component.keybind("key.hotbar." + skillKey(s, o.target()))))
                        : Messages.get("tutorial.objective.skill", Text.ph("slot", o.target()),
                        Text.ph("key", keys[Integer.parseInt(o.target()) - 1]));
            }
            case ATTRIBUTES -> Messages.get("tutorial.objective.attributes",
                    Text.ph("points", s.character().peek(ProfileService.ATTRIBUTES).unspent));
            case QUEST_ACCEPT -> {
                QuestService q = hooks.quests();
                QuestDef def = q == null ? null : q.quest(o.target()).orElse(null);
                Component title = def == null ? Component.text(o.target()) : Text.mm(def.title());
                Component giver = def == null || def.giver() == null ? Messages.get("tutorial.objective.giver_unknown") : npcName(def.giver());
                yield Messages.get("tutorial.objective.quest_accept", Text.ph("quest", title), Text.ph("npc", giver));
            }
            default -> Messages.get("tutorial.objective." + o.id());
        };
    }

    /**
     * Number key that casts skill slot {@code target} right now. In stance the slot whose number is
     * the weapon's hotbar slot moves to key 6, so the hint follows the skill bar instead of assuming
     * the slot number is the key.
     */
    private int skillKey(PlayerSession s, String target) {
        int slot;
        try {
            slot = Integer.parseInt(target);
        } catch (NumberFormatException e) {
            return 1;
        }
        gg.resona.clazz.SkillService skills = hooks.skills();
        gg.resona.clazz.SkillBarState bar = skills == null ? null : skills.getSkillBarState(s);
        if (bar != null && slot >= 1 && slot <= bar.slots().size()) return bar.slots().get(slot - 1).key();
        return slot;
    }

    /** Objective line with a check mark or an open box, for lists. */
    public Component checklist(PlayerSession s, TutorialMachine m, TutorialData d, Objective o) {
        boolean done = m.isDone(d, o);
        return Messages.get(done ? "tutorial.check.done" : "tutorial.check.open", Text.ph("text", objective(s, m, d, o)));
    }

    /** What the current harbour stop is for (heading and description lines), or nothing for other objectives. */
    public java.util.List<Component> stopNotes(Objective o) {
        TourStop stop = o == null || o.stopId() == null ? null : stops.find(o.stopId()).orElse(null);
        if (stop == null || stop.description().isEmpty()) return java.util.List.of();
        java.util.List<Component> out = new java.util.ArrayList<>();
        out.add(Messages.get("tutorial.detail.stop", Text.ph("name", Text.mm(stop.name()))));
        for (String line : stop.description()) out.add(Messages.get("tutorial.detail.stop_line", Text.ph("text", Text.mm(line))));
        return out;
    }

    Component npcName(String id) {
        NpcService npcs = hooks.npcs();
        NpcDef def = npcs == null ? null : npcs.npc(id).orElse(null);
        return def == null ? Component.text(id) : Text.mm(Text.escape(def.name()));
    }
}
