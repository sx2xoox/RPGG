package gg.resona.zone.build.deep;

import gg.resona.zone.terrain.TerrainModel;
import gg.resona.zone.terrain.WorldLayout;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;

/**
 * Dev tool (skipped unless RESONA_DEEP_SURVEY is set to an output directory): Hollow Deep site plateaus, the deep path
 * profile, and a shaded relief map of a box ({@code RESONA_DEEP_BOX} = "x0,z0,x1,z1[,scale]", default the whole crater)
 * with 10-block contours, roads and sites — so the stair, the village and the floor plans can be fitted to the generated
 * ground without a server.
 */
class DeepSurvey {
    @Test
    void survey() throws Exception {
        String out = System.getenv("RESONA_DEEP_SURVEY");
        if (out == null) return;
        TerrainModel m = new TerrainModel(WorldLayout.bundled());
        for (WorldLayout.Site s : m.layout.sites) {
            if (!"hollow_deep".equals(s.region())) continue;
            System.out.printf("SITE %s (%.0f,%.0f) r%.0f plateau=%s y=%.1f%n", s.id(), s.x(), s.z(), s.radius(), s.plateau(), m.siteY(s.id()));
        }
        TerrainModel.Column c = new TerrainModel.Column();
        for (int i = 0; i < m.roadCount(); i++) {
            String id = m.roadId(i);
            if (!id.equals("deep_path") && !id.equals("gorge_road")) continue;
            System.out.printf("ROAD %s len %.0f spans %s%n", id, m.roadLength(i),
                    m.roadSpans(i).stream().map(a -> String.format("[%.0f..%.0f]", a[0], a[1])).toList());
            for (double p = 0; p <= m.roadLength(i); p += 8) {
                double[] q = m.roadPoint(i, p);
                if (id.equals("gorge_road") && q[0] < -320) continue;
                m.sample(q[0], q[1], c);
                System.out.printf("  RP %s %.0f (%.1f,%.1f) prof=%.1f top=%d r=%.0f%n", id, p, q[0], q[1], m.roadProfile(i, p), c.top(), c.craterR);
            }
        }
        String sky = System.getenv("RESONA_DEEP_SKY");
        if (sky != null) {
            // island underside/top table: x0,z0,x1,z1,step  ("b/t" per cell, '.' = open sky)
            String[] p = sky.split(",");
            int sx0 = Integer.parseInt(p[0]), sz0 = Integer.parseInt(p[1]), sx1 = Integer.parseInt(p[2]), sz1 = Integer.parseInt(p[3]);
            int st = Integer.parseInt(p[4]);
            StringBuilder sb = new StringBuilder("SKY      ");
            for (int x = sx0; x <= sx1; x += st) sb.append(String.format("%8d", x));
            System.out.println(sb);
            for (int z = sz0; z <= sz1; z += st) {
                sb = new StringBuilder(String.format("SKY %5d", z));
                for (int x = sx0; x <= sx1; x += st) {
                    m.sample(x, z, c);
                    sb.append(Double.isNaN(c.skyTop) ? "       ." : String.format("%4d/%3d", (int) Math.floor(c.skyBottom), (int) Math.floor(c.skyTop)));
                }
                System.out.println(sb);
            }
        }
        String rad = System.getenv("RESONA_DEEP_RADIAL");
        if (rad != null) {
            // "a0,a1,da,r0,r1,dr": top along radial lines from the crater centre (angle 0 = east, 90 = south)
            String[] q = rad.split(",");
            double a0 = Double.parseDouble(q[0]), a1 = Double.parseDouble(q[1]), da = Double.parseDouble(q[2]);
            int r0 = Integer.parseInt(q[3]), r1 = Integer.parseInt(q[4]), dr = Integer.parseInt(q[5]);
            WorldLayout.Crater cr = m.layout.crater;
            StringBuilder sb = new StringBuilder("   r:");
            for (int r = r0; r <= r1; r += dr) sb.append(String.format("%4d", r));
            System.out.println("RAD " + sb);
            for (double a = a0; a <= a1 + 1e-9; a += da) {
                sb = new StringBuilder(String.format("%5.1f:", a));
                for (int r = r0; r <= r1; r += dr) {
                    double x = cr.cx() + r * Math.cos(Math.toRadians(a)), z = cr.cz() + r * Math.sin(Math.toRadians(a));
                    m.sample(x, z, c);
                    sb.append(String.format("%4d", c.top()));
                }
                System.out.println("RAD " + sb);
            }
        }
        String box = System.getenv().getOrDefault("RESONA_DEEP_BOX", "-300,-1620,600,-740,1");
        String[] b = box.split(",");
        int x0 = Integer.parseInt(b[0]), z0 = Integer.parseInt(b[1]), x1 = Integer.parseInt(b[2]), z1 = Integer.parseInt(b[3]);
        int sc = b.length > 4 ? Integer.parseInt(b[4]) : 1;
        int w = x1 - x0 + 1, h = z1 - z0 + 1;
        int[][] top = new int[w][h];
        boolean[][] road = new boolean[w][h];
        boolean[][] wet = new boolean[w][h];
        for (int x = 0; x < w; x++) {
            for (int z = 0; z < h; z++) {
                m.sample(x0 + x, z0 + z, c);
                top[x][z] = c.top();
                road[x][z] = c.roadClass > 0 && c.roadD < c.roadHalf;
                wet[x][z] = c.water != TerrainModel.NONE && c.water > c.top() + 1;
            }
        }
        BufferedImage img = new BufferedImage(w * sc, h * sc, BufferedImage.TYPE_INT_RGB);
        for (int x = 0; x < w; x++) {
            for (int z = 0; z < h; z++) {
                int t = top[x][z];
                double hl = (t + 45) / 200.0;
                int e = x > 0 ? top[x - 1][z] : t, n = z > 0 ? top[x][z - 1] : t;
                double shade = Math.max(-0.35, Math.min(0.35, ((t - e) + (t - n)) * 0.04));
                double l = Math.max(0, Math.min(1, 0.25 + 0.6 * hl + shade));
                Color col = new Color((float) l, (float) (l * 0.95), (float) (l * 0.85));
                if (wet[x][z]) col = new Color(60, 90, 200);
                boolean contour = (x > 0 && Math.floorDiv(top[x - 1][z], 10) != Math.floorDiv(t, 10))
                        || (z > 0 && Math.floorDiv(top[x][z - 1], 10) != Math.floorDiv(t, 10));
                if (contour) col = Math.floorMod(Math.floorDiv(t, 10), 5) == 0 ? new Color(200, 40, 40) : new Color(120, 70, 50);
                if (road[x][z]) col = new Color(255, 220, 0);
                if (Math.floorMod(x0 + x, 50) == 0 || Math.floorMod(z0 + z, 50) == 0) col = col.darker();
                for (int i = 0; i < sc; i++) for (int j = 0; j < sc; j++) img.setRGB(x * sc + i, z * sc + j, col.getRGB());
            }
        }
        Graphics2D g = img.createGraphics();
        for (WorldLayout.Site s : m.layout.sites) {
            double px = (s.x() - x0) * sc, pz = (s.z() - z0) * sc;
            if (px < 0 || pz < 0 || px >= w * sc || pz >= h * sc) continue;
            g.setColor(Color.CYAN);
            int r = (int) (s.radius() * sc);
            g.drawOval((int) px - r, (int) pz - r, 2 * r, 2 * r);
            g.drawString(s.id(), (int) px + 3, (int) pz);
        }
        for (WorldLayout.Waystone ws : m.layout.waystones) {
            double px = (ws.x() - x0) * sc, pz = (ws.z() - z0) * sc;
            g.setColor(Color.MAGENTA);
            g.fillRect((int) px - 2, (int) pz - 2, 5, 5);
        }
        g.dispose();
        new File(out).mkdirs();
        ImageIO.write(img, "png", new File(out, "deep_relief_" + x0 + "_" + z0 + ".png"));
        // a coarse table: top every RESONA_DEEP_STEP (10) blocks
        int step = Integer.parseInt(System.getenv().getOrDefault("RESONA_DEEP_STEP", "10"));
        StringBuilder sb = new StringBuilder();
        sb.append("       ");
        for (int x = 0; x < w; x += step) sb.append(String.format("%4d", (x0 + x) % 1000));
        sb.append('\n');
        for (int z = 0; z < h; z += step) {
            sb.append(String.format("%6d:", z0 + z));
            for (int x = 0; x < w; x += step) sb.append(String.format("%4d", top[x][z]));
            sb.append('\n');
        }
        java.nio.file.Files.writeString(new File(out, "deep_table_" + x0 + "_" + z0 + ".txt").toPath(), sb.toString());
    }
}
