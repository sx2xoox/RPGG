package gg.resona.social.friend;

import gg.resona.core.text.Messages;
import gg.resona.social.Social;
import gg.resona.social.chat.ChatChannel;
import gg.resona.social.common.Icons;
import gg.resona.social.common.Lore;
import gg.resona.social.common.SocialContext;
import gg.resona.social.common.SocialPrefs;
import gg.resona.ui.menu.Button;
import gg.resona.ui.menu.Menu;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * Social settings ({@code menu.bg.settings}, 5 rows): two columns of four (icon r·9+1 / r·9+5, toggle r·9+3 / r·9+7);
 * 36 back, 44 help. Account-wide.
 */
public final class SettingsMenu extends Menu {

    private record Entry(String key, String model, Material fallback, Predicate<SocialPrefs> get, Consumer<SocialPrefs> flip) {
    }

    private final Social social;
    private final Runnable back;

    public SettingsMenu(Player viewer, Social social, Runnable back) {
        super(viewer, 5);
        this.social = social;
        this.back = back;
    }

    @Override
    protected Component title() {
        return Menu.title(Icons.background("menu.bg.settings", "menu.bg.generic_5"), Messages.get("social.settings.title"));
    }

    private List<Entry> entries() {
        return List.of(
                new Entry("party_invites", "gui/feature/party", Material.CAKE, p -> p.partyInvites, p -> p.partyInvites = !p.partyInvites),
                new Entry("guild_invites", "gui/feature/guild", Material.WHITE_BANNER, p -> p.guildInvites, p -> p.guildInvites = !p.guildInvites),
                new Entry("trade_requests", "gui/feature/market", Material.EMERALD, p -> p.tradeRequests, p -> p.tradeRequests = !p.tradeRequests),
                new Entry("friend_notify", "gui/feature/character", Material.BELL, p -> p.friendNotify, p -> p.friendNotify = !p.friendNotify),
                new Entry("party_frames", "gui/feature/party", Material.RED_BANNER, p -> p.partyFrames, p -> p.partyFrames = !p.partyFrames),
                new Entry("global_chat", "gui/feature/mail", Material.PAPER, p -> !p.hidden.contains(ChatChannel.GLOBAL.id()),
                        p -> flipHidden(p, ChatChannel.GLOBAL)),
                new Entry("trade_chat", "gui/feature/market", Material.GOLD_NUGGET, p -> !p.hidden.contains(ChatChannel.TRADE.id()),
                        p -> flipHidden(p, ChatChannel.TRADE)));
    }

    private static void flipHidden(SocialPrefs p, ChatChannel c) {
        if (!p.hidden.remove(c.id())) p.hidden.add(c.id());
    }

    @Override
    protected void render() {
        SocialPrefs prefs = social.ctx().prefs(viewer);
        set(36, Button.of(Icons.icon(back == null ? "gui/close" : "gui/back", Material.ARROW,
                Messages.item(back == null ? "social.common.close" : "social.common.back"), List.of()), c -> {
            if (back != null) back.run();
            else viewer.closeInventory();
        }));
        set(44, Button.display(Icons.icon("gui/info", Material.BOOK, Messages.item("social.settings.help"), Lore.lines("social.settings.help_lore"))));
        if (prefs == null) return;
        List<Entry> list = entries();
        for (int i = 0; i < list.size(); i++) {
            Entry e = list.get(i);
            int row = i / 2;
            int icon = row * 9 + (i % 2 == 0 ? 1 : 5);
            int toggle = row * 9 + (i % 2 == 0 ? 3 : 7);
            set(icon, Button.display(Icons.icon(e.model(), e.fallback(), Messages.item("social.settings." + e.key()),
                    List.of(Messages.item("social.settings." + e.key() + "_desc")))));
            boolean on = e.get().test(prefs);
            set(toggle, Button.of(toggle(on), c -> {
                e.flip().accept(prefs);
                changed();
            }));
        }
        // whispers: three states
        int i = list.size();
        int row = i / 2;
        int icon = row * 9 + (i % 2 == 0 ? 1 : 5);
        int toggle = row * 9 + (i % 2 == 0 ? 3 : 7);
        set(icon, Button.display(Icons.icon("gui/feature/mail", Material.FEATHER, Messages.item("social.settings.whispers"),
                List.of(Messages.item("social.settings.whispers_desc")))));
        SocialPrefs.Whispers w = prefs.whispers == null ? SocialPrefs.Whispers.ALL : prefs.whispers;
        String id = w.name().toLowerCase(java.util.Locale.ROOT);
        set(toggle, Button.of(Icons.icon(w == SocialPrefs.Whispers.NONE ? "gui/toggle_off" : "gui/toggle_on",
                w == SocialPrefs.Whispers.NONE ? Material.GRAY_DYE : w == SocialPrefs.Whispers.FRIENDS ? Material.YELLOW_DYE : Material.LIME_DYE,
                Messages.item("social.settings.whispers_" + id), List.of(Messages.item("social.settings.whispers_click"))), c -> {
            prefs.whispers = SocialPrefs.Whispers.values()[(w.ordinal() + 1) % SocialPrefs.Whispers.values().length];
            changed();
        }));
    }

    private void changed() {
        var s = social.ctx().session(viewer);
        if (s != null) s.account().data().markDirty();
        social.chat().refresh(viewer);
        social.parties().party(viewer).ifPresent(p -> social.parties().refresh(p));
        SocialContext.ping(viewer);
        refresh();
    }

    private static ItemStack toggle(boolean on) {
        return Icons.icon(on ? "gui/toggle_on" : "gui/toggle_off", on ? Material.LIME_DYE : Material.GRAY_DYE,
                Messages.item(on ? "social.common.on" : "social.common.off"), List.of(Messages.item("social.common.click_toggle")));
    }
}
