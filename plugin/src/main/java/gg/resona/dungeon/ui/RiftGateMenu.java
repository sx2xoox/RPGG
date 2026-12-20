package gg.resona.dungeon.ui;

import gg.resona.core.balance.Balance;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.core.util.Formats;
import gg.resona.core.util.ItemBuilder;
import gg.resona.dungeon.RiftConfig;
import gg.resona.dungeon.content.ModifierDef;
import gg.resona.dungeon.content.ThemeDef;
import gg.resona.dungeon.data.RiftProgress;
import gg.resona.dungeon.layout.LayoutSpec;
import gg.resona.dungeon.logic.KeystoneRules;
import gg.resona.dungeon.logic.RiftScaling;
import gg.resona.dungeon.logic.RiftSeason;
import gg.resona.dungeon.run.RiftManager;
import gg.resona.profile.PlayerSession;
import gg.resona.ui.menu.Button;
import gg.resona.ui.menu.ClickContext;
import gg.resona.ui.menu.Menu;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * Rift gate ({@code menu.bg.rift}, 6 rows).
 * <pre>
 * row 0   2 modifier · 4 season · 6 modifier (3/5 when more than two)
 * row 1   10 −5 · 11 −1 · 13 tier · 15 +1 · 16 +5
 * row 2   18 random · 19–26 themes (26 = next page beyond eight)
 * row 3   29–33 party
 * row 4   38 my record · 42 leaderboard
 * row 5   45 close · 49 open · 53 guide
 * </pre>
 */
public final class RiftGateMenu extends Menu {

    static final int[] THEME_SLOTS = {19, 20, 21, 22, 23, 24, 25, 26};
    static final int[] PARTY_SLOTS = {29, 30, 31, 32, 33};

    private final RiftManager mgr;
    private final PlayerSession session;
    /** Reopens the screen this window came from (NPC dialogue); null = slot 45 closes. */
    private final Runnable back;
    private int tier;
    private String theme;
    private int themePage;

    public RiftGateMenu(Player viewer, PlayerSession session, RiftManager mgr) {
        this(viewer, session, mgr, null);
    }

    public RiftGateMenu(Player viewer, PlayerSession session, RiftManager mgr, Runnable back) {
        super(viewer, 6);
        this.mgr = mgr;
        this.session = session;
        this.back = back;
        this.tier = mgr.keystone(session);
        String last = mgr.peekProgress(session).lastTheme;
        this.theme = last != null && mgr.theme(last).isPresent() ? last : "";
    }

    @Override
    protected Component title() {
        return Menu.title(RiftIcons.background("menu.bg.rift"), Messages.get("dungeon.menu.gate.title"));
    }

    private boolean alive() {
        return session.hasCharacter() && viewer.isOnline() && session.player() == viewer;
    }

    @Override
    protected void render() {
        if (!alive()) return;
        RiftConfig c = mgr.config();
        int keystone = mgr.keystone(session);
        tier = Math.clamp(tier, KeystoneRules.MIN, Math.max(KeystoneRules.MIN, Math.min(keystone, c.keystoneCap())));

        // row 0: weekly modifiers and the season
        List<ModifierDef> mods = mgr.weeklyModifierDefs();
        int[] modSlots = mods.size() <= 2 ? new int[]{2, 6} : new int[]{2, 3, 5, 6};
        for (int i = 0; i < mods.size() && i < modSlots.length; i++) set(modSlots[i], Button.display(modifierIcon(mods.get(i))));
        if (mods.isEmpty()) set(2, Button.display(RiftIcons.nav("gui/slot_empty", Material.PAPER, "dungeon.menu.gate.no_modifiers")));
        set(4, Button.display(seasonIcon()));

        // row 1: tier
        tierButton(10, -5, keystone);
        tierButton(11, -1, keystone);
        set(13, Button.display(tierIcon(keystone)));
        tierButton(15, 1, keystone);
        tierButton(16, 5, keystone);

        // row 2: themes
        set(18, Button.of(randomIcon(), ctx -> pickTheme("")));
        List<ThemeDef> themes = new ArrayList<>(mgr.themes());
        int per = themes.size() <= THEME_SLOTS.length ? THEME_SLOTS.length : THEME_SLOTS.length - 1;
        int pages = Math.max(1, (themes.size() + per - 1) / per);
        themePage = Math.floorMod(themePage, pages);
        for (int i = 0; i < per; i++) {
            int idx = themePage * per + i;
            if (idx >= themes.size()) break;
            ThemeDef t = themes.get(idx);
            set(THEME_SLOTS[i], Button.of(themeIcon(t), ctx -> pickTheme(t.id())));
        }
        if (pages > 1) {
            set(26, Button.of(RiftIcons.nav("gui/arrow_next", Material.ARROW, "dungeon.menu.gate.theme_page",
                    Text.ph("page", themePage + 1), Text.ph("pages", pages)), ctx -> {
                themePage++;
                click();
                refresh();
            }));
        }

        // row 3: party
        Collection<Player> party = mgr.partyHook().members(viewer);
        List<Player> list = new ArrayList<>();
        list.add(viewer);
        for (Player p : party) if (p != viewer && list.size() < PARTY_SLOTS.length) list.add(p);
        for (int i = 0; i < list.size(); i++) set(PARTY_SLOTS[i], Button.display(memberIcon(list.get(i))));

        // row 4
        set(38, Button.display(recordIcon(keystone)));
        set(42, Button.of(RiftIcons.base(Material.GOLDEN_HELMET, "gui/rift/leaderboard", "gui/feature/season")
                .name(Messages.item("dungeon.menu.gate.board.name"))
                .lore(Messages.item("dungeon.menu.gate.board.lore"))
                .hideVanillaTooltip().menuItem().build(), ctx -> new LeaderboardMenu(viewer, session, mgr, this::reopen).show()));

        // row 5
        if (back == null) {
            set(45, Button.of(RiftIcons.nav("gui/close", Material.BARRIER, "dungeon.menu.close"), ctx -> viewer.closeInventory()));
        } else {
            set(45, Button.of(RiftIcons.nav("gui/back", Material.ARROW, "dungeon.menu.back"), ctx -> {
                viewer.closeInventory();
                back.run();
            }));
        }
        set(49, Button.of(startIcon(), this::start));
        set(53, Button.display(guideIcon()));
    }

