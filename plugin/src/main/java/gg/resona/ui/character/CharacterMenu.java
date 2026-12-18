package gg.resona.ui.character;

import gg.resona.clazz.ClassService;
import gg.resona.clazz.model.ClassDef;
import gg.resona.core.balance.Balance;
import gg.resona.core.economy.Currency;
import gg.resona.core.economy.WalletService;
import gg.resona.core.text.Glyphs;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.core.util.Formats;
import gg.resona.profile.AttributePoints;
import gg.resona.profile.AttributeService;
import gg.resona.profile.CharacterRecord;
import gg.resona.profile.LevelService;
import gg.resona.profile.PlayerSession;
import gg.resona.profile.ProfileService;
import gg.resona.stat.Stat;
import gg.resona.ui.MainMenuService;
import gg.resona.ui.common.UiKit;
import gg.resona.ui.menu.Button;
import gg.resona.ui.menu.ClickContext;
import gg.resona.ui.menu.Menu;
import gg.resona.ui.screen.Art;
import gg.resona.ui.screen.ConfirmScreen;
import gg.resona.ui.screen.Screen;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Character sheet (6 rows, {@code menu.bg.character}): portrait, class and progress on the left, the five primary
 * stats with allocation buttons in the middle (left +1, right +5, shift all), and five secondary stat groups on the
 * right whose tooltips explain what each number does ({@link SheetLines}). Bottom bar: back, attribute reset, help.
 */
public final class CharacterMenu extends Menu {

    public static final int ROWS = 6;
    public static final String BACKGROUND = "menu.bg.character";
    static final int SLOT_PORTRAIT = 10, SLOT_CLASS = 28, SLOT_PROGRESS = 37;
    static final int[] SLOT_PRIMARY = {4, 13, 22, 31, 40};
    static final int[] SLOT_ALLOCATE = {5, 14, 23, 32, 41};
    static final int[] SLOT_GROUP = {7, 16, 25, 34, 43};
    static final int SLOT_BACK = 45, SLOT_RESET = 49, SLOT_HELP = 53;

    private static final Material[] PRIMARY_FALLBACK = {Material.IRON_SWORD, Material.FEATHER, Material.AMETHYST_SHARD,
            Material.GOLDEN_APPLE, Material.GLOW_BERRIES};
    private static final Material[] GROUP_FALLBACK = {Material.IRON_SWORD, Material.SHIELD, Material.RED_DYE,
            Material.BLAZE_POWDER, Material.LEATHER_BOOTS};

    private final MainMenuService service;
    private final Runnable back;

    public CharacterMenu(Player viewer, MainMenuService service, Runnable back) {
        super(viewer, ROWS);
        this.service = service;
        this.back = back;
    }

    @Override
    protected Component title() {
        return Menu.title(UiKit.background(BACKGROUND, ROWS), Messages.get("ui.character.title"));
    }

    @Override
    protected void render() {
        PlayerSession s = service.plugin().sessions().active(viewer);
        if (s == null) return;
        SheetLines.Input in = input(s);
        AttributePoints ap = s.character().peek(ProfileService.ATTRIBUTES);
        set(SLOT_PORTRAIT, Button.display(portrait(s)));
        set(SLOT_CLASS, classButton(s));
        set(SLOT_PROGRESS, Button.display(progress(s, ap)));
        for (int i = 0; i < SheetLines.PRIMARY.length; i++) {
            Stat st = SheetLines.PRIMARY[i];
            set(SLOT_PRIMARY[i], Button.display(primary(st, i, in)));
            set(SLOT_ALLOCATE[i], allocateButton(st, in, ap.unspent));
        }
        SheetLines.Group[] groups = SheetLines.Group.values();
        for (int i = 0; i < groups.length; i++) set(SLOT_GROUP[i], Button.display(group(groups[i], i, in)));
        set(SLOT_BACK, Button.of(UiKit.icon("gui/back", Material.ARROW, Messages.item(back == null ? "ui.common.close" : "ui.common.back"),
                List.of()), ctx -> {
            if (back != null) back.run();
            else viewer.closeInventory();
        }));
        set(SLOT_RESET, resetButton(s, ap));
        set(SLOT_HELP, Button.display(UiKit.icon("gui/info", Material.BOOK, Messages.item("ui.character.help.name"),
                UiKit.lines("ui.character.help.lore"))));
    }

