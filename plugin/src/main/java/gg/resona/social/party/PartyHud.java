package gg.resona.social.party;

import gg.resona.core.text.Glyphs;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.core.util.Formats;
import gg.resona.hud.HudService;
import gg.resona.hud.MarkerKind;
import gg.resona.profile.PlayerSession;
import gg.resona.social.PartyService;
import gg.resona.social.common.SocialContext;
import gg.resona.social.common.SocialPrefs;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Party member frames: one boss bar line per other member ("emblem name Lv.30 · 82 %", progress = health, colour by
 * health; offline members show the grace countdown), plus a compass marker per member through
 * {@link HudService#trackEntity}. Lines are rebuilt only when what they show changes (signature compare), every
 * {@code party.hud.update-ticks}. Cost per run: O(members²) per party, nothing for players outside parties.
 * Boss bar colour WHITE is never used: the resource pack makes it transparent for the HUD's own title lines.
 */
public final class PartyHud implements PartyService.Events {

    private record Line(BossBar bar, long[] sig) {
    }

    private final SocialContext ctx;
    private final PartyService parties;
    /** member → their frame (shown to the other members). */
    private final Map<UUID, Line> lines = new HashMap<>();
    /** viewer → member frames currently shown. */
    private final Map<UUID, Set<UUID>> shown = new HashMap<>();
    /** viewer → members with a compass marker. */
    private final Map<UUID, Set<UUID>> marked = new HashMap<>();
    private int ticks;

    public PartyHud(SocialContext ctx, PartyService parties) {
        this.ctx = ctx;
        this.parties = parties;
    }

    @Override
    public void changed(Party party) {
        refresh(party);
    }

    @Override
    public void removed(UUID player, Party party) {
        clearViewer(player);
        hideLine(player);
    }

    @Override
    public void disbanded(Party party, Collection<UUID> members) {
        for (UUID u : members) {
            clearViewer(u);
            hideLine(u);
        }
    }

    /** Called every tick; does the work every {@code update-ticks}. */
    public void tick() {
        if (++ticks < ctx.config().party().hudTicks()) return;
        ticks = 0;
        for (Party p : parties.all()) refresh(p);
    }

    /** Markers are cleared by the HUD on character load; forget ours so they are re-added. */
    public void characterLoaded(Player p) {
        marked.remove(p.getUniqueId());
        parties.party(p).ifPresent(this::refresh);
    }

    /**
     * The HUD has just (re)shown its own boss-bar lines for {@code viewer}: the client lists boss bars in the order they
     * were shown, so the member frames are shown again to stay below the HUD instead of pushing it down.
     */
    public void reshow(Player viewer) {
        Set<UUID> cur = shown.get(viewer.getUniqueId());
        if (cur == null || cur.isEmpty()) return;
        Party party = parties.party(viewer).orElse(null);
        List<UUID> order = party == null ? List.copyOf(cur) : party.members().stream().filter(cur::contains).toList();
        for (UUID m : order) {
            Line l = lines.get(m);
            if (l != null) viewer.hideBossBar(l.bar());
        }
        for (UUID m : order) {
            Line l = lines.get(m);
            if (l != null) viewer.showBossBar(l.bar());
        }
    }

    public void quit(Player p) {
        UUID u = p.getUniqueId();
        shown.remove(u);
        marked.remove(u);
    }

    public void shutdown() {
        for (UUID v : List.copyOf(shown.keySet())) clearViewer(v);
        for (UUID u : List.copyOf(lines.keySet())) hideLine(u);
        lines.clear();
    }

    private void refresh(Party party) {
        boolean enabled = ctx.config().party().hud();
        long now = ctx.now();
        for (UUID member : party.members()) updateLine(party, member, now);
        for (UUID viewer : party.onlineMembers()) {
            Player v = Bukkit.getPlayer(viewer);
            if (v == null) continue;
            SocialPrefs prefs = ctx.prefs(v);
            boolean frames = enabled && (prefs == null || prefs.partyFrames);
            Set<UUID> want = new HashSet<>();
            if (frames) for (UUID m : party.members()) if (!m.equals(viewer)) want.add(m);
            Set<UUID> cur = shown.computeIfAbsent(viewer, k -> new HashSet<>());
            for (UUID m : List.copyOf(cur)) {
                if (!want.contains(m)) {
                    Line l = lines.get(m);
                    if (l != null) v.hideBossBar(l.bar());
                    cur.remove(m);
                }
            }
            for (UUID m : party.members()) {
                if (!want.contains(m) || cur.contains(m)) continue;
                Line l = lines.get(m);
                if (l != null) {
                    v.showBossBar(l.bar());
                    cur.add(m);
                }
            }
            markers(v, party);
        }
    }

    private void markers(Player viewer, Party party) {
        HudService hud = ctx.hud();
        if (hud == null) return;
        Set<UUID> want = new HashSet<>();
        if (ctx.config().party().markers()) {
            for (UUID m : party.onlineMembers()) if (!m.equals(viewer.getUniqueId())) want.add(m);
        }
        Set<UUID> cur = marked.computeIfAbsent(viewer.getUniqueId(), k -> new HashSet<>());
        if (cur.equals(want)) return;
        for (UUID m : cur) if (!want.contains(m)) hud.removeMarker(viewer, "party:" + m);
        for (UUID m : want) {
            Player e = Bukkit.getPlayer(m);
            if (e != null) hud.trackEntity(viewer, "party:" + m, MarkerKind.PARTY, e);
        }
        cur.clear();
        cur.addAll(want);
    }

    private void updateLine(Party party, UUID member, long now) {
        Player p = Bukkit.getPlayer(member);
        PlayerSession s = p == null ? null : ctx.active(p);
        boolean online = party.online(member) && p != null;
        int hpPct = s == null ? 0 : (int) Math.round(Math.clamp(s.health() / s.maxHealth(), 0, 1) * 100);
        boolean dead = s != null && s.isDead();
        long graceLeft = online ? 0 : Math.max(0, party.offlineSince(member) + ctx.config().party().offlineGraceMs() - now) / 1000;
        long[] sig = {online ? 1 : 0, hpPct, dead ? 1 : 0, s == null ? 0 : s.level(), Objects.hashCode(s == null ? null : s.classId()),
                party.isLeader(member) ? 1 : 0, graceLeft, party.name(member).hashCode()};
        Line line = lines.get(member);
        if (line != null && java.util.Arrays.equals(line.sig(), sig)) return;
        Component name = text(party, member, s, online, dead, hpPct, graceLeft);
        float progress = online && !dead ? hpPct / 100f : 0f;
        BossBar.Color color = !online ? BossBar.Color.PURPLE : dead || hpPct < 25 ? BossBar.Color.RED
                : hpPct < 50 ? BossBar.Color.YELLOW : BossBar.Color.GREEN;
        if (line == null) {
            line = new Line(BossBar.bossBar(name, progress, color, BossBar.Overlay.PROGRESS), sig);
            lines.put(member, line);
        } else {
            line.bar().name(name);
            line.bar().progress(progress);
            line.bar().color(color);
            lines.put(member, new Line(line.bar(), sig));
        }
    }

    private Component text(Party party, UUID member, PlayerSession s, boolean online, boolean dead, int hpPct, long graceLeft) {
        Component leader = party.isLeader(member)
                ? (Glyphs.has("icon.ui.party_leader") ? Glyphs.of("icon.ui.party_leader") : Messages.get("social.party.hud.leader_mark"))
                : Component.empty();
        Component emblem = s == null ? Component.empty() : SocialContext.emblem(s.classId());
        String name = party.name(member);
        if (!online) {
            return Messages.get("social.party.hud.offline", Text.ph("leader", leader), Text.ph("player", name),
                    Text.ph("time", Formats.duration(graceLeft)));
        }
        if (dead) return Messages.get("social.party.hud.dead", Text.ph("leader", leader), Text.ph("emblem", emblem), Text.ph("player", name));
        return Messages.get("social.party.hud.line", Text.ph("leader", leader), Text.ph("emblem", emblem), Text.ph("player", name),
                Text.ph("level", s == null ? 1 : s.level()), Text.ph("hp", hpPct));
    }

    private void clearViewer(UUID viewer) {
        Player v = Bukkit.getPlayer(viewer);
        Set<UUID> cur = shown.remove(viewer);
        if (v != null && cur != null) {
            for (UUID m : cur) {
                Line l = lines.get(m);
                if (l != null) v.hideBossBar(l.bar());
            }
        }
        Set<UUID> mk = marked.remove(viewer);
        HudService hud = ctx.hud();
        if (v != null && hud != null && mk != null) for (UUID m : mk) hud.removeMarker(v, "party:" + m);
    }

    private void hideLine(UUID member) {
        Line l = lines.remove(member);
        if (l == null) return;
        for (Map.Entry<UUID, Set<UUID>> e : shown.entrySet()) {
            if (e.getValue().remove(member)) {
                Player v = Bukkit.getPlayer(e.getKey());
                if (v != null) v.hideBossBar(l.bar());
            }
        }
    }
}