    private void reopen() {
        RiftGateMenu next = new RiftGateMenu(viewer, session, mgr, back);
        next.tier = tier;
        next.theme = theme;
        next.themePage = themePage;
        next.open();
    }

    private void click() {
        gg.resona.ui.menu.MenuService.ownSound();
        viewer.playSound(viewer.getLocation(), Sound.UI_BUTTON_CLICK, 0.4f, 1.4f);
    }

    private void pickTheme(String id) {
        theme = id;
        click();
        refresh();
    }

    private void tierButton(int slot, int delta, int keystone) {
        int target = Math.clamp(tier + delta, KeystoneRules.MIN, Math.max(KeystoneRules.MIN, Math.min(keystone, mgr.config().keystoneCap())));
        boolean up = delta > 0;
        String model = up ? "gui/arrow_up" : "gui/arrow_down";
        if (target == tier) {
            set(slot, Button.display(RiftIcons.base(Material.GRAY_DYE, model + "_disabled")
                    .name(Messages.item(up ? "dungeon.menu.gate.tier_max" : "dungeon.menu.gate.tier_min"))
                    .hideVanillaTooltip().menuItem().build()));
            return;
        }
        ItemStack icon = RiftIcons.base(up ? Material.LIME_DYE : Material.RED_DYE, model)
                .amount(Math.abs(delta))
                .name(Messages.item(up ? "dungeon.menu.gate.tier_up" : "dungeon.menu.gate.tier_down",
                        Text.ph("delta", Math.abs(delta)), Text.ph("tier", target)))
                .hideVanillaTooltip().menuItem().build();
        set(slot, Button.of(icon, ctx -> {
            tier = target;
            click();
            refresh();
        }));
    }

    private void start(ClickContext ctx) {
        if (mgr.busy(viewer)) {
            Messages.send(viewer, "dungeon.gate.busy");
            return;
        }
        if (mgr.open(viewer, theme.isEmpty() ? null : theme, tier, false) == RiftManager.OpenResult.OPENED) {
            viewer.closeInventory();
            viewer.playSound(viewer.getLocation(), Sound.BLOCK_END_PORTAL_FRAME_FILL, 0.8f, 0.7f);
        } else {
            viewer.playSound(viewer.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 0.6f, 0.6f);
        }
    }

    // ------------------------------------------------------------------ icons

    private ItemStack modifierIcon(ModifierDef m) {
        Material fallback = Material.matchMaterial(m.fallback());
        ItemBuilder b = RiftIcons.base(fallback == null || !fallback.isItem() ? Material.PAPER : fallback, m.icon())
                .name(Messages.item("dungeon.menu.gate.modifier.name", Text.ph("name", Text.mm(m.name()).color(Text.color(m.color())))));
        for (String line : m.description()) b.lore(Text.item(line));
        b.blankLine();
        b.lore(Messages.item("dungeon.menu.gate.modifier.weekly"));
        return b.hideVanillaTooltip().menuItem().build();
    }

