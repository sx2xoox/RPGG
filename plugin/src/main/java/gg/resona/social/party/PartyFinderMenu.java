package gg.resona.social.party;

import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.profile.PlayerSession;
import gg.resona.social.Social;
import gg.resona.social.common.Icons;
import gg.resona.social.common.Lore;
import gg.resona.ui.menu.Button;
import gg.resona.ui.menu.Menu;
import gg.resona.ui.menu.Paginator;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Party finder board ({@code menu.bg.party_finder}, falls back to {@code menu.bg.generic_6}): listed parties with room
 * in the 7×3 well (10–16, 19–25, 28–34), newest first; NAV row 45 back, 48 previous, 49 page, 50 next, 53 help.
 * Clicking a listing sends a join request to its leader.
 */
public final class PartyFinderMenu extends Menu {

    private static final int[] WELL = {10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25, 28, 29, 30, 31, 32, 33, 34};

    private final Social social;
    private final Runnable back;
    private Paginator<Party> pages;

    public PartyFinderMenu(Player viewer, Social social, Runnable back) {
        super(viewer, 6);
        this.social = social;
        this.back = back;
    }

    @Override
    protected Component title() {
        return Menu.title(Icons.background("menu.bg.party_finder", "menu.bg.generic_6"), Messages.get("social.party.finder.title"));
    }

    @Override
    protected void render() {
        int page = pages == null ? 0 : pages.page();
        pages = new Paginator<>(social.parties().board(), WELL.length);
        pages.setPage(page);
        List<Party> list = pages.current();
        // a party of one (own solo listing) may still ask to join another party
        boolean inParty = social.parties().party(viewer).map(p -> p.size() > 1).orElse(false);
        for (int i = 0; i < list.size(); i++) set(WELL[i], entry(list.get(i), inParty));
        if (list.isEmpty()) {
            set(22, Button.display(Icons.icon("gui/slot_empty", Material.PAPER, Messages.item("social.party.finder.empty"),
                    List.of(Messages.item("social.party.finder.empty_hint")))));
        }
        set(45, Button.of(Icons.icon(back == null ? "gui/close" : "gui/back", Material.ARROW,
                Messages.item(back == null ? "social.common.close" : "social.common.back"), List.of()), c -> {
            if (back != null) back.run();
            else viewer.closeInventory();
        }));
        if (pages.hasPrev()) set(48, Button.of(Icons.icon("gui/arrow_prev", Material.ARROW, Messages.item("social.common.prev"), List.of()), c -> {
            pages.prev();
            refresh();
        }));
        set(49, Button.of(Icons.icon("gui/page", Material.CLOCK, Messages.item("social.common.page",
                Text.ph("page", pages.page() + 1), Text.ph("pages", Math.max(1, pages.pages()))),
                List.of(Messages.item("social.party.finder.refresh"))), c -> refresh()));
        if (pages.hasNext()) set(50, Button.of(Icons.icon("gui/arrow_next", Material.ARROW, Messages.item("social.common.next"), List.of()), c -> {
            pages.next();
            refresh();
        }));
        set(53, Button.display(Icons.icon("gui/info", Material.BOOK, Messages.item("social.party.finder.help"),
                Lore.lines("social.party.finder.help_lore"))));
    }

    private Button entry(Party p, boolean inParty) {
        Player leader = Bukkit.getPlayer(p.leader());
        List<Component> lore = new ArrayList<>();
        lore.add(Messages.item("social.party.finder.goal", Text.ph("goal", Messages.get("social.party.goal." + p.goal()))));
        lore.add(Messages.item("social.party.finder.size", Text.ph("count", p.size()), Text.ph("max", social.parties().maxSize())));
        int sum = 0;
        int n = 0;
        for (UUID u : p.members()) {
            Player m = Bukkit.getPlayer(u);
            PlayerSession s = m == null || !p.online(u) ? null : social.ctx().active(m);
            if (s != null) {
                sum += s.level();
                n++;
                lore.add(Messages.item(p.isLeader(u) ? "social.party.finder.member_leader" : "social.party.finder.member",
                        Text.ph("player", p.name(u)), Text.ph("level", s.level()), Text.ph("class", social.ctx().className(s.classId()))));
            } else {
                lore.add(Messages.item("social.party.finder.member_away", Text.ph("player", p.name(u))));
            }
        }
        if (n > 0) lore.add(Messages.item("social.party.finder.avg_level", Text.ph("level", Math.round((float) sum / n))));
        lore.add(Component.empty());
        boolean own = p.contains(viewer.getUniqueId());
        lore.add(Messages.item(own ? "social.party.finder.own" : inParty ? "social.party.finder.in_party" : "social.party.finder.click"));
        Component name = Messages.item("social.party.finder.entry", Text.ph("player", p.name(p.leader())));
        return Button.of(Icons.head(leader, name, lore), c -> {
            if (own || inParty) return;
            viewer.closeInventory();
            social.parties().requestJoin(viewer, p.id());
        });
    }
}
