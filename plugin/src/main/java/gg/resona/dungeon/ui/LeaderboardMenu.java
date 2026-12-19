package gg.resona.dungeon.ui;

import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.core.util.ItemBuilder;
import gg.resona.dungeon.data.LeaderboardRepo;
import gg.resona.dungeon.data.RiftProgress;
import gg.resona.dungeon.run.RiftManager;
import gg.resona.profile.PlayerSession;
import gg.resona.ui.menu.Button;
import gg.resona.ui.menu.Menu;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Season leaderboard ({@code menu.bg.rift_leaderboard}, 6 rows).
 * <pre>
 * row 0      sub-tabs: 1–6 classes, or 2–6 party sizes 1..5
 * rows 1–4   28 entries in columns 1–7 (10–16, 19–25, 28–34, 37–43)
 * row 5      45 back · 46 class board · 47 party board · 48 previous season · 49 my record · 50 next season · 53 guide
 * </pre>
 * Rows load asynchronously; the menu refreshes when they arrive if it is still open.
 */
public final class LeaderboardMenu extends Menu {

    /** Fallback tab order when the class module is absent. */
    static final List<String> CLASSES = List.of("vanguard", "seeker", "arcanist", "cantor", "lasher", "dancer");
    /** Tab slots in row 0 (4 is the centre ornament). */
    static final int[] CLASS_TAB_SLOTS = {1, 2, 3, 5, 6, 7};
    static final int[] ENTRY_SLOTS = {10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25, 28, 29, 30, 31, 32, 33, 34,
            37, 38, 39, 40, 41, 42, 43};

    private final RiftManager mgr;
    private final PlayerSession session;
    private final Runnable back;
    private final List<String> classes;
    private boolean partyMode;
    private String classId;
    private int party = 1;
    private int season;
    private List<LeaderboardRepo.Row> rows;
    private boolean failed;
    private long request;

    public LeaderboardMenu(Player viewer, PlayerSession session, RiftManager mgr, @Nullable Runnable back) {
        super(viewer, 6);
        this.mgr = mgr;
        this.session = session;
        this.back = back;
        this.classes = classTabs(mgr);
        String own = session.hasCharacter() ? session.classId() : classes.getFirst();
        this.classId = classes.contains(own) ? own : classes.getFirst();
        this.season = Math.max(1, mgr.season().index());
        this.party = Math.clamp(mgr.partyHook().members(viewer).size(), 1, 5);
    }

    /** Playable classes in design order (class module), else the built-in six. */
    private static List<String> classTabs(RiftManager mgr) {
        List<String> out = new java.util.ArrayList<>();
        mgr.plugin().services().find(gg.resona.clazz.ClassService.class)
                .ifPresent(c -> c.playable().forEach(d -> out.add(d.id())));
        return out.isEmpty() ? CLASSES : List.copyOf(out);
    }

    /** Starts the query and opens the menu (rows appear when the query completes). */
    public void show() {
        load();
        open();
    }

    @Override
    protected Component title() {
        return Menu.title(RiftIcons.background("menu.bg.rift_leaderboard"), Messages.get("dungeon.menu.board.title",
                Text.ph("season", season)));
    }

    private void load() {
        rows = null;
        failed = false;
        long id = ++request;
        int limit = Math.min(ENTRY_SLOTS.length, Math.max(1, mgr.config().boardSize()));
        CompletableFuture<List<LeaderboardRepo.Row>> f = partyMode
                ? mgr.repo().partyBoard(season, party, limit)
                : mgr.repo().classBoard(season, classId, limit);
        f.whenComplete((list, err) -> mgr.plugin().sync(() -> {
            if (id != request) return;
            if (err != null) {
                failed = true;
                mgr.plugin().getLogger().warning("Rift leaderboard query failed: " + err);
            } else {
                rows = list;
            }
            if (isOpen()) refresh();
        }));
    }

    private boolean isOpen() {
        return viewer.isOnline() && viewer.getOpenInventory().getTopInventory().getHolder() == this;
    }