    static SheetLines.Input input(PlayerSession s) {
        AttributePoints ap = s.character().peek(ProfileService.ATTRIBUTES);
        Map<Stat, Integer> alloc = new EnumMap<>(Stat.class);
        alloc.put(Stat.STRENGTH, ap.strength);
        alloc.put(Stat.DEXTERITY, ap.dexterity);
        alloc.put(Stat.INTELLIGENCE, ap.intelligence);
        alloc.put(Stat.VITALITY, ap.vitality);
        alloc.put(Stat.SPIRIT, ap.spirit);
        Stat main = ResonaServices.mainStat(s);
        return new SheetLines.Input(s.stats(), s.level(), main, alloc);
    }

    // ------------------------------------------------------------------ left column

    private ItemStack portrait(PlayerSession s) {
        CharacterRecord c = s.character();
        List<Component> lore = new ArrayList<>();
        lore.add(UiKit.line("ui.character.portrait.class", Text.ph("class", service.classLabel(s))));
        lore.add(UiKit.line("ui.character.portrait.level", Text.ph("level", c.level())));
        if (c.paragon() > 0) lore.add(UiKit.line("ui.character.portrait.paragon", Text.ph("paragon", c.paragon())));
        lore.add(UiKit.line("ui.character.portrait.health", Text.ph("hp", Formats.integer(s.health())),
                Text.ph("max", Formats.integer(s.maxHealth()))));
        lore.add(UiKit.line("ui.character.portrait.mana", Text.ph("mp", Formats.integer(s.mana())),
                Text.ph("max", Formats.integer(s.maxMana()))));
        lore.add(Component.empty());
        lore.add(UiKit.line("ui.character.portrait.playtime", Text.ph("time", Formats.duration(c.playtimeSeconds()))));
        lore.add(UiKit.line("ui.character.portrait.created",
                Text.ph("date", java.time.format.DateTimeFormatter.ofPattern("yyyy.MM.dd")
                        .withZone(java.time.ZoneId.systemDefault())
                        .format(java.time.Instant.ofEpochMilli(c.createdAt())))));
        return UiKit.head(viewer, Messages.item("ui.character.portrait.name", Text.ph("name", viewer.getName())), lore);
    }

    private Button classButton(PlayerSession s) {
        ClassService classes = service.plugin().services().find(ClassService.class).orElse(null);
        ClassDef def = classes == null ? null : classes.classOf(s).orElse(null);
        if (def == null) {
            return Button.display(UiKit.icon(null, Material.BARRIER, Messages.item("ui.common.no_class"), List.of()));
        }
        List<Component> lore = new ArrayList<>();
        if (def.epithet() != null && !def.epithet().isBlank()) lore.add(Text.item("<c:muted>" + Text.escape(def.epithet()) + "</c:muted>"));
        lore.add(UiKit.line("ui.character.class.main_stat", Text.ph("stat", Messages.get(def.mainStat().langKey()))));
        String spec = classes.specialization(s);
        if (spec != null && def.specs().containsKey(spec)) {
            lore.add(UiKit.line("ui.character.class.spec", Text.ph("spec", def.specs().get(spec).name())));
        } else if (s.level() < ClassDef.SPEC_LEVEL) {
            lore.add(UiKit.line("ui.character.class.spec_locked", Text.ph("level", ClassDef.SPEC_LEVEL)));
        } else {
            lore.add(UiKit.line("ui.character.class.spec_ready"));
        }
        boolean talents = service.availability(viewer, new gg.resona.ui.hub.HubTarget.Builtin(
                gg.resona.ui.hub.HubTarget.Builtin.Id.TALENTS)) == MainMenuService.Unavailable.NONE;
        if (talents) {
            lore.add(Component.empty());
            lore.add(UiKit.line("ui.character.class.click"));
        }
        Component name = Messages.item("ui.character.class.name", Text.ph("class", def.name()));
        ItemStack icon = UiKit.icon(def.buttonModel(), Material.NETHER_STAR, name, lore);
        if (!talents) return Button.display(icon);
        return Button.of(icon, ctx -> classes.openTalentMenu(viewer, this::reopen));
    }

