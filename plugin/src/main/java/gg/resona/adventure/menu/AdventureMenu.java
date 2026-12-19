package gg.resona.adventure.menu;

import gg.resona.adventure.Adv;
import gg.resona.adventure.data.AdventureAccount;
import gg.resona.adventure.data.AdventureData;
import gg.resona.adventure.event.ActiveEvent;
import gg.resona.adventure.event.EventDirector;
import gg.resona.adventure.fx.Displays;
import gg.resona.adventure.logic.Bearing;
import gg.resona.adventure.model.EventType;
import gg.resona.adventure.model.PuzzleDef;
import gg.resona.adventure.model.TreasureMapDef;
import gg.resona.adventure.model.VariantDef;
import gg.resona.core.text.Glyphs;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.core.util.Formats;
import gg.resona.core.util.ItemBuilder;
import gg.resona.mob.model.MobDef;
import gg.resona.profile.PlayerSession;
import gg.resona.ui.menu.Button;
import gg.resona.ui.menu.Menu;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * 모험 수첩: four tabs on the catalog background {@code menu.bg.adventure} (tab column 0, entry grid columns 2-8).
 * Events (running nearby + record by type), treasure maps, puzzles, monster variants. Unfound entries show as
 * "아직 모른다" with only the zone, so the journal hints without spoiling.
 */
public final class AdventureMenu extends Menu {

    public enum Tab {
        EVENTS, TREASURE, PUZZLES, VARIANTS;

        String id() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    private static final int[] TAB_SLOTS = {0, 9, 18, 27};
    private static final int[] GRID = grid();
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy.MM.dd");

    private static int[] grid() {
        int[] out = new int[35];
        int n = 0;
        for (int r = 0; r < 5; r++) for (int c = 2; c < 9; c++) out[n++] = r * 9 + c;
        return out;
    }

    private final Adv adv;
    private final EventDirector events;
    private Tab tab;
    private int page;

    public AdventureMenu(Player viewer, Adv adv, EventDirector events, Tab tab) {
        super(viewer, 6);
        this.adv = adv;
        this.events = events;
        this.tab = tab;
    }

    @Override
    protected Component title() {
        String bg = Glyphs.has("menu.bg.adventure") ? "menu.bg.adventure" : "menu.bg.generic_6";
        return Menu.title(bg, Messages.get("adventure.menu.title." + tab.id()));
    }

    private static ItemStack icon(String model, Material fallback, Component name, List<Component> lore, boolean glint) {
        boolean has = Displays.hasModel(model);
        ItemBuilder b = ItemBuilder.of(has ? Material.PAPER : fallback).name(name).hideVanillaTooltip().menuItem();
        if (lore != null && !lore.isEmpty()) b.lore(lore);
        if (has) b.model(model);
        if (glint) b.glint(true);
        return b.build();
    }

    private static List<Component> lines(String key, net.kyori.adventure.text.minimessage.tag.resolver.TagResolver... r) {
        List<Component> out = new ArrayList<>();
        for (String l : Messages.raw(key).split("<newline>")) out.add(Text.item(l, r));
        return out;
    }

    private String date(long ms) {
        return DATE.format(Instant.ofEpochMilli(ms).atZone(adv.config.zone()));
    }

    private Component zoneName(String zone) {
        return adv.zones().zone(zone).map(z -> adv.zones().displayName(z)).orElse(Component.text(zone));
    }