    @Override
    protected void render() {
        // row 0: sub-tabs
        if (partyMode) {
            for (int n = 1; n <= 5; n++) {
                int size = n;
                boolean on = size == party;
                ItemStack icon = RiftIcons.base(on ? Material.LIME_DYE : Material.GRAY_DYE, "gui/rift/party_" + size, "gui/feature/party")
                        .amount(size)
                        .name(Messages.item(on ? "dungeon.menu.board.party_tab_on" : "dungeon.menu.board.party_tab", Text.ph("size", size)))
                        .glint(on).hideVanillaTooltip().menuItem().build();
                set(1 + n, Button.of(icon, ctx -> {
                    if (party == size) return;
                    party = size;
                    switched();
                }));
            }
        } else {
            for (int i = 0; i < classes.size() && i < CLASS_TAB_SLOTS.length; i++) {
                String id = classes.get(i);
                boolean on = id.equals(classId);
                ItemStack icon = RiftIcons.base(on ? Material.LIME_DYE : Material.GRAY_DYE, "gui/class/" + id)
                        .name(Messages.item(on ? "dungeon.menu.board.class_tab_on" : "dungeon.menu.board.class_tab",
                                Text.ph("class", mgr.className(id))))
                        .glint(on).hideVanillaTooltip().menuItem().build();
                set(CLASS_TAB_SLOTS[i], Button.of(icon, ctx -> {
                    if (classId.equals(id)) return;
                    classId = id;
                    switched();
                }));
            }
        }

        // entries
        if (failed) {
            set(22, Button.display(RiftIcons.nav("gui/slot_empty", Material.BARRIER, "dungeon.menu.board.failed")));
        } else if (rows == null) {
            set(22, Button.display(RiftIcons.nav("gui/slot_empty", Material.CLOCK, "dungeon.menu.board.loading")));
        } else if (rows.isEmpty()) {
            set(22, Button.display(RiftIcons.nav("gui/slot_empty", Material.PAPER, "dungeon.menu.board.empty")));
        } else {
            for (int i = 0; i < rows.size() && i < ENTRY_SLOTS.length; i++) set(ENTRY_SLOTS[i], Button.display(entry(rows.get(i))));
        }

        // row 5
        if (back != null) {
            set(45, Button.of(RiftIcons.nav("gui/back", Material.ARROW, "dungeon.menu.back"), ctx -> back.run()));
        } else {
            set(45, Button.of(RiftIcons.nav("gui/close", Material.BARRIER, "dungeon.menu.close"), ctx -> viewer.closeInventory()));
        }
        set(46, Button.of(modeIcon(false), ctx -> {
            if (!partyMode) return;
            partyMode = false;
            switched();
        }));
        set(47, Button.of(modeIcon(true), ctx -> {
            if (partyMode) return;
            partyMode = true;
            switched();
        }));
        if (season > 1) {
            set(48, Button.of(RiftIcons.nav("gui/arrow_prev", Material.ARROW, "dungeon.menu.board.prev_season",
                    Text.ph("season", season - 1)), ctx -> {
                season--;
                switched();
            }));
        }
        int current = Math.max(1, mgr.season().index());
        if (season < current) {
            set(50, Button.of(RiftIcons.nav("gui/arrow_next", Material.ARROW, "dungeon.menu.board.next_season",
                    Text.ph("season", season + 1)), ctx -> {
                season++;
                switched();
            }));
        }
        set(49, Button.display(mine()));
        set(53, Button.display(RiftIcons.base(Material.BOOK, "gui/info")
                .name(Messages.item("dungeon.menu.board.guide.name"))
                .lore(Messages.item("dungeon.menu.board.guide.l1"))
                .lore(Messages.item("dungeon.menu.board.guide.l2"))
                .lore(Messages.item("dungeon.menu.board.guide.l3", Text.ph("top", mgr.config().broadcastTop())))
                .hideVanillaTooltip().menuItem().build()));
    }

    /** Season changes alter the title, so they reopen; tab changes refresh in place. */
    private void switched() {
        viewer.playSound(viewer.getLocation(), Sound.UI_BUTTON_CLICK, 0.4f, 1.4f);
        LeaderboardMenu next = new LeaderboardMenu(viewer, session, mgr, back);
        next.partyMode = partyMode;
        next.classId = classId;
        next.party = party;
        next.season = season;
        next.show();
    }

