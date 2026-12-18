package gg.resona.activity.fishing;

import gg.resona.activity.Act;
import gg.resona.activity.data.ActivityAccount;
import gg.resona.activity.logic.FishSize;
import gg.resona.activity.model.FishSpecies;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.hud.Toast;
import gg.resona.item.ItemService;
import gg.resona.profile.PlayerSession;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.concurrent.ThreadLocalRandom;

/**
 * Rolls a length for every landed fish, keeps the account's records and the server board {@code fish:<item>}, and
 * hands the catch to the tournament (docs/modules/diversity_activities.md §2).
 */
public final class FishingRecords {

    private final Act act;
    private final TournamentDirector tournaments;

    public FishingRecords(Act act, TournamentDirector tournaments) {
        this.act = act;
        this.tournaments = tournaments;
    }

    /** Returns the rolled length (cm), or 0 when the item has no record entry. */
    public double onCatch(Player p, String item, String table, String zone) {
        return onCatch(p, item, table, zone, ThreadLocalRandom.current().nextDouble());
    }

    /** Same with a fixed size draw {@code u} in [0, 1) ({@code /rpgact fish <item> [u]} tests a size tier). */
    public double onCatch(Player p, String item, String table, String zone, double u) {
        PlayerSession s = act.session(p);
        if (s == null) return 0;
        FishSpecies f = act.fish.find(item).orElse(null);
        if (f == null) return 0;
        double cm = FishSize.length(f, u);
        FishSize.Grade g = FishSize.grade(f, cm);
        ActivityAccount.FishRecord rec = act.account(s).fish.computeIfAbsent(item, k -> new ActivityAccount.FishRecord());
        boolean best = cm > rec.best;
        rec.caught++;
        if (g.ordinal() >= FishSize.Grade.BIG.ordinal()) rec.big++;
        if (g.ordinal() >= FishSize.Grade.TROPHY.ordinal()) rec.trophies++;
        if (g == FishSize.Grade.RECORD) rec.records++;
        if (best) {
            rec.best = cm;
            rec.at = act.now();
        }
        Component name = fishName(item);
        String key = "activity.fish.size." + g.id() + (best && rec.caught > 1 ? "_best" : "");
        act.toast(p, g == FishSize.Grade.NORMAL ? Toast.Kind.INFO : Toast.Kind.ACHIEVE,
                Messages.get(key, Text.ph("fish", name), Text.ph("length", fmt(cm))), "activity.fish", g == FishSize.Grade.NORMAL ? 2200 : 4000);
        if (g.ordinal() >= FishSize.Grade.TROPHY.ordinal()) {
            p.playSound(net.kyori.adventure.sound.Sound.sound(org.bukkit.Sound.ENTITY_PLAYER_LEVELUP,
                    net.kyori.adventure.sound.Sound.Source.PLAYER, 0.6f, 1.4f));
        }
        if (best) {
            String holder = s.account().uuid().toString();
            act.boards.submit("fish:" + item, holder, p.getName(), Math.round(cm * 10), false, false, rank -> {
                if (rank == 1 && g.ordinal() >= FishSize.Grade.TROPHY.ordinal()) {
                    Component msg = Messages.get("activity.fish.server_record", Text.ph("player", p.getName()),
                            Text.ph("fish", name), Text.ph("length", fmt(cm)));
                    for (Player o : Bukkit.getOnlinePlayers()) o.sendMessage(msg);
                }
            });
        }
        tournaments.onCatch(p, s, zone, table, f, cm);
        gg.resona.core.event.RpgActivityEvent.fire(p, gg.resona.core.event.Activity.INTERACT, "fish_size:" + g.id(), 1,
                java.util.Map.of("fish", item, "length", fmt(cm)));
        return cm;
    }

    public Component fishName(String item) {
        ItemService items = act.find(ItemService.class).orElse(null);
        if (items == null) return Component.text(item);
        return items.def(item).map(d -> Text.mm(d.name())).orElse(Component.text(item));
    }

    public static String fmt(double cm) {
        return String.format("%.1f", cm);
    }
}
