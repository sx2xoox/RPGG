package gg.resona.ui.settings;

import gg.resona.ResonaPlugin;
import gg.resona.combat.CombatService;
import gg.resona.combat.CombatSettings;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.hud.HudService;
import gg.resona.hud.HudSettings;
import gg.resona.hud.dialogue.DialogueSettings;
import gg.resona.hud.dialogue.HudDialogueService;
import gg.resona.profile.PlayerSession;
import gg.resona.social.ChatService;
import gg.resona.social.GuildService;
import gg.resona.social.PartyService;
import gg.resona.social.chat.ChatChannel;
import gg.resona.social.common.SocialContext;
import gg.resona.social.common.SocialPrefs;
import gg.resona.tutorial.TutorialService;
import gg.resona.tutorial.data.TutorialSettings;
import gg.resona.ui.MainMenuService;
import gg.resona.ui.data.UiSettings;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Every setting the menu shows, in display order (8 per page). Each one reads and writes the owning module's
 * account data through that module's public API, so a change here is the same as a change made with the module's
 * own command; settings of a disabled module are hidden.
 */
public final class SettingsCatalog {

    /** Channel cycle order for the default chat channel button. */
    static final ChatChannel[] CHANNELS = {ChatChannel.GLOBAL, ChatChannel.LOCAL, ChatChannel.TRADE, ChatChannel.PARTY,
            ChatChannel.GUILD};

    private final ResonaPlugin plugin;
    private final MainMenuService service;

    public SettingsCatalog(MainMenuService service) {
        this.service = service;
        this.plugin = service.plugin();
    }

