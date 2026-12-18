package gg.resona.tutorial.logic;

import gg.resona.tutorial.data.Status;
import gg.resona.tutorial.data.TutorialData;
import gg.resona.tutorial.model.Objective;
import gg.resona.tutorial.model.StepId;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Pure state machine over {@link TutorialData} and a {@link TutorialPlan}. Progress only counts for objectives of
 * the current step, in any order; a step whose objectives are all done advances to the next planned step, and the
 * last one completes the tutorial. Every method returns what happened, in order.
 */
public final class TutorialMachine {

    private final TutorialPlan plan;

    public TutorialMachine(TutorialPlan plan) {
        this.plan = plan;
    }

    public TutorialPlan plan() {
        return plan;
    }

    /** NONE → ACTIVE at the first planned step (or straight to COMPLETED when nothing is planned). */
    public List<Transition> start(TutorialData d, long now) {
        List<Transition> out = new ArrayList<>();
        if (d.status() != Status.NONE) return out;
        d.status = Status.ACTIVE;
        d.startedAt = now;
        out.add(new Transition.Started());
        Optional<TutorialPlan.Step> first = plan.first();
        if (first.isEmpty()) {
            finish(d, Status.COMPLETED, now, out);
            return out;
        }
        enter(d, first.get(), now, out);
        return out;
    }

    /** Adds {@code amount} to an objective of the current step; ignored for any other objective. */
    public List<Transition> progress(TutorialData d, String objectiveId, int amount, long now) {
        List<Transition> out = new ArrayList<>();
        if (amount <= 0 || d.status() != Status.ACTIVE || d.step == null) return out;
        Objective o = plan.objective(objectiveId).orElse(null);
        if (o == null || o.step() != d.step || d.done.contains(o.id())) return out;
        int count = (int) Math.min((long) o.required(), (long) d.count(o.id()) + amount);
        if (count < o.required()) {
            d.progress.put(o.id(), count);
            out.add(new Transition.Progressed(o, count));
            return out;
        }
        d.progress.remove(o.id());
        d.done.add(o.id());
        out.add(new Transition.ObjectiveDone(o));
        advanceIfDone(d, now, out);
        return out;
    }

    /** Completes an objective of the current step outright. */
    public List<Transition> complete(TutorialData d, String objectiveId, long now) {
        Objective o = plan.objective(objectiveId).orElse(null);
        return o == null ? List.of() : progress(d, objectiveId, o.required(), now);
    }

    /**
     * Brings stored data in line with the current plan after a relog, reload or module change: an unplanned step
     * moves to the next planned one, a step that is already done advances, a plan with nothing left completes.
     */
    public List<Transition> resume(TutorialData d, long now) {
        List<Transition> out = new ArrayList<>();
        d.normalize();
        if (d.status() != Status.ACTIVE) return out;
        Optional<TutorialPlan.Step> cur = d.step == null ? Optional.empty() : plan.step(d.step);
        if (cur.isEmpty()) {
            Optional<TutorialPlan.Step> next = d.step == null ? plan.first() : plan.atOrAfter(d.step);
            if (next.isEmpty()) {
                finish(d, Status.COMPLETED, now, out);
            } else {
                enter(d, next.get(), now, out);
            }
            return out;
        }
        d.progress.keySet().removeIf(id -> cur.get().objectives().stream().noneMatch(o -> o.id().equals(id)));
        advanceIfDone(d, now, out);
        return out;
    }

    /** Skips the rest (from NONE or ACTIVE). */
    public List<Transition> skip(TutorialData d, long now) {
        List<Transition> out = new ArrayList<>();
        if (d.status().finished()) return out;
        finish(d, Status.SKIPPED, now, out);
        return out;
    }

    /** Admin: completes the tutorial now. */
    public List<Transition> forceComplete(TutorialData d, long now) {
        List<Transition> out = new ArrayList<>();
        if (d.status() == Status.COMPLETED) return out;
        finish(d, Status.COMPLETED, now, out);
        return out;
    }

    /** Admin: (re)starts at {@code step} or the next planned step after it. Objectives of later steps are reopened. */
    public List<Transition> jump(TutorialData d, StepId step, long now) {
        List<Transition> out = new ArrayList<>();
        Optional<TutorialPlan.Step> target = plan.atOrAfter(step);
        if (target.isEmpty()) return out;
        if (d.status() != Status.ACTIVE) {
            d.status = Status.ACTIVE;
            if (d.startedAt == 0) d.startedAt = now;
            d.finishedAt = 0;
            out.add(new Transition.Started());
        }
        for (TutorialPlan.Step s : plan.steps()) {
            if (s.id().compareTo(target.get().id()) >= 0) s.objectives().forEach(o -> d.done.remove(o.id()));
        }
        enter(d, target.get(), now, out);
        return out;
    }

    /** Admin reset: back to NONE. Claimed rewards and seen tips stay, so a reset never pays twice. */
    public static void reset(TutorialData d) {
        d.normalize();
        d.status = Status.NONE;
        d.step = null;
        d.progress.clear();
        d.done.clear();
        d.offers = 0;
        d.startedAt = 0;
        d.finishedAt = 0;
        d.stepStartedAt = 0;
    }

    // ------------------------------------------------------------------ queries

    /** Objectives of the current step (empty unless ACTIVE). */
    public List<Objective> objectives(TutorialData d) {
        if (d.status() != Status.ACTIVE || d.step == null) return List.of();
        return plan.step(d.step).map(TutorialPlan.Step::objectives).orElse(List.of());
    }

    /** Objectives of the current step that are not done, in plan order. */
    public List<Objective> pending(TutorialData d) {
        List<Objective> out = new ArrayList<>();
        for (Objective o : objectives(d)) if (!d.done.contains(o.id())) out.add(o);
        return out;
    }

    /** The objective to show: the first pending one of the current step. */
    public Optional<Objective> current(TutorialData d) {
        List<Objective> p = pending(d);
        return p.isEmpty() ? Optional.empty() : Optional.of(p.getFirst());
    }

    public boolean isDone(TutorialData d, Objective o) {
        return d.done.contains(o.id());
    }

    /** Count towards {@code o.required()} (required when done). */
    public int count(TutorialData d, Objective o) {
        return d.done.contains(o.id()) ? o.required() : Math.min(o.required(), d.count(o.id()));
    }

    // ------------------------------------------------------------------ internals

    private void enter(TutorialData d, TutorialPlan.Step step, long now, List<Transition> out) {
        d.step = step.id();
        d.progress.clear();
        d.stepStartedAt = now;
        out.add(new Transition.StepEntered(step.id()));
        advanceIfDone(d, now, out);
    }

    private void advanceIfDone(TutorialData d, long now, List<Transition> out) {
        if (d.status() != Status.ACTIVE || d.step == null) return;
        TutorialPlan.Step cur = plan.step(d.step).orElse(null);
        if (cur == null) return;
        for (Objective o : cur.objectives()) if (!d.done.contains(o.id())) return;
        out.add(new Transition.StepCompleted(cur.id()));
        Optional<TutorialPlan.Step> next = plan.after(cur.id());
        if (next.isPresent()) {
            enter(d, next.get(), now, out);
        } else {
            finish(d, Status.COMPLETED, now, out);
        }
    }

    private static void finish(TutorialData d, Status status, long now, List<Transition> out) {
        d.status = status;
        d.step = null;
        d.progress.clear();
        d.finishedAt = now;
        out.add(new Transition.Finished(status));
    }
}
