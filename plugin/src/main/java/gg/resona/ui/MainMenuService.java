package gg.resona.ui;

import gg.resona.ResonaPlugin;
import gg.resona.clazz.ClassService;
import gg.resona.clazz.SkillService;
import gg.resona.core.action.ActionRegistry;
import gg.resona.core.content.ContentRegistry;
import gg.resona.core.text.Messages;
import gg.resona.economy.BankService;
import gg.resona.economy.MailService;
import gg.resona.economy.MarketService;
import gg.resona.item.ItemService;
import gg.resona.profession.ProfessionService;
import gg.resona.profile.DataKey;
import gg.resona.profile.PlayerSession;
import gg.resona.profile.ProfileService;
import gg.resona.progression.paragon.ParagonService;
import gg.resona.progression.reputation.FactionDef;
import gg.resona.progression.reputation.ReputationService;
import gg.resona.quest.QuestService;
import gg.resona.tutorial.TutorialService;
import gg.resona.ui.character.CharacterMenu;
import gg.resona.ui.common.UiKit;
import gg.resona.ui.data.UiPresence;
import gg.resona.ui.data.UiSettings;
import gg.resona.ui.hub.HubEntry;
import gg.resona.ui.hub.HubMenu;
import gg.resona.ui.hub.HubTarget;
import gg.resona.ui.screen.ConfirmScreen;
import gg.resona.ui.screen.Screen;
import gg.resona.ui.settings.SettingsMenu;
import gg.resona.zone.WaystoneService;
import gg.resona.zone.ZoneService;
import gg.resona.zone.model.ZoneDef;
import gg.resona.zone.model.ZoneType;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Public API of the ui module: the main menu (hub), character sheet and settings menu, plus the account preferences
 * the module owns ({@link UiSettings}). Main thread only.
 *
 * <pre>{@code
 * MainMenuService menu = plugin.services().get(MainMenuService.class);
 * menu.openHub(player);
 * menu.openCharacter(player, () -> menu.openHub(player));
 * }</pre>
 */
public final class MainMenuService {

    public static final DataKey<UiSettings> SETTINGS = DataKey.account("ui.settings", UiSettings.class, UiSettings::new);
    public static final DataKey<UiPresence> PRESENCE = DataKey.account("ui.presence", UiPresence.class, UiPresence::new);

    /** Why a hub tile cannot be used right now (lang {@code ui.hub.unavailable.<id>}). */
    public enum Unavailable { NONE, HIDDEN, TOWN_ONLY, SHRINE_ONLY, NO_CLASS, IN_COMBAT, LOADING }

    private record MailCount(int count, long at) {
    }

    private final ResonaPlugin plugin;
    private final ContentRegistry<HubEntry> entries;
    private volatile UiConfig config;
    private volatile boolean townOnly = true;
    private final Map<UUID, MailCount> mail = new HashMap<>();
    private final Map<UUID, Long> mailPending = new HashMap<>();

    public MainMenuService(ResonaPlugin plugin, ContentRegistry<HubEntry> entries, UiConfig config) {
        this.plugin = plugin;
        this.entries = entries;
        this.config = config;
    }

    public ResonaPlugin plugin() {
        return plugin;
    }

    public UiConfig config() {
        return config;
    }

    void config(UiConfig config) {
        this.config = config;
    }

    /** Mirrors the economy module's {@code access.town-only} (read at enable/reload, not per render). */
    void townOnly(boolean townOnly) {
        this.townOnly = townOnly;
    }

    // ------------------------------------------------------------------ screens

    /** Opens the main menu. Returns false (with a message) when the player has no active character. */
    public boolean openHub(Player p) {
        PlayerSession s = plugin.sessions().active(p);
        if (s == null) {
            Messages.send(p, "ui.hub.no_character");
            return false;
        }
        new HubMenu(p, this).open();
        UiKit.cue(p, UiKit.Cue.OPEN);
        requestMail(p, false);
        return true;
    }

    /** Opens the character sheet; {@code back} (null = close) runs from its back button. */
    public boolean openCharacter(Player p, Runnable back) {
        PlayerSession s = plugin.sessions().active(p);
        if (s == null) {
            Messages.send(p, "ui.hub.no_character");
            return false;
        }
        new CharacterMenu(p, this, back).open();
        return true;
    }

