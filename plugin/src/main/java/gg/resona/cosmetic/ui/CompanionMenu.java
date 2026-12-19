package gg.resona.cosmetic.ui;

import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.cosmetic.CosmeticService;
import gg.resona.cosmetic.Kind;
import gg.resona.cosmetic.companion.MountController;
import gg.resona.cosmetic.companion.PetController;
import gg.resona.cosmetic.model.CosmeticDef;
import gg.resona.cosmetic.model.MountDef;
import gg.resona.cosmetic.model.PetDef;
import gg.resona.profile.PlayerSession;
import gg.resona.ui.menu.Button;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Pets and mounts (동료): tabs at slots 0 (pets) and 9 (mounts), the companion out now at 19, the collection grid,
 * and bottom buttons: put away / ride (47), hide others' pets (51), token exchange (53).
 */
public final class CompanionMenu extends CosmeticMenu {

    public static final int CURRENT = 19;

    private final PetController pets;
    private final MountController mounts;
    private final Screens screens;
    private Kind tab;
    private int page;
    private boolean seen;

    public CompanionMenu(Player viewer, CosmeticService svc, PetController pets, MountController mounts, Screens screens,
                         Kind tab, @Nullable Runnable back) {
        super(viewer, svc, "menu.bg.cosmetic_companions", back);
        this.pets = pets;
        this.mounts = mounts;
        this.screens = screens;
        this.tab = tab == Kind.MOUNT ? Kind.MOUNT : Kind.PET;
    }

    @Override
    protected Component heading() {
        return Messages.get(tab == Kind.PET ? "cosmetic.pet.title" : "cosmetic.mount.title");
    }

    @Override
    protected void render(PlayerSession s) {
        tabButton(s, 0, Kind.PET, "gui/cosmetic/tab_pet", Material.PARROT_SPAWN_EGG);
        tabButton(s, 9, Kind.MOUNT, "gui/cosmetic/tab_mount", Material.SADDLE);
        if (tab == Kind.PET) renderPets(s);
        else renderMounts(s);
        backButton();
        set(53, Button.silent(icon("gui/cosmetic/tab_exchange", Material.GOLD_NUGGET, line("cosmetic.collection.exchange"),
                List.of(line("cosmetic.collection.tokens", Text.ph("tokens", svc.tokens(s))), Component.empty(), line("cosmetic.ui.open_hint"))),
                ctx -> {
                    click();
                    screens.exchange(viewer, reopen());
                }));
        if (!seen) {
            seen = true;
            Kind k = tab;
            svc.plugin().sync(() -> {
                PlayerSession now = svc.session(viewer);
                if (now != null) svc.markSeen(now, k);
            });
        }
    }

    private void tabButton(PlayerSession s, int slot, Kind kind, String model, Material fallback) {
        boolean on = tab == kind;
        List<Component> lore = List.of(line("cosmetic.collection.owned", Text.ph("have", svc.count(s, kind)), Text.ph("total", svc.total(kind))));
        set(slot, Button.silent(icon(model, fallback, line(on ? "cosmetic.ui.tab_on" : "cosmetic.ui.tab_off",
                Text.ph("name", Messages.get("cosmetic.kind." + kind.id()))), lore, on), ctx -> {
            if (tab == kind) return;
            tab = kind;
            page = 0;
            seen = false;
            click();
            open(); // title changes with the tab
        }));
    }

    private void grid(List<Button> cells) {
        int pages = Math.max(1, (cells.size() + GRID.length - 1) / GRID.length);
        page = Math.clamp(page, 0, pages - 1);
        for (int i = 0; i < GRID.length; i++) {
            int idx = page * GRID.length + i;
            if (idx >= cells.size()) break;
            set(GRID[i], cells.get(idx));
        }
        pager(page, pages, () -> {
            page--;
            click();
            refresh();
        }, () -> {
            page++;
            click();
            refresh();
        });
        set(49, Button.display(icon("gui/page", Material.PAPER, line("cosmetic.ui.page", Text.ph("page", page + 1), Text.ph("pages", pages)),
                List.of())));
    }