    @Override
    protected void render() {
        PlayerSession s = adv.session(viewer);
        if (s == null) {
            adv.plugin.sync(viewer::closeInventory);
            return;
        }
        for (Tab t : Tab.values()) {
            boolean on = t == tab;
            Material mat = switch (t) {
                case EVENTS -> Material.BELL;
                case TREASURE -> Material.FILLED_MAP;
                case PUZZLES -> Material.NOTE_BLOCK;
                case VARIANTS -> Material.SPYGLASS;
            };
            set(TAB_SLOTS[t.ordinal()], Button.of(icon("gui/adventure/tab_" + t.id() + (on ? "_on" : ""), mat,
                    Messages.item("adventure.menu.tab." + t.id()), lines("adventure.menu.tab_help." + t.id()), on), ctx -> {
                if (tab == t) return;
                tab = t;
                page = 0;
                gg.resona.ui.menu.MenuService.ownSound();
                viewer.playSound(viewer.getLocation(), Sound.UI_BUTTON_CLICK, 0.5f, 1.2f);
                reopen();
            }));
        }
        List<Button> entries = switch (tab) {
            case EVENTS -> events(s);
            case TREASURE -> treasure(s);
            case PUZZLES -> puzzles(s);
            case VARIANTS -> variants(s);
        };
        int pages = Math.max(1, (entries.size() + GRID.length - 1) / GRID.length);
        page = Math.clamp(page, 0, pages - 1);
        for (int i = 0; i < GRID.length; i++) {
            int idx = page * GRID.length + i;
            if (idx < entries.size()) set(GRID[i], entries.get(idx));
        }
        set(45, Button.of(icon("gui/close", Material.BARRIER, Messages.item("adventure.menu.close"), List.of(), false),
                ctx -> viewer.closeInventory()));
        if (page > 0) set(48, Button.of(icon("gui/arrow_prev", Material.ARROW, Messages.item("adventure.menu.prev"), List.of(), false), ctx -> {
            page--;
            refresh();
        }));
        // always shown (as in the social menus), so the painted page slot between the arrows is never an empty box
        set(49, Button.display(icon("gui/page", Material.BOOK, Messages.item("adventure.menu.page",
                Text.ph("page", page + 1), Text.ph("pages", pages)), List.of(), false)));
        if (page < pages - 1) set(50, Button.of(icon("gui/arrow_next", Material.ARROW, Messages.item("adventure.menu.next"), List.of(), false), ctx -> {
            page++;
            refresh();
        }));
        set(53, Button.display(icon("gui/adventure/journal", Material.WRITABLE_BOOK, Messages.item("adventure.menu.summary.name"), summary(s), false)));
    }

    private void reopen() {
        new AdventureMenu(viewer, adv, events, tab).open();
    }

    private List<Component> summary(PlayerSession s) {
        AdventureData d = adv.data(s);
        AdventureAccount a = adv.account(s);
        int won = d.won.values().stream().mapToInt(Integer::intValue).sum();
        int solved = (int) d.puzzles.values().stream().filter(r -> r.firstAt > 0).count();
        List<Component> out = new ArrayList<>();
        out.add(Messages.item("adventure.menu.summary.events", Text.ph("won", won)));
        out.add(Messages.item("adventure.menu.summary.treasure", Text.ph("count", d.treasures)));
        out.add(Messages.item("adventure.menu.summary.puzzles", Text.ph("solved", solved), Text.ph("total", adv.puzzles.size())));
        out.add(Messages.item("adventure.menu.summary.variants", Text.ph("found", a.variants.size()), Text.ph("total", adv.variants.size())));
        out.add(Messages.item("adventure.menu.summary.merchants", Text.ph("met", d.merchants.size())));
        return out;
    }

    // ------------------------------------------------------------------ events

