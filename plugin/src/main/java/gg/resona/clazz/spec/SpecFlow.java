package gg.resona.clazz.spec;

import gg.resona.ResonaPlugin;
import gg.resona.clazz.ClassService;
import gg.resona.clazz.SkillService;
import gg.resona.clazz.model.ClassDef;
import gg.resona.clazz.model.SpecDef;
import gg.resona.clazz.talent.TalentDescriber;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.core.util.Formats;
import gg.resona.profile.PlayerSession;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;

/** Specialization selection: comparison screen, confirmation and the result message. */
public final class SpecFlow {

    private final ResonaPlugin plugin;
    private final ClassService classes;
    private final SkillService skills;
    private final TalentDescriber describer;

    public SpecFlow(ResonaPlugin plugin, ClassService classes, SkillService skills) {
        this.plugin = plugin;
        this.classes = classes;
        this.skills = skills;
        this.describer = new TalentDescriber(
                id -> skills.skill(id).map(d -> Text.mm(d.name())).orElse(Component.text(id)),
                id -> Messages.get("combat.effect." + id + ".name"));
    }

    ClassService classes() {
        return classes;
    }

    SkillService skills() {
        return skills;
    }

    TalentDescriber describer() {
        return describer;
    }

    /** Opens the comparison screen ({@code change} = trainer mode). */
    public void open(Player p, boolean change) {
        open(p, change, null);
    }

    /** {@link #open(Player, boolean)}; {@code back} (may be null) is where the back button / Escape returns. */
    public void open(Player p, boolean change, Runnable back) {
        PlayerSession s = plugin.sessions().active(p);
        if (s == null) return;
        ClassDef c = classes.classOf(s).orElse(null);
        if (c == null || c.specs().isEmpty()) return;
        new SpecSelectScreen(p, this, s, change, back).show();
    }

    void apply(Player p, PlayerSession s, String specId) {
        if (plugin.sessions().active(p) != s) return;
        long cost = classes.specChangeCost(s);
        ClassService.SpecResult r = classes.chooseSpecialization(s, specId);
        switch (r) {
            case OK -> {
                SpecDef sp = classes.classOf(s).map(c -> c.specs().get(specId)).orElse(null);
                Component name = sp == null ? Component.text(specId) : Text.mm(sp.name());
                p.playSound(Sound.sound(org.bukkit.Sound.UI_TOAST_CHALLENGE_COMPLETE, Sound.Source.PLAYER, 0.7f, 1.2f));
                p.playSound(Sound.sound(org.bukkit.Sound.BLOCK_BELL_RESONATE, Sound.Source.PLAYER, 0.8f, 1.0f));
                Messages.send(p, "clazz.spec.chosen", Text.ph("spec", name));
                if (cost > 0) Messages.send(p, "clazz.spec.paid", Text.ph("cost", Formats.integer(cost)));
                if (skills.builds() != null && skills.builds().attribute(s) == null) Messages.send(p, "clazz.attribute.notice");
            }
            case LEVEL -> Messages.send(p, "clazz.spec.need_level", Text.ph("level", ClassDef.SPEC_LEVEL));
            case SAME -> Messages.send(p, "clazz.spec.same");
            case IN_COMBAT -> Messages.send(p, "clazz.spec.in_combat");
            case NOT_ENOUGH_GOLD -> Messages.send(p, "clazz.spec.no_gold", Text.ph("cost", Formats.integer(cost)));
            case UNKNOWN, NO_CHARACTER -> Messages.send(p, "clazz.spec.unavailable");
        }
    }
}
