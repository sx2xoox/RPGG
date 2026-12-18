package gg.resona.cosmetic.ui;

import gg.resona.core.action.ActionRegistry;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.cosmetic.CosmeticService;
import gg.resona.cosmetic.Kind;
import gg.resona.profile.PlayerSession;
import gg.resona.progression.title.TitleService;
import gg.resona.ui.menu.Button;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Collection overview (수집): looks, dyes, pets, mounts, titles and the token exchange. Each tile shows owned/total
 * and the newest entries, and opens its own screen.
 */
public final class CollectionMenu extends CosmeticMenu {

    public static final int SLOT_APPEARANCE = 11;
    public static final int SLOT_DYE = 13;
    public static final int SLOT_PET = 15;
    public static final int SLOT_MOUNT = 29;
    public static final int SLOT_TITLE = 31;
    public static final int SLOT_EXCHANGE = 33;

    private final Screens screens;

    public CollectionMenu(Player viewer, CosmeticService svc, Screens screens, @Nullable Runnable back) {
        super(viewer, svc, "menu.bg.cosmetic_collection", back);
        this.screens = screens;
    }

    @Override
    protected Component heading() {
        return Messages.get("cosmetic.collection.title");
    }

    @Override
    protected void render(PlayerSession s) {
        Runnable self = reopen();
        set(SLOT_APPEARANCE, tile(s, Kind.APPEARANCE, "gui/cosmetic/tab_appearance", Material.LEATHER_CHESTPLATE,
                () -> screens.wardrobe(viewer, self)));
        set(SLOT_DYE, tile(s, Kind.DYE, "gui/cosmetic/tab_dye", Material.CYAN_DYE, () -> screens.wardrobeDyes(viewer, self)));
        set(SLOT_PET, tile(s, Kind.PET, "gui/cosmetic/tab_pet", Material.PARROT_SPAWN_EGG, () -> screens.pets(viewer, self)));
        set(SLOT_MOUNT, tile(s, Kind.MOUNT, "gui/cosmetic/tab_mount", Material.SADDLE, () -> screens.mounts(viewer, self)));
        titles(s, self);
        int tokens = svc.tokens(s);
        List<Component> ex = new ArrayList<>();
        ex.add(line("cosmetic.collection.tokens", Text.ph("tokens", tokens)));
        ex.add(Component.empty());
        ex.addAll(lines("cosmetic.collection.exchange_lore"));
        ex.add(Component.empty());
        ex.add(line("cosmetic.ui.open_hint"));
        set(SLOT_EXCHANGE, Button.silent(icon("gui/cosmetic/tab_exchange", Material.GOLD_NUGGET, line("cosmetic.collection.exchange"), ex),
                ctx -> {
                    click();
                    screens.exchange(viewer, self);
                }));
        backButton();
        int have = 0;
        int total = 0;
        for (Kind k : Kind.values()) {
            have += svc.count(s, k);
            total += svc.total(k);
        }
        List<Component> info = new ArrayList<>();
        info.add(line("cosmetic.collection.total", Text.ph("have", have), Text.ph("total", total)));
        info.add(bar(have, total, 12));
        info.add(Component.empty());
        info.addAll(lines("cosmetic.collection.rules"));
        set(49, Button.display(icon("gui/info", Material.BOOK, line("cosmetic.collection.info"), info)));
    }

    private Button tile(PlayerSession s, Kind kind, String model, Material fallback, Runnable open) {
        int have = svc.count(s, kind);
        int total = svc.total(kind);
        List<Component> lore = new ArrayList<>();
        lore.add(line("cosmetic.collection.owned", Text.ph("have", have), Text.ph("total", total)));
        lore.add(bar(have, total, 10));
        List<String> recent = svc.recent(s, kind, 3);
        if (!recent.isEmpty()) {
            lore.add(Component.empty());
            lore.add(line("cosmetic.collection.recent"));
            for (String n : recent) lore.add(line("cosmetic.collection.recent_line", Text.ph("name", n)));
        }
        lore.add(Component.empty());
        lore.addAll(lines("cosmetic.collection.lore." + kind.id()));
        lore.add(Component.empty());
        lore.add(line("cosmetic.ui.open_hint"));
        boolean fresh = svc.peek(s).fresh.stream().anyMatch(f -> f.startsWith(kind.id() + ":"));
        Component name = line(fresh ? "cosmetic.collection.tile_fresh" : "cosmetic.collection.tile",
                Text.ph("name", Messages.get("cosmetic.kind." + kind.id())));
        return Button.silent(icon(model, fallback, name, lore, fresh), ctx -> {
            click();
            open.run();
        });
    }

    private void titles(PlayerSession s, Runnable self) {
        TitleService titles = svc.plugin().services().find(TitleService.class).orElse(null);
        if (titles == null) return;
        int have = titles.ownedCount(s);
        int total = 0;
        for (var t : titles.all()) if (!t.hidden() || titles.owns(s, t.id())) total++;
        List<Component> lore = new ArrayList<>();
        lore.add(line("cosmetic.collection.owned", Text.ph("have", have), Text.ph("total", total)));
        lore.add(bar(have, total, 10));
        String eq = titles.equipped(s);
        var cur = titles.def(eq);
        if (cur != null) lore.add(line("cosmetic.collection.title_worn", Text.ph("title", titles.name(cur))));
        lore.add(Component.empty());
        lore.addAll(lines("cosmetic.collection.lore.title"));
        lore.add(Component.empty());
        lore.add(line("cosmetic.ui.open_hint"));
        set(SLOT_TITLE, Button.silent(icon("gui/cosmetic/tab_title", Material.NAME_TAG,
                line("cosmetic.collection.tile", Text.ph("name", Messages.get("cosmetic.kind.title"))), lore), ctx -> {
            click();
            ActionRegistry.of(svc.plugin().services()).run(viewer, "titles");
        }));
    }
}
