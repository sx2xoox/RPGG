package gg.resona.tutorial;

import gg.resona.profile.DataKey;
import gg.resona.profile.PlayerSession;
import gg.resona.tutorial.data.Status;
import gg.resona.tutorial.data.TutorialData;
import gg.resona.tutorial.data.TutorialSettings;
import gg.resona.tutorial.logic.TutorialPlan;
import gg.resona.tutorial.menu.TutorialScreens;
import gg.resona.tutorial.model.StepId;
import gg.resona.tutorial.model.TipTrigger;
import gg.resona.tutorial.runtime.TutorialRuntime;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Optional;

/**
 * Public API of the tutorial module. Main thread only.
 *
 * <p>Other modules use it to ask whether a character is still onboarding (e.g. to hold back their own pop-ups),
 * to show a contextual tip once ({@link #trigger}), or to react to tutorial milestones ({@link Listener}). Step
 * finishes and the end of the tutorial are also published as {@code Activity.TUTORIAL} activity events (key = step
 * id, {@code complete} or {@code skip}) for achievements and quests.
 */
public final class TutorialService {

    /** Per-character tutorial state. */
    public static final DataKey<TutorialData> DATA = TutorialRuntime.DATA;
    /** Per-account tutorial settings (tips / guidance toggles, veteran flag). */
    public static final DataKey<TutorialSettings> SETTINGS = TutorialRuntime.SETTINGS;

    /** Milestone callbacks. Every method runs on the main thread right after the change is saved. */
    public interface Listener {
        default void started(Player player) {
        }

        default void stepEntered(Player player, StepId step) {
        }

        default void stepCompleted(Player player, StepId step) {
        }

        /** {@link Status#COMPLETED} or {@link Status#SKIPPED}. */
        default void finished(Player player, Status status) {
        }
    }

    private final TutorialRuntime rt;
    private final TutorialScreens screens;

    public TutorialService(TutorialRuntime rt, TutorialScreens screens) {
        this.rt = rt;
        this.screens = screens;
    }

    /** Status of the player's loaded character; {@link Status#NONE} without a character. */
    public Status status(Player p) {
        PlayerSession s = rt.session(p);
        return s == null ? Status.NONE : rt.peek(s).status();
    }

    /** The current step while the tutorial runs. */
    public Optional<StepId> step(Player p) {
        PlayerSession s = rt.session(p);
        if (s == null) return Optional.empty();
        TutorialData d = rt.peek(s);
        return d.status() == Status.ACTIVE ? Optional.ofNullable(d.step) : Optional.empty();
    }

    /** True while the character is in the middle of the tutorial. */
    public boolean isActive(Player p) {
        return status(p) == Status.ACTIVE;
    }

    /** True once the tutorial was completed or skipped. */
    public boolean isFinished(Player p) {
        return status(p).finished();
    }

    /** True while the intro cinematic plays (movement frozen, HUD hidden). */
    public boolean inCinematic(Player p) {
        return rt.inCinematic(p);
    }

    /** Opens the first dialog (watch / quick start / skip) when the tutorial has not been started. */
    public boolean offer(Player p) {
        PlayerSession s = rt.session(p);
        if (s == null || rt.peek(s).status() != Status.NONE) return false;
        rt.offer(p);
        return true;
    }

    /** Starts the tutorial without the dialog. */
    public boolean start(Player p, boolean watchIntro) {
        return rt.begin(p, watchIntro);
    }

    /** Skips the rest of the tutorial (grants the on-skip rewards). */
    public boolean skip(Player p) {
        return rt.skip(p);
    }

    /** Opens the {@code /튜토리얼} menu. */
    public void openMenu(Player p) {
        screens.menu(p);
    }

    /** Shows a tip by id, whether or not it was seen. */
    public boolean showTip(Player p, String tipId) {
        return rt.showTip(p, tipId);
    }

    /** Shows the tip for a trigger if this character has not seen it and tips are enabled. */
    public boolean trigger(Player p, TipTrigger trigger) {
        return rt.trigger(p, trigger);
    }

    /** The steps of the current plan (steps whose modules or content are missing are left out). */
    public List<StepId> plannedSteps() {
        return rt.machine().plan().steps().stream().map(TutorialPlan.Step::id).toList();
    }

    public void addListener(Listener l) {
        rt.addListener(l);
    }

    public void removeListener(Listener l) {
        rt.removeListener(l);
    }
}
