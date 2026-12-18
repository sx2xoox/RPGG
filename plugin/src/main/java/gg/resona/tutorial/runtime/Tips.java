package gg.resona.tutorial.runtime;

import gg.resona.core.content.ContentRegistry;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.hud.HudService;
import gg.resona.hud.Toast;
import gg.resona.profile.PlayerSession;
import gg.resona.tutorial.TutorialConfig;
import gg.resona.tutorial.data.Status;
import gg.resona.tutorial.data.TutorialData;
import gg.resona.tutorial.model.TipDef;
import gg.resona.tutorial.model.TipTrigger;
import net.kyori.adventure.sound.Sound;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Contextual tips: each shows once per character (HUD notification + a chat line linking to the full text),
 * unless the player turned tips off. A tip whose topic the running tutorial step teaches waits for a later trigger.
 */
final class Tips {

    private final TutorialRuntime rt;
    private final ContentRegistry<TipDef> tips;
    private TutorialConfig cfg;

    Tips(TutorialRuntime rt, ContentRegistry<TipDef> tips, TutorialConfig cfg) {
        this.rt = rt;
        this.tips = tips;
        this.cfg = cfg;
    }

    void config(TutorialConfig cfg) {
        this.cfg = cfg;
    }

    List<TipDef> all() {
        List<TipDef> out = new ArrayList<>(tips.all());
        out.sort(Comparator.comparingInt(TipDef::order).thenComparing(TipDef::id));
        return out;
    }

    Optional<TipDef> find(String id) {
        return tips.find(id);
    }

    /** Shows the first unseen tip of {@code trigger}; false when none (seen, off, or waiting for a step). */
    boolean trigger(Player p, TipTrigger trigger) {
        PlayerSession s = rt.session(p);
        if (s == null || !rt.settings(s).tips || rt.inCinematic(p)) return false;
        TutorialData peek = rt.peek(s);
        TipDef tip = null;
        for (TipDef t : all()) {
            if (t.trigger() == trigger && !peek.tips.contains(t.id())) {
                tip = t;
                break;
            }
        }
        if (tip == null) return false;
        if (peek.status() == Status.ACTIVE && peek.step != null && tip.suppressDuring().contains(peek.step)) return false;
        rt.data(s).tips.add(tip.id());
        TipDef shown = tip;
        long character = s.character().id();
        rt.later(cfg.tipDelayTicks(), () -> {
            PlayerSession now = rt.session(p);
            if (now != null && now.character().id() == character) show(p, shown);
        });
        return true;
    }

    /** Shows a tip now (also for replays from the tips list). */
    void show(Player p, TipDef tip) {
        HudService hud = rt.hooks().hud();
        if (hud != null) {
            hud.notify(p, Toast.of(Toast.Kind.INFO, Messages.get("tutorial.tip.toast", Text.ph("text", Text.mm(tip.toast()))))
                    .withKey("tutorial:tip").withMillis(cfg.tipToastMillis()));
        }
        p.sendMessage(Messages.get("tutorial.tip.chat", Text.ph("title", Text.mm(tip.title())), Text.ph("text", Text.mm(tip.toast())),
                Text.ph("button", Buttons.of("tutorial.button.tip", "tutorial.button.tip_hover", Buttons.sub("도움말 " + tip.id())))));
        p.playSound(Sound.sound(org.bukkit.Sound.BLOCK_NOTE_BLOCK_BELL, Sound.Source.MASTER, 0.35f, 1.6f));
    }
}