    private ItemStack progress(PlayerSession s, AttributePoints ap) {
        CharacterRecord c = s.character();
        List<Component> lore = new ArrayList<>();
        double lp = LevelService.progress(c);
        if (c.level() < Balance.MAX_LEVEL) {
            long need = Balance.xpToNext(c.level());
            lore.add(UiKit.line("ui.character.progress.level", Text.ph("level", c.level()), Text.ph("next", c.level() + 1)));
            lore.add(UiKit.line("ui.character.progress.bar", Text.ph("bar", UiKit.bar(lp, 20)),
                    Text.ph("pct", Formats.decimal(Math.clamp(lp, 0, 1) * 100) + "%")));
            lore.add(UiKit.line("ui.character.progress.xp", Text.ph("xp", Formats.integer(c.xp())), Text.ph("need", Formats.integer(need))));
        } else {
            long need = Balance.paragonXpToNext(c.paragon());
            lore.add(UiKit.line("ui.character.progress.max_level", Text.ph("level", c.level())));
            lore.add(UiKit.line("ui.character.progress.paragon", Text.ph("paragon", c.paragon()), Text.ph("next", c.paragon() + 1)));
            lore.add(UiKit.line("ui.character.progress.bar", Text.ph("bar", UiKit.bar(lp, 20)),
                    Text.ph("pct", Formats.decimal(Math.clamp(lp, 0, 1) * 100) + "%")));
            lore.add(UiKit.line("ui.character.progress.xp", Text.ph("xp", Formats.integer(c.paragonXp())), Text.ph("need", Formats.integer(need))));
        }
        lore.add(Component.empty());
        lore.add(UiKit.line("ui.character.progress.points", Text.ph("points", ap.unspent)));
        int skill = service.badge(viewer, gg.resona.ui.hub.HubEntry.Badge.SKILL_POINTS);
        int talent = service.badge(viewer, gg.resona.ui.hub.HubEntry.Badge.TALENT_POINTS);
        int paragon = service.badge(viewer, gg.resona.ui.hub.HubEntry.Badge.CONSTELLATION_POINTS);
        if (skill > 0) lore.add(UiKit.line("ui.character.progress.skill_points", Text.ph("points", skill)));
        if (talent > 0) lore.add(UiKit.line("ui.character.progress.talent_points", Text.ph("points", talent)));
        if (paragon > 0) lore.add(UiKit.line("ui.character.progress.constellation_points", Text.ph("points", paragon)));
        return UiKit.icon("gui/stat/progress", Material.EXPERIENCE_BOTTLE, Messages.item("ui.character.progress.name"), lore,
                ap.unspent > 0, false);
    }

    // ------------------------------------------------------------------ primary stats

    private ItemStack primary(Stat st, int index, SheetLines.Input in) {
        SheetLines.Breakdown b = SheetLines.breakdown(st, in);
        List<Component> lore = new ArrayList<>();
        if (st == in.mainStat()) lore.add(UiKit.line("ui.character.primary.main"));
        lore.add(UiKit.line("ui.character.primary.base", Text.ph("value", b.base())));
        lore.add(UiKit.line("ui.character.primary.allocated", Text.ph("value", b.allocated())));
        if (b.other() != 0) lore.add(UiKit.line("ui.character.primary.other", Text.ph("value", SheetLines.signed(st, b.other()))));
        lore.add(Component.empty());
        for (SheetLines.Line l : SheetLines.primaryEffects(st, in)) lore.add(render(l));
        Component name = Messages.item("ui.character.primary.name", Text.ph("icon", icon(st.id())),
                Text.ph("stat", Messages.get(st.langKey())), Text.ph("value", SheetLines.value(st, b.total())));
        return UiKit.icon("gui/stat/" + st.id(), PRIMARY_FALLBACK[index], name, lore);
    }