    private ItemStack seasonIcon() {
        RiftSeason s = mgr.season();
        long left = s.remainingMillis(System.currentTimeMillis()) / 1000;
        return RiftIcons.base(Material.CLOCK, "gui/rift/season", "gui/feature/season")
                .name(Messages.item("dungeon.menu.gate.season.name", Text.ph("season", s.index())))
                .lore(Messages.item("dungeon.menu.gate.season.reset", Text.ph("time", Formats.duration(left))))
                .lore(Messages.item("dungeon.menu.gate.season.lore"))
                .hideVanillaTooltip().menuItem().build();
    }

    private ItemStack tierIcon(int keystone) {
        RiftConfig c = mgr.config();
        int n = Math.max(1, mgr.partyHook().members(viewer).size());
        double hp = RiftScaling.health(tier, n, c.healthPerMember(), 1);
        double dmg = RiftScaling.damage(tier, 1);
        int ilvl = RiftScaling.rewardItemLevel(session.level(), tier, c.ascendThreshold(), c.maxItemLevel());
        boolean ascended = ilvl > Balance.MAX_LEVEL;
        ItemBuilder b = RiftIcons.base(Material.ECHO_SHARD, "gui/rift/keystone")
                .amount(Math.clamp(tier, 1, 99))
                .name(Messages.item("dungeon.menu.gate.tier.name", Text.ph("tier", tier)))
                .lore(Messages.item("dungeon.menu.gate.tier.keystone", Text.ph("keystone", keystone)))
                .blankLine()
                .lore(Messages.item("dungeon.menu.gate.tier.health", Text.ph("value", Formats.percent(hp))))
                .lore(Messages.item("dungeon.menu.gate.tier.damage", Text.ph("value", Formats.percent(dmg))))
                .lore(Messages.item(ascended ? "dungeon.menu.gate.tier.ilvl_ascended" : "dungeon.menu.gate.tier.ilvl", Text.ph("ilvl", ilvl)))
                .lore(Messages.item("dungeon.menu.gate.tier.crystals", Text.ph("icon", RiftIcons.glyph("icon.currency.rift_crystal", "dungeon.menu.crystal_fallback")),
                        Text.ph("amount", Formats.integer(RiftScaling.crystals(tier, c.crystalsBase(), c.crystalsPerTier(), true)))));
        if (!ascended && session.level() >= Balance.MAX_LEVEL) {
            b.lore(Messages.item("dungeon.menu.gate.tier.ascend_hint", Text.ph("tier", c.ascendThreshold() + 1)));
        }
        b.blankLine().lore(Messages.item("dungeon.menu.gate.tier.hint"));
        return b.glint(tier == keystone).hideVanillaTooltip().menuItem().build();
    }

    private ItemStack randomIcon() {
        boolean on = theme.isEmpty();
        return RiftIcons.base(Material.ENDER_EYE, "gui/rift/theme/random")
                .name(Messages.item(on ? "dungeon.menu.gate.random.name_on" : "dungeon.menu.gate.random.name"))
                .lore(Messages.item("dungeon.menu.gate.random.lore"))
                .blankLine()
                .lore(Messages.item(on ? "dungeon.menu.gate.theme.selected" : "dungeon.menu.gate.theme.click"))
                .glint(on).hideVanillaTooltip().menuItem().build();
    }

    private ItemStack themeIcon(ThemeDef t) {
        boolean on = t.id().equals(theme);
        Component name = Text.mm(t.name()).color(Text.color(t.color()));
        ItemBuilder b = RiftIcons.theme(t)
                .name(Messages.item(on ? "dungeon.menu.gate.theme.name_on" : "dungeon.menu.gate.theme.name", Text.ph("theme", name)));
        for (String line : t.description()) b.lore(Text.item(line));
        b.blankLine();
        b.lore(Messages.item("dungeon.menu.gate.theme.guardians", Text.ph("count", t.guardians().size())));
        b.lore(Messages.item(on ? "dungeon.menu.gate.theme.selected" : "dungeon.menu.gate.theme.click"));
        return b.glint(on).hideVanillaTooltip().menuItem().build();
    }

