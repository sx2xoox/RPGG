package gg.resona.zone.menu;

import gg.resona.core.text.Glyphs;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Space;
import gg.resona.core.text.Text;
import gg.resona.core.util.Formats;
import gg.resona.core.util.ItemBuilder;
import gg.resona.profile.PlayerSession;
import gg.resona.zone.WaystoneService;
import gg.resona.zone.ZoneService;
import gg.resona.zone.logic.Compass;
import gg.resona.zone.model.WaystoneDef;
import gg.resona.zone.model.ZoneDef;
import gg.resona.ui.menu.Button;
import gg.resona.ui.menu.Menu;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Travel menu of the waystones.
 * <ul>
 *   <li>Map view ({@code menu.bg.waystones}): every waystone with a {@code map_slot} sits on its socket of the painted
 *       world map. 45 back/close, 49 summary, 53 list view.</li>
 *   <li>List view ({@code menu.bg.generic_6}): one row per zone (header in column 0, waystones in 1–8), five zones a
 *       page. 45 map view, 48/50 pages, 49 summary.</li>
 * </ul>
 * Left-click an open waystone to start the travel channel.
 */
public final class WaystoneMenu extends Menu {

    private final PlayerSession session;
    private final WaystoneService waystones;
    private final ZoneService zones;
    private final String from;
    private final Runnable back;
    private boolean list;
    private int page;

    /**
     * @param from waystone the player stands at, or null for remote travel
     * @param back what the back button returns to, or null to show a close button
     */
    public WaystoneMenu(Player viewer, PlayerSession session, WaystoneService waystones, ZoneService zones,
                        @Nullable String from, @Nullable Runnable back) {
        super(viewer, 6);
        this.session = session;
        this.waystones = waystones;
        this.zones = zones;
        this.from = from;
        this.back = back;
    }

    @Override
    protected Component title() {
        Component text = Messages.get(list ? "zone.menu.title_list" : "zone.menu.title");
        return Menu.title(list ? "menu.bg.generic_6" : "menu.bg.waystones", text);
    }

    private boolean alive() {
        return session.hasCharacter() && viewer.isOnline() && session.player() == viewer;
    }

    @Override
    protected void render() {
        if (!alive()) return;
        if (list) renderList();
        else renderMap();
        set(49, Button.display(summary()));
    }

    private void renderMap() {
        for (WaystoneDef d : waystones.waystones()) {
            int slot = d.mapSlot();
            if (slot < 0 || slot >= 45) continue;
            set(slot, Button.of(icon(d), ctx -> click(d)));
        }
        if (back != null) {
            set(45, Button.of(nav("gui/back", Material.ARROW, "zone.menu.back"), ctx -> {
                viewer.closeInventory();
                back.run();
            }));
        } else {
            set(45, Button.of(nav("gui/close", Material.BARRIER, "zone.menu.close"), ctx -> viewer.closeInventory()));
        }
        // list bars, not the help "i": this button switches to the by-zone list view (uiux critique 3)
        ItemStack listIcon = ItemBuilder.of(PackModels.has("gui/sort") ? Material.PAPER : Material.BOOK)
                .model(PackModels.has("gui/sort") ? "gui/sort" : null)
                .name(Messages.item("zone.menu.list.name"))
                .lore(Messages.item("zone.menu.list.lore"))
                .hideVanillaTooltip().menuItem().build();
        set(53, Button.of(listIcon, ctx -> {
            list = true;
            page = 0;
            reopen();
        }));
    }

    /** Zones that own at least one waystone, in content order. */
    private Map<String, List<WaystoneDef>> byZone() {
        Map<String, List<WaystoneDef>> out = new LinkedHashMap<>();
        for (ZoneDef z : zones.zones()) out.put(z.id(), new ArrayList<>());
        for (WaystoneDef d : waystones.waystones()) {
            String zid = zones.canonical(d.zone());
            out.computeIfAbsent(zid == null ? d.zone() : zid, k -> new ArrayList<>()).add(d);
        }
        out.values().removeIf(List::isEmpty);
        return out;
    }

