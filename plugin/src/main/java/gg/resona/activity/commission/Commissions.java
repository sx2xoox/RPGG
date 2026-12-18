package gg.resona.activity.commission;

import gg.resona.activity.Act;
import gg.resona.activity.data.ActivityData;
import gg.resona.activity.logic.CommissionRoller;
import gg.resona.activity.logic.Days;
import gg.resona.activity.model.CommissionDef;
import gg.resona.core.event.Activity;
import gg.resona.core.event.RpgActivityEvent;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.hud.Toast;
import gg.resona.profession.ProfessionService;
import gg.resona.profession.model.Profession;
import gg.resona.profile.PlayerSession;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Crafting, cooking, gathering and fishing commissions (docs/modules/diversity_activities.md §3). Boards are rolled
 * per character and period from a fixed seed; only actions after the board was rolled count, and a finished
 * commission pays at once.
 */
public final class Commissions {

    private final Act act;

    public Commissions(Act act) {
        this.act = act;
    }

    public int professionLevel(PlayerSession s, String profession) {
        ProfessionService ps = act.find(ProfessionService.class).orElse(null);
        Profession p = Profession.parse(profession);
        if (ps == null || p == null) return 1;
        return Math.max(1, ps.level(s, p));
    }

    /** Rolls a new board when the day or week changed. Returns the (current) data. */
    public ActivityData ensure(PlayerSession s) {
        ActivityData d = act.peek(s);
        long now = act.now();
        String day = Days.day(now, act.config.zone());
        String week = Days.week(now, act.config.zone());
        if (!day.equals(d.daily.period) || d.daily.slots.size() != act.config.dailyCommissions()) {
            d = act.data(s);
            roll(s, d.daily, CommissionDef.Cadence.DAILY, day, act.config.dailyCommissions());
        }
        if (!week.equals(d.weekly.period) || d.weekly.slots.size() != act.config.weeklyCommissions()) {
            d = act.data(s);
            roll(s, d.weekly, CommissionDef.Cadence.WEEKLY, week, act.config.weeklyCommissions());
        }
        return d;
    }

    private void roll(PlayerSession s, ActivityData.Board b, CommissionDef.Cadence cadence, String period, int n) {
        boolean samePeriod = period.equals(b.period);
        List<String> ids = CommissionRoller.roll(List.copyOf(act.commissions.all()), cadence, n, prof -> professionLevel(s, prof),
                CommissionRoller.seed(s.character().id(), period, 0), Set.of());
        if (samePeriod) {
            // only the slot count changed (config): keep what is there
            for (String id : ids) {
                if (b.slots.size() >= n) break;
                if (b.slots.stream().noneMatch(x -> x.id.equals(id))) b.slots.add(new ActivityData.Slot(id));
            }
            while (b.slots.size() > n) b.slots.removeLast();
            return;
        }
        b.period = period;
        b.rerolls = 0;
        b.slots.clear();
        for (String id : ids) b.slots.add(new ActivityData.Slot(id));
    }

    public List<ActivityData.Slot> slots(PlayerSession s, CommissionDef.Cadence c) {
        ActivityData d = ensure(s);
        return c == CommissionDef.Cadence.DAILY ? d.daily.slots : d.weekly.slots;
    }

    public int rerollsLeft(PlayerSession s) {
        return Math.max(0, act.config.rerollsPerDay() - ensure(s).daily.rerolls);
    }

    /** Replaces an unpaid daily slot with another commission (counts against the day's rerolls). */
    public boolean reroll(PlayerSession s, int index, boolean free) {
        ActivityData d = act.data(s);
        ensure(s);
        if (index < 0 || index >= d.daily.slots.size()) return false;
        ActivityData.Slot slot = d.daily.slots.get(index);
        if (slot.paid) return false;
        if (!free && d.daily.rerolls >= act.config.rerollsPerDay()) return false;
        Set<String> avoid = new HashSet<>();
        for (ActivityData.Slot x : d.daily.slots) avoid.add(x.id);
        List<String> pick = CommissionRoller.roll(List.copyOf(act.commissions.all()), CommissionDef.Cadence.DAILY, 1,
                prof -> professionLevel(s, prof), CommissionRoller.seed(s.character().id(), d.daily.period, 1 + d.daily.rerolls + index * 7), avoid);
        if (pick.isEmpty()) return false;
        d.daily.slots.set(index, new ActivityData.Slot(pick.getFirst()));
        if (!free) d.daily.rerolls++;
        return true;
    }

