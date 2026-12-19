package gg.resona.profession.menu;

import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.core.util.Formats;
import gg.resona.profession.ContentView;
import gg.resona.profession.buff.BuffController;
import gg.resona.profession.model.BuffKind;
import gg.resona.profession.model.NodeDef;
import gg.resona.profession.model.PerkDef;
import gg.resona.profession.model.Profession;
import gg.resona.profession.model.ProfessionDef;
import gg.resona.profession.model.Yield;
import gg.resona.profession.progress.ProfessionData;
import gg.resona.profession.progress.XpCurve;
import gg.resona.profile.PlayerSession;
import gg.resona.ui.menu.Button;
import gg.resona.ui.menu.Menu;
import gg.resona.zone.ZoneService;
import gg.resona.zone.model.ZoneDef;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Profession overview ({@code menu.bg.professions}, fallback {@code menu.bg.generic_6}): gathering emblems 10·12·14·16,
 * crafting emblems 28·30·32·34, perk pips under each (19·21·23·25, 37·39·41·43), buff wells 47 (food) and 51 (elixir),
 * 45 back/close, 49 summary, 53 help.
 */
public final class ProfessionMenu extends Menu {

    static final int[] GATHER_SLOTS = {10, 12, 14, 16};
    static final int[] CRAFT_SLOTS = {28, 30, 32, 34};
    static final int FOOD = 47, ELIXIR = 51, BACK = 45, INFO = 49, HELP = 53;

    private final MenuContext ctx;
    private final Runnable back;

    public ProfessionMenu(MenuContext ctx, Player viewer, Runnable back) {
        super(viewer, 6);
        this.ctx = ctx;
        this.back = back;
    }

    @Override
    protected Component title() {
        return Menu.title(Ui.background("menu.bg.professions", "menu.bg.generic_6"), Messages.get("profession.menu.title"));
    }

    @Override
    protected void render() {
        PlayerSession s = ctx.plugin().sessions().active(viewer);
        if (s == null) return;
        int g = 0, c = 0;
        int total = 0;
        for (Profession p : Profession.VALUES) {
            int slot = p.gathering() ? GATHER_SLOTS[g++] : CRAFT_SLOTS[c++];
            total += ctx.progress().level(s, p);
            set(slot, Button.of(emblem(s, p), click -> {
                sound();
                if (p.crafting() && click.left() && !click.shift()) {
                    new CraftingMenu(ctx, viewer, p, null, this::reopen).show();
                } else {
                    new MasteryMenu(ctx, viewer, p, this::reopen).open();
                }
            }));
            set(slot + 9, Button.of(pips(s, p), click -> {
                sound();
                new MasteryMenu(ctx, viewer, p, this::reopen).open();
            }));
        }
        set(FOOD, Button.display(buffWell(s, BuffKind.FOOD)));
        set(ELIXIR, Button.display(buffWell(s, BuffKind.ELIXIR)));
        set(BACK, Button.of(Ui.icon("gui/back", Material.ARROW, Ui.line(back != null ? "profession.ui.back" : "profession.ui.close"), List.of()), click -> {
            if (back != null) back.run();
            else viewer.closeInventory();
        }));
        set(INFO, Button.display(Ui.icon("gui/equipment_stats", Material.BOOK, Ui.line("profession.menu.summary.name"),
                Ui.lines("profession.menu.summary.lore", Text.ph("total", total), Text.ph("max", XpCurve.MAX_LEVEL * Profession.VALUES.length)))));
        set(HELP, Button.display(Ui.icon("gui/info", Material.WRITABLE_BOOK, Ui.line("profession.menu.help.name"), Ui.lines("profession.menu.help.lore"))));
    }

    public void reopen() {
        new ProfessionMenu(ctx, viewer, back).open();
    }

    private ItemStack emblem(PlayerSession s, Profession p) {
        ContentView v = ctx.view().get();
        ProfessionDef def = v.profession(p);
        ProfessionData.Entry e = ctx.progress().data(s).entry(p);
        List<Component> lore = new ArrayList<>();
        lore.add(Ui.line(p.gathering() ? "profession.menu.kind.gathering" : "profession.menu.kind.crafting"));
        lore.add(Ui.line("profession.ui.level", Text.ph("level", e.level), Text.ph("max", XpCurve.MAX_LEVEL)));
        if (e.level < XpCurve.MAX_LEVEL) {
            lore.add(Ui.line("profession.ui.xp", Text.ph("bar", Ui.bar(XpCurve.progress(e.level, e.xp), 10)),
                    Text.ph("xp", Formats.integer(e.xp)), Text.ph("next", Formats.integer(XpCurve.toNext(e.level)))));
        }
        if (def != null && !def.description().isEmpty()) {
            lore.add(Component.empty());
            for (String d : def.description()) lore.add(Text.item("<c:muted>" + d + "</c:muted>"));
        }
        if (p.gathering() && p != Profession.FISHING) {
            List<Component> here = nodesHere(v, p, e.level);
            if (!here.isEmpty()) {
                lore.add(Component.empty());
                lore.add(Ui.line("profession.menu.here"));
                lore.addAll(here);
            }
        }
        int next = 0;
        for (int m : ProfessionDef.MILESTONES) {
            if (!e.perks.containsKey(String.valueOf(m))) {
                next = m;
                break;
            }
        }
        lore.add(Component.empty());
        if (next > 0 && e.level >= next) lore.add(Ui.line("profession.menu.perk_ready", Text.ph("milestone", next)));
        else if (next > 0) lore.add(Ui.line("profession.menu.perk_next", Text.ph("milestone", next)));
        lore.add(Ui.line(p.crafting() ? "profession.menu.hint.crafting" : "profession.menu.hint.gathering"));
        boolean ready = next > 0 && e.level >= next;
        return Ui.icon(def == null ? null : def.icon(), def == null ? Material.BOOK : def.fallback(),
                Text.noItalic(Messages.get("profession.menu.emblem", Text.ph("profession", Ui.profession(p)), Text.ph("level", e.level))), lore, ready);
    }