    private void renderList() {
        List<Map.Entry<String, List<WaystoneDef>>> rows = new ArrayList<>(byZone().entrySet());
        int pages = Math.max(1, (rows.size() + 4) / 5);
        page = Math.clamp(page, 0, pages - 1);
        for (int r = 0; r < 5; r++) {
            int i = page * 5 + r;
            if (i >= rows.size()) break;
            Map.Entry<String, List<WaystoneDef>> row = rows.get(i);
            set(r * 9, Button.display(zoneHeader(row.getKey())));
            List<WaystoneDef> list = row.getValue();
            for (int c = 0; c < 8 && c < list.size(); c++) {
                WaystoneDef d = list.get(c);
                set(r * 9 + 1 + c, Button.of(icon(d), ctx -> click(d)));
            }
        }
        set(45, Button.of(nav("gui/back", Material.ARROW, "zone.menu.map"), ctx -> {
            list = false;
            reopen();
        }));
        if (page > 0) set(48, Button.of(nav("gui/arrow_prev", Material.ARROW, "zone.menu.prev"), ctx -> {
            page--;
            refresh();
        }));
        if (page < pages - 1) set(50, Button.of(nav("gui/arrow_next", Material.ARROW, "zone.menu.next"), ctx -> {
            page++;
            refresh();
        }));
    }

    /** Title and background differ between views, so switching reopens the inventory. */
    private void reopen() {
        WaystoneMenu next = new WaystoneMenu(viewer, session, waystones, zones, from, back);
        next.list = list;
        next.page = page;
        next.open();
    }

    private void click(WaystoneDef d) {
        if (d.id().equals(from)) return;
        if (waystones.travel(viewer, from, d.id())) viewer.closeInventory();
    }

    // ------------------------------------------------------------------ icons

    private static ItemStack nav(String model, Material fallback, String key) {
        boolean has = PackModels.has(model);
        return ItemBuilder.of(has ? Material.PAPER : fallback).model(has ? model : null).name(Messages.item(key))
                .hideVanillaTooltip().menuItem().build();
    }

    private ItemStack zoneHeader(String zoneId) {
        ZoneDef z = zones.zone(zoneId).orElse(null);
        String model = "gui/zone/" + zoneId;
        boolean has = PackModels.has(model);
        ItemBuilder b = ItemBuilder.of(has ? Material.PAPER : Material.FILLED_MAP).model(has ? model : null);
        if (z == null) return b.name(Text.item(zoneId)).hideVanillaTooltip().menuItem().build();
        b.name(Messages.item("zone.menu.zone.name", Text.ph("zone", zones.displayName(z))));
        if (z.hasLevel()) b.lore(Messages.item("zone.menu.zone.level", Text.ph("level", levelText(z))));
        if (z.subtitle() != null && !z.subtitle().isEmpty()) b.lore(Messages.item("zone.menu.zone.subtitle", Text.ph("subtitle", Text.mm(z.subtitle()))));
        boolean seen = zones.hasDiscovered(session, z.id());
        b.lore(Messages.item(seen ? "zone.menu.zone.discovered" : "zone.menu.zone.undiscovered"));
        return b.hideVanillaTooltip().menuItem().build();
    }

    private Component levelText(ZoneDef z) {
        return Messages.get("zone.level", Text.ph("min", z.levelMin()), Text.ph("max", z.levelMax()))
                .color(Text.color(zones.danger(session.level(), z).color()));
    }