    private Button allocateButton(Stat st, SheetLines.Input in, int unspent) {
        List<Component> lore = new ArrayList<>();
        lore.add(UiKit.line("ui.character.allocate.per_point"));
        for (SheetLines.Line l : SheetLines.perPoint(st, in.mainStat())) lore.add(render(l));
        lore.add(Component.empty());
        lore.add(UiKit.line("ui.character.allocate.unspent", Text.ph("points", unspent)));
        if (unspent > 0) lore.addAll(UiKit.lines("ui.character.allocate.controls"));
        else lore.add(UiKit.line("ui.character.allocate.none"));
        Component name = Messages.item("ui.character.allocate.name", Text.ph("stat", Messages.get(st.langKey())));
        ItemStack icon = UiKit.icon("gui/arrow_up", Material.LIME_DYE, name, lore, false, unspent <= 0);
        return Button.silent(icon, ctx -> allocate(ctx, st));
    }

    private void allocate(ClickContext ctx, Stat st) {
        if (!UiKit.plainClick(ctx.click())) return;
        PlayerSession s = service.plugin().sessions().active(viewer);
        if (s == null) return;
        AttributePoints ap = s.character().peek(ProfileService.ATTRIBUTES);
        Allocation.Mode mode = Allocation.mode(ctx.shift(), ctx.right());
        int amount = Allocation.amount(mode, ap.unspent);
        AttributeService attributes = service.plugin().services().find(AttributeService.class).orElse(null);
        if (amount <= 0 || attributes == null || !attributes.allocate(s, st, amount)) {
            Messages.send(viewer, "ui.character.allocate.no_points");
            UiKit.cue(viewer, UiKit.Cue.DENY);
            return;
        }
        service.plugin().stats().recompute(s);
        UiKit.cue(viewer, UiKit.Cue.ALLOCATE);
        refresh();
    }

    // ------------------------------------------------------------------ secondary groups

    private ItemStack group(SheetLines.Group g, int index, SheetLines.Input in) {
        List<Component> lore = new ArrayList<>();
        boolean notes = false;
        for (SheetLines.Line l : SheetLines.group(g, in)) {
            if (l.kind() == SheetLines.Line.Kind.NOTE && !notes) {
                lore.add(Component.empty());
                notes = true;
            }
            lore.add(render(l));
        }
        return UiKit.icon("gui/stat/" + g.id(), GROUP_FALLBACK[index], Messages.item("ui.character.group." + g.id()), lore);
    }

    private Component render(SheetLines.Line l) {
        List<TagResolver> r = new ArrayList<>();
        for (Map.Entry<String, String> e : l.args().entrySet()) r.add(Text.ph(e.getKey(), e.getValue()));
        if (l.kind() == SheetLines.Line.Kind.STAT) {
            boolean weapon = l.stat() == Stat.WEAPON_DAMAGE_MIN;
            r.add(Text.ph("icon", icon(weapon ? "weapon_damage" : l.stat().id())));
            r.add(Text.ph("stat", Messages.get(weapon ? "ui.character.weapon_damage" : l.stat().langKey())));
        }
        return Messages.item(l.key(), r.toArray(TagResolver[]::new));
    }

    private static Component icon(String statId) {
        String g = "icon.stat." + statId;
        return Glyphs.has(g) ? Glyphs.of(g) : Component.empty();
    }

    // ------------------------------------------------------------------ reset

    private Button resetButton(PlayerSession s, AttributePoints ap) {
        long cost = AttributeService.resetCost(ap, s.level());
        List<Component> lore = new ArrayList<>(UiKit.lines("ui.character.reset.lore"));
        lore.add(Component.empty());
        lore.add(cost == 0 ? UiKit.line("ui.character.reset.free")
                : UiKit.line("ui.character.reset.cost", Text.ph("amount", Formats.integer(cost))));
        boolean nothing = ap.allocated() == 0;
        if (nothing) lore.add(UiKit.line("ui.character.reset.nothing_lore"));
        ItemStack icon = UiKit.icon("gui/cancel", Material.GRINDSTONE, Messages.item("ui.character.reset.name"), lore, false, nothing);
        return Button.of(icon, ctx -> confirmReset());
    }

