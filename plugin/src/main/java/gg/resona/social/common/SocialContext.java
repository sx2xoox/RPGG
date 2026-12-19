package gg.resona.social.common;

import gg.resona.ResonaPlugin;
import gg.resona.clazz.ClassService;
import gg.resona.clazz.model.ClassDef;
import gg.resona.core.text.Glyphs;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.hud.HudService;
import gg.resona.hud.Toast;
import gg.resona.item.ItemService;
import gg.resona.profile.DataKey;
import gg.resona.profile.PlayerSession;
import gg.resona.social.SocialConfig;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.entity.Player;

import java.util.UUID;
import java.util.function.BiPredicate;

/**
 * Shared state of the social module: plugin, configuration, data keys, optional services of other modules and small
 * presentation helpers. Main-thread only unless stated.
 */
public final class SocialContext {

    public static final DataKey<SocialPrefs> PREFS = DataKey.account("social.prefs", SocialPrefs.class, SocialPrefs::new);
    public static final DataKey<SocialCharData> CHAR = DataKey.character("social.character", SocialCharData.class, SocialCharData::new);

    private final ResonaPlugin plugin;
    private volatile SocialConfig config;
    private volatile BiPredicate<UUID, UUID> blocks = (a, b) -> false;

    public SocialContext(ResonaPlugin plugin, SocialConfig config) {
        this.plugin = plugin;
        this.config = config;
    }

    public ResonaPlugin plugin() {
        return plugin;
    }

    public SocialConfig config() {
        return config;
    }

    public void config(SocialConfig c) {
        this.config = c;
    }

    public long now() {
        return System.currentTimeMillis();
    }

    /** Session with a loaded character, or null. */
    public PlayerSession active(Player p) {
        return p == null ? null : plugin.sessions().active(p);
    }

    public PlayerSession session(Player p) {
        return p == null ? null : plugin.sessions().get(p);
    }

    /** Account prefs (any session, also without a character). Null when the player has no session. */
    public SocialPrefs prefs(Player p) {
        PlayerSession s = session(p);
        return s == null ? null : s.account().get(PREFS);
    }

    /** Whether {@code viewer} blocked {@code other} (friend module). Thread-safe. */
    public boolean blocks(UUID viewer, UUID other) {
        return blocks.test(viewer, other);
    }

    public void blockCheck(BiPredicate<UUID, UUID> check) {
        this.blocks = check;
    }

    // ------------------------------------------------------------------ optional services

    public HudService hud() {
        return plugin.services().find(HudService.class).orElse(null);
    }

    public ItemService items() {
        return plugin.services().find(ItemService.class).orElse(null);
    }

    public ClassService classes() {
        return plugin.services().find(ClassService.class).orElse(null);
    }

    // ------------------------------------------------------------------ presentation

    /** Class name in its colour ("뱅가드"), or the "no class" label. */
    public Component className(String classId) {
        ClassService cs = classes();
        if (classId != null && cs != null) {
            ClassDef d = cs.find(classId).orElse(null);
            if (d != null) return Text.mm("<c:" + d.color() + ">" + Text.escape(d.name()) + "</c:" + d.color() + ">");
        }
        return Messages.get("social.common.no_class");
    }

    /** Inline 9×9 class emblem glyph, empty when unknown. */
    public static Component emblem(String classId) {
        if (classId == null || !Glyphs.has("icon.class." + classId)) return Component.empty();
        return Glyphs.of("icon.class." + classId);
    }

    /** Sends a lang message. */
    public static void send(Player p, String key, TagResolver... r) {
        if (p != null && p.isOnline()) p.sendMessage(Messages.get(key, r));
    }

    /**
     * HUD toast that accompanies a chat line already sent (the toast repeats it in short form). Without the hud module
     * the chat line stands alone. {@code dedupe} (nullable) replaces an earlier toast of the same key instead of
     * stacking.
     */
    public void toast(Player p, Toast.Kind kind, String dedupe, String key, TagResolver... r) {
        if (p == null || !p.isOnline()) return;
        HudService hud = hud();
        if (hud == null) return;
        Toast t = Toast.of(kind, Messages.get(key, r));
        hud.notify(p, dedupe == null ? t : t.withKey(dedupe));
    }

    public static void ping(Player p) {
        p.playSound(Sound.sound(org.bukkit.Sound.BLOCK_NOTE_BLOCK_BELL, Sound.Source.MASTER, 0.6f, 1.6f));
    }

    public static void deny(Player p) {
        p.playSound(Sound.sound(org.bukkit.Sound.BLOCK_NOTE_BLOCK_BASS, Sound.Source.MASTER, 0.6f, 0.7f));
    }

    public static void success(Player p) {
        p.playSound(Sound.sound(org.bukkit.Sound.ENTITY_EXPERIENCE_ORB_PICKUP, Sound.Source.MASTER, 0.6f, 1.2f));
    }
}
