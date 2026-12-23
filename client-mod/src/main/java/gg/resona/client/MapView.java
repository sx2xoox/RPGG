package gg.resona.client;

import com.mojang.blaze3d.platform.Window;
import org.joml.Matrix3x2f;

/**
 * Where the server's world map (a 304 x 192 panel drawn on a book page) stands with the mod: in the middle of the
 * window at the largest whole number of screen pixels per map pixel, instead of small at the upper edge.
 */
public final class MapView {

    private static final int W = 304, H = 192;
    /** The panel starts this far left of the 192 px book; its first row is the top row of the screen. */
    private static final int LEFT_OF_BOOK = 56;

    private MapView() {
    }

    /** Vanilla GUI coordinates of the panel to where it is drawn. */
    public static Matrix3x2f placed(Window window, int guiWidth) {
        int w = window.getWidth(), h = window.getHeight();
        float gui = window.getGuiScale();
        int px = Math.max(1, Math.min((int) ((w - 8 * gui) / W), (int) ((h - 6 * gui) / H)));
        int left = (w - W * px) / 2, top = (h - H * px) / 2;
        return new Matrix3x2f().translate(left / gui, top / gui).scale(px / gui).translate(-((guiWidth - 192) / 2 - LEFT_OF_BOOK), 0);
    }
}
