package gg.resona.adventure;

import gg.resona.adventure.event.ActiveEvent;
import gg.resona.adventure.event.EventDirector;
import gg.resona.adventure.menu.AdventureMenu;
import gg.resona.adventure.puzzle.PuzzleService;
import gg.resona.adventure.treasure.TreasureService;
import gg.resona.adventure.variant.VariantService;
import org.bukkit.entity.Player;

import java.util.Collection;

/** Public face of the adventure module for other modules (main menu, admin tools). Main thread. */
public final class AdventureService {

    private final Adv adv;
    private final EventDirector events;
    private final TreasureService treasure;
    private final PuzzleService puzzles;
    private final VariantService variants;

    AdventureService(Adv adv, EventDirector events, TreasureService treasure, PuzzleService puzzles, VariantService variants) {
        this.adv = adv;
        this.events = events;
        this.treasure = treasure;
        this.puzzles = puzzles;
        this.variants = variants;
    }

    /** Opens the journal (모험 수첩). False without a loaded character. */
    public boolean openJournal(Player p) {
        if (adv.session(p) == null) return false;
        new AdventureMenu(p, adv, events, AdventureMenu.Tab.EVENTS).open();
        return true;
    }

    public Collection<ActiveEvent> activeEvents() {
        return events.active();
    }

    /** Gives a treasure map that fits {@code zone} (quest rewards, NPC gifts). */
    public boolean giveTreasureMap(Player p, String zone) {
        return treasure.give(p, zone, "gift");
    }

    public TreasureService treasure() {
        return treasure;
    }

    public PuzzleService puzzles() {
        return puzzles;
    }

    public VariantService variants() {
        return variants;
    }
}
