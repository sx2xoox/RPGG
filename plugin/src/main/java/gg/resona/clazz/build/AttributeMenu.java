package gg.resona.clazz.build;

import gg.resona.clazz.engine.PackModels;
import gg.resona.combat.Element;
import gg.resona.core.text.LoreWrap;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.core.util.Formats;
import gg.resona.core.util.ItemBuilder;
import gg.resona.profile.PlayerSession;
import gg.resona.ui.menu.Button;
import gg.resona.ui.menu.IconState;
import gg.resona.ui.menu.Menu;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Resonance attribute screen ({@code menu.bg.attribute}): the five elements on a ring around "none" (22), back in 45,
 * explanation in 49.
 */
public final class AttributeMenu extends Menu {

    static final int NONE = 22;
    static final Map<Integer, Element> SEATS = new LinkedHashMap<>();

    static {
        SEATS.put(4, Element.FIRE);
        SEATS.put(20, Element.FROST);
        SEATS.put(24, Element.LIGHTNING);
        SEATS.put(39, Element.VOID);
        SEATS.put(41, Element.HOLY);
    }

    private final PlayerSession session;
    private final EngravingService service;
    private final Runnable back;

    public AttributeMenu(Player viewer, PlayerSession session, EngravingService service, Runnable back) {
        super(viewer, 6);
        this.session = session;
        this.service = service;
        this.back = back;
    }

    @Override
    protected Component title() {
        return Menu.title("menu.bg.attribute", Messages.get("clazz.attribute.title"));
    }

    private boolean alive() {
        return session.hasCharacter() && viewer.isOnline() && session.player() == viewer;
    }

    /** Coloured name of an element. */
    static Component name(Element e) {
        return Text.item("<c:" + e.paletteName() + ">" + Messages.raw(e.langKey()) + "</c:" + e.paletteName() + ">");
    }

    private static ItemBuilder icon(Element e) {
        return ItemBuilder.of(Material.PAPER).model(PackModels.pick("gui/attribute/" + e.id(), null));
    }

    /** The skill screen's button: the chosen element, glowing while a free choice waits. */
    public static ItemStack button(PlayerSession s, EngravingService service) {
        Element now = service.attribute(s);
        boolean open = s.level() >= service.attributeLevel();
        ItemBuilder b = now != null ? icon(now) : ItemBuilder.of(Material.PAPER).model(PackModels.pick("gui/attribute/open", null));
        b.name(Messages.item("clazz.attribute.button.name"));
        if (!open) b.lore(Messages.item("clazz.attribute.button.locked", Text.ph("level", service.attributeLevel())));
        else if (now == null) b.lore(Messages.item("clazz.attribute.button.none"));
        else b.lore(Messages.item("clazz.attribute.button.now", Text.ph("element", name(now))));
        b.lore(LoreWrap.wrap(Messages.item("clazz.attribute.button.what"), LoreWrap.WIDTH, false));
        b.blankLine().lore(Messages.item("clazz.attribute.button.hint"));
        return IconState.dimIf(b.glint(open && now == null).hideVanillaTooltip().menuItem().build(), !open);
    }

    @Override
    protected void render() {
        if (!alive()) return;
        SEATS.forEach((slot, e) -> set(slot, Button.of(card(e), ctx -> choose(e))));
        set(NONE, Button.of(card(null), ctx -> choose(null)));
        set(45, Button.of(ItemBuilder.of(Material.PAPER).model("gui/back").name(Messages.item("clazz.menu.back"))
                .hideVanillaTooltip().menuItem().build(), ctx -> {
            viewer.closeInventory();
            if (back != null) back.run();
        }));
        ItemBuilder info = ItemBuilder.of(Material.PAPER).model("gui/info").name(Messages.item("clazz.attribute.info.name"));
        for (String k : new String[]{"weapon", "weakness", "engraving", "talents"}) {
            info.lore(LoreWrap.wrap(Messages.item("clazz.attribute.info." + k), LoreWrap.WIDTH, false));
        }
        info.blankLine().lore(Messages.item(service.atShrine(session) ? "clazz.engrave.info.place_ok" : "clazz.engrave.info.place_no"));
        set(49, Button.display(info.hideVanillaTooltip().menuItem().build()));
    }

    private ItemStack card(Element e) {
        Element now = service.attribute(session);
        boolean on = now == e;
        boolean open = session.level() >= service.attributeLevel();
        Element shown = e == null ? Element.PHYSICAL : e;
        ItemBuilder b = icon(shown);
        if (e == null) b.name(Messages.item(on ? "clazz.attribute.card.none_on" : "clazz.attribute.card.none"));
        else b.name(Messages.item(on ? "clazz.attribute.card.name_on" : "clazz.attribute.card.name", Text.ph("element", name(e))));
        b.lore(LoreWrap.wrap(Messages.item("clazz.attribute.text." + shown.id()), LoreWrap.WIDTH, false));
        b.blankLine();
        if (e != null) {
            b.lore(Messages.item("clazz.attribute.card.status",
                    Text.ph("status", Messages.get("combat.effect." + Attribute.status(e) + ".name"))));
            b.lore(Messages.item("clazz.attribute.card.gear", Text.ph("stat", Messages.get(e.damageStat().langKey()))));
        }
        if (!open) b.lore(Messages.item("clazz.attribute.card.locked", Text.ph("level", service.attributeLevel())));
        else if (!on) {
            long cost = service.attributeCost(session);
            b.lore(Messages.item(cost > 0 ? "clazz.attribute.card.hint_cost" : "clazz.attribute.card.hint_free",
                    Text.ph("cost", Formats.integer(cost))));
        }
        return IconState.dimIf(b.glint(on).hideVanillaTooltip().menuItem().build(), !open);
    }

    private void choose(Element e) {
        if (!alive()) return;
        switch (service.setAttribute(session, e, false)) {
            case OK -> {
                viewer.playSound(Sound.sound(e == null ? org.bukkit.Sound.BLOCK_AMETHYST_CLUSTER_BREAK
                        : org.bukkit.Sound.BLOCK_AMETHYST_BLOCK_RESONATE, Sound.Source.PLAYER, 1f, 1.1f));
                if (e == null) Messages.send(viewer, "clazz.attribute.msg.cleared");
                else Messages.send(viewer, "clazz.attribute.msg.chosen", Text.ph("element", name(e)));
            }
            case LEVEL -> deny("clazz.attribute.msg.level");
            case PLACE -> deny("clazz.engrave.msg.place");
            case COMBAT -> deny("clazz.engrave.msg.combat");
            case GOLD -> deny("clazz.engrave.msg.need_gold");
            default -> {
            }
        }
        refresh();
    }

    private void deny(String key) {
        viewer.playSound(Sound.sound(org.bukkit.Sound.BLOCK_NOTE_BLOCK_BASS, Sound.Source.PLAYER, 0.6f, 0.6f));
        Messages.send(viewer, key, Text.ph("level", service.attributeLevel()));
    }
}
