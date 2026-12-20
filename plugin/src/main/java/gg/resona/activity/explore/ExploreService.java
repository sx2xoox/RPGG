package gg.resona.activity.explore;

import gg.resona.activity.Act;
import gg.resona.activity.data.ActivityAccount;
import gg.resona.activity.data.ActivityData;
import gg.resona.activity.model.ActReward;
import gg.resona.activity.model.MilestoneDef;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.hud.Toast;
import gg.resona.profile.PlayerSession;
import gg.resona.progression.codex.CodexService;
import gg.resona.stat.Stat;
import gg.resona.stat.StatAccumulator;
import gg.resona.stat.StatProvider;
import gg.resona.zone.ZoneService;
import gg.resona.zone.model.PoiDef;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

/**
 * Exploration milestones (docs/modules/diversity_activities.md §4): points of interest of a region, zones and lore
 * found. Experience, gold and seals are paid per character; titles and the account experience bonus once per account.
 */
public final class ExploreService implements StatProvider {

    /** Progress of one milestone. */
    public record Progress(MilestoneDef def, int have, int need, boolean paid) {
        public boolean done() {
            return have >= need;
        }
    }

    private final Act act;

    public ExploreService(Act act) {
        this.act = act;
    }

    public List<MilestoneDef> ordered() {
        List<MilestoneDef> all = new ArrayList<>(act.milestones.all());
        all.sort(Comparator.comparingInt(MilestoneDef::order).thenComparing(MilestoneDef::id));
        return all;
    }

    public Progress progress(PlayerSession s, MilestoneDef d) {
        CodexService codex = act.find(CodexService.class).orElse(null);
        ZoneService zones = act.zones();
        int have = 0;
        int total = 1;
        if (codex != null && zones != null) {
            switch (d.kind()) {
                case POIS -> {
                    Set<String> found = codex.pois(s);
                    total = 0;
                    for (PoiDef p : zones.pois()) {
                        if (!d.region().equals(p.zone())) continue;
                        total++;
                        if (found.contains(p.id())) have++;
                    }
                }
                case ZONES -> {
                    int[] counted = countZones(zones.zones(), codex.zones(s));
                    have = counted[0];
                    total = counted[1];
                }
                case LORE -> {
                    total = Math.max(1, codex.loreTotal());
                    have = codex.loreCount(s);
                }
            }
        }
        int need = d.count() > 0 ? d.count() : Math.max(1, total);
        boolean paid = act.peek(s).milestones.contains(d.id());
        return new Progress(d, Math.min(have, need), need, paid);
    }

    /**
     * Explored-zone count {@code [have, total]}. Opt-in PvP areas (the arena) are not exploration: they count
     * neither in the total nor in what the player has found, even if an older record lists them.
     */
    static int[] countZones(java.util.Collection<gg.resona.zone.model.ZoneDef> all, Set<String> found) {
        int have = 0;
        int total = 0;
        for (gg.resona.zone.model.ZoneDef z : all) {
            if (z.type() == gg.resona.zone.model.ZoneType.PVP) continue;
            total++;
            if (found.contains(z.id())) have++;
        }
        return new int[]{have, total};
    }

    /** Pays every milestone that is now met. Called on discoveries and at join. */
    public void check(Player p) {
        PlayerSession s = act.session(p);
        if (s == null) return;
        for (MilestoneDef d : ordered()) {
            Progress pr = progress(s, d);
            if (!pr.done() || pr.paid()) continue;
            grant(p, s, d);
        }
    }

    private void grant(Player p, PlayerSession s, MilestoneDef d) {
        ActivityData data = act.data(s);
        data.milestones.add(d.id());
        ActivityAccount acc = act.account(s);
        boolean firstOnAccount = acc.milestones.add(d.id());
        ActReward r = d.rewards();
        if (!firstOnAccount && !r.titles().isEmpty()) r = new ActReward(r.xp(), r.goldMin(), r.goldMax(), r.seals(), r.reputation(), List.of(), r.items());
        int level = d.kind() == MilestoneDef.Kind.POIS ? act.zoneLevel(d.region()) : s.level();
        level = Math.max(1, Math.min(level, s.level() + 5));
        List<Component> got = act.pay(s, r, level, "explore:" + d.id(), "explore");
        if (firstOnAccount && d.xpBonus() > 0) {
            got.add(Messages.get("activity.explore.bonus", Text.ph("bonus", gg.resona.core.util.Formats.percent(d.xpBonus()))));
            act.plugin.stats().markDirty(s);
        }
        act.toast(p, Toast.Kind.ACHIEVE, Messages.get("activity.explore.done", Text.ph("name", Text.mm(d.name()))), "activity.explore", 5000);
        Messages.send(p, "activity.explore.paid", Text.ph("name", Text.mm(d.name())), Text.ph("rewards", Act.join(got)));
        p.playSound(net.kyori.adventure.sound.Sound.sound(org.bukkit.Sound.UI_TOAST_CHALLENGE_COMPLETE,
                net.kyori.adventure.sound.Sound.Source.PLAYER, 0.6f, 1.2f));
    }

    /** Account experience bonus from milestones, capped by config. */
    public double bonus(PlayerSession s) {
        double sum = 0;
        Set<String> got = s.account().data().get(Act.ACCOUNT).milestones;
        for (String id : got) {
            MilestoneDef d = act.milestones.find(id).orElse(null);
            if (d != null) sum += d.xpBonus();
        }
        return Math.min(sum, act.config.exploreBonusCap());
    }

    @Override
    public void contribute(PlayerSession s, StatAccumulator acc) {
        if (!s.hasCharacter()) return;
        double b = bonus(s);
        if (b > 0) acc.add(Stat.XP_BONUS, b);
    }

    /** Admin: forget the milestones paid to this character (account titles and bonuses stay). */
    public void reset(PlayerSession s) {
        act.data(s).milestones.clear();
    }
}
