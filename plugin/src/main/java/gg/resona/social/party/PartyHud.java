package gg.resona.social.party;

import gg.resona.core.text.Glyphs;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Palette;
import gg.resona.core.text.Text;
import gg.resona.core.util.Formats;
import gg.resona.hud.HudService;
import gg.resona.hud.MarkerKind;
import gg.resona.profile.PlayerSession;
import gg.resona.social.PartyService;
import gg.resona.social.common.SocialContext;
import gg.resona.social.common.SocialPrefs;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Party member frames: one sidebar line per other member ("emblem name Lv.30 ■■■■■■ 82 %", the cell bar and its
 * colour follow health; offline members show the grace countdown), plus a compass marker per member through
 * {@link HudService#trackEntity}. The lines go to the HUD's right-edge sidebar section below the quest tracker
 * ({@link HudService#setPartyLines}): boss bars stack in the top centre under the compass/plate/toast lines, which
 * is where the frames used to sit, and the sidebar is the one surface the client anchors to a screen edge at every
 * GUI scale. Lines are rebuilt only when what they show changes (signature compare) and re-sent only when a
 * viewer's list changes, every {@code party.hud.update-ticks}. Cost per run: O(members²) per party, nothing for
 * players outside parties.
 */
public final class PartyHud implements PartyService.Events {

    /** Health cells in a member line. */
    static final int BAR_CELLS = 6;

    private record Line(Component text, long[] sig) {
    }

    private final SocialContext ctx;
    private final PartyService parties;
    /** member → their frame line (shown to the other members). */
    private final Map<UUID, Line> lines = new HashMap<>();
    /** viewer → member lines currently sent to their sidebar. */
    private final Map<UUID, List<Component>> sent = new HashMap<>();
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
        lines.remove(player);
    }

    @Override
    public void disbanded(Party party, Collection<UUID> members) {
        for (UUID u : members) {
            clearViewer(u);
            lines.remove(u);
        }
    }

    /** Called every tick; does the work every {@code update-ticks}. */
    public void tick() {
        if (++ticks < ctx.config().party().hudTicks()) return;
        ticks = 0;
        for (Party p : parties.all()) refresh(p);
    }

    /**
     * Markers and sidebar lines are cleared by the HUD on character load; forget what was sent so the refresh
     * below re-sends both.
     */
    public void characterLoaded(Player p) {
        marked.remove(p.getUniqueId());
        sent.remove(p.getUniqueId());
        parties.party(p).ifPresent(this::refresh);
    }

    public void quit(Player p) {
        UUID u = p.getUniqueId();
        sent.remove(u);
        marked.remove(u);
    }

    public void shutdown() {
        for (UUID v : List.copyOf(sent.keySet())) clearViewer(v);
        lines.clear();
    }

    private void refresh(Party party) {
        boolean enabled = ctx.config().party().hud();
        long now = ctx.now();
        for (UUID member : party.members()) updateLine(party, member, now);
        HudService hud = ctx.hud();
        for (UUID viewer : party.onlineMembers()) {
            Player v = Bukkit.getPlayer(viewer);
            if (v == null) continue;
            SocialPrefs prefs = ctx.prefs(v);
            boolean frames = enabled && (prefs == null || prefs.partyFrames);
            List<Component> want = new ArrayList<>();
            if (frames) {
                for (UUID m : party.members()) {
                    if (m.equals(viewer)) continue;
                    Line l = lines.get(m);
                    if (l != null) want.add(l.text());
                }
            }
            if (hud != null && !want.equals(sent.get(viewer))) {
                hud.setPartyLines(v, want);
                sent.put(viewer, List.copyOf(want));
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
        lines.put(member, new Line(text(party, member, s, online, dead, hpPct, graceLeft), sig));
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
                Text.ph("level", s == null ? 1 : s.level()), Text.ph("bar", bar(hpPct)), Text.ph("hp", hpPct));
    }

    /** Filled health cells of {@code hpPct} (0–100): some health always shows a cell, full only at 100. */
    static int barCells(int hpPct) {
        if (hpPct <= 0) return 0;
        if (hpPct >= 100) return BAR_CELLS;
        return Math.clamp(Math.round(hpPct * BAR_CELLS / 100f), 1, BAR_CELLS - 1);
    }

    /** "■■■■■■" with the filled cells coloured by health (green / amber under half / red under a quarter). */
    private static Component bar(int hpPct) {
        int filled = barCells(hpPct);
        TextColor color = hpPct < 25 ? Palette.ERROR : hpPct < 50 ? Palette.WARNING : Palette.SUCCESS;
        Component out = Component.text("■".repeat(filled)).color(color);
        if (filled < BAR_CELLS) out = out.append(Component.text("■".repeat(BAR_CELLS - filled)).color(Palette.DIM));
        return out;
    }

    private void clearViewer(UUID viewer) {
        Player v = Bukkit.getPlayer(viewer);
        sent.remove(viewer);
        HudService hud = ctx.hud();
        if (v != null && hud != null) hud.clearPartyLines(v);
        Set<UUID> mk = marked.remove(viewer);
        if (v != null && hud != null && mk != null) for (UUID m : mk) hud.removeMarker(v, "party:" + m);
    }
}
