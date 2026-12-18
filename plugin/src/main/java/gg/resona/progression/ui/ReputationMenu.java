package gg.resona.progression.ui;

import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.core.util.Formats;
import gg.resona.economy.ShopService;
import gg.resona.item.model.ItemDef;
import gg.resona.profile.PlayerSession;
import gg.resona.progression.Progression;
import gg.resona.progression.reputation.FactionDef;
import gg.resona.progression.reputation.RankTable;
import gg.resona.progression.reputation.ReputationService;
import gg.resona.progression.title.TitleDef;
import gg.resona.ui.menu.Button;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Reputation (평판): one banner column per faction (columns 1, 4 and 7 of the background) — the faction emblem with its
 * standing on top, ranks 1-4 below it and ranks 5-8 in the next column (click a reached rank to claim its rewards).
 * A faction with a shop gets a shop button under its banner.
 */
public final class ReputationMenu extends ProgressionMenu {

    /** Banner columns drawn by {@code menu.bg.reputation}. */
    private static final int[] COLUMNS = {1, 4, 7};
    private static final int ROWS = COLUMNS.length;
    private final @Nullable String focus;
    private int page;

    public ReputationMenu(Player viewer, Progression pg, @Nullable String focus, @Nullable Runnable back) {
        super(viewer, pg, "menu.bg.reputation", back);
        this.focus = focus;
        List<FactionDef> all = pg.reputation().factions();
        for (int i = 0; i < all.size(); i++) if (all.get(i).id().equals(focus)) page = i / ROWS;
    }

    @Override
    protected Component heading() {
        FactionDef f = pg.reputation().faction(focus);
        return f == null ? Messages.get("progression.reputation.menu.title")
                : Messages.get("progression.reputation.menu.title_faction", Text.ph("faction", f.name()));
    }

    @Override
    protected void render(PlayerSession s) {
        ReputationService r = pg.reputation();
        List<FactionDef> all = r.factions();
        int pages = Math.max(1, (all.size() + ROWS - 1) / ROWS);
        page = Math.clamp(page, 0, pages - 1);
        for (int i = 0; i < ROWS; i++) {
            int idx = page * ROWS + i;
            if (idx >= all.size()) break;
            FactionDef f = all.get(idx);
            column(s, r, f, COLUMNS[i]);
            if (f.shop() != null) set(45 + COLUMNS[i], shopButton(s, f));
        }
        backButton();
        if (page > 0) set(47, Button.of(Ui.icon("gui/arrow_prev", Material.ARROW, Messages.item("progression.ui.prev_page"), List.of()), ctx -> {
            page--;
            refresh();
        }));
        set(53, Button.display(Ui.icon("gui/info", Material.BOOK, Messages.item("progression.reputation.menu.help_name"),
                Ui.lines("progression.reputation.menu.help"))));
        if (page < pages - 1) set(51, Button.of(Ui.icon("gui/arrow_next", Material.ARROW, Messages.item("progression.ui.next_page"), List.of()), ctx -> {
            page++;
            refresh();
        }));
    }

    private void column(PlayerSession s, ReputationService r, FactionDef f, int col) {
        RankTable t = f.table();
        int value = r.value(s, f);
        int rank = t.rank(value);
        int best = r.best(s, f);
        List<Component> lore = new ArrayList<>();
        lore.addAll(Ui.content(List.of(f.description().split("<newline>")), "muted"));
        lore.add(Component.empty());
        lore.add(Messages.item("progression.reputation.menu.rank", Text.ph("rank", f.rankName(rank)), Text.ph("step", rank), Text.ph("max", t.ranks())));
        lore.add(Messages.item("progression.reputation.menu.value", Text.ph("value", Formats.integer(value))));
        if (rank < t.ranks()) {
            lore.add(Messages.item("progression.reputation.menu.next", Text.ph("bar", Ui.bar(t.progress(value), 10)),
                    Text.ph("need", Formats.integer(t.toNext(value))), Text.ph("rank", f.rankName(rank + 1))));
        } else {
            lore.add(Messages.item("progression.reputation.menu.top"));
        }
        if (!f.kills().isEmpty()) {
            lore.add(Messages.item("progression.reputation.menu.kill_room", Text.ph("room", Formats.integer(r.killRoomToday(s, f))),
                    Text.ph("cap", Formats.integer(f.killDailyCap()))));
        }
        int claimable = r.claimable(s, f);
        if (claimable > 0) lore.add(Messages.item("progression.reputation.menu.claimable", Text.ph("count", claimable)));
        Component name = Text.item("<c:primary>" + Text.escape(f.name()) + "</c:primary>");
        set(col, Button.display(Ui.icon(f.icon(), Material.WHITE_BANNER, name, lore, f.id().equals(focus))));
        for (int k = 1; k <= Math.min(8, t.ranks()); k++) {
            int row = 1 + (k - 1) % 4;
            set(row * 9 + col + (k - 1) / 4, rankButton(s, r, f, k, rank, best));
        }
    }

