package gg.resona.progression;

import gg.resona.ResonaPlugin;
import gg.resona.core.economy.WalletService;
import gg.resona.hud.HudService;
import gg.resona.item.ItemService;
import gg.resona.mob.MobService;
import gg.resona.npc.DialogueService;
import gg.resona.npc.NpcService;
import gg.resona.profile.PlayerSession;
import gg.resona.social.FriendService;
import gg.resona.social.GuildService;
import gg.resona.social.PartyService;
import gg.resona.zone.ZoneService;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

import java.util.function.Supplier;

/**
 * Shared state of the progression module: plugin, live config and content, and the services of other modules it
 * reads. Optional services are null when their module is disabled.
 */
public final class Ctx {

    public final ResonaPlugin plugin;
    private final Supplier<ProgressionConfig> config;
    private final Supplier<ProgressionContent> content;
    public final @Nullable HudService hud;
    public final @Nullable ItemService items;
    public final @Nullable WalletService wallet;
    public final @Nullable MobService mobs;
    public final @Nullable ZoneService zones;
    public final @Nullable DialogueService dialogue;
    public final @Nullable NpcService npcs;
    public final @Nullable GuildService guilds;
    public final @Nullable PartyService parties;
    public final @Nullable FriendService friends;

    Ctx(ResonaPlugin plugin, Supplier<ProgressionConfig> config, Supplier<ProgressionContent> content) {
        this.plugin = plugin;
        this.config = config;
        this.content = content;
        var s = plugin.services();
        hud = s.find(HudService.class).orElse(null);
        items = s.find(ItemService.class).orElse(null);
        wallet = s.find(WalletService.class).orElse(null);
        mobs = s.find(MobService.class).orElse(null);
        zones = s.find(ZoneService.class).orElse(null);
        dialogue = s.find(DialogueService.class).orElse(null);
        npcs = s.find(NpcService.class).orElse(null);
        guilds = s.find(GuildService.class).orElse(null);
        parties = s.find(PartyService.class).orElse(null);
        friends = s.find(FriendService.class).orElse(null);
    }

    public ProgressionConfig config() {
        return config.get();
    }

    public ProgressionContent content() {
        return content.get();
    }

    /** The player's session with a loaded character, or null. */
    public @Nullable PlayerSession session(Player p) {
        PlayerSession s = plugin.sessions().active(p);
        return s != null && s.hasCharacter() && !s.isLoading() ? s : null;
    }
}