    private ItemStack icon(WaystoneDef d) {
        boolean current = d.id().equals(from);
        boolean open = waystones.isActivated(session, d.id());
        String model = current ? "gui/waystone_current" : open ? "gui/waystone" : "gui/waystone_locked";
        Material fallback = current ? Material.RECOVERY_COMPASS : open ? Material.AMETHYST_SHARD : Material.GRAY_DYE;
        boolean has = PackModels.has(model);
        ItemBuilder b = ItemBuilder.of(has ? Material.PAPER : fallback).model(has ? model : null);
        Component name = Text.mm(d.name());
        b.name(Messages.item(current ? "zone.menu.waystone.name_current" : open ? "zone.menu.waystone.name" : "zone.menu.waystone.name_locked",
                Text.ph("waystone", name)));
        ZoneDef z = zones.zone(d.zone()).orElse(null);
        if (z != null) {
            b.lore(z.hasLevel()
                    ? Messages.item("zone.menu.waystone.zone_level", Text.ph("zone", zones.displayName(z)), Text.ph("level", levelText(z)))
                    : Messages.item("zone.menu.waystone.zone", Text.ph("zone", zones.displayName(z))));
        }
        for (String line : d.description()) b.lore(Text.item("<c:muted>" + line + "</c:muted>"));
        boolean respawn = waystones.respawnWaystone(session).map(w -> w.id().equals(d.id())).orElse(false);
        if (respawn) b.lore(Messages.item("zone.menu.waystone.respawn"));
        b.blankLine();
        if (current) {
            b.lore(Messages.item("zone.menu.waystone.here"));
        } else if (!open) {
            b.lore(Messages.item("zone.menu.waystone.locked"));
        } else {
            Location dest = waystones.arrival(d.id()).orElse(null);
            long cost = waystones.travelCost(from, viewer.getLocation(), d.id());
            b.lore(cost > 0 ? Messages.item("zone.menu.waystone.cost", Text.ph("icon", goldIcon()), Text.ph("cost", Formats.integer(cost)))
                    : Messages.item("zone.menu.waystone.free"));
            if (dest != null && dest.getWorld() == viewer.getWorld()) {
                Compass.Reading r = zones.bearing(viewer, dest);
                b.lore(Messages.item("zone.menu.waystone.distance", Text.ph("distance", Formats.integer(r.distance())),
                        Text.ph("direction", Messages.get("zone.compass." + Compass.WINDS[Compass.wind8(r.bearing())]))));
            }
            b.blankLine();
            WaystoneService.Refusal why = waystones.canTravel(session, from, d.id());
            b.lore(switch (why) {
                case NONE -> Messages.item("zone.menu.waystone.click");
                case COOLDOWN -> Messages.item("zone.menu.waystone.cooldown", Text.ph("seconds", waystones.cooldownLeft(session)));
                case GOLD -> Messages.item("zone.menu.waystone.no_gold");
                case COMBAT -> Messages.item("zone.menu.waystone.combat");
                default -> Messages.item("zone.menu.waystone.unavailable");
            });
        }
        return b.glint(current).hideVanillaTooltip().menuItem().build();
    }

    private ItemStack summary() {
        boolean has = PackModels.has("gui/feature/waystones");
        ItemBuilder b = ItemBuilder.of(has ? Material.PAPER : Material.LODESTONE).model(has ? "gui/feature/waystones" : null)
                .name(Messages.item("zone.menu.summary.name"));
        long open = waystones.waystones().stream().filter(d -> waystones.isActivated(session, d.id())).count();
        b.lore(Messages.item("zone.menu.summary.count", Text.ph("open", open), Text.ph("total", waystones.waystones().size())));
        waystones.respawnWaystone(session).ifPresent(d ->
                b.lore(Messages.item("zone.menu.summary.respawn", Text.ph("waystone", Text.mm(d.name())))));
        b.lore(Messages.item("zone.menu.summary.gold", Text.ph("icon", goldIcon()), Text.ph("amount", Formats.integer(waystones.gold(session)))));
        int cd = waystones.cooldownLeft(session);
        if (cd > 0) b.lore(Messages.item("zone.menu.summary.cooldown", Text.ph("seconds", cd)));
        if (from == null) b.lore(Messages.item("zone.menu.summary.remote"));
        b.blankLine();
        b.lore(Messages.item("zone.menu.summary.hint"));
        return b.hideVanillaTooltip().menuItem().build();
    }

    private static Component goldIcon() {
        Glyphs.Glyph g = Glyphs.has("icon.currency.gold") ? Glyphs.get("icon.currency.gold") : null;
        if (g != null && g.width() > 0) return Component.empty().append(g.component()).append(Space.of(1));
        return Messages.item("zone.menu.gold_fallback");
    }
}