    private ItemStack memberIcon(Player p) {
        PlayerSession s = mgr.plugin().sessions().active(p);
        double r = mgr.config().gateRadius();
        boolean near = p == viewer || p.getWorld() == viewer.getWorld() && p.getLocation().distanceSquared(viewer.getLocation()) <= r * r;
        boolean busy = mgr.busy(p);
        String classId = s != null && s.hasCharacter() ? s.classId() : "";
        ItemBuilder b = RiftIcons.base(Material.PLAYER_HEAD, "gui/class/" + classId)
                .name(Messages.item("dungeon.menu.gate.member.name", Text.ph("name", p.getName())));
        if (s != null && s.hasCharacter()) {
            b.lore(Messages.item("dungeon.menu.gate.member.info", Text.ph("level", s.level()), Text.ph("class", mgr.className(classId))));
            b.lore(Messages.item("dungeon.menu.gate.member.keystone", Text.ph("keystone", mgr.keystone(s))));
        }
        b.lore(Messages.item(busy ? "dungeon.menu.gate.member.busy" : near ? "dungeon.menu.gate.member.ready" : "dungeon.menu.gate.member.far",
                Text.ph("radius", (int) r)));
        return b.hideVanillaTooltip().menuItem().build();
    }

    private ItemStack recordIcon(int keystone) {
        RiftProgress pr = mgr.peekProgress(session);
        RiftSeason s = mgr.season();
        ItemBuilder b = RiftIcons.base(Material.WRITABLE_BOOK, "gui/rift/record", "gui/feature/journal")
                .name(Messages.item("dungeon.menu.gate.record.name"))
                .lore(Messages.item("dungeon.menu.gate.record.keystone", Text.ph("keystone", keystone)))
                .lore(Messages.item("dungeon.menu.gate.record.clears", Text.ph("clears", pr.clears), Text.ph("timed", pr.timedClears)));
        if (pr.bestTier > 0) {
            b.lore(Messages.item("dungeon.menu.gate.record.best", Text.ph("tier", pr.bestTier), Text.ph("time", clock(pr.bestTimeMillis))));
        }
        if (pr.season == s.index() && pr.seasonBestTier > 0) {
            b.lore(Messages.item("dungeon.menu.gate.record.season", Text.ph("tier", pr.seasonBestTier),
                    Text.ph("time", clock(pr.seasonBestTimeMillis))));
        } else {
            b.lore(Messages.item("dungeon.menu.gate.record.season_none"));
        }
        return b.hideVanillaTooltip().menuItem().build();
    }

    private ItemStack startIcon() {
        RiftConfig c = mgr.config();
        LayoutSpec spec = c.layout();
        int fight = spec.combatRooms() + spec.corridors() + (spec.elite() ? 1 : 0) + 1;
        int limit = RiftScaling.timeLimitSeconds(c.timeBase(), c.timePerRoom(), fight);
        Component themeName = theme.isEmpty() ? Messages.get("dungeon.menu.gate.random.short")
                : mgr.theme(theme).map(t -> Text.mm(t.name()).color(Text.color(t.color()))).orElse(Component.text(theme));
        int members = Math.max(1, mgr.partyHook().members(viewer).size());
        boolean leader = mgr.partyHook().canOpen(viewer);
        ItemBuilder b = RiftIcons.base(Material.END_CRYSTAL, "gui/rift/start", "gui/confirm")
                .name(Messages.item("dungeon.menu.gate.start.name"))
                .lore(Messages.item("dungeon.menu.gate.start.theme", Text.ph("theme", themeName)))
                .lore(Messages.item("dungeon.menu.gate.start.tier", Text.ph("tier", tier)))
                .lore(Messages.item("dungeon.menu.gate.start.party", Text.ph("count", members)))
                .lore(Messages.item("dungeon.menu.gate.start.limit", Text.ph("time", clock(limit * 1000L))))
                .blankLine()
                .lore(Messages.item(leader ? "dungeon.menu.gate.start.click" : "dungeon.menu.gate.start.leader_only"));
        return b.glint(leader).hideVanillaTooltip().menuItem().build();
    }

    private ItemStack guideIcon() {
        RiftConfig c = mgr.config();
        return RiftIcons.base(Material.BOOK, "gui/info")
                .name(Messages.item("dungeon.menu.gate.guide.name"))
                .lore(Messages.item("dungeon.menu.gate.guide.l1"))
                .lore(Messages.item("dungeon.menu.gate.guide.l2"))
                .lore(Messages.item("dungeon.menu.gate.guide.l3", Text.ph("seconds", c.deathPenalty())))
                .lore(Messages.item("dungeon.menu.gate.guide.l4"))
                .lore(Messages.item("dungeon.menu.gate.guide.l5", Text.ph("minutes", Math.max(1, c.disconnectGrace() / 60))))
                .lore(Messages.item("dungeon.menu.gate.guide.l6"))
                .hideVanillaTooltip().menuItem().build();
    }

    static String clock(long millis) {
        long s = Math.max(0, millis) / 1000;
        return String.format("%d:%02d", s / 60, s % 60);
    }
}