    public List<SettingEntry> entries() {
        List<SettingEntry> out = new ArrayList<>();
        // ---- combat / HUD
        out.add(toggle("damage_numbers", "gui/feature/skills", Material.IRON_SWORD, has(CombatService.class),
                p -> combat(p).damageNumbers, p -> {
                    CombatSettings c = combat(p);
                    c.damageNumbers = !c.damageNumbers;
                    find(CombatService.class).ifPresent(cs -> cs.saveSettings(p, c));
                }));
        out.add(toggle("low_health", "gui/feature/character", Material.RED_DYE, has(CombatService.class),
                p -> combat(p).lowHealthEffects, p -> {
                    CombatSettings c = combat(p);
                    c.lowHealthEffects = !c.lowHealthEffects;
                    find(CombatService.class).ifPresent(cs -> cs.saveSettings(p, c));
                }));
        out.add(toggle("compact_hud", "gui/feature/settings", Material.SPYGLASS, has(HudService.class),
                p -> hud(p).compact, p -> editHud(p, h -> h.compact = !h.compact)));
        out.add(toggle("tracker", "gui/feature/journal", Material.WRITABLE_BOOK, has(HudService.class),
                p -> !hud(p).hideTracker, p -> editHud(p, h -> h.hideTracker = !h.hideTracker)));
        out.add(value("hud_scale", "gui/feature/settings", Material.ITEM_FRAME, has(HudService.class),
                p -> Messages.get("ui.settings.value.scale." + hud(p).scaleOrDefault().name().toLowerCase(java.util.Locale.ROOT)),
                (p, right) -> editHud(p, h -> h.scale = h.scaleOrDefault() == HudSettings.Scale.NORMAL
                        ? HudSettings.Scale.COMPACT : HudSettings.Scale.NORMAL)));
        out.add(toggle("text_hud", "gui/feature/settings", Material.NAME_TAG, has(HudService.class),
                p -> hud(p).textMode, p -> editHud(p, h -> h.textMode = !h.textMode)));
        out.add(toggle("tutorial_tips", "gui/info", Material.BOOK, has(TutorialService.class),
                p -> tutorial(p).map(t -> t.tips).orElse(true), p -> editTutorial(p, t -> t.tips = !t.tips)));
        out.add(toggle("tutorial_guidance", "gui/info", Material.COMPASS, has(TutorialService.class),
                p -> tutorial(p).map(t -> t.guidance).orElse(true), p -> editTutorial(p, t -> t.guidance = !t.guidance)));
        // ---- social / system
        out.add(value("chat_channel", "gui/feature/guild", Material.OAK_SIGN, has(ChatService.class),
                p -> find(ChatService.class).map(c -> ChatService.channelName(c.channel(p))).orElse(Component.empty()),
                this::cycleChannel));
        out.add(toggle("party_invites", "gui/feature/party", Material.CAKE, has(ChatService.class),
                p -> social(p).map(s -> s.partyInvites).orElse(true), p -> editSocial(p, s -> s.partyInvites = !s.partyInvites)));
        out.add(toggle("trade_requests", "gui/feature/market", Material.EMERALD, has(ChatService.class),
                p -> social(p).map(s -> s.tradeRequests).orElse(true), p -> editSocial(p, s -> s.tradeRequests = !s.tradeRequests)));
        out.add(value("social_more", "gui/feature/party", Material.PLAYER_HEAD, has(ChatService.class),
                p -> Messages.get("ui.settings.value.open"), (p, right) -> {
                    p.closeInventory();
                    p.performCommand("socialsettings");
                }));
        out.add(value("ui_volume", "gui/feature/settings", Material.NOTE_BLOCK, p -> true,
                p -> Messages.get("ui.settings.value.volume", Text.ph("value", service.settings(p).uiVolume)),
                (p, right) -> editUi(p, u -> u.uiVolume = right ? UiSettings.previousVolume(u.uiVolume) : UiSettings.nextVolume(u.uiVolume))));
        out.add(toggle("welcome", "gui/feature/mail", Material.PAPER, p -> true,
                p -> service.settings(p).welcome, p -> editUi(p, u -> u.welcome = !u.welcome)));
        out.add(toggle("menu_key", "gui/feature/character", Material.KNOWLEDGE_BOOK, p -> service.config().menuKey(),
                p -> service.settings(p).menuKey, p -> editUi(p, u -> u.menuKey = !u.menuKey)));
        out.add(toggle("join_notices", "gui/feature/party", Material.BELL, p -> true,
                p -> service.settings(p).joinNotices, p -> editUi(p, u -> u.joinNotices = !u.joinNotices)));
        // ---- NPC dialogue (docs/modules/hud_dialogue.md §15.2, same data as /대화설정)
        out.add(value("dialogue_speed", "gui/feature/settings", Material.FEATHER, has(HudDialogueService.class),
                p -> Messages.get("ui.settings.value.dialogue_speed." + dialogue(p).speed().name().toLowerCase(java.util.Locale.ROOT)),
                (p, right) -> editDialogue(p, d -> d.textSpeed = cycle(DialogueSettings.Speed.values(), d.speed(), right))));
        out.add(value("dialogue_mode", "gui/feature/settings", Material.OAK_HANGING_SIGN, has(HudDialogueService.class),
                p -> Messages.get("ui.settings.value.dialogue_mode." + dialogue(p).modeOrDefault().name().toLowerCase(java.util.Locale.ROOT)),
                (p, right) -> editDialogue(p, d -> d.mode = cycle(DialogueSettings.Mode.values(), d.modeOrDefault(), right))));
        out.add(toggle("dialogue_hold_chat", "gui/feature/guild", Material.WRITABLE_BOOK, has(HudDialogueService.class),
                p -> dialogue(p).holdChat, p -> editDialogue(p, d -> d.holdChat = !d.holdChat)));
        out.add(toggle("dialogue_mouse_hints", "gui/feature/settings", Material.STONE_BUTTON, has(HudDialogueService.class),
                p -> dialogue(p).mouseHints, p -> editDialogue(p, d -> d.mouseHints = !d.mouseHints)));
        out.add(toggle("dialogue_tick_sound", "gui/feature/settings", Material.NOTE_BLOCK, has(HudDialogueService.class),
                p -> dialogue(p).tickSound, p -> editDialogue(p, d -> d.tickSound = !d.tickSound)));
        return out;
    }

    /** Restores every setting shown here to its default. */
    public void resetAll(Player p) {
        find(CombatService.class).ifPresent(c -> c.saveSettings(p, new CombatSettings()));
        find(HudService.class).ifPresent(h -> h.saveSettings(p, new HudSettings()));
        editTutorial(p, t -> {
            t.tips = true;
            t.guidance = true;
        });
        editSocial(p, s -> {
            s.partyInvites = true;
            s.tradeRequests = true;
        });
        find(ChatService.class).ifPresent(c -> {
            if (social(p).map(s -> s.channel != null && !s.channel.isEmpty()).orElse(false)) c.setChannel(p, null);
        });
        service.saveSettings(p, new UiSettings());
        find(HudDialogueService.class).ifPresent(d -> d.saveSettings(p, new DialogueSettings()));
    }

    // ------------------------------------------------------------------ builders

