package gg.resona.progression.title;

import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.hud.Toast;
import gg.resona.profile.DataKey;
import gg.resona.profile.PlayerSession;
import gg.resona.progression.Ctx;
import gg.resona.social.ChatService;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Titles (칭호). Owned account-wide, one equipped per character. Purely cosmetic: shown before the name in chat
 * ({@link ChatService#setTitleSource}) and, when enabled, as a nameplate prefix through one main-scoreboard team per
 * title (mirrored onto personal HUD boards). Titles never grant stats. Main thread only.
 */
public final class TitleService {

    public static final DataKey<TitleData> DATA = DataKey.account("progression.titles", TitleData.class, TitleData::new);
    public static final DataKey<TitleChoice> CHOICE = DataKey.character("progression.title", TitleChoice.class, TitleChoice::new);
    private static final String TEAM_PREFIX = "rprog_t";

    private final Ctx ctx;
    private final Map<String, String> teams = new HashMap<>();
    private @Nullable ChatService chat;
    private Consumer<PlayerSession> onChange = s -> {
    };

    public TitleService(Ctx ctx) {
        this.ctx = ctx;
    }

    public void onChange(Consumer<PlayerSession> listener) {
        this.onChange = listener;
    }

    public void bindChat(@Nullable ChatService chat) {
        this.chat = chat;
        if (chat != null) chat.setTitleSource(this::display);
    }

    // ------------------------------------------------------------------ queries

    public boolean exists(String id) {
        return id != null && ctx.content().titleMap().containsKey(id);
    }

    public @Nullable TitleDef def(String id) {
        return id == null ? null : ctx.content().titleMap().get(id);
    }

    public List<TitleDef> all() {
        return ctx.content().titles();
    }

    public boolean owns(PlayerSession s, String id) {
        return s.account().data().get(DATA).owned.contains(id);
    }

    /** Owned titles that still exist in content. */
    public int ownedCount(PlayerSession s) {
        int n = 0;
        for (String id : s.account().data().get(DATA).owned) if (exists(id)) n++;
        return n;
    }

    public boolean isFresh(PlayerSession s, String id) {
        return s.account().data().get(DATA).fresh.contains(id);
    }

    public @Nullable String equipped(PlayerSession s) {
        String id = s.character().peek(CHOICE).equipped;
        return exists(id) ? id : null;
    }

    /** Rendered name of a title (MiniMessage, palette tags only). */
    public Component name(TitleDef t) {
        return Text.mm(t.name());
    }

    /** The equipped title of a player, empty when none. Used by chat. */
    public Component display(Player p) {
        PlayerSession s = ctx.session(p);
        if (s == null) return Component.empty();
        TitleDef t = def(equipped(s));
        return t == null ? Component.empty() : Messages.get("progression.title.chat", Text.ph("title", name(t)));
    }

    // ------------------------------------------------------------------ mutations

    /** Grants a title. False when unknown or already owned. Notifies the player. */
    public boolean grant(PlayerSession s, String id) {
        TitleDef t = def(id);
        if (t == null) return false;
        TitleData d = s.account().get(DATA);
        if (!d.owned.add(id)) return false;
        d.fresh.add(id);
        Player p = s.player();
        if (p.isOnline()) {
            if (ctx.hud != null) {
                ctx.hud.notify(p, Toast.of(Toast.Kind.ACHIEVE, Messages.get("progression.title.granted", Text.ph("title", name(t))))
                        .withPriority(Toast.Priority.HIGH).withMillis(5000));
            }
            Messages.send(p, "progression.title.granted_chat", Text.ph("title", name(t)));
        }
        onChange.accept(s);
        return true;
    }

    /** Removes a title (admin). Unequips it from the current character. */
    public boolean revoke(PlayerSession s, String id) {
        TitleData d = s.account().get(DATA);
        boolean had = d.owned.remove(id);
        d.fresh.remove(id);
        if (id.equals(s.character().peek(CHOICE).equipped)) equip(s, null);
        if (had) onChange.accept(s);
        return had;
    }

    /** Equips an owned title, or clears it with null. */
    public boolean equip(PlayerSession s, @Nullable String id) {
        if (id != null && (!exists(id) || !owns(s, id))) return false;
        s.character().get(CHOICE).equipped = id;
        apply(s);
        onChange.accept(s);
        return true;
    }

    public void markSeen(PlayerSession s) {
        TitleData d = s.account().data().get(DATA);
        if (!d.fresh.isEmpty()) s.account().get(DATA).fresh.clear();
    }

    // ------------------------------------------------------------------ display

    /** Pushes the equipped title to chat and the nameplate (character load, equip, content reload). */
    public void apply(PlayerSession s) {
        TitleChoice c = s.character().peek(CHOICE);
        if (c.equipped != null && (!exists(c.equipped) || !owns(s, c.equipped))) s.character().get(CHOICE).equipped = null;
        nameplate(s.player(), equipped(s));
        if (chat != null) chat.refreshAll();
    }

    private void nameplate(Player p, @Nullable String titleId) {
        Scoreboard board = Bukkit.getScoreboardManager().getMainScoreboard();
        String entry = p.getName();
        Team current = board.getEntryTeam(entry);
        String want = titleId != null && ctx.config().nameplate() ? team(board, titleId) : null;
        if (current != null && current.getName().startsWith(TEAM_PREFIX) && !current.getName().equals(want)) current.removeEntry(entry);
        if (want != null) {
            Team t = board.getTeam(want);
            if (t != null && !t.hasEntry(entry)) {
                // never steal a player from a team another feature put them in
                Team other = board.getEntryTeam(entry);
                if (other == null || other.getName().startsWith(TEAM_PREFIX)) t.addEntry(entry);
            }
        }
    }

    private String team(Scoreboard board, String titleId) {
        String name = teams.computeIfAbsent(titleId, k -> TEAM_PREFIX + teams.size());
        Team t = board.getTeam(name);
        if (t == null) t = board.registerNewTeam(name);
        TitleDef def = def(titleId);
        if (def != null) t.prefix(Messages.get("progression.title.nameplate", Text.ph("title", name(def))));
        return name;
    }

    /** Removes the player from title teams (quit). */
    public void clearNameplate(Player p) {
        Scoreboard board = Bukkit.getScoreboardManager().getMainScoreboard();
        Team t = board.getEntryTeam(p.getName());
        if (t != null && t.getName().startsWith(TEAM_PREFIX)) t.removeEntry(p.getName());
    }

    /** Re-applies prefixes after a content reload and re-syncs every online character. */
    public void contentReloaded() {
        Scoreboard board = Bukkit.getScoreboardManager().getMainScoreboard();
        for (Map.Entry<String, String> e : teams.entrySet()) {
            Team t = board.getTeam(e.getValue());
            TitleDef def = def(e.getKey());
            if (t == null) continue;
            if (def == null) {
                for (String entry : List.copyOf(t.getEntries())) t.removeEntry(entry);
            } else {
                t.prefix(Messages.get("progression.title.nameplate", Text.ph("title", name(def))));
            }
        }
        for (PlayerSession s : ctx.plugin.sessions().all()) if (s.hasCharacter()) apply(s);
    }

    /** Removes title teams a crashed earlier run left on the main scoreboard (module enable). */
    public void cleanStale() {
        Scoreboard board = Bukkit.getScoreboardManager().getMainScoreboard();
        for (Team t : List.copyOf(board.getTeams())) if (t.getName().startsWith(TEAM_PREFIX)) t.unregister();
        teams.clear();
    }

    /** Unregisters every title team (module disable). */
    public void shutdown() {
        Scoreboard board = Bukkit.getScoreboardManager().getMainScoreboard();
        for (Team t : List.copyOf(board.getTeams())) if (t.getName().startsWith(TEAM_PREFIX)) t.unregister();
        teams.clear();
        if (chat != null) chat.setTitleSource(null);
    }

    static void sound(Player p) {
        p.playSound(p.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.6f, 1.2f);
    }
}
