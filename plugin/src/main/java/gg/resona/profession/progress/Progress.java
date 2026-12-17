package gg.resona.profession.progress;

import gg.resona.core.event.Activity;
import gg.resona.core.event.RpgActivityEvent;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.hud.HudService;
import gg.resona.hud.Toast;
import gg.resona.profession.ContentView;
import gg.resona.profession.model.PerkEffect;
import gg.resona.profession.model.Profession;
import gg.resona.profession.model.ProfessionDef;
import gg.resona.profile.PlayerSession;
import net.kyori.adventure.sound.Sound;
import org.bukkit.entity.Player;

import java.util.function.Supplier;

/** Profession XP, levels and level-up feedback. Main thread. */
public final class Progress {

    private final Supplier<ContentView> view;
    private final HudService hud;

    public Progress(Supplier<ContentView> view, HudService hud) {
        this.view = view;
        this.hud = hud;
    }

    public ProfessionData data(PlayerSession s) {
        return s.get(ProfessionKeys.DATA);
    }

    public int level(PlayerSession s, Profession p) {
        return s.hasCharacter() ? data(s).level(p) : 1;
    }

    public Mastery mastery(PlayerSession s, Profession p) {
        if (!s.hasCharacter()) return Mastery.NONE;
        ProfessionDef def = view.get().profession(p);
        return Mastery.of(def, data(s).professions.get(p.id()));
    }

    /**
     * Grants profession XP for content of {@code contentLevel}: falls off far above the content level, raised by the
     * profession XP perk. Returns the XP granted.
     */
    public long award(PlayerSession s, Profession p, long base, int contentLevel) {
        if (!s.hasCharacter() || base <= 0) return 0;
        ProfessionData.Entry e = data(s).entry(p);
        if (e.level >= XpCurve.MAX_LEVEL) return 0;
        double mult = XpCurve.grayFactor(e.level, contentLevel) * (1 + mastery(s, p).get(PerkEffect.PROFESSION_XP, 1));
        long amount = Math.max(1, Math.round(base * mult));
        add(s, p, amount);
        return amount;
    }

    /** Adds raw XP (admin) and runs level-up feedback. */
    public void add(PlayerSession s, Profession p, long amount) {
        ProfessionData.Entry e = data(s).entry(p);
        int from = e.level;
        XpCurve.Result r = XpCurve.add(e.level, e.xp, amount);
        e.level = r.level();
        e.xp = r.xp();
        if (r.level() > from) levelUp(s, p, from, r.level());
    }

    /** Sets a level (admin); XP resets to 0. Perks of milestones above the new level stay stored but inactive. */
    public void setLevel(PlayerSession s, Profession p, int level) {
        ProfessionData.Entry e = data(s).entry(p);
        int from = e.level;
        e.level = Math.max(1, Math.min(XpCurve.MAX_LEVEL, level));
        e.xp = 0;
        if (e.level > from) levelUp(s, p, from, e.level);
    }

    private void levelUp(PlayerSession s, Profession p, int from, int to) {
        Player player = s.player();
        String name = Messages.raw(ProfessionKeys.langName(p));
        hud.notify(player, Toast.of(Toast.Kind.LEVEL, Messages.get("profession.level.toast", Text.ph("profession", Text.mm(name)),
                Text.ph("level", to))).withKey("profession.level." + p.id()));
        Messages.send(player, "profession.level.chat", Text.ph("profession", Text.mm(name)), Text.ph("level", to));
        player.playSound(Sound.sound(org.bukkit.Sound.ENTITY_PLAYER_LEVELUP, Sound.Source.PLAYER, 0.6f, 1.4f));
        for (int milestone : ProfessionDef.MILESTONES) {
            if (from < milestone && to >= milestone && !data(s).entry(p).perks.containsKey(String.valueOf(milestone))) {
                Messages.send(player, "profession.level.milestone", Text.ph("profession", Text.mm(name)), Text.ph("milestone", milestone));
            }
        }
        for (int l = from + 1; l <= to; l++) RpgActivityEvent.fire(player, Activity.PROFESSION_LEVEL, p.id(), l);
    }
}
