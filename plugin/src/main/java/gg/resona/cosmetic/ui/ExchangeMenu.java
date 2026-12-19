package gg.resona.cosmetic.ui;

import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.cosmetic.CosmeticService;
import gg.resona.cosmetic.Kind;
import gg.resona.cosmetic.model.CosmeticDef;
import gg.resona.profile.PlayerSession;
import gg.resona.ui.menu.Button;
import gg.resona.ui.screen.Art;
import gg.resona.ui.screen.ConfirmScreen;
import gg.resona.ui.screen.Screen;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Token exchange (증표 교환): cosmetics with a {@code tokens} source, bought with cosmetic tokens earned from
 * achievements. The same tokens buy token titles, so the player chooses. Spending and granting happen together.
 */
public final class ExchangeMenu extends CosmeticMenu {

    private static final Kind[] KINDS = {Kind.PET, Kind.MOUNT, Kind.DYE};
    private static final String[] MODELS = {"gui/cosmetic/tab_pet", "gui/cosmetic/tab_mount", "gui/cosmetic/tab_dye"};
    private static final Material[] FALLBACK = {Material.PARROT_SPAWN_EGG, Material.SADDLE, Material.CYAN_DYE};
    private int tab;

    public ExchangeMenu(Player viewer, CosmeticService svc, @Nullable Runnable back) {
        super(viewer, svc, "menu.bg.cosmetic_exchange", back);
    }

    @Override
    protected Component heading() {
        return Messages.get("cosmetic.exchange.title");
    }

    @Override
    protected void render(PlayerSession s) {
        for (int i = 0; i < KINDS.length; i++) {
            int idx = i;
            boolean on = i == tab;
            int n = 0;
            for (CosmeticDef d : svc.defs(KINDS[i])) if (d.tokenCost() > 0) n++;
            set(TABS[i], Button.silent(icon(MODELS[i], FALLBACK[i], line(on ? "cosmetic.ui.tab_on" : "cosmetic.ui.tab_off",
                    Text.ph("name", Messages.get("cosmetic.kind." + KINDS[i].id()))), List.of(line("cosmetic.exchange.count", Text.ph("count", n))), on),
                    ctx -> {
                        if (tab == idx) return;
                        tab = idx;
                        click();
                        refresh();
                    }));
        }
        int tokens = svc.tokens(s);
        List<Component> info = new ArrayList<>();
        info.add(line("cosmetic.collection.tokens", Text.ph("tokens", tokens)));
        info.add(Component.empty());
        info.addAll(lines("cosmetic.collection.exchange_lore"));
        set(CompanionMenu.CURRENT, Button.display(icon("gui/cosmetic/token", Material.GOLD_NUGGET, line("cosmetic.exchange.balance"), info)));
        List<CosmeticDef> list = new ArrayList<>();
        for (CosmeticDef d : svc.defs(KINDS[tab])) if (d.tokenCost() > 0) list.add(d);
        list.sort((a, b) -> Boolean.compare(svc.owns(s, a.kind(), a.id()), svc.owns(s, b.kind(), b.id())) != 0
                ? Boolean.compare(svc.owns(s, a.kind(), a.id()), svc.owns(s, b.kind(), b.id()))
                : Integer.compare(a.tokenCost(), b.tokenCost()));
        for (int i = 0; i < GRID.length && i < list.size(); i++) set(GRID[i], entry(s, list.get(i), tokens));
        backButton();
    }

    private String model(CosmeticDef d) {
        return "cosmetic/" + d.kind().id() + "/" + d.id();
    }

    private Button entry(PlayerSession s, CosmeticDef d, int tokens) {
        boolean owned = svc.owns(s, d.kind(), d.id());
        List<Component> lore = new ArrayList<>();
        lore.add(line("cosmetic.ui.rarity_region", Text.ph("rarity", Messages.get("item.rarity." + d.rarity().id())),
                Text.ph("region", Messages.get("cosmetic.region." + d.region()))));
        if (!d.description().isEmpty()) {
            lore.add(Component.empty());
            lore.addAll(text(d.description()));
        }
        lore.add(Component.empty());
        if (owned) lore.add(line("cosmetic.exchange.owned"));
        else {
            lore.add(line("cosmetic.exchange.cost", Text.ph("cost", d.tokenCost()), Text.ph("tokens", tokens)));
            lore.add(line(tokens >= d.tokenCost() ? "cosmetic.exchange.hint" : "cosmetic.exchange.short"));
        }
        Component name = line(owned ? "cosmetic.ui.name" : "cosmetic.ui.locked_name", Text.ph("name", d.name()),
                Text.ph("rarity", Messages.get("item.rarity." + d.rarity().id())));
        var icon = icon(model(d), Material.GOLD_NUGGET, name, lore, owned);
        if (owned) return Button.display(icon);
        return Button.silent(icon, ctx -> confirm(d));
    }

    private void confirm(CosmeticDef d) {
        PlayerSession s = svc.session(viewer);
        if (s == null) return;
        int have = svc.tokens(s);
        if (have < d.tokenCost()) {
            deny();
            Messages.send(viewer, "cosmetic.exchange.no_tokens", Text.ph("cost", d.tokenCost()), Text.ph("tokens", have));
            return;
        }
        click();
        Runnable reopen = reopen();
        ConfirmScreen.builder(viewer)
                .frame(Screen.Frame.INVENTORY)
                .title(Messages.get("cosmetic.exchange.title"))
                .icon(icon(model(d), Material.GOLD_NUGGET, Component.text(d.name()), List.of()))
                .heading(Component.text(d.name()))
                .body(Messages.get("cosmetic.exchange.body", Text.ph("cost", d.tokenCost()), Text.ph("tokens", have)))
                .confirm(Messages.get("cosmetic.exchange.confirm"), Art.Style.PRIMARY, p -> {
                    PlayerSession now = svc.session(p);
                    if (now != null) {
                        CosmeticService.Exchange r = svc.exchange(now, d.kind(), d.id());
                        if (r == CosmeticService.Exchange.OK) p.playSound(p.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.6f, 1.3f);
                        else Messages.send(p, "cosmetic.exchange." + r.id(), Text.ph("cost", d.tokenCost()), Text.ph("tokens", svc.tokens(now)));
                    }
                    reopen.run();
                })
                .cancel(Messages.get("cosmetic.ui.cancel"), p -> reopen.run())
                .build().show();
    }
}