    private Button rankButton(PlayerSession s, ReputationService r, FactionDef f, int k, int rank, int best) {
        boolean reached = k <= best;
        boolean current = k == rank;
        List<Component> lore = new ArrayList<>();
        lore.add(Messages.item("progression.reputation.menu.threshold", Text.ph("value", Formats.integer(f.table().threshold(k)))));
        String title = f.rankTitles().get(k);
        TitleDef td = title == null ? null : pg.titles().def(title);
        if (td != null) lore.add(Messages.item("progression.reputation.menu.rank_title", Text.ph("title", pg.titles().name(td))));
        List<FactionDef.ItemReward> rewards = f.rankRewards().get(k);
        boolean claimable = false;
        if (rewards != null) {
            lore.add(Component.empty());
            lore.add(Messages.item("progression.reputation.menu.rewards"));
            for (FactionDef.ItemReward it : rewards) {
                ItemDef d = pg.ctx().items == null ? null : pg.ctx().items.def(it.item()).orElse(null);
                String n = d == null ? it.item() : d.name();
                lore.add(Messages.item("progression.reputation.menu.reward_line", Text.ph("item", n), Text.ph("amount", it.amount())));
            }
            boolean claimed = r.claimed(s, f, k);
            claimable = reached && !claimed;
            lore.add(Messages.item(claimed ? "progression.reputation.menu.claimed" : claimable ? "progression.reputation.menu.claim_hint"
                    : "progression.reputation.menu.reward_locked"));
        }
        String state = current ? "current" : reached ? "reached" : "locked";
        Material mat = current ? Material.LIME_STAINED_GLASS_PANE : reached ? Material.GREEN_STAINED_GLASS_PANE : Material.GRAY_STAINED_GLASS_PANE;
        if (claimable) mat = Material.CHEST_MINECART;
        String palette = reached ? (current ? "success" : "text") : "dim";
        Component name = Text.item("<c:" + palette + ">" + k + ". " + Text.escape(f.rankName(k)) + "</c:" + palette + ">");
        var icon = Ui.icon("gui/reputation/rank_" + state, mat, name, lore, claimable);
        if (!claimable) return Button.display(icon);
        return Button.silent(icon, ctx -> {
            PlayerSession now = pg.ctx().session(viewer);
            if (now != null && r.claim(now, f, k)) viewer.playSound(viewer.getLocation(), Sound.ENTITY_ITEM_PICKUP, 0.8f, 1.0f);
            else deny();
            refresh();
        });
    }

    private Button shopButton(PlayerSession s, FactionDef f) {
        List<Component> lore = List.of(Messages.item("progression.reputation.menu.shop_lore", Text.ph("faction", f.name()),
                Text.ph("rank", f.rankName(pg.reputation().rank(s, f)))));
        return Button.of(Ui.icon("gui/feature/market", Material.EMERALD, Messages.item("progression.reputation.menu.shop", Text.ph("faction", f.name())), lore),
                ctx -> {
                    ShopService shops = pg.ctx().plugin.services().find(ShopService.class).orElse(null);
                    if (shops == null || !shops.open(viewer, f.shop())) {
                        deny();
                        Messages.send(viewer, "progression.reputation.shop_unavailable");
                    }
                });
    }
}
