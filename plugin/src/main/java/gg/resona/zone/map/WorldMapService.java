package gg.resona.zone.map;

import gg.resona.ResonaPlugin;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Palette;
import gg.resona.core.text.Text;
import gg.resona.hud.HudService;
import gg.resona.hud.MarkerKind;
import gg.resona.hud.MarkerView;
import gg.resona.hud.Toast;
import gg.resona.profile.CharacterRecord;
import gg.resona.profile.PlayerSession;
import gg.resona.quest.QuestService;
import gg.resona.quest.model.QuestDef;
import gg.resona.zone.WaystoneService;
import gg.resona.zone.ZoneService;
import gg.resona.zone.logic.Compass;
import gg.resona.zone.model.PoiDef;
import gg.resona.zone.model.WaystoneDef;
import gg.resona.mob.MobService;
import gg.resona.mob.boss.WorldBossScheduler;
import gg.resona.zone.model.ZoneDef;
import gg.resona.zone.model.ZoneType;
import gg.resona.zone.terrain.TerrainService;
import gg.resona.zone.terrain.WorldBootstrap;
import net.kyori.adventure.inventory.Book;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The world map screen (docs/modules/worldmap.md): a continent page and one page per region, drawn as an open book
 * so every icon has its own tooltip and page changes never wait for the server. A map is a snapshot of the moment it
 * was opened. Clicking a place runs {@code /지도 안내 <pin>}, which puts a waypoint on the compass until arrival.
 */
public final class WorldMapService {

    public static final String COMMAND = "지도";
    /** Compass marker of the chosen destination. */
    public static final String GUIDE = "map:guide";
    private static final double ARRIVE = 12;
    private static final int WRAP = 26;

    /** A drawn place. {@code id} is the argument of the guide command, or null when it cannot be a destination. */
    private static final class Pin extends PinLayout.Spot {
        final String id, glyph;
        final int height;
        final Component tip;
        final Location at;

        Pin(String id, String glyph, int height, double px, double py, boolean fixed, Component tip, Location at) {
            super(px, py, fixed);
            this.id = id;
            this.glyph = glyph;
            this.height = height;
            this.tip = tip;
            this.at = at;
        }
    }

    private record Guide(String pin, CharacterRecord character, Location at) {
    }

    private final ResonaPlugin plugin;
    private final ZoneService zones;
    private final WaystoneService waystones;
    private final MapViews views;
    private final Map<UUID, Guide> guides = new HashMap<>();
    private BukkitTask task;

    public WorldMapService(ResonaPlugin plugin, ZoneService zones, WaystoneService waystones, MapViews views) {
        this.plugin = plugin;
        this.zones = zones;
        this.waystones = waystones;
        this.views = views;
    }