    private List<Component> common(PlayerSession s, CosmeticDef d, boolean owned) {
        List<Component> lore = new ArrayList<>();
        lore.add(line("cosmetic.ui.rarity_region", Text.ph("rarity", Messages.get("item.rarity." + d.rarity().id())),
                Text.ph("region", Messages.get("cosmetic.region." + d.region()))));
        if (!d.description().isEmpty()) {
            lore.add(Component.empty());
            lore.addAll(text(d.description()));
        }
        if (!owned) {
            lore.add(Component.empty());
            lore.addAll(sources(d.sources()));
        }
        return lore;
    }

    private Component name(PlayerSession s, CosmeticDef d, boolean owned) {
        if (!owned) return line("cosmetic.ui.locked_name", Text.ph("name", d.name()));
        return line(svc.isFresh(s, d.kind(), d.id()) ? "cosmetic.ui.fresh_name" : "cosmetic.ui.name",
                Text.ph("name", d.name()), Text.ph("rarity", Messages.get("item.rarity." + d.rarity().id())));
    }

    // ------------------------------------------------------------------ pets

    private void renderPets(PlayerSession s) {
        PetDef out = pets.active(viewer);
        List<Button> cells = new ArrayList<>();
        for (CosmeticDef c : svc.defs(Kind.PET)) {
            PetDef d = (PetDef) c;
            boolean owned = svc.owns(s, Kind.PET, d.id());
            if (!owned && d.hidden()) continue;
            boolean active = out != null && out.id().equals(d.id());
            List<Component> lore = common(s, d, owned);
            if (owned) {
                lore.add(line("cosmetic.pet.movement", Text.ph("movement", Messages.get("cosmetic.pet.move." + d.movement().name().toLowerCase(Locale.ROOT)))));
                lore.add(Component.empty());
                lore.add(line(active ? "cosmetic.pet.active_hint" : "cosmetic.pet.summon_hint"));
            }
            String model = owned ? "cosmetic/pet/" + d.id() : "gui/cosmetic/locked_pet";
            var icon = icon(model, owned ? Material.PARROT_SPAWN_EGG : Material.GRAY_DYE, name(s, d, owned), lore, active);
            if (!owned) cells.add(Button.display(icon));
            else cells.add(Button.silent(icon, ctx -> togglePet(d, active)));
        }
        grid(cells);
        List<Component> cur = new ArrayList<>();
        if (out == null) cur.addAll(lines("cosmetic.pet.none_out"));
        else {
            cur.add(line("cosmetic.pet.out_now", Text.ph("name", out.name())));
            cur.addAll(lines("cosmetic.pet.rules"));
        }
        set(CURRENT, Button.display(icon(out == null ? "gui/cosmetic/pet_empty" : "cosmetic/pet/" + out.id(), Material.LEAD,
                line("cosmetic.pet.current"), cur)));
        if (out != null) {
            set(47, Button.of(icon("gui/cancel", Material.BARRIER, line("cosmetic.pet.dismiss"), List.of()), ctx -> {
                PlayerSession now = svc.session(viewer);
                pets.dismiss(viewer, now, true);
                Messages.send(viewer, "cosmetic.pet.dismissed", Text.ph("name", out.name()));
                refresh();
            }));
        } else {
            // the footer seat stays explained when there is nothing to put away (ART 17.9: blank tooltip carrier)
            set(47, Button.display(gg.resona.ui.screen.Art.blank(line("cosmetic.pet.dismiss"), lines("cosmetic.pet.none_out"))));
        }
        boolean hide = svc.peek(s).hideOthersPets;
        List<Component> hl = new ArrayList<>(lines("cosmetic.pet.hide_lore"));
        hl.add(Component.empty());
        hl.add(line(hide ? "cosmetic.ui.toggle_on" : "cosmetic.ui.toggle_off"));
        set(51, Button.of(icon(hide ? "gui/cosmetic/eye_closed" : "gui/cosmetic/eye_open", hide ? Material.ENDER_EYE : Material.ENDER_PEARL,
                line("cosmetic.pet.hide_others"), hl, hide), ctx -> {
            PlayerSession now = svc.session(viewer);
            if (now == null) return;
            svc.plugin().getServer().getScheduler().runTask(svc.plugin(), () -> pets.applyVisibility(viewer));
            now.account().get(CosmeticService.COLLECTION).hideOthersPets = !hide;
            refresh();
        }));
    }