    private List<Button> events(PlayerSession s) {
        List<Button> out = new ArrayList<>();
        AdventureData d = adv.data(s);
        long now = System.currentTimeMillis();
        List<ActiveEvent> near = new ArrayList<>(events.near(viewer, adv.config.announceRadius() * 2));
        Location me = viewer.getLocation();
        near.sort(Comparator.comparingDouble(e -> e.markerLocation().distanceSquared(me)));
        for (ActiveEvent e : near) {
            Location l = e.markerLocation();
            double dx = l.getX() - me.getX(), dz = l.getZ() - me.getZ();
            String dir = Bearing.point(dx, dz);
            List<Component> lore = new ArrayList<>();
            lore.add(Messages.item("adventure.menu.event.zone", Text.ph("zone", e.zoneName())));
            lore.add(Messages.item("adventure.menu.event.status", Text.ph("status", e.statusLine())));
            lore.add(Messages.item("adventure.menu.event.where", Text.ph("dir", Messages.get("adventure.dir." + dir)),
                    Text.ph("distance", (int) Math.round(Math.hypot(dx, dz)))));
            lore.add(Messages.item("adventure.menu.event.left", Text.ph("time", Formats.duration(e.secondsLeft(now)))));
            out.add(Button.display(icon("gui/adventure/event_" + e.def.type().id(), material(e.def.type()),
                    Messages.item("adventure.menu.event.running", Text.ph("event", e.title())), lore, true)));
        }
        for (EventType t : EventType.values()) {
            int joined = d.joined.getOrDefault(t.id(), 0), won = d.won.getOrDefault(t.id(), 0);
            List<Component> lore = new ArrayList<>(lines("adventure.menu.event.about." + t.id()));
            lore.add(Component.empty());
            if (t == EventType.WANDERING_MERCHANT) {
                lore.add(Messages.item("adventure.menu.event.met", Text.ph("met", d.merchants.size()),
                        Text.ph("total", adv.events.all().stream().filter(w -> w.type() == EventType.WANDERING_MERCHANT).count())));
            } else {
                lore.add(Messages.item("adventure.menu.event.record", Text.ph("joined", joined), Text.ph("won", won)));
            }
            out.add(Button.display(icon("gui/adventure/event_" + t.id(), material(t),
                    Messages.item("adventure.menu.event.type", Text.ph("event", Messages.get("adventure.event.type." + t.id()))), lore, false)));
        }
        return out;
    }

    private static Material material(EventType t) {
        return switch (t) {
            case SHARD_FALL -> Material.AMETHYST_SHARD;
            case DISCORD_INVASION -> Material.ENDER_EYE;
            case CARAVAN_ESCORT -> Material.CHEST_MINECART;
            case RARE_MONSTER -> Material.WITHER_SKELETON_SKULL;
            case WANDERING_MERCHANT -> Material.EMERALD;
        };
    }

    // ------------------------------------------------------------------ treasure

    private List<Button> treasure(PlayerSession s) {
        List<Button> out = new ArrayList<>();
        AdventureData d = adv.data(s);
        List<TreasureMapDef> maps = new ArrayList<>(adv.maps.all());
        maps.sort(Comparator.comparingInt(TreasureMapDef::levelMin).thenComparing(TreasureMapDef::id));
        for (TreasureMapDef m : maps) {
            boolean dug = d.treasureMaps.contains(m.id());
            List<Component> lore = new ArrayList<>();
            lore.add(Messages.item("adventure.menu.treasure.zone", Text.ph("zone", zoneName(m.zone())),
                    Text.ph("min", m.levelMin()), Text.ph("max", m.levelMax())));
            lore.add(Messages.item(dug ? "adventure.menu.treasure.dug" : "adventure.menu.treasure.not_dug"));
            Component name = dug ? adv.items().def(m.item()).map(i -> Text.item("<c:gold>" + Text.escape(Text.plain(Text.mm(i.name()))) + "</c:gold>"))
                    .orElse(Component.text(m.id())) : Messages.item("adventure.menu.unknown");
            String model = adv.items().def(m.item()).map(i -> i.model()).orElse("gui/adventure/unknown");
            out.add(Button.display(icon(dug ? model : "gui/adventure/unknown", dug ? Material.FILLED_MAP : Material.GRAY_DYE, name, lore, false)));
        }
        List<Component> how = new ArrayList<>(lines("adventure.menu.treasure.how"));
        how.add(Component.empty());
        how.add(Messages.item("adventure.menu.treasure.count", Text.ph("count", d.treasures), Text.ph("chains", d.chains)));
        out.addFirst(Button.display(icon("gui/adventure/treasure_help", Material.MAP, Messages.item("adventure.menu.treasure.how_name"), how, false)));
        return out;
    }