    private void confirmReset() {
        PlayerSession s = service.plugin().sessions().active(viewer);
        if (s == null) return;
        AttributePoints ap = s.character().peek(ProfileService.ATTRIBUTES);
        if (ap.allocated() == 0) {
            Messages.send(viewer, "ui.character.reset.nothing");
            UiKit.cue(viewer, UiKit.Cue.DENY);
            return;
        }
        if (s.inCombat()) {
            Messages.send(viewer, "ui.character.reset.in_combat");
            UiKit.cue(viewer, UiKit.Cue.DENY);
            return;
        }
        long cost = AttributeService.resetCost(ap, s.level());
        long characterId = s.character().id();
        ConfirmScreen.builder(viewer)
                .frame(Screen.Frame.INVENTORY)
                .title(Messages.get("ui.character.reset.title"))
                .heading(Messages.get("ui.character.reset.heading"))
                .body(Messages.get("ui.character.reset.body", Text.ph("points", ap.allocated())))
                .note(cost == 0 ? Messages.get("ui.character.reset.note_free")
                        : Messages.get("ui.character.reset.note_cost", Text.ph("amount", Formats.integer(cost))))
                .confirm(Messages.get("ui.character.reset.ok"), Art.Style.DANGER, p -> doReset(characterId, cost))
                .cancel(Messages.get("ui.common.cancel"), p -> reopen())
                .build().show();
    }

    private void doReset(long characterId, long quotedCost) {
        PlayerSession s = service.plugin().sessions().active(viewer);
        if (s == null || s.isLoading()) return;
        if (s.character().id() != characterId) {
            // The character was switched while the confirmation was open: never reset (or charge) another one.
            Messages.send(viewer, "ui.character.reset.changed");
            reopen();
            return;
        }
        AttributePoints ap = s.character().peek(ProfileService.ATTRIBUTES);
        long cost = AttributeService.resetCost(ap, s.level());
        AttributeService attributes = service.plugin().services().find(AttributeService.class).orElse(null);
        if (attributes == null || ap.allocated() == 0 || cost != quotedCost) {
            Messages.send(viewer, "ui.character.reset.changed");
            reopen();
            return;
        }
        if (s.inCombat()) {
            Messages.send(viewer, "ui.character.reset.in_combat");
            reopen();
            return;
        }
        if (cost > 0) {
            WalletService wallet = service.plugin().services().find(WalletService.class).orElse(null);
            if (wallet == null || !wallet.withdraw(s, Currency.GOLD, cost, "attribute_reset")) {
                Messages.send(viewer, "ui.character.reset.no_gold", Text.ph("amount", Formats.integer(cost)));
                UiKit.cue(viewer, UiKit.Cue.DENY);
                reopen();
                return;
            }
        }
        attributes.reset(s);
        service.plugin().stats().recompute(s);
        Messages.send(viewer, "ui.character.reset.done", Text.ph("points", s.character().peek(ProfileService.ATTRIBUTES).unspent));
        UiKit.cue(viewer, UiKit.Cue.CONFIRM);
        reopen();
    }

    private void reopen() {
        if (!viewer.isOnline()) return;
        new CharacterMenu(viewer, service, back).open();
    }

    /** Main-stat lookup kept separate so the sheet still renders without the class module. */
    private static final class ResonaServices {
        static Stat mainStat(PlayerSession s) {
            gg.resona.ResonaPlugin plugin = gg.resona.ResonaPlugin.get();
            if (plugin == null) return null;
            return plugin.services().find(ClassService.class).flatMap(c -> c.classOf(s)).map(ClassDef::mainStat).orElse(null);
        }
    }
}