    private static SettingEntry toggle(String id, String model, Material fallback, Predicate<Player> available,
                                       Function<Player, Boolean> on, java.util.function.Consumer<Player> flip) {
        return new SettingEntry(id, model, fallback, available, on,
                p -> Messages.get(Boolean.TRUE.equals(on.apply(p)) ? "ui.settings.value.on" : "ui.settings.value.off"),
                (p, right) -> flip.accept(p));
    }

    private static SettingEntry value(String id, String model, Material fallback, Predicate<Player> available,
                                      Function<Player, Component> value, BiConsumer<Player, Boolean> click) {
        return new SettingEntry(id, model, fallback, available, null, value, click);
    }

    private Predicate<Player> has(Class<?> type) {
        return p -> plugin.services().find(type).isPresent();
    }

    private <T> Optional<T> find(Class<T> type) {
        return plugin.services().find(type);
    }

    // ------------------------------------------------------------------ module data

    private CombatSettings combat(Player p) {
        return find(CombatService.class).map(c -> c.settings(p)).orElseGet(CombatSettings::new);
    }

    private HudSettings hud(Player p) {
        return find(HudService.class).map(h -> h.settings(p)).orElseGet(HudSettings::new);
    }

    private void editHud(Player p, java.util.function.Consumer<HudSettings> edit) {
        HudService h = find(HudService.class).orElse(null);
        if (h == null) return;
        HudSettings s = h.settings(p);
        edit.accept(s);
        h.saveSettings(p, s);
    }

    private Optional<TutorialSettings> tutorial(Player p) {
        PlayerSession s = plugin.sessions().get(p);
        if (s == null || find(TutorialService.class).isEmpty()) return Optional.empty();
        return Optional.of(s.account().data().get(TutorialService.SETTINGS));
    }

    private void editTutorial(Player p, java.util.function.Consumer<TutorialSettings> edit) {
        PlayerSession s = plugin.sessions().get(p);
        if (s == null || find(TutorialService.class).isEmpty()) return;
        TutorialSettings t = s.account().data().get(TutorialService.SETTINGS);
        edit.accept(t);
        s.account().data().set(TutorialService.SETTINGS, t);
    }

    private Optional<SocialPrefs> social(Player p) {
        PlayerSession s = plugin.sessions().get(p);
        if (s == null || find(ChatService.class).isEmpty()) return Optional.empty();
        return Optional.of(s.account().data().get(SocialContext.PREFS));
    }

    private void editSocial(Player p, java.util.function.Consumer<SocialPrefs> edit) {
        PlayerSession s = plugin.sessions().get(p);
        if (s == null || find(ChatService.class).isEmpty()) return;
        SocialPrefs prefs = s.account().data().get(SocialContext.PREFS);
        edit.accept(prefs);
        s.account().data().set(SocialContext.PREFS, prefs);
    }

    private void editUi(Player p, java.util.function.Consumer<UiSettings> edit) {
        UiSettings u = service.settings(p);
        edit.accept(u);
        service.saveSettings(p, u);
    }

    private DialogueSettings dialogue(Player p) {
        return find(HudDialogueService.class).map(d -> d.settings(p)).orElseGet(DialogueSettings::new);
    }

    private void editDialogue(Player p, java.util.function.Consumer<DialogueSettings> edit) {
        HudDialogueService d = find(HudDialogueService.class).orElse(null);
        if (d == null) return;
        DialogueSettings s = d.settings(p).copy();
        edit.accept(s);
        d.saveSettings(p, s);
    }

    /** Next (left click) or previous (right click) value, wrapping. */
    static <E extends Enum<E>> E cycle(E[] values, E current, boolean back) {
        return values[Math.floorMod(current.ordinal() + (back ? -1 : 1), values.length)];
    }

    private void cycleChannel(Player p, boolean right) {
        ChatService chat = find(ChatService.class).orElse(null);
        if (chat == null) return;
        boolean party = find(PartyService.class).map(ps -> ps.party(p).isPresent()).orElse(false);
        boolean guild = find(GuildService.class).map(gs -> gs.guild(p).isPresent()).orElse(false);
        List<ChatChannel> usable = new ArrayList<>();
        for (ChatChannel ch : CHANNELS) {
            if (ch == ChatChannel.PARTY && !party) continue;
            if (ch == ChatChannel.GUILD && !guild) continue;
            usable.add(ch);
        }
        int i = usable.indexOf(chat.channel(p));
        int step = right ? -1 : 1;
        ChatChannel next = usable.get(Math.floorMod((i < 0 ? 0 : i) + step, usable.size()));
        chat.setChannel(p, next);
    }
}