    public void onCraft(Player p, String recipe, int amount, int quality, String profession) {
        progress(p, CommissionDef.Kind.CRAFT, recipe, profession, amount, quality, 0);
    }

    public void onGather(Player p, String node, String profession) {
        progress(p, CommissionDef.Kind.GATHER, node, profession, 1, 0, 0);
    }

    public void onFish(Player p, String item, double cm) {
        progress(p, CommissionDef.Kind.FISH, item, "fishing", 1, 0, cm);
    }

    private void progress(Player p, CommissionDef.Kind kind, String key, String profession, int amount, int quality, double cm) {
        PlayerSession s = act.session(p);
        if (s == null || amount <= 0) return;
        ActivityData d = ensure(s);
        boolean touched = false;
        for (ActivityData.Board b : List.of(d.daily, d.weekly)) {
            for (ActivityData.Slot slot : b.slots) {
                if (slot.paid) continue;
                CommissionDef def = act.commissions.find(slot.id).orElse(null);
                if (def == null || !matches(def, kind, key, profession, quality, cm)) continue;
                if (!touched) {
                    act.data(s);
                    touched = true;
                }
                slot.progress = Math.min(def.count(), slot.progress + amount);
                if (quality >= 4) slot.masterwork = true;
                if (slot.progress >= def.count()) complete(p, s, def, slot);
                else act.toast(p, Toast.Kind.QUEST, Messages.get("activity.commission.progress", Text.ph("name", Text.mm(def.name())),
                        Text.ph("have", slot.progress), Text.ph("need", def.count())), "activity.commission", 2200);
            }
        }
    }

    static boolean matches(CommissionDef def, CommissionDef.Kind kind, String key, String profession, int quality, double cm) {
        if (def.kind() != kind) return false;
        if (!def.keys().isEmpty() && !def.keys().contains(key)) return false;
        if (def.keys().isEmpty() && !def.profession().equals(profession)) return false;
        if (kind == CommissionDef.Kind.CRAFT && quality < def.minQuality()) return false;
        return kind != CommissionDef.Kind.FISH || cm >= def.minLength();
    }

    private void complete(Player p, PlayerSession s, CommissionDef def, ActivityData.Slot slot) {
        slot.paid = true;
        double f = CommissionRoller.masterworkBonus(slot.masterwork);
        List<Component> got = act.pay(s, def.rewards().scaled(f), s.level(), "commission:" + def.id(), "commission");
        act.toast(p, Toast.Kind.ACHIEVE, Messages.get(slot.masterwork ? "activity.commission.done_masterwork" : "activity.commission.done",
                Text.ph("name", Text.mm(def.name()))), "activity.commission", 4500);
        Messages.send(p, "activity.commission.paid", Text.ph("name", Text.mm(def.name())), Text.ph("rewards", Act.join(got)));
        p.playSound(net.kyori.adventure.sound.Sound.sound(org.bukkit.Sound.ENTITY_VILLAGER_WORK_CARTOGRAPHER,
                net.kyori.adventure.sound.Sound.Source.PLAYER, 0.8f, 1.1f));
        RpgActivityEvent.fire(p, Activity.INTERACT, "commission:" + def.cadence().id(), 1, Map.of("id", def.id(), "kind", def.kind().id()));
    }

    /** Admin: completes a slot (daily 0..n-1, weekly n..). */
    public boolean forceComplete(Player p, int index) {
        PlayerSession s = act.session(p);
        if (s == null) return false;
        ActivityData d = act.data(s);
        ensure(s);
        List<ActivityData.Slot> all = new ArrayList<>(d.daily.slots);
        all.addAll(d.weekly.slots);
        if (index < 0 || index >= all.size()) return false;
        ActivityData.Slot slot = all.get(index);
        CommissionDef def = act.commissions.find(slot.id).orElse(null);
        if (def == null || slot.paid) return false;
        slot.progress = def.count();
        complete(p, s, def, slot);
        return true;
    }

    public void reset(PlayerSession s) {
        ActivityData d = act.data(s);
        d.daily = new ActivityData.Board();
        d.weekly = new ActivityData.Board();
    }

    public @Nullable CommissionDef def(String id) {
        return act.commissions.find(id).orElse(null);
    }
}