    // ------------------------------------------------------------------ puzzles

    private List<Button> puzzles(PlayerSession s) {
        List<Button> out = new ArrayList<>();
        AdventureData d = adv.data(s);
        List<PuzzleDef> list = new ArrayList<>(adv.puzzles.all());
        list.sort(Comparator.comparing(PuzzleDef::zone).thenComparing(PuzzleDef::id));
        for (PuzzleDef p : list) {
            AdventureData.PuzzleRecord r = d.puzzles.get(p.id());
            boolean solved = r != null && r.firstAt > 0;
            List<Component> lore = new ArrayList<>();
            lore.add(Messages.item("adventure.menu.puzzle.zone", Text.ph("zone", zoneName(p.zone()))));
            lore.add(Messages.item("adventure.menu.puzzle.kind", Text.ph("kind", Messages.get("adventure.puzzle.type." + p.type().id()))));
            if (solved) {
                lore.add(Messages.item("adventure.menu.puzzle.first", Text.ph("date", date(r.firstAt))));
                lore.add(Messages.item("adventure.menu.puzzle.solves", Text.ph("count", r.solves)));
                if (r.clean) lore.add(Messages.item("adventure.menu.puzzle.clean"));
            } else {
                lore.add(Messages.item("adventure.menu.puzzle.unsolved"));
            }
            Component name = solved ? Text.item("<c:primary>" + Text.escape(Text.plain(Text.mm(p.name()))) + "</c:primary>")
                    : Messages.item("adventure.menu.unknown");
            out.add(Button.display(icon(solved ? "gui/adventure/puzzle_" + p.type().id() : "gui/adventure/unknown",
                    solved ? Material.NOTE_BLOCK : Material.GRAY_DYE, name, lore, solved && r.clean)));
        }
        return out;
    }

    // ------------------------------------------------------------------ variants

    private List<Button> variants(PlayerSession s) {
        List<Button> out = new ArrayList<>();
        AdventureAccount a = adv.account(s);
        List<VariantDef> list = new ArrayList<>(adv.variants.all());
        list.sort(Comparator.comparing(VariantDef::base).thenComparing(VariantDef::id));
        for (VariantDef v : list) {
            MobDef def = adv.mobs().def(v.id()).orElse(null);
            MobDef base = adv.mobs().def(v.base()).orElse(null);
            Long first = a.variants.get(v.id());
            List<Component> lore = new ArrayList<>();
            Component baseName = base == null ? Component.text(v.base()) : Text.mm(base.name());
            lore.add(Messages.item("adventure.menu.variant.base", Text.ph("base", baseName)));
            lore.add(Messages.item("adventure.menu.variant.kind." + v.kind().name().toLowerCase(java.util.Locale.ROOT)));
            if (first != null) {
                lore.add(Messages.item("adventure.menu.variant.first", Text.ph("date", date(first))));
                lore.add(Messages.item("adventure.menu.variant.kills", Text.ph("count", a.variantKills.getOrDefault(v.id(), 0))));
                if (def != null && !def.lore().isEmpty()) {
                    lore.add(Component.empty());
                    for (String l : def.lore()) lore.add(Text.item("<c:muted>" + l + "</c:muted>"));
                }
            } else {
                lore.add(Messages.item("adventure.menu.variant.unseen"));
            }
            Component name = first != null && def != null ? Text.item("<c:epic>" + Text.escape(Text.plain(Text.mm(def.name()))) + "</c:epic>")
                    : Messages.item("adventure.menu.unknown");
            String model = "gui/adventure/variant_" + v.kind().name().toLowerCase(java.util.Locale.ROOT);
            out.add(Button.display(icon(first != null ? model : "gui/adventure/unknown", first != null ? Material.SPYGLASS : Material.GRAY_DYE,
                    name, lore, false)));
        }
        return out;
    }
}
