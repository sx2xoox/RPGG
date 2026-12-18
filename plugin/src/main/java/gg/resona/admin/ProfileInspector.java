package gg.resona.admin;

import gg.resona.ResonaPlugin;
import gg.resona.clazz.ClassService;
import gg.resona.core.balance.Balance;
import gg.resona.core.economy.Currency;
import gg.resona.core.economy.WalletService;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.core.util.Formats;
import gg.resona.profile.AttributePoints;
import gg.resona.profile.CharacterRecord;
import gg.resona.profile.CharacterSummary;
import gg.resona.profile.PlayerSession;
import gg.resona.profile.ProfileRepository;
import gg.resona.profile.ProfileService;
import gg.resona.stat.Stat;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * {@code /rpgadmin profile <player>}: live session details for online players; account and character list from the
 * database for offline ones (looked up by last known name, off the main thread).
 */
public final class ProfileInspector {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(ZoneId.systemDefault());

    private final ResonaPlugin plugin;

    public ProfileInspector(ResonaPlugin plugin) {
        this.plugin = plugin;
    }

    public void inspect(CommandSender to, String name) {
        Player online = Bukkit.getPlayerExact(name);
        if (online != null && plugin.sessions().get(online) != null) {
            for (Component c : online(plugin.sessions().get(online))) to.sendMessage(c);
            return;
        }
        if (!name.matches("[A-Za-z0-9_]{1,16}")) {
            Messages.send(to, "admin.profile.not_found", Text.ph("name", name));
            return;
        }
        Messages.send(to, "admin.profile.looking_up", Text.ph("name", name));
        ProfileRepository repo = new ProfileRepository(plugin.database());
        plugin.database().async(c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT uuid, name, created_at, last_login, active_slot, unlocked_slots FROM resona_accounts WHERE LOWER(name) = ?")) {
                ps.setString(1, name.toLowerCase(Locale.ROOT));
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) return null;
                    UUID uuid = UUID.fromString(rs.getString(1));
                    String found = rs.getString(2);
                    long created = rs.getLong(3), last = rs.getLong(4);
                    int active = rs.getInt(5), slots = rs.getInt(6);
                    return new Offline(uuid, found, created, last, active, slots, repo.listCharacters(c, uuid));
                }
            }
        }).whenComplete((o, err) -> plugin.sync(() -> {
            if (to instanceof Player p && !p.isOnline()) return;
            if (err != null) {
                Messages.send(to, "admin.profile.failed", Text.ph("error", String.valueOf(err.getMessage())));
                return;
            }
            if (o == null) {
                Messages.send(to, "admin.profile.not_found", Text.ph("name", name));
                return;
            }
            for (Component c : offline(o)) to.sendMessage(c);
        }));
    }

    private record Offline(UUID uuid, String name, long created, long lastLogin, int activeSlot, int slots,
                           List<CharacterSummary> characters) {
    }

    private List<Component> online(PlayerSession s) {
        List<Component> out = new ArrayList<>();
        Player p = s.player();
        out.add(Messages.get("admin.profile.header", Text.ph("name", p.getName()), Text.ph("state", Messages.get("admin.profile.online"))));
        out.add(Messages.get("admin.profile.account", Text.ph("uuid", s.uuid().toString()),
                Text.ph("created", DATE.format(Instant.ofEpochMilli(s.account().createdAt()))),
                Text.ph("slots", s.account().unlockedSlots()), Text.ph("active", s.account().activeSlot())));
        out.add(Messages.get("admin.profile.connection", Text.ph("ping", p.getPing()),
                Text.ph("world", p.getWorld().getName()),
                Text.ph("pos", p.getLocation().getBlockX() + " " + p.getLocation().getBlockY() + " " + p.getLocation().getBlockZ()),
                Text.ph("session", Formats.duration((System.currentTimeMillis() - s.joinedAt()) / 1000))));
        if (!s.hasCharacter()) {
            out.add(Messages.get(s.isLoading() ? "admin.profile.loading" : "admin.profile.no_character"));
        } else {
            CharacterRecord c = s.character();
            String cls = plugin.services().find(ClassService.class).flatMap(k -> k.classOf(s)).map(d -> d.name()).orElse(c.classId());
            String spec = plugin.services().find(ClassService.class).map(k -> k.specialization(s)).orElse(null);
            long need = c.level() >= Balance.MAX_LEVEL ? Balance.paragonXpToNext(c.paragon()) : Balance.xpToNext(c.level());
            long xp = c.level() >= Balance.MAX_LEVEL ? c.paragonXp() : c.xp();
            out.add(Messages.get("admin.profile.character", Text.ph("id", c.id()), Text.ph("slot", c.slot()),
                    Text.ph("class", cls + (spec == null ? "" : " / " + spec)), Text.ph("level", c.level()),
                    Text.ph("paragon", c.paragon()), Text.ph("xp", Formats.integer(xp)), Text.ph("need", Formats.integer(need)),
                    Text.ph("playtime", Formats.duration(c.playtimeSeconds()))));
            WalletService wallet = plugin.services().find(WalletService.class).orElse(null);
            if (wallet != null) {
                StringBuilder sb = new StringBuilder();
                for (Currency cur : Currency.values()) {
                    sb.append(sb.isEmpty() ? "" : "  ").append(Messages.raw("currency." + cur.id()).replaceAll("<[^>]+>", ""))
                            .append(' ').append(Formats.integer(wallet.balance(s, cur)));
                }
                out.add(Messages.get("admin.profile.wallet", Text.ph("balances", sb.toString())));
            }
            AttributePoints ap = c.peek(ProfileService.ATTRIBUTES);
            out.add(Messages.get("admin.profile.attributes", Text.ph("str", ap.strength), Text.ph("dex", ap.dexterity),
                    Text.ph("int", ap.intelligence), Text.ph("vit", ap.vitality), Text.ph("spi", ap.spirit),
                    Text.ph("unspent", ap.unspent), Text.ph("resets", ap.resets)));
            out.add(Messages.get("admin.profile.stats",
                    Text.ph("hp", Formats.integer(s.health()) + "/" + Formats.integer(s.maxHealth())),
                    Text.ph("mp", Formats.integer(s.mana()) + "/" + Formats.integer(s.maxMana())),
                    Text.ph("armor", Formats.integer(s.stat(Stat.ARMOR))),
                    Text.ph("crit", Formats.percent(s.stat(Stat.CRIT_CHANCE))),
                    Text.ph("combat", Messages.get(s.inCombat() ? "admin.profile.yes" : "admin.profile.no"))));
            out.add(Messages.get("admin.profile.sections", Text.ph("kind", "character"),
                    Text.ph("ids", String.join(", ", c.data().sectionIds()))));
        }
        out.add(Messages.get("admin.profile.sections", Text.ph("kind", "account"),
                Text.ph("ids", String.join(", ", s.account().data().sectionIds()))));
        return out;
    }

    private List<Component> offline(Offline o) {
        List<Component> out = new ArrayList<>();
        out.add(Messages.get("admin.profile.header", Text.ph("name", o.name()), Text.ph("state", Messages.get("admin.profile.offline"))));
        out.add(Messages.get("admin.profile.account", Text.ph("uuid", o.uuid().toString()),
                Text.ph("created", DATE.format(Instant.ofEpochMilli(o.created()))), Text.ph("slots", o.slots()),
                Text.ph("active", o.activeSlot())));
        out.add(Messages.get("admin.profile.last_login", Text.ph("date", DATE.format(Instant.ofEpochMilli(o.lastLogin())))));
        if (o.characters().isEmpty()) out.add(Messages.get("admin.profile.no_characters"));
        for (CharacterSummary c : o.characters()) {
            String cls = plugin.services().find(ClassService.class).flatMap(k -> k.find(c.classId())).map(d -> d.name()).orElse(c.classId());
            out.add(Messages.get("admin.profile.summary", Text.ph("slot", c.slot()), Text.ph("id", c.id()), Text.ph("class", cls),
                    Text.ph("level", c.level()), Text.ph("paragon", c.paragon()),
                    Text.ph("playtime", Formats.duration(c.playtimeSeconds())),
                    Text.ph("last", c.lastPlayed() <= 0 ? "-" : DATE.format(Instant.ofEpochMilli(c.lastPlayed())))));
        }
        return out;
    }
}
