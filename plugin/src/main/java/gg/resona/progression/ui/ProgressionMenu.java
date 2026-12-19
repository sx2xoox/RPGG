package gg.resona.progression.ui;

import gg.resona.core.text.Messages;
import gg.resona.profile.PlayerSession;
import gg.resona.progression.Progression;
import gg.resona.ui.menu.Button;
import gg.resona.ui.menu.Menu;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.jetbrains.annotations.Nullable;
import org.bukkit.entity.Player;

/**
 * Base of the progression menus: six rows, a background glyph, the services and an optional {@code back} action
 * (dialogue or another menu). Every render checks that the viewer still has a loaded character; otherwise the menu
 * closes.
 */
public abstract class ProgressionMenu extends Menu {

    protected final Progression pg;
    protected final @Nullable Runnable back;
    private final String background;

    /** Tab column of the catalog backgrounds (codex, achievements): column 0, rows 0-4. */
    protected static final int[] TAB_SLOTS = {0, 9, 18, 27, 36};
    /** Entry grid of the catalog backgrounds: columns 2-8 of rows 0-4 (column 1 holds the drawn medallion). */
    protected static final int[] GRID = grid();

    private static int[] grid() {
        int[] out = new int[35];
        int n = 0;
        for (int r = 0; r < 5; r++) for (int c = 2; c < 9; c++) out[n++] = r * 9 + c;
        return out;
    }

    protected ProgressionMenu(Player viewer, Progression pg, String background, @Nullable Runnable back) {
        super(viewer, 6);
        this.pg = pg;
        this.back = back;
        this.background = Ui.background(background);
    }

    /** Title text (without the background). */
    protected abstract Component heading();

    /** Renders with a session that has a loaded character. */
    protected abstract void render(PlayerSession s);

    @Override
    protected final Component title() {
        return Menu.title(background, heading());
    }

    @Override
    protected final void render() {
        PlayerSession s = pg.ctx().session(viewer);
        if (s == null) {
            pg.ctx().plugin.sync(viewer::closeInventory);
            return;
        }
        render(s);
    }

    /** Back (when opened from somewhere) or close, at slot 45. */
    protected void backButton() {
        if (back != null) {
            set(45, Button.of(Ui.icon("gui/back", Material.ARROW, Ui.back(), java.util.List.of()), ctx -> back.run()));
        } else {
            set(45, Button.of(Ui.icon("gui/close", Material.BARRIER, Messages.item("progression.ui.close"), java.util.List.of()),
                    ctx -> viewer.closeInventory()));
        }
    }

    protected void click() {
        gg.resona.ui.menu.MenuService.ownSound();
        viewer.playSound(viewer.getLocation(), Sound.UI_BUTTON_CLICK, 0.5f, 1.2f);
    }

    protected void deny() {
        gg.resona.ui.menu.MenuService.ownSound();
        viewer.playSound(viewer.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.5f, 1.0f);
    }

    /** Reopens this menu later (after a screen). */
    protected Runnable reopen() {
        return () -> {
            if (pg.ctx().session(viewer) != null) open();
        };
    }
}