    /** Opens the settings menu; {@code back} (null = close) runs from its back button. */
    public boolean openSettings(Player p, Runnable back) {
        if (plugin.sessions().get(p) == null) return false;
        new SettingsMenu(p, this, back).open();
        return true;
    }

    // ------------------------------------------------------------------ settings

    /** The player's ui preferences (live object; call {@link #saveSettings} after changing it). Defaults offline. */
    public UiSettings settings(Player p) {
        PlayerSession s = plugin.sessions().get(p);
        return s == null ? new UiSettings() : s.account().data().get(SETTINGS);
    }

    public void saveSettings(Player p, UiSettings settings) {
        PlayerSession s = plugin.sessions().get(p);
        if (s == null) return;
        s.account().data().set(SETTINGS, settings);
    }

    /** UI cue volume factor 0..1 (MenuService click hook). */
    public double volume(Player p) {
        PlayerSession s = plugin.sessions().get(p);
        if (s == null) return 1.0;
        return s.account().data().get(SETTINGS).volumeFactor();
    }

    // ------------------------------------------------------------------ hub tiles

    /** Tiles of the hub, by slot order. */
    public List<HubEntry> entries() {
        List<HubEntry> out = new ArrayList<>(entries.all());
        out.sort(Comparator.comparingInt(HubEntry::order).thenComparingInt(HubEntry::slot));
        return out;
    }

    /** Availability of a tile, also honouring its {@code requires} module. */
    public Unavailable availability(Player p, HubEntry e) {
        if (e.requires() != null && !moduleEnabled(e.requires())) return Unavailable.HIDDEN;
        return availability(p, e.target());
    }

    /** Whether a module with this id is enabled (ids of {@code Modules}). */
    public boolean moduleEnabled(String id) {
        for (gg.resona.core.module.RpgModule m : plugin.enabledModules()) if (m.id().equals(id)) return true;
        return false;
    }

    /** Whether the tile can be used now; {@code HIDDEN} when the module behind it is not running. */
    public Unavailable availability(Player p, HubTarget target) {
        PlayerSession s = plugin.sessions().active(p);
        if (s == null) return Unavailable.LOADING;
        return switch (target) {
            case HubTarget.Action a -> ActionRegistry.of(plugin.services()).hasPrefix(ActionRegistry.split(a.action())[0])
                    ? Unavailable.NONE : Unavailable.HIDDEN;
            case HubTarget.Command c -> Unavailable.NONE;
            case HubTarget.Builtin b -> builtinAvailability(p, s, b.id());
        };
    }

    private Unavailable builtinAvailability(Player p, PlayerSession s, HubTarget.Builtin.Id id) {
        return switch (id) {
            case CHARACTER, SETTINGS -> Unavailable.NONE;
            case EQUIPMENT -> has(ItemService.class);
            case SKILLS -> has(SkillService.class);
            case TALENTS -> {
                Optional<ClassService> c = service(ClassService.class);
                if (c.isEmpty() || service(gg.resona.clazz.talent.TalentService.class).isEmpty()) yield Unavailable.HIDDEN;
                yield c.get().classOf(s).isEmpty() ? Unavailable.NO_CLASS : Unavailable.NONE;
            }
            case JOURNAL -> has(QuestService.class);
            case WAYSTONES -> {
                Optional<ZoneService> z = service(ZoneService.class);
                if (z.isEmpty() || service(WaystoneService.class).isEmpty()) yield Unavailable.HIDDEN;
                yield z.get().config().remoteTravel() ? Unavailable.NONE : Unavailable.SHRINE_ONLY;
            }
            case MARKET -> service(MarketService.class).isEmpty() ? Unavailable.HIDDEN
                    : inTown(p) ? Unavailable.NONE : Unavailable.TOWN_ONLY;
            case BANK, BANK_SHARED -> service(BankService.class).isEmpty() ? Unavailable.HIDDEN
                    : inTown(p) ? Unavailable.NONE : Unavailable.TOWN_ONLY;
            case MAIL -> has(MailService.class);
            case PROFESSIONS -> has(ProfessionService.class);
            case TUTORIAL -> has(TutorialService.class);
            case CHARACTER_SELECT -> service(ClassService.class).isEmpty() ? Unavailable.HIDDEN
                    : s.inCombat() ? Unavailable.IN_COMBAT : Unavailable.NONE;
        };
    }

