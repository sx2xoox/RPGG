package gg.resona.ui.hub;

import gg.resona.core.balance.Balance;
import gg.resona.core.economy.Currency;
import gg.resona.core.economy.WalletService;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.core.util.Formats;
import gg.resona.profile.CharacterRecord;
import gg.resona.profile.LevelService;
import gg.resona.profile.PlayerSession;
import gg.resona.ui.MainMenuService;
import gg.resona.ui.MainMenuService.Unavailable;
import gg.resona.ui.UiConfig;
import gg.resona.ui.common.UiKit;
import gg.resona.ui.menu.Button;
import gg.resona.ui.menu.Menu;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * The main menu (6 rows, {@code menu.bg.main}): four pillars of tiles from {@code content/main_menu}, pillar
 * medallions (tooltip-only), and the bottom bar: character select (45), player summary (49), settings (53).
 */
public final class HubMenu extends Menu {

    public static final int ROWS = 6;
    public static final int SLOT_SELECT = 45;
    public static final int SLOT_SUMMARY = 49;
    public static final int SLOT_SETTINGS = 53;
    public static final String BACKGROUND = "menu.bg.main";

    private final MainMenuService service;

    public HubMenu(Player viewer, MainMenuService service) {
        super(viewer, ROWS);
        this.service = service;
    }

    /** Slots hub tiles may not use: the bottom bar and the configured pillar medallions. */
    public static Set<Integer> reservedSlots(UiConfig config) {
        Set<Integer> out = new HashSet<>(Set.of(SLOT_SELECT, SLOT_SUMMARY, SLOT_SETTINGS));
        out.addAll(config.columns().keySet());
        return out;
    }

    @Override
    protected Component title() {
        return Menu.title(UiKit.background(BACKGROUND, ROWS), Messages.get("ui.hub.title"));
    }

    @Override
    protected void render() {
        PlayerSession s = service.plugin().sessions().active(viewer);
        if (s == null) return;
        Set<Integer> reserved = reservedSlots(service.config());
        for (Map.Entry<Integer, String> col : service.config().columns().entrySet()) {
            String key = "ui.hub.column." + col.getValue();
            ItemStack hint = UiKit.hint(Messages.item(key + ".name"),
                    Messages.has(key + ".lore") ? UiKit.lines(key + ".lore") : List.of());
            if (hint != null) set(col.getKey(), Button.display(hint));
        }
        for (HubEntry e : service.entries()) {
            if (reserved.contains(e.slot())) continue;
            Unavailable why = service.availability(viewer, e);
            if (why == Unavailable.HIDDEN) continue;
            set(e.slot(), tile(e, why));
        }
        HubTarget select = new HubTarget.Builtin(HubTarget.Builtin.Id.CHARACTER_SELECT);
        if (service.availability(viewer, select) != Unavailable.HIDDEN) {
            set(SLOT_SELECT, builtin("select", "gui/feature/character_select", Material.OAK_DOOR, select));
        }
        set(SLOT_SETTINGS, builtin("settings", "gui/feature/settings", Material.COMPARATOR,
                new HubTarget.Builtin(HubTarget.Builtin.Id.SETTINGS)));
        set(SLOT_SUMMARY, Button.of(summary(s), ctx -> service.openCharacter(viewer, this::back)));
    }

    private void back() {
        service.openHub(viewer);
    }

    private Button tile(HubEntry e, Unavailable why) {
        Component name = e.name() != null ? Text.item(e.name()) : Messages.item(e.nameKey());
        List<Component> lore = new ArrayList<>();
        if (e.lore() != null) {
            for (String l : e.lore().split("<newline>|\n")) lore.add(Text.item(l));
        } else if (Messages.has(e.loreKey())) {
            lore.addAll(UiKit.lines(e.loreKey()));
        }
        int badge = service.badge(viewer, e.badge());
        if (badge > 0) {
            lore.add(Component.empty());
            lore.add(UiKit.line("ui.hub.badge." + e.badge().id(), Text.ph("count", Formats.integer(badge))));
        }
        boolean dim = why != Unavailable.NONE;
        lore.add(Component.empty());
        lore.add(dim ? UiKit.line("ui.hub.lore." + why.name().toLowerCase(Locale.ROOT)) : UiKit.line("ui.hub.click.open"));
        ItemStack icon = UiKit.icon(e.model(), e.fallback(), name, lore, badge > 0 && !dim, dim);
        return Button.of(icon, ctx -> service.open(viewer, e.target(), this::back));
    }

    private Button builtin(String key, String model, Material fallback, HubTarget target) {
        Unavailable why = service.availability(viewer, target);
        List<Component> lore = new ArrayList<>(UiKit.lines("ui.hub." + key + ".lore"));
        boolean dim = why != Unavailable.NONE && why != Unavailable.HIDDEN;
        if (dim) {
            lore.add(Component.empty());
            lore.add(UiKit.line("ui.hub.lore." + why.name().toLowerCase(Locale.ROOT)));
        }
        ItemStack icon = UiKit.icon(model, fallback, Messages.item("ui.hub." + key + ".name"), lore, false, dim);
        return Button.of(icon, ctx -> service.open(viewer, target, this::back));
    }

    private ItemStack summary(PlayerSession s) {
        CharacterRecord c = s.character();
        List<Component> lore = new ArrayList<>();
        lore.add(UiKit.line("ui.hub.summary.class", Text.ph("class", service.classLabel(s))));
        double progress = LevelService.progress(c);
        String pct = Formats.decimal(Math.clamp(progress, 0, 1) * 100) + "%";
        if (c.level() >= Balance.MAX_LEVEL) {
            lore.add(UiKit.line("ui.hub.summary.paragon", Text.ph("paragon", c.paragon()),
                    Text.ph("bar", UiKit.bar(progress, 10)), Text.ph("pct", pct)));
        } else {
            lore.add(UiKit.line("ui.hub.summary.level", Text.ph("bar", UiKit.bar(progress, 10)), Text.ph("pct", pct)));
        }
        long gold = service.plugin().services().find(WalletService.class).map(w -> w.balance(s, Currency.GOLD)).orElse(0L);
        lore.add(UiKit.line("ui.hub.summary.gold", Text.ph("amount", Formats.integer(gold))));
        lore.add(UiKit.line("ui.hub.summary.playtime", Text.ph("time", Formats.duration(c.playtimeSeconds()))));
        if (service.config().menuKey() && service.settings(viewer).menuKey) {
            lore.add(Component.empty());
            lore.add(UiKit.line("ui.hub.summary.keybind"));
        }
        lore.add(Component.empty());
        lore.add(UiKit.line("ui.hub.summary.click"));
        Component name = Messages.item("ui.hub.summary.name",
                Text.ph("name", viewer.getName()), Text.ph("level", c.level()));
        return UiKit.head(viewer, name, lore);
    }
}
