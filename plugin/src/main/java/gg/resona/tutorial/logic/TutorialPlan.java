package gg.resona.tutorial.logic;

import gg.resona.tutorial.model.Objective;
import gg.resona.tutorial.model.ObjectiveKind;
import gg.resona.tutorial.model.StepId;
import gg.resona.tutorial.model.TourStop;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;

/** The steps and objectives this server can run, in canonical order. Steps without objectives are left out. */
public final class TutorialPlan {

    public record Step(StepId id, List<Objective> objectives) {
        public Step {
            objectives = List.copyOf(objectives);
        }
    }

    private final List<Step> steps;
    private final Map<String, Objective> byId = new HashMap<>();

    private TutorialPlan(List<Step> steps) {
        this.steps = List.copyOf(steps);
        for (Step s : this.steps) {
            for (Objective o : s.objectives()) {
                if (o.step() != s.id()) throw new IllegalArgumentException("objective " + o.id() + " is not in step " + s.id());
                if (byId.putIfAbsent(o.id(), o) != null) throw new IllegalArgumentException("duplicate objective " + o.id());
            }
        }
    }

    /** A plan from explicit steps (sorted into canonical order, empty steps dropped). */
    public static TutorialPlan of(List<Step> steps) {
        List<Step> out = new ArrayList<>();
        for (Step s : steps) if (!s.objectives().isEmpty()) out.add(s);
        out.sort(Comparator.comparing(Step::id));
        return new TutorialPlan(out);
    }

    public static TutorialPlan empty() {
        return new TutorialPlan(List.of());
    }

    /**
     * Builds the plan from the configured shape and the tour stops, keeping only the objectives {@code available}
     * accepts (missing modules, unknown NPCs or quests).
     */
    public static TutorialPlan build(PlanSpec spec, List<TourStop> stops, Predicate<Objective> available) {
        Map<StepId, List<Objective>> m = new EnumMap<>(StepId.class);
        for (StepId s : StepId.values()) m.put(s, new ArrayList<>());
        if (spec.intro()) m.get(StepId.INTRO).add(Objective.of("intro", StepId.INTRO, ObjectiveKind.INTRO));
        m.get(StepId.CLASS).add(Objective.of("class_welcome", StepId.CLASS, ObjectiveKind.CLASS_WELCOME));
        List<TourStop> sorted = new ArrayList<>(stops);
        sorted.sort(Comparator.comparingInt(TourStop::order).thenComparing(TourStop::id));
        for (TourStop t : sorted) {
            m.get(StepId.GUIDE).add(new Objective(Objective.STOP_PREFIX + t.id(), StepId.GUIDE, t.kind(), t.target(), 1));
        }
        List<Objective> tr = m.get(StepId.TRAINING);
        if (spec.dummyHits() > 0) tr.add(new Objective("dummy_hits", StepId.TRAINING, ObjectiveKind.DUMMY_HITS, "", spec.dummyHits()));
        if (spec.stance()) tr.add(Objective.of("stance", StepId.TRAINING, ObjectiveKind.STANCE));
        for (int slot : spec.skillSlots()) {
            if (slot < 1 || slot > 5) continue;
            tr.add(new Objective("skill_" + slot, StepId.TRAINING, ObjectiveKind.SKILL, Integer.toString(slot), 1));
        }
        if (spec.dodges() > 0) tr.add(new Objective("dodge", StepId.TRAINING, ObjectiveKind.DODGE, "", spec.dodges()));
        if (spec.attributes()) m.get(StepId.GROWTH).add(Objective.of("attributes", StepId.GROWTH, ObjectiveKind.ATTRIBUTES));
        if (spec.equip()) m.get(StepId.GROWTH).add(Objective.of("equip", StepId.GROWTH, ObjectiveKind.EQUIP));
        if (spec.mainQuest() != null && !spec.mainQuest().isBlank()) {
            m.get(StepId.QUEST).add(new Objective("quest_accept", StepId.QUEST, ObjectiveKind.QUEST_ACCEPT, spec.mainQuest(), 1));
        }
        if (spec.depart()) m.get(StepId.QUEST).add(Objective.of("depart", StepId.QUEST, ObjectiveKind.DEPART));
        List<Step> out = new ArrayList<>();
        for (Map.Entry<StepId, List<Objective>> e : m.entrySet()) {
            List<Objective> keep = new ArrayList<>();
            for (Objective o : e.getValue()) if (available.test(o)) keep.add(o);
            out.add(new Step(e.getKey(), keep));
        }
        return of(out);
    }

    public List<Step> steps() {
        return steps;
    }

    public boolean isEmpty() {
        return steps.isEmpty();
    }

    public Optional<Step> step(StepId id) {
        for (Step s : steps) if (s.id() == id) return Optional.of(s);
        return Optional.empty();
    }

    public Optional<Step> first() {
        return steps.isEmpty() ? Optional.empty() : Optional.of(steps.getFirst());
    }

    /** The first planned step strictly after {@code id} in canonical order. */
    public Optional<Step> after(StepId id) {
        for (Step s : steps) if (s.id().compareTo(id) > 0) return Optional.of(s);
        return Optional.empty();
    }

    /** {@code id} itself when planned, else the next planned step after it. */
    public Optional<Step> atOrAfter(StepId id) {
        for (Step s : steps) if (s.id().compareTo(id) >= 0) return Optional.of(s);
        return Optional.empty();
    }

    /** 1-based position of a planned step, 0 when not planned. */
    public int position(StepId id) {
        for (int i = 0; i < steps.size(); i++) if (steps.get(i).id() == id) return i + 1;
        return 0;
    }

    public int size() {
        return steps.size();
    }

    public Optional<Objective> objective(String id) {
        return Optional.ofNullable(byId.get(id));
    }
}
