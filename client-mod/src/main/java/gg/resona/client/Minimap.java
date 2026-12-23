package gg.resona.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.client.DeltaTracker;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The live minimap in the upper right corner. The terrain lives in one {@value #TEX} px texture that wraps around: block
 * (x, z) is texel (x mod {@value #TEX}, z mod {@value #TEX}). Walking only shifts the drawn part, and each chunk is
 * read again every few seconds or when it was not seen before, a few per tick.
 */
final class Minimap implements HudElement {

    static final int WINDOW = 84, RIM = 6, SIZE = WINDOW + 2 * RIM, MARGIN = 2;
    /** GUI pixels per block. The widest view, WINDOW / ZOOMS[0], must stay below the texture. */
    static final float[] ZOOMS = {0.36f, 0.5f, 1f};

    private static final int TEX = 256, CHUNKS = TEX / 16, PER_TICK = 6, REFRESH_TICKS = 60;
    /** Under a roof the map shows the floor around the player: from this far above the feet downwards. */
    private static final int CAVE_UP = 3, CAVE_DOWN = 24;
    private static final int VOID = 0xFF15151B, WALL = 0xFF24222B;

    private final Settings settings;
    private final NativeImage tile = new NativeImage(16, 16, false);
    private final long[] owner = new long[CHUNKS * CHUNKS];
    private final int[] seen = new int[CHUNKS * CHUNKS];
    private final Map<String, Identifier> icons = new HashMap<>();
    private GpuTexture texture;
    private GpuTextureView view;
    private boolean visible;
    private List<Wire.Dot> dots = List.of();
    private Object level;
    private int now;
    private boolean cave;
    private int caveY, roofed;

    Minimap(Settings settings) {
        this.settings = settings;
    }

    void update(boolean visible, List<Wire.Dot> dots) {
        this.visible = visible;
        this.dots = dots;
    }

    void clear() {
        visible = false;
        dots = List.of();
        level = null;
    }

    boolean showing() {
        Minecraft mc = Minecraft.getInstance();
        return visible && settings.minimap && view != null && mc.player != null && !mc.gui.hud.isHidden()
                && !mc.gui.hud.getDebugOverlay().showDebugScreen();
    }

    /** Halls and tunnels are small: under a roof everything is drawn twice as large. */
    private float zoom() {
        return ZOOMS[settings.zoom] * (cave ? 2 : 1);
    }

    // ------------------------------------------------------------------ terrain

    void tick(Minecraft mc) {
        if (!visible || !settings.minimap) return;
        if (texture == null) {
            var gpu = RenderSystem.getDevice();
            texture = gpu.createTexture("resona minimap", GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING,
                    GpuFormat.RGBA8_UNORM, TEX, TEX, 1, 1);
            view = gpu.createTextureView(texture);
        }
        now++;
        ClientLevel world = mc.level;
        BlockPos feet = mc.player.blockPosition();
        boolean stale = level != world;
        level = world;
        // a roof has to stay for half a second either way, so a doorway or a tree does not flip the map
        boolean covered = world.getBrightness(LightLayer.SKY, feet.above()) < 6
                && world.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, feet.getX(), feet.getZ()) > feet.getY() + 2;
        roofed = covered == cave ? 0 : roofed + 1;
        if (roofed > 10) {
            cave = covered;
            roofed = 0;
            caveY = feet.getY();
            stale = true;
        }
        if (cave && Math.abs(feet.getY() - caveY) >= 3) {
            caveY = feet.getY();
            stale = true;
        }
        if (stale) java.util.Arrays.fill(seen, -REFRESH_TICKS);

        int cx = feet.getX() >> 4, cz = feet.getZ() >> 4;
        int reach = Math.min(CHUNKS / 2 - 1, (int) (WINDOW / 2 / zoom()) / 16 + 1);
        for (int n = 0; n < PER_TICK; n++) {
            int bestX = 0, bestZ = 0;
            long best = Long.MAX_VALUE;
            for (int dz = -reach; dz <= reach; dz++) {
                for (int dx = -reach; dx <= reach; dx++) {
                    int i = index(cx + dx, cz + dz);
                    boolean mine = owner[i] == key(cx + dx, cz + dz);
                    int age = now - seen[i];
                    if (mine && age < REFRESH_TICKS) continue;
                    // unknown ground first, then outdated ground; nearest first within each
                    long rank = (mine ? 1_000_000L : 0) + dx * dx + dz * dz;
                    if (rank < best) {
                        best = rank;
                        bestX = cx + dx;
                        bestZ = cz + dz;
                    }
                }
            }
            if (best == Long.MAX_VALUE) return;
            int i = index(bestX, bestZ);
            owner[i] = key(bestX, bestZ);
            boolean loaded = world.hasChunk(bestX, bestZ);
            seen[i] = loaded ? now : now - REFRESH_TICKS + 10; // look again soon for a chunk still on its way
            paint(world, bestX, bestZ, loaded);
        }
    }

    private static int index(int cx, int cz) {
        return Math.floorMod(cz, CHUNKS) * CHUNKS + Math.floorMod(cx, CHUNKS);
    }

    private static long key(int cx, int cz) {
        return (long) cx << 32 | cz & 0xFFFFFFFFL;
    }

    private void paint(ClientLevel world, int cx, int cz, boolean loaded) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        LevelChunk chunk = loaded ? world.getChunk(cx, cz) : null;
        for (int z = 0; z < 16; z++) {
            for (int x = 0; x < 16; x++) {
                pos.set((cx << 4) + x, 0, (cz << 4) + z);
                tile.setPixel(x, z, chunk == null ? VOID : cave ? floor(world, chunk, pos) : surface(world, chunk, pos));
            }
        }
        tile.writeToGpuTexture(RenderSystem.getDevice().createCommandEncoder(), texture, 0, 0,
                Math.floorMod(cx, CHUNKS) * 16, Math.floorMod(cz, CHUNKS) * 16);
    }

    private static int top(ClientLevel world, int x, int z) {
        return world.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1;
    }

    private int surface(ClientLevel world, LevelChunk chunk, BlockPos.MutableBlockPos pos) {
        int x = pos.getX(), z = pos.getZ(), min = world.getMinY();
        int y = top(world, x, z);
        MapColor color = MapColor.NONE;
        BlockState state = null;
        // barriers, glass and the like have no colour of their own: look through them
        for (; y >= min; y--) {
            state = chunk.getBlockState(pos.setY(y));
            color = state.getMapColor(world, pos);
            if (color != MapColor.NONE && !tuft(state, color)) break;
        }
        if (y < min) return VOID;
        if (!state.getFluidState().isEmpty() && color == MapColor.WATER) {
            int depth = 1;
            while (depth < 14 && !chunk.getBlockState(pos.setY(y - depth)).getFluidState().isEmpty()) depth++;
            return shade(color.col, 1.08f - depth * 0.035f);
        }
        // light from the north-west: slopes facing it are bright, slopes facing away dark
        int slope = 2 * y - near(world, x - 1, z, y) - near(world, x, z - 1, y);
        return shade(color.col, Math.clamp(0.9f + slope * 0.055f, 0.62f, 1.14f));
    }

    private static int near(ClientLevel world, int x, int z, int own) {
        return world.hasChunk(x >> 4, z >> 4) ? top(world, x, z) : own;
    }

    private int floor(ClientLevel world, LevelChunk chunk, BlockPos.MutableBlockPos pos) {
        int from = caveY + CAVE_UP;
        if (solid(world, chunk, pos.setY(from)) && solid(world, chunk, pos.setY(caveY + 1))) return WALL;
        for (int y = solid(world, chunk, pos.setY(from)) ? caveY + 1 : from; y > from - CAVE_DOWN; y--) {
            BlockState state = chunk.getBlockState(pos.setY(y));
            if (state.isAir()) continue;
            MapColor c = state.getMapColor(world, pos);
            if (c == MapColor.NONE || tuft(state, c)) continue;
            return shade(c.col, Math.clamp(0.95f + (y - caveY) * 0.05f, 0.4f, 1.12f));
        }
        return VOID;
    }

    private static boolean solid(ClientLevel world, LevelChunk chunk, BlockPos pos) {
        BlockState s = chunk.getBlockState(pos);
        return !s.isAir() && !s.getCollisionShape(world, pos).isEmpty();
    }

    /** Short grass, ferns and the like would speckle every meadow. */
    private static boolean tuft(BlockState s, MapColor c) {
        return s.canBeReplaced() && s.getFluidState().isEmpty() && c == MapColor.PLANT;
    }

    /** The world map's inks instead of the vanilla map's: vanilla colours, muted and a little warmer, then lit. */
    private static int shade(int rgb, float f) {
        float r0 = rgb >> 16 & 255, g0 = rgb >> 8 & 255, b0 = rgb & 255;
        float grey = 0.3f * r0 + 0.55f * g0 + 0.15f * b0;
        return pack((grey + (r0 - grey) * 0.58f) * 0.88f + 6, (grey + (g0 - grey) * 0.58f) * 0.86f + 3,
                (grey + (b0 - grey) * 0.58f) * 0.84f + 4, f);
    }

    private static int pack(float r1, float g1, float b1, float f) {
        int r = Math.min(255, (int) (r1 * f)), g = Math.min(255, (int) (g1 * f)),
                b = Math.min(255, (int) (b1 * f));
        return 0xFF000000 | r << 16 | g << 8 | b;
    }

    // ------------------------------------------------------------------ drawing

    @Override
    public void update(DeltaTracker delta) {
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g) {
        if (!showing()) return;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer me = mc.player;
        float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        Vec3 at = me.getPosition(partial);
        float zoom = zoom();
        int x0 = g.guiWidth() - SIZE - MARGIN + RIM, y0 = MARGIN + RIM;
        double half = WINDOW / 2.0 / zoom;
        double u = Math.floorMod((int) Math.floor(at.x), TEX) + at.x - Math.floor(at.x);
        double v = Math.floorMod((int) Math.floor(at.z), TEX) + at.z - Math.floor(at.z);
        g.blit(view, RenderSystem.getSamplerCache().getRepeat(zoom < 1 ? FilterMode.LINEAR : FilterMode.NEAREST),
                x0, y0, x0 + WINDOW, y0 + WINDOW,
                (float) ((u - half) / TEX), (float) ((u + half) / TEX), (float) ((v - half) / TEX), (float) ((v + half) / TEX));
        g.blit(GuiPipeline.TEXTURED, icon("frame"), x0 - RIM, y0 - RIM, 0, 0, SIZE, SIZE, SIZE, SIZE);

        float mx = x0 + WINDOW / 2f, my = y0 + WINDOW / 2f;
        for (Wire.Dot d : dots) {
            Entity e = d.entity() == null ? null : mc.level.getEntity(d.entity());
            Vec3 p = e == null ? new Vec3(d.x() + 0.5, 0, d.z() + 0.5) : e.getPosition(partial);
            float dx = (float) (p.x - at.x) * zoom, dy = (float) (p.z - at.z) * zoom;
            boolean marker = d.icon().startsWith("marker_");
            float limit = WINDOW / 2f - (marker ? 3 : 6), far = Math.max(Math.abs(dx), Math.abs(dy));
            if (far > limit) {
                if (!marker) continue;
                // a goal outside the window waits on its edge, in its direction
                dx *= limit / far;
                dy *= limit / far;
            }
            draw(g, d.icon(), mx + dx, my + dy, 0);
        }
        draw(g, "self", mx, my, (float) Math.toRadians(me.getViewYRot(partial) + 180));
    }

    private void draw(GuiGraphicsExtractor g, String name, float x, float y, float turn) {
        Icon i = Icon.of(name);
        if (i == null) return;
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        if (turn != 0) g.pose().rotate(turn);
        g.pose().translate(-i.w / 2f, -i.h / 2f);
        g.blit(GuiPipeline.TEXTURED, icon(name), 0, 0, 0, 0, i.w, i.h, i.w, i.h);
        g.pose().popMatrix();
    }

    private Identifier icon(String name) {
        return icons.computeIfAbsent(name, n -> Identifier.fromNamespaceAndPath(ResonaClient.ID, "textures/map/" + n + ".png"));
    }

    /** Size of a texture in the jar; null for an icon a newer server knows and this version does not. */
    private record Icon(int w, int h) {
        private static final Map<String, java.util.Optional<Icon>> KNOWN = new HashMap<>();

        static Icon of(String name) {
            return KNOWN.computeIfAbsent(name, n -> {
                if (!n.matches("[a-z0-9_]+")) return java.util.Optional.empty();
                try (var in = Minimap.class.getResourceAsStream("/assets/" + ResonaClient.ID + "/textures/map/" + n + ".png")) {
                    if (in == null) return java.util.Optional.empty();
                    byte[] head = in.readNBytes(24); // PNG: width and height follow the IHDR tag at byte 16
                    var b = java.nio.ByteBuffer.wrap(head);
                    return java.util.Optional.of(new Icon(b.getInt(16), b.getInt(20)));
                } catch (java.io.IOException | IndexOutOfBoundsException e) {
                    return java.util.Optional.empty();
                }
            }).orElse(null);
        }
    }
}