    private Unavailable has(Class<?> type) {
        return service(type).isPresent() ? Unavailable.NONE : Unavailable.HIDDEN;
    }

    private <T> Optional<T> service(Class<T> type) {
        return plugin.services().find(type);
    }

    /**
     * Remote bank and market follow the economy module's {@code access.town-only}: allowed inside safe towns only
     * (everywhere when the zone module is off or the option is false).
     */
    public boolean inTown(Player p) {
        if (!townOnly) return true;
        return service(ZoneService.class).map(z -> {
            ZoneDef zone = z.zoneAt(p.getLocation());
            return zone != null && zone.type() == ZoneType.SAFE_TOWN;
        }).orElse(true);
    }

    /** Opens what a tile points at. {@code back} reopens the hub where the target screen has a back button. */
    public boolean open(Player p, HubTarget target, Runnable back) {
        Unavailable why = availability(p, target);
        if (why != Unavailable.NONE) {
            if (why != Unavailable.HIDDEN) Messages.send(p, "ui.hub.unavailable." + why.name().toLowerCase(java.util.Locale.ROOT));
            UiKit.cue(p, UiKit.Cue.DENY);
            return false;
        }
        return switch (target) {
            case HubTarget.Action a -> ActionRegistry.of(plugin.services()).run(p, a.action(), back);
            case HubTarget.Command c -> {
                p.closeInventory();
                yield p.performCommand(c.line());
            }
            case HubTarget.Builtin b -> openBuiltin(p, b.id(), back);
        };
    }

    private boolean openBuiltin(Player p, HubTarget.Builtin.Id id, Runnable back) {
        return switch (id) {
            case CHARACTER -> openCharacter(p, back);
            case SETTINGS -> openSettings(p, back);
            case EQUIPMENT -> {
                plugin.services().get(ItemService.class).openEquipment(p, back);
                yield true;
            }
            case SKILLS -> {
                plugin.services().get(SkillService.class).openSkillMenu(p, back);
                yield true;
            }
            case TALENTS -> plugin.services().get(ClassService.class).openTalentMenu(p, back);
            case JOURNAL -> {
                plugin.services().get(QuestService.class).openJournal(p, back == null ? null : pl -> back.run());
                yield true;
            }
            case WAYSTONES -> plugin.services().get(WaystoneService.class).openTravelMenu(p, back);
            case MARKET -> {
                plugin.services().get(MarketService.class).open(p, back);
                yield true;
            }
            case MAIL -> {
                plugin.services().get(MailService.class).open(p, back);
                mail.remove(p.getUniqueId());
                yield true;
            }
            case BANK -> {
                plugin.services().get(BankService.class).open(p, false, back);
                yield true;
            }
            case BANK_SHARED -> {
                plugin.services().get(BankService.class).open(p, true, back);
                yield true;
            }
            case PROFESSIONS -> plugin.services().get(ProfessionService.class).openOverview(p, back);
            case TUTORIAL -> {
                plugin.services().get(TutorialService.class).openMenu(p);
                yield true;
            }
            case CHARACTER_SELECT -> {
                confirmCharacterSelect(p, back);
                yield true;
            }
        };
    }

    private void confirmCharacterSelect(Player p, Runnable back) {
        ConfirmScreen.builder(p)
                .frame(Screen.Frame.INVENTORY)
                .title(Messages.get("ui.hub.select.title"))
                .heading(Messages.get("ui.hub.select.heading"))
                .body(Messages.get("ui.hub.select.body"))
                .note(Messages.get("ui.hub.select.note"))
                .confirm(Messages.get("ui.hub.select.ok"), gg.resona.ui.screen.Art.Style.PRIMARY, pl -> {
                    pl.closeInventory();
                    ClassService classes = plugin.services().find(ClassService.class).orElse(null);
                    if (classes != null) classes.returnToCharacterSelect(pl);
                })
                .cancel(Messages.get("ui.hub.select.cancel"), pl -> {
                    if (back != null) back.run();
                    else pl.closeInventory();
                })
                .build().show();
    }