    public void start() {
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::arrivals, 20, 20);
    }

    public void stop() {
        if (task != null) task.cancel();
        guides.clear();
    }

    // ------------------------------------------------------------------ open

    /** Opens the map on the page of the region the player stands in. False when no character is active. */
    public boolean open(Player p) {
        return open(p, here(p));
    }

    public boolean open(Player p, String first) {
        PlayerSession s = plugin.sessions().active(p);
        if (s == null || !s.hasCharacter() || s.isLoading()) return false;
        List<MapViews.View> order = new ArrayList<>(views.views());
        MapViews.View start = views.view(first);
        if (start == null || !start.id().equals(MapViews.WORLD) && !known(s, start.id())) {
            start = views.view(MapViews.WORLD);
        }
        // a book always opens on its first page, so the wanted page goes first; tabs address pages by name
        order.remove(start);
        order.addFirst(start);
        Map<String, Integer> pageNo = new HashMap<>();
        for (int i = 0; i < order.size(); i++) pageNo.put(order.get(i).id(), i + 1);
        List<Component> pages = new ArrayList<>();
        for (MapViews.View v : order) pages.add(page(p, s, v, pageNo));
        p.openBook(Book.book(Component.empty(), Component.empty(), pages));
        p.playSound(Sound.sound(org.bukkit.Sound.ITEM_BOOK_PAGE_TURN, Sound.Source.MASTER, 0.6f, 0.9f));
        return true;
    }

    /**
     * Whether a region is off the fog. Standing in a village counts for the zone tracker as the village only, so any
     * place of the region the character has been to reveals it (the harbor lies on the fields' page but is its own land).
     */
    private boolean known(PlayerSession s, String region) {
        if (zones.hasDiscovered(s, region)) return true;
        for (String id : zones.discoveredZones(s)) {
            if (!id.startsWith("lumen_") && views.pageOf(id).equals(region)) return true;
        }
        return false;
    }

    /** Page of the region around the player, or the continent when that page would not show where they stand. */
    private String here(Player p) {
        if (p.getWorld() != plugin.mainWorld()) return MapViews.WORLD;
        for (ZoneDef z : zones.stack(p.getLocation())) {
            MapViews.View v = views.view(views.pageOf(z.id()));
            if (!v.id().equals(MapViews.WORLD)) {
                return views.visible(v.px(p.getX()), v.py(p.getZ())) ? v.id() : MapViews.WORLD;
            }
        }
        return MapViews.WORLD;
    }

    // ------------------------------------------------------------------ pages

    private Component page(Player p, PlayerSession s, MapViews.View v, Map<String, Integer> pageNo) {
        boolean world = v.id().equals(MapViews.WORLD);
        MapPage page = new MapPage();
        // the chart swallows stray clicks: the vanilla page arrows lie underneath it
        ClickEvent stay = ClickEvent.changePage(pageNo.get(v.id()));
        page.fixed("map.page." + v.id() + "_l", 0, null, stay);
        page.fixed("map.page." + v.id() + "_r", views.panelWidth / 2, null, stay);
        views.fog(v.id()).forEach((region, pieces) -> {
            if (known(s, region)) return;
            for (MapViews.Placed f : pieces) page.fixed(f.glyph(), f.x(), null, stay);
        });
        List<Pin> pins = pins(p, s, v);
        for (MapViews.Town t : views.towns().values()) {
            if (!t.view().equals(v.id()) || !zones.hasDiscovered(s, t.id())) continue;
            MapViews.Label n = t.name();
            PinLayout.clear(pins, n.x(), n.y(), n.width(), n.height());
        }
        PinLayout.settle(pins);
        String guided = guides.containsKey(p.getUniqueId()) ? guides.get(p.getUniqueId()).pin() : null;
        for (Pin pin : pins) {
            Component tip = pin.tip;
            ClickEvent click = stay;
            if (pin.id != null) {
                tip = tip.appendNewline().append(Messages.get(pin.id.equals(guided) ? "map.tip.guide_stop" : "map.tip.guide"));
                click = ClickEvent.runCommand("/" + COMMAND + " 안내 " + pin.id);
            }
            page.pin(pin.glyph, pin.x, pin.y, pin.height, HoverEvent.showText(tip), click);
        }
        self(page, p, v, stay);
        // names last: the own arrow must not cover them
        if (world) {
            for (MapViews.View r : views.views()) {
                MapViews.Label name = views.regionName(r.id());
                if (name == null || !known(s, r.id())) continue;
                page.fixed(name.parts(), regionTip(s, r.id(), true), ClickEvent.changePage(pageNo.get(r.id())));
            }
        }
        for (MapViews.Town t : views.towns().values()) {
            if (t.view().equals(v.id()) && zones.hasDiscovered(s, t.id())) page.fixed(t.name().parts(), null, stay);
        }
        HoverEvent<?> about = world ? null : regionTip(s, v.id(), false);
        page.fixed("map.title." + v.id(), views.titleX, about, stay);
        page.fixed(views.title(v.id()), about, stay);
        for (MapViews.View t : views.views()) tab(page, s, v, t, pageNo);
        return page.build();
    }

    private void tab(MapPage page, PlayerSession s, MapViews.View current, MapViews.View t, Map<String, Integer> pageNo) {
        boolean world = t.id().equals(MapViews.WORLD);
        ClickEvent go = ClickEvent.changePage(pageNo.get(t.id()));
        if (!world && !known(s, t.id())) {
            page.fixed("map.tab." + t.id() + "_locked", views.tabX, HoverEvent.showText(Messages.get("map.tip.locked")),
                    ClickEvent.changePage(pageNo.get(current.id())));
            return;
        }
        page.fixed("map.tab." + t.id() + (t == current ? "_on" : ""), views.tabX,
                world ? HoverEvent.showText(Messages.get("map.tip.world")) : regionTip(s, t.id(), t != current), go);
    }

    private HoverEvent<Component> regionTip(PlayerSession s, String region, boolean clickable) {
        ZoneDef z = zones.zone(region).orElse(null);
        if (z == null) return HoverEvent.showText(Component.text(region));
        int all = 0, found = 0, stones = 0, active = 0;
        Set<String> seen = zones.discoveredPois(s);
        for (PoiDef d : zones.pois()) {
            if (d.hidden() || !views.pageOf(d.zone()).equals(region)) continue;
            all++;
            if (seen.contains(d.id())) found++;
        }
        for (WaystoneDef d : waystones.waystones()) {
            if (!views.pageOf(d.zone()).equals(region)) continue;
            stones++;
            if (waystones.isActivated(s, d.id())) active++;
        }
        Component tip = zones.displayName(z).append(Component.text("  "))
                .append(Messages.get("zone.level", Text.ph("min", z.levelMin()), Text.ph("max", z.levelMax()))
                        .colorIfAbsent(Text.color(zones.danger(s.level(), z).color())));
        tip = tip.append(description(z.description()))
                .appendNewline().append(Messages.get("map.tip.region_places", Text.ph("found", found), Text.ph("all", all)))
                .appendNewline().append(Messages.get("map.tip.region_stones", Text.ph("found", active), Text.ph("all", stones)));
        if (clickable) tip = tip.appendNewline().append(Messages.get("map.tip.open"));
        return HoverEvent.showText(tip);
    }

    // ------------------------------------------------------------------ pins

    private List<Pin> pins(Player p, PlayerSession s, MapViews.View v) {
        List<Pin> out = new ArrayList<>();
        towns(out, p, s, v);
        if (!v.id().equals(MapViews.WORLD) && known(s, v.id())) places(out, p, s, v);
        markers(out, p, v);
        return out;
    }

    private void towns(List<Pin> out, Player p, PlayerSession s, MapViews.View v) {
        boolean world = v.id().equals(MapViews.WORLD);
        for (MapViews.Town t : views.towns().values()) {
            boolean known = zones.hasDiscovered(s, t.id());
            if (world ? !known : !t.view().equals(v.id())) continue;
            Location at = place(t.x(), Double.NaN, t.z());
            if (!known) add(out, p, v, "town:" + t.id(), "unknown", 8, false, Messages.get("map.tip.unknown"), at);
            else add(out, p, v, "town:" + t.id(), "town", 9, true, zones.zone(t.id()).map(z -> zones.displayName(z)
                    .appendNewline().append(Messages.get("map.tip.town")).append(description(z.description())))
                    .orElse(Component.empty()), at);
        }
    }

    /** Places around the player that their map shows, for the client mod's minimap: icon name and position. */
    public void nearby(Player p, PlayerSession s, double range, java.util.function.BiConsumer<String, Location> out) {
        if (p.getWorld() != plugin.mainWorld()) return;
        Location me = p.getLocation();
        for (MapViews.View v : views.views()) {
            if (v.id().equals(MapViews.WORLD) || !v.id().equals(regionPage(me)) || !known(s, v.id())) continue;
            List<Pin> pins = new ArrayList<>();
            towns(pins, p, s, v);
            places(pins, p, s, v);
            for (Pin pin : pins) {
                if (Math.hypot(pin.at.getX() - me.getX(), pin.at.getZ() - me.getZ()) <= range) {
                    out.accept(pin.glyph.substring(pin.glyph.lastIndexOf('.') + 1), pin.at);
                }
            }
        }
    }

    private String regionPage(Location at) {
        for (ZoneDef z : zones.stack(at)) {
            String page = views.pageOf(z.id());
            if (!page.equals(MapViews.WORLD)) return page;
        }
        return MapViews.WORLD;
    }

    /** Lairs, waystones, dungeon entrances and landmarks of a region page. */
    private void places(List<Pin> out, Player p, PlayerSession s, MapViews.View v) {
        views.lairs().forEach((id, view) -> {
            ZoneDef z = zones.zone(id).orElse(null);
            if (z == null || !view.equals(v.id())) return;
            boolean known = zones.hasDiscovered(s, id);
            Component tip = known ? zones.displayName(z).appendNewline().append(Messages.get("map.tip.lair"))
                    .append(description(z.description())) : Messages.get("map.tip.lair_unknown");
            double[] c = z.shape().center();
            add(out, p, v, "lair:" + id, known ? "lair" : "lair_off", 9, false, tip, place(c[0], Double.NaN, c[1]));
        });
        for (WaystoneDef d : waystones.waystones()) {
            if (!views.pageOf(d.zone()).equals(v.id()) || !main(d.world())) continue;
            boolean on = waystones.isActivated(s, d.id());
            Component tip = Text.mm("<c:secondary><name></c:secondary>", Text.ph("name", Text.mm(d.name()))).appendNewline()
                    .append(Messages.get(on ? "map.tip.waystone_on" : "map.tip.waystone_off"));
            add(out, p, v, "stone:" + d.id(), on ? "waystone" : "waystone_off", 9, false, tip,
                    waystones.core(d.id()).orElseGet(() -> place(d.x(), d.onGround() ? Double.NaN : d.y(), d.z())));
        }
        for (ZoneDef z : zones.zones()) {
            if (z.type() != ZoneType.DUNGEON_ENTRY || !views.pageOf(z.id()).equals(v.id()) || !main(z.world())) continue;
            double[] c = z.shape().center();
            add(out, p, v, "gate:" + z.id(), "rift", 8, false, zones.displayName(z).appendNewline()
                    .append(Messages.get("map.tip.rift")), place(c[0], Double.NaN, c[1]));
        }
        Set<String> seen = zones.discoveredPois(s);
        MapViews.Town hub = views.towns().get("lumen_harbor");
        for (PoiDef d : zones.pois()) {
            if (!views.pageOf(d.zone()).equals(v.id()) || !main(d.world()) || views.lairs().containsKey(d.id())) continue;
            // the harbor's own sights stand under the town icon at this scale
            if (Math.hypot(d.x() - hub.x(), d.z() - hub.z()) < 70) continue;
            boolean known = seen.contains(d.id());
            if (!known && d.hidden()) continue;
            Component tip = known ? Text.mm("<c:primary><name></c:primary>", Text.ph("name", Text.mm(d.name())))
                    .appendNewline().append(Messages.get(d.hidden() ? "map.tip.secret" : "map.tip.landmark"))
                    .append(description(d.description())) : Messages.get("map.tip.unknown");
            add(out, p, v, "poi:" + d.id(), known ? d.hidden() ? "secret" : "landmark" : "unknown", 8, false, tip,
                    place(d.x(), d.y(), d.z()));
        }
    }

    /** Party members, quest targets, events and every other compass marker, on whichever page shows their ground. */
    private void markers(List<Pin> out, Player p, MapViews.View v) {
        HudService hud = plugin.services().find(HudService.class).orElse(null);
        if (hud == null) return;
        List<MarkerView> all = new ArrayList<>(hud.markerViews(p));
        all.sort(java.util.Comparator.comparing(MarkerView::kind));
        List<WorldBossScheduler.Sighting> bosses = plugin.services().find(MobService.class).map(MobService::worldBosses).orElse(List.of());
        for (MarkerView m : all) {
            if (m.location().getWorld() != plugin.mainWorld()) continue;
            Component name = null;
            if (m.entity() != null && Bukkit.getPlayer(m.entity()) instanceof Player mate) {
                PlayerSession ms = plugin.sessions().active(mate);
                name = Messages.get("map.tip.mate", Text.ph("name", mate.getName()), Text.ph("level", ms == null ? 1 : ms.level()));
            } else if (m.id().startsWith("quest:")) {
                name = plugin.services().find(QuestService.class).flatMap(q -> q.quest(m.id().substring(6)))
                        .map(QuestDef::title).map(Text::mm).map(t -> Text.mm("<c:primary><name></c:primary>", Text.ph("name", t)))
                        .orElse(null);
            }
            Component kind = Messages.get("map.marker." + m.kind().id());
            for (WorldBossScheduler.Sighting b : bosses) {
                if (!m.id().equals(WorldBossScheduler.MARKER + b.mob())) continue;
                name = b.name().append(Component.text(" Lv." + b.level(), Palette.MUTED));
                kind = Messages.get(b.entity() == null ? "map.marker.world_boss_soon" : "map.marker.world_boss_live",
                        Text.ph("time", WorldBossScheduler.time(Math.max(1, (b.until() - System.currentTimeMillis()) / 1000))));
            }
            add(out, p, v, null, "map.marker." + m.kind().id(), 11, m.kind() != MarkerKind.PARTY,
                    name == null ? kind : name.appendNewline().append(kind), m.location());
        }
    }

    private void add(List<Pin> out, Player p, MapViews.View v, @Nullable String id, String glyph, int height,
                     boolean fixed, Component tip, Location at) {
        double px = v.px(at.getX()), py = v.py(at.getZ());
        if (!views.visible(px, py)) return;
        if (p.getWorld() == at.getWorld()) {
            Location me = p.getLocation();
            Compass.Reading r = Compass.read(me.getX(), me.getY(), me.getZ(), me.getYaw(), at.getX(), at.getY(), at.getZ());
            tip = tip.appendNewline().append(Messages.get("map.tip.distance", Text.ph("distance", Math.round(r.distance())),
                    Text.ph("direction", Messages.get("zone.compass." + r.wind()))));
        }
        out.add(new Pin(id, glyph.indexOf('.') < 0 ? "map.pin." + glyph : glyph, height, px, py, fixed, tip, at));
    }

    private void self(MapPage page, Player p, MapViews.View v, ClickEvent stay) {
        if (p.getWorld() != plugin.mainWorld()) return;
        Location at = p.getLocation();
        double px = v.px(at.getX()), py = v.py(at.getZ());
        if (!views.visible(px, py)) return;
        Component tip = Messages.get("map.tip.self");
        ZoneDef z = zones.zoneAt(at);
        if (z != null) tip = tip.appendNewline().append(zones.displayName(z));
        page.pin("map.self." + Compass.wind8(Compass.yawToBearing(at.getYaw())), px, py, 15, HoverEvent.showText(tip), stay);
    }

    /** Lines of a description, wrapped for a tooltip, each on its own line in the muted colour. */
    private static Component description(List<String> lines) {
        Component out = Component.empty();
        for (String raw : lines) {
            for (String l : wrap(Text.plain(Text.mm(raw)))) out = out.appendNewline().append(Component.text(l, Palette.MUTED));
        }
        return out;
    }

    static List<String> wrap(String text) {
        List<String> out = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (String word : text.split(" ")) {
            if (!line.isEmpty() && line.length() + 1 + word.length() > WRAP) {
                out.add(line.toString());
                line.setLength(0);
            }
            if (!line.isEmpty()) line.append(' ');
            line.append(word);
        }
        if (!line.isEmpty()) out.add(line.toString());
        return out;
    }

    private boolean main(@Nullable String world) {
        return world == null || world.equals(plugin.mainWorld().getName());
    }

    /** A place of the main world; an unknown height comes from the terrain raster, never from loading a chunk. */
    private Location place(double x, double y, double z) {
        World w = plugin.mainWorld();
        if (Double.isNaN(y)) {
            TerrainService t = WorldBootstrap.service();
            y = t != null && t.world() == w ? t.raster().ground((int) Math.floor(x), (int) Math.floor(z)) + 1 : 66;
        }
        return new Location(w, x, y, z);
    }

    // ------------------------------------------------------------------ guide

    /** Clicked pin: sets the compass waypoint there, or clears it when it was already the destination. */
    public boolean guide(Player p, String pinId) {
        PlayerSession s = plugin.sessions().active(p);
        HudService hud = plugin.services().find(HudService.class).orElse(null);
        if (s == null || !s.hasCharacter() || hud == null) return false;
        Guide old = guides.remove(p.getUniqueId());
        hud.removeMarker(p, GUIDE);
        if (old != null && old.pin().equals(pinId)) {
            toast(hud, p, Messages.get("map.guide.stopped"));
            return true;
        }
        // only what the player's own map shows can be a destination: hidden places stay hidden
        for (MapViews.View v : views.views()) {
            for (Pin pin : pins(p, s, v)) {
                if (!pinId.equals(pin.id)) continue;
                guides.put(p.getUniqueId(), new Guide(pinId, s.character(), pin.at));
                hud.setMarker(p, GUIDE, MarkerKind.WAYPOINT, pin.at);
                toast(hud, p, Messages.get("map.guide.set", Text.ph("place", name(pin))));
                return true;
            }
        }
        Messages.send(p, "map.guide.unknown");
        return false;
    }

    private Component name(Pin pin) {
        String id = pin.id.substring(pin.id.indexOf(':') + 1);
        if (pin.glyph.endsWith("unknown") || pin.glyph.endsWith("lair_off")) return Messages.get("map.tip.unknown");
        if (pin.id.startsWith("poi:")) return zones.poi(id).map(d -> Text.mm(d.name())).orElse(pin.tip);
        if (pin.id.startsWith("stone:")) return waystones.waystone(id).map(d -> Text.mm(d.name())).orElse(pin.tip);
        return zones.zone(id).map(zones::displayName).orElse(pin.tip);
    }

    private void arrivals() {
        if (guides.isEmpty()) return;
        HudService hud = plugin.services().find(HudService.class).orElse(null);
        guides.entrySet().removeIf(e -> {
            Player p = Bukkit.getPlayer(e.getKey());
            PlayerSession s = p == null ? null : plugin.sessions().active(p);
            Guide g = e.getValue();
            if (s == null || hud == null || !s.hasCharacter() || s.character() != g.character()) return true;
            Location at = p.getLocation();
            if (at.getWorld() != g.at().getWorld() || Math.hypot(at.getX() - g.at().getX(), at.getZ() - g.at().getZ()) > ARRIVE) return false;
            hud.removeMarker(p, GUIDE);
            toast(hud, p, Messages.get("map.guide.arrived"));
            return true;
        });
    }

    private static void toast(HudService hud, Player p, Component text) {
        hud.notify(p, Toast.of(Toast.Kind.INFO, text).withKey(GUIDE));
    }
}