    private void togglePet(PetDef d, boolean active) {
        PlayerSession now = svc.session(viewer);
        if (now == null) return;
        if (active) {
            pets.dismiss(viewer, now, true);
            Messages.send(viewer, "cosmetic.pet.dismissed", Text.ph("name", d.name()));
        } else {
            PetController.Result r = pets.summon(now, d.id(), true);
            if (r == PetController.Result.OK) {
                viewer.playSound(viewer.getLocation(), Sound.ENTITY_ALLAY_ITEM_GIVEN, 0.6f, 1.3f);
                Messages.send(viewer, "cosmetic.pet.summoned", Text.ph("name", d.name()));
            } else {
                deny();
                Messages.send(viewer, "cosmetic.pet.refuse." + r.name().toLowerCase(Locale.ROOT));
            }
        }
        refresh();
    }

    // ------------------------------------------------------------------ mounts

    private void renderMounts(PlayerSession s) {
        String fav = s.character().peek(CosmeticService.COMPANION).mount;
        MountDef riding = mounts.riding(viewer);
        List<Button> cells = new ArrayList<>();
        for (CosmeticDef c : svc.defs(Kind.MOUNT)) {
            MountDef d = (MountDef) c;
            boolean owned = svc.owns(s, Kind.MOUNT, d.id());
            if (!owned && d.hidden()) continue;
            List<Component> lore = common(s, d, owned);
            if (owned) {
                lore.add(Component.empty());
                lore.add(line(d.id().equals(fav) ? "cosmetic.mount.fav_hint" : "cosmetic.mount.ride_hint"));
            }
            String model = owned ? "cosmetic/mount/" + d.id() : "gui/cosmetic/locked_mount";
            var icon = icon(model, owned ? Material.SADDLE : Material.GRAY_DYE, name(s, d, owned), lore, d.id().equals(fav));
            if (!owned) cells.add(Button.display(icon));
            else cells.add(Button.silent(icon, ctx -> ride(d)));
        }
        grid(cells);
        MountDef favDef = svc.mount(fav);
        List<Component> cur = new ArrayList<>();
        if (favDef == null) cur.addAll(lines("cosmetic.mount.none_fav"));
        else cur.add(line("cosmetic.mount.fav_now", Text.ph("name", favDef.name())));
        cur.add(Component.empty());
        cur.addAll(lines("cosmetic.mount.speed", Text.ph("speed", mounts.speedText())));
        cur.add(Component.empty());
        cur.addAll(lines("cosmetic.mount.rules"));
        set(CURRENT, Button.display(icon(favDef == null ? "gui/cosmetic/mount_empty" : "cosmetic/mount/" + favDef.id(), Material.SADDLE,
                line("cosmetic.mount.current"), cur)));
        if (riding != null) {
            set(47, Button.of(icon("gui/cancel", Material.BARRIER, line("cosmetic.mount.get_off"), List.of()), ctx -> {
                mounts.dismount(viewer, MountController.Reason.VOLUNTARY);
                refresh();
            }));
        } else {
            set(47, Button.display(gg.resona.ui.screen.Art.blank(line("cosmetic.mount.get_off"), lines("cosmetic.mount.not_riding"))));
        }
    }

    private void ride(MountDef d) {
        PlayerSession now = svc.session(viewer);
        if (now == null) return;
        MountController.Refusal r = mounts.summon(now, d.id());
        if (r == MountController.Refusal.NONE) {
            viewer.closeInventory();
        } else {
            deny();
            Messages.send(viewer, "cosmetic.mount.refuse." + r.name().toLowerCase(Locale.ROOT), Text.ph("seconds", mounts.cooldownSeconds(viewer)));
            refresh();
        }
    }
}