    private List<Component> nodesHere(ContentView v, Profession p, int level) {
        List<Component> out = new ArrayList<>();
        ZoneService zones = ctx.plugin().services().find(ZoneService.class).orElse(null);
        if (zones == null) return out;
        ZoneDef z = zones.zoneAt(viewer.getLocation());
        if (z == null) return out;
        for (NodeDef n : v.nodes()) {
            if (n.profession() != p || !n.zone().equals(z.id()) && !z.aliases().contains(n.zone())) continue;
            String item = null;
            for (Yield y : n.yields()) if (!y.rare() && y.chance() >= 1) item = y.items().getFirst();
            if (item == null) continue;
            out.add(Ui.line(level >= n.level() ? "profession.menu.here_ok" : "profession.menu.here_low",
                    Text.ph("item", Ui.itemName(ctx.items(), item)), Text.ph("level", n.level())));
        }
        return out;
    }

    private ItemStack pips(PlayerSession s, Profession p) {
        ProfessionDef def = ctx.view().get().profession(p);
        ProfessionData.Entry e = ctx.progress().data(s).entry(p);
        List<Component> lore = new ArrayList<>();
        int chosen = 0;
        int ready = 0;
        for (int m : ProfessionDef.MILESTONES) {
            String id = e.perks.get(String.valueOf(m));
            PerkDef perk = id == null || def == null ? null : def.perk(id).orElse(null);
            if (perk != null) {
                chosen++;
                lore.add(Ui.line(e.level >= m ? "profession.menu.pip.active" : "profession.menu.pip.inactive",
                        Text.ph("milestone", m), Text.ph("perk", Text.mm(Text.escape(perk.name())))));
            } else {
                if (e.level >= m) ready++;
                lore.add(Ui.line(e.level >= m ? "profession.menu.pip.ready" : "profession.menu.pip.locked", Text.ph("milestone", m)));
            }
        }
        lore.add(Component.empty());
        lore.add(Ui.line("profession.menu.pip.hint"));
        // Perk medallion (ART §14.2): gold pip = chosen, hollow green = milestone reached and a perk waiting, carved = locked.
        String model = "gui/perk_pips/" + Math.min(4, chosen) + "_" + Math.min(4 - Math.min(4, chosen), ready);
        return Ui.icon(model, chosen == 0 ? Material.GRAY_DYE : Material.LIME_DYE,
                Ui.line("profession.menu.pip.name", Text.ph("count", chosen)), lore);
    }

    private ItemStack buffWell(PlayerSession s, BuffKind kind) {
        BuffController.ActiveBuff a = null;
        for (BuffController.ActiveBuff b : ctx.buffs().active(s)) if (b.kind() == kind) a = b;
        Component name = Messages.get("profession.buff.kind." + kind.id());
        if (a == null) {
            return Ui.icon("gui/slot_locked", kind == BuffKind.FOOD ? Material.BOWL : Material.GLASS_BOTTLE,
                    Ui.line("profession.menu.buff.empty_name", Text.ph("kind", name)), Ui.lines("profession.menu.buff.empty_" + kind.id()));
        }
        List<Component> lore = new ArrayList<>();
        lore.add(Ui.line("profession.menu.buff.item", Text.ph("item", Ui.itemName(ctx.items(), a.def().id()))));
        lore.add(Ui.line("profession.menu.buff.stats", Text.ph("stats", BuffController.statLine(a.def()))));
        lore.add(Ui.line("profession.menu.buff.left", Text.ph("bar", Ui.bar(a.remainingMs() / (double) Math.max(1, a.totalMs()), 10)),
                Text.ph("time", Formats.duration((a.remainingMs() + 999) / 1000))));
        var d = ctx.items().def(a.def().id()).orElse(null);
        return Ui.icon(d == null ? null : d.model(), d == null ? Material.BOWL : CraftingMenu.matchOr(d.material(), Material.BOWL),
                Ui.line("profession.menu.buff.name", Text.ph("kind", name)), lore, true);
    }

    private void sound() {
        gg.resona.ui.menu.MenuService.ownSound();
        viewer.playSound(Sound.sound(org.bukkit.Sound.UI_BUTTON_CLICK, Sound.Source.MASTER, 0.4f, 1.0f));
    }
}