    // ------------------------------------------------------------------ labels

    /** "<class glyph> 클래스 · 전문화" (or the no-class label) as a component for lore lines. */
    public net.kyori.adventure.text.Component classLabel(PlayerSession s) {
        ClassService classes = service(ClassService.class).orElse(null);
        gg.resona.clazz.model.ClassDef def = classes == null ? null : classes.classOf(s).orElse(null);
        if (def == null) return Messages.get("ui.common.no_class");
        String specId = classes.specialization(s);
        gg.resona.clazz.model.SpecDef spec = specId == null ? null : def.specs().get(specId);
        String glyph = gg.resona.core.text.Glyphs.has(def.inlineIcon()) ? "<glyph:" + def.inlineIcon() + "> " : "";
        return spec == null
                ? Messages.get("ui.common.class", gg.resona.core.text.Text.ph("glyph", gg.resona.core.text.Text.mm(glyph)),
                        gg.resona.core.text.Text.ph("class", def.name()))
                : Messages.get("ui.common.class_spec", gg.resona.core.text.Text.ph("glyph", gg.resona.core.text.Text.mm(glyph)),
                        gg.resona.core.text.Text.ph("class", def.name()), gg.resona.core.text.Text.ph("spec", spec.name()));
    }

    // ------------------------------------------------------------------ badges

    /** Attention count of a tile badge (0 = nothing new). */
    public int badge(Player p, HubEntry.Badge badge) {
        PlayerSession s = plugin.sessions().active(p);
        if (s == null || badge == null) return 0;
        return switch (badge) {
            case ATTRIBUTE_POINTS -> Math.max(0, s.character().peek(ProfileService.ATTRIBUTES).unspent);
            case SKILL_POINTS -> service(SkillService.class).map(k -> Math.max(0, k.availablePoints(s))).orElse(0);
            case TALENT_POINTS -> service(gg.resona.clazz.talent.TalentService.class).map(t -> Math.max(0, t.available(s))).orElse(0);
            case CONSTELLATION_POINTS -> service(ParagonService.class).map(g -> g.points(s)).orElse(0);
            case REPUTATION_REWARDS -> service(ReputationService.class).map(r -> {
                int n = 0;
                for (FactionDef f : r.factions()) n += r.claimable(s, f);
                return n;
            }).orElse(0);
            case MAIL_UNREAD -> {
                MailCount m = mail.get(p.getUniqueId());
                yield m == null ? 0 : m.count();
            }
        };
    }

    /**
     * Refreshes the cached unread-mail count (at most every {@code hub.mail-cache-seconds}); the open hub repaints when
     * the answer arrives. {@code force} ignores the cache.
     */
    public void requestMail(Player p, boolean force) {
        MailService ms = service(MailService.class).orElse(null);
        PlayerSession s = plugin.sessions().active(p);
        if (ms == null || s == null) return;
        UUID u = p.getUniqueId();
        long now = System.currentTimeMillis();
        MailCount cached = mail.get(u);
        if (!force && cached != null && now - cached.at() < config.mailCacheSeconds() * 1000L) return;
        Long pending = mailPending.get(u);
        if (pending != null && now - pending < 10_000L) return;
        mailPending.put(u, now);
        ms.unread(s.account().uuid(), n -> {
            mailPending.remove(u);
            if (!p.isOnline()) return;
            int count = n == null ? 0 : n;
            MailCount prev = mail.put(u, new MailCount(count, System.currentTimeMillis()));
            if ((prev == null || prev.count() != count)
                    && p.getOpenInventory().getTopInventory().getHolder(false) instanceof HubMenu hub) {
                hub.refresh();
            }
        });
    }

    /** Last known unread-mail count, or -1 when unknown. */
    public int cachedMail(Player p) {
        MailCount m = mail.get(p.getUniqueId());
        return m == null ? -1 : m.count();
    }

    void forget(UUID u) {
        mail.remove(u);
        mailPending.remove(u);
    }
}