    private ItemStack modeIcon(boolean party) {
        boolean on = party == partyMode;
        return RiftIcons.base(on ? Material.LIME_DYE : Material.GRAY_DYE, party ? "gui/feature/party" : "gui/feature/character")
                .name(Messages.item(party ? (on ? "dungeon.menu.board.mode_party_on" : "dungeon.menu.board.mode_party")
                        : (on ? "dungeon.menu.board.mode_class_on" : "dungeon.menu.board.mode_class")))
                .lore(Messages.item(party ? "dungeon.menu.board.mode_party_lore" : "dungeon.menu.board.mode_class_lore"))
                .glint(on).hideVanillaTooltip().menuItem().build();
    }

    private ItemStack entry(LeaderboardRepo.Row r) {
        String model = switch (r.rank()) {
            case 1 -> "gui/rift/rank_1";
            case 2 -> "gui/rift/rank_2";
            case 3 -> "gui/rift/rank_3";
            default -> "gui/rift/rank";
        };
        Material fallback = switch (r.rank()) {
            case 1 -> Material.GOLD_BLOCK;
            case 2 -> Material.IRON_BLOCK;
            case 3 -> Material.COPPER_BLOCK;
            default -> Material.PAPER;
        };
        boolean me = !partyMode && session.hasCharacter() && r.characterId() == session.character().id();
        Component theme = mgr.theme(r.theme()).map(t -> Text.mm(t.name()).color(Text.color(t.color())))
                .orElse(Component.text(r.theme()));
        ItemBuilder b = RiftIcons.base(fallback, model).amount(Math.clamp(r.rank(), 1, 64))
                .name(Messages.item(me ? "dungeon.menu.board.entry.name_me" : "dungeon.menu.board.entry.name",
                        Text.ph("rank", r.rank()), Text.ph("name", r.name())))
                .lore(Messages.item("dungeon.menu.board.entry.tier", Text.ph("tier", r.tier()), Text.ph("time", RiftGateMenu.clock(r.timeMillis()))))
                .lore(Messages.item("dungeon.menu.board.entry.theme", Text.ph("theme", theme)));
        if (partyMode) {
            StringBuilder classes = new StringBuilder();
            for (String c : r.classes().split(",")) {
                if (c.isBlank()) continue;
                if (!classes.isEmpty()) classes.append(", ");
                classes.append(mgr.className(c.trim()));
            }
            b.lore(Messages.item("dungeon.menu.board.entry.classes", Text.ph("classes", classes.toString())));
        } else {
            b.lore(Messages.item("dungeon.menu.board.entry.party", Text.ph("party", r.party())));
        }
        b.lore(Messages.item("dungeon.menu.board.entry.date", Text.ph("date", date(r.clearedAt()))));
        return b.glint(me).hideVanillaTooltip().menuItem().build();
    }

    private ItemStack mine() {
        ItemBuilder b = RiftIcons.base(Material.WRITABLE_BOOK, "gui/rift/record", "gui/feature/journal")
                .name(Messages.item("dungeon.menu.board.mine.name"));
        if (!session.hasCharacter()) return b.hideVanillaTooltip().menuItem().build();
        RiftProgress pr = mgr.peekProgress(session);
        if (pr.season == season && pr.seasonBestTier > 0) {
            b.lore(Messages.item("dungeon.menu.board.mine.best", Text.ph("tier", pr.seasonBestTier),
                    Text.ph("time", RiftGateMenu.clock(pr.seasonBestTimeMillis))));
        } else {
            b.lore(Messages.item("dungeon.menu.board.mine.none"));
        }
        if (rows != null && !partyMode) {
            for (LeaderboardRepo.Row r : rows) {
                if (r.characterId() == session.character().id()) {
                    b.lore(Messages.item("dungeon.menu.board.mine.rank", Text.ph("rank", r.rank())));
                    break;
                }
            }
        }
        b.lore(Messages.item("dungeon.menu.board.mine.keystone", Text.ph("keystone", mgr.keystone(session))));
        return b.hideVanillaTooltip().menuItem().build();
    }

    private String date(long millis) {
        java.time.ZonedDateTime t = java.time.Instant.ofEpochMilli(millis).atZone(mgr.config().seasonZone());
        return String.format("%d.%02d.%02d %02d:%02d", t.getYear(), t.getMonthValue(), t.getDayOfMonth(), t.getHour(), t.getMinute());
    }
}
