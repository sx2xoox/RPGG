package gg.resona.client;

import com.mojang.blaze3d.platform.InputConstants;
import gg.resona.client.mixin.ContainerScreenAccess;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.BookViewScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.Scoreboard;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * RESONA's own client mod. Everything it does needs the server's consent: until the server answers on
 * {@code resona:client} it stays idle, so the same installation plays on any other server unchanged.
 */
public final class ResonaClient implements ClientModInitializer {

    static final String ID = "resona_client";
    static final Logger LOG = LoggerFactory.getLogger(ID);

    private static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(ID, "main"));

    private final KeyMapping[] screens = {key("map", InputConstants.KEY_M), key("skills", InputConstants.KEY_K),
            key("journal", InputConstants.KEY_J), key("hub", InputConstants.KEY_O)};
    private final KeyMapping[] skills = {key("skill_1", InputConstants.KEY_R), key("skill_2", InputConstants.KEY_Z),
            key("skill_3", InputConstants.KEY_X), key("skill_4", InputConstants.KEY_C), key("skill_5", InputConstants.KEY_V)};
    private final KeyMapping minimapKey = key("minimap", InputConstants.KEY_N);
    private final KeyMapping zoomKey = key("zoom", InputConstants.KEY_B);

    private final Settings settings = Settings.load();
    private final Minimap minimap = new Minimap(settings);
    private final String version = FabricLoader.getInstance().getModContainer(ID).orElseThrow().getMetadata().getVersion().getFriendlyString();

    /** The server answered our hello. */
    private static boolean linked;
    /** A class weapon is held: the skill keys work. */
    private boolean armed;
    /** Key names of the last hello; null before the first. */
    private List<String> told;
    private int ticks;
    /** The screen key that opened the menu on screen, or -1. */
    private int opened = -1;
    private int openedAt;

    public static boolean linked() {
        return linked;
    }

    /** On RESONA, whether one of our bindings uses this key. */
    public static boolean uses(InputConstants.Key key) {
        if (!linked) return false;
        for (KeyMapping k : Minecraft.getInstance().options.keyMappings) {
            if (k.getCategory() == CATEGORY && k.matches(key)) return true;
        }
        return false;
    }

    /** A menu of the server: a container whose items are buttons (the plugin's Keys.MENU_ITEM). */
    public static boolean isMenu(AbstractContainerMenu menu) {
        if (!linked || menu.containerId == 0) return false;
        for (Slot slot : menu.slots) {
            CustomData data = slot.getItem().get(DataComponents.CUSTOM_DATA);
            if (data != null && data.copyTag().getCompoundOrEmpty("PublicBukkitValues").contains("resona:menu_item")) return true;
        }
        return false;
    }

    private static KeyMapping key(String name, int code) {
        return KeyMappingHelper.registerKeyMapping(new KeyMapping("key." + ID + "." + name, InputConstants.Type.KEYBOARD, code, CATEGORY));
    }

    @Override
    public void onInitializeClient() {
        Updater.start(FabricLoader.getInstance().getModContainer(ID).orElseThrow());
        ClientTickEvents.END_CLIENT_TICK.register(Updater::joinOnce);
        PayloadTypeRegistry.serverboundPlay().register(Wire.Packet.TYPE, Wire.Packet.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Wire.Packet.TYPE, Wire.Packet.CODEC);
        ClientPlayNetworking.registerGlobalReceiver(Wire.Packet.TYPE, (packet, ctx) -> Wire.read(packet.data(), new Wire.Handler() {
            @Override
            public void welcome() {
                linked = true;
            }

            @Override
            public void map(boolean visible, boolean weapon, List<Wire.Dot> dots) {
                armed = weapon;
                minimap.update(visible, dots);
            }
        }));
        ClientPlayConnectionEvents.JOIN.register((l, s, mc) -> reset());
        ClientPlayConnectionEvents.DISCONNECT.register((l, mc) -> reset());
        ClientTickEvents.START_CLIENT_TICK.register(this::tick);
        ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
            // the server's menus are containers, its world map is a book
            if (screen instanceof AbstractContainerScreen<?> && !(screen instanceof CreativeModeInventoryScreen)
                    || screen instanceof BookViewScreen) {
                ScreenKeyboardEvents.allowKeyPress(screen).register((s, e) -> !screenKey(mc, s, k -> k.matches(e), e.repeat()));
                ScreenMouseEvents.allowMouseClick(screen).register((s, e) -> !screenKey(mc, s, k -> k.matchesMouse(e), false));
            }
        });
        HudElementRegistry.attachElementAfter(VanillaHudElements.MOB_EFFECTS, Identifier.fromNamespaceAndPath(ID, "minimap"), minimap);
        // the effect icons share the minimap's corner: move them to its left; a long quest list reaches up into it:
        // move that down
        moved(VanillaHudElements.MOB_EFFECTS, () -> new int[]{-Minimap.SIZE - Minimap.MARGIN, 0});
        moved(VanillaHudElements.SCOREBOARD, () -> new int[]{0, sidebarShift()});
    }

    private static int sidebarShift() {
        Minecraft mc = Minecraft.getInstance();
        Scoreboard board = mc.level.getScoreboard();
        Objective o = board.getDisplayObjective(DisplaySlot.SIDEBAR);
        if (o == null) return 0;
        int lines = 9 * Math.min(15, (int) board.listPlayerScores(o).stream().filter(e -> !e.isHidden()).count());
        // vanilla: the last line ends a third of the list below the middle, the title stands on top of the first
        int top = mc.getWindow().getGuiScaledHeight() / 2 + lines / 3 - lines - 10;
        return Math.max(0, Minimap.MARGIN + Minimap.SIZE + 3 - top);
    }

    private void moved(Identifier element, Supplier<int[]> by) {
        HudElementRegistry.replaceElement(element, vanilla -> new HudElement() {
            @Override
            public void update(DeltaTracker delta) {
                vanilla.update(delta);
            }

            @Override
            public void extractRenderState(GuiGraphicsExtractor g) {
                boolean shift = minimap.showing();
                if (shift) {
                    int[] d = by.get();
                    g.pose().pushMatrix().translate(d[0], d[1]);
                }
                vanilla.extractRenderState(g);
                if (shift) g.pose().popMatrix();
            }
        });
    }

    private void reset() {
        linked = false;
        armed = false;
        told = null;
        opened = -1;
        minimap.clear();
    }

    private void tick(Minecraft mc) {
        if (mc.player == null || mc.level == null) return;
        if (ticks++ % 20 == 0 && Wire.available()) {
            List<String> now = new ArrayList<>();
            for (KeyMapping k : skills) now.add(label(KeyMappingHelper.getBoundKeyOf(k)));
            if (!now.equals(told)) {
                Wire.hello(version, now);
                told = now;
            }
        }
        // the menu arrives a moment after the request
        if (mc.gui.screen() == null && ticks - openedAt > 40) opened = -1;
        for (int i = 0; i < screens.length; i++) {
            if (pressed(screens[i])) {
                overrule(mc, screens[i]);
                open(i);
            }
        }
        for (int i = 0; i < skills.length; i++) {
            if (pressed(skills[i]) && armed) {
                overrule(mc, skills[i]);
                Wire.cast(i);
            }
        }
        if (pressed(minimapKey)) {
            settings.minimap = !settings.minimap;
            settings.save();
        }
        if (pressed(zoomKey) && settings.minimap) {
            settings.zoom = (settings.zoom + 1) % Minimap.ZOOMS.length;
            settings.save();
        }
        if (linked) minimap.tick(mc);
    }

    /** Drains the presses even while unlinked, so they do not fire later. */
    private boolean pressed(KeyMapping key) {
        boolean hit = false;
        while (key.consumeClick()) hit = true;
        return hit && linked;
    }

    /**
     * A key shared with a vanilla action does only ours: this runs before vanilla looks at its presses. Without a class
     * weapon in the hand a skill key does nothing, and the vanilla action keeps working.
     */
    private static void overrule(Minecraft mc, KeyMapping ours) {
        InputConstants.Key key = KeyMappingHelper.getBoundKeyOf(ours);
        for (KeyMapping k : mc.options.keyMappings) {
            if (k.getCategory() == CATEGORY || !k.matches(key)) continue;
            while (k.consumeClick()) ;
        }
    }

    private void open(int target) {
        Wire.open(target);
        opened = target;
        openedAt = ticks;
    }

    /** Our keys inside a menu: the key that opened it closes it, another screen key switches, a skill key assigns. */
    private boolean screenKey(Minecraft mc, Screen screen, Predicate<KeyMapping> hit, boolean repeat) {
        if (!linked || mc.player == null || typing(screen)) return false;
        for (int i = 0; i < screens.length; i++) {
            if (!hit.test(screens[i])) continue;
            if (repeat) return true;
            if (opened == i) screen.onClose();
            else open(i);
            return true;
        }
        if (!(screen instanceof AbstractContainerScreen<?>)) return false;
        SlotWidget hovered = ((ContainerScreenAccess) screen).resona$hoveredSlot();
        if (hovered == null || hovered.slot().container == mc.player.getInventory()) return false;
        for (int i = 0; i < skills.length; i++) {
            if (!hit.test(skills[i])) continue;
            if (!repeat) Wire.assign(hovered.slot().getContainerSlot(), i);
            return true;
        }
        return false;
    }

    private static boolean typing(Screen screen) {
        return screen.getFocused() instanceof EditBox;
    }

    /** Short name for the HUD's key tab: A-Z, 0-9, M3-M5; anything else is shown as a neutral mark by the server. */
    private static String label(InputConstants.Key key) {
        String n = key.getName();
        String last = n.substring(n.lastIndexOf('.') + 1).toUpperCase(java.util.Locale.ROOT);
        if (key.getType() == InputConstants.Type.MOUSE) return last.equals("MIDDLE") ? "M3" : "M" + last;
        return n.startsWith("key.keyboard.") && last.length() == 1 ? last : "";
    }
}
