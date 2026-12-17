package gg.resona.zone.terrain;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Dev tool: turns a viewpoint list (RESONA_VIEWS file: "name x z yaw pitch above [time]" per line, above = blocks over the
 * ground, or "@Y" for an absolute height) into a tools/client session script (RESONA_VIEWS_OUT). Skipped unless set.
 */
class ViewpointScript {
    @Test
    void write() throws Exception {
        String in = System.getenv("RESONA_VIEWS");
        if (in == null) return;
        TerrainModel m = new TerrainModel(WorldLayout.bundled());
        TerrainModel.Column c = new TerrainModel.Column();
        List<String> out = new ArrayList<>();
        String head = System.getenv().getOrDefault("RESONA_VIEWS_HEAD", "");
        out.add(Files.readString(Path.of(head)).stripTrailing());
        int wait = Integer.parseInt(System.getenv().getOrDefault("RESONA_VIEWS_WAIT", "25"));
        for (String line : Files.readAllLines(Path.of(in))) {
            line = line.strip();
            if (line.isEmpty() || line.startsWith("#")) continue;
            String[] a = line.split("\\s+");
            if (a[1].equals("look")) {
                // name look tx tz dist bearing above [time] [wait]: camera 'dist' blocks from the target along compass
                // bearing (0 = camera south of target), 'above' over its own ground, aimed at the target's surface
                double tx = Double.parseDouble(a[2]), tz = Double.parseDouble(a[3]);
                double dist = Double.parseDouble(a[4]), br = Math.toRadians(Double.parseDouble(a[5]));
                m.sample(tx, tz, c);
                double ty = Math.max(c.top() + 1, c.water != TerrainModel.NONE ? c.water : -999);
                if (!Double.isNaN(c.skyTop)) ty = Math.max(ty, Math.floor(c.skyTop) + 1);
                double cx = tx + Math.sin(br) * dist, cz = tz + Math.cos(br) * dist;
                double yaw = Math.toDegrees(Math.atan2(-(tx - cx), tz - cz));
                String[] b = new String[a.length - 1];
                b[0] = a[0]; b[1] = fmt(cx); b[2] = fmt(cz); b[3] = fmt(yaw);
                b[5] = a[6];
                for (int i = 7; i < a.length; i++) b[i - 1] = a[i];
                m.sample(cx, cz, c);
                double g = Math.max(c.top() + 1, c.water != TerrainModel.NONE ? c.water : -999);
                double cy = b[5].startsWith("@") ? Double.parseDouble(b[5].substring(1)) : g + Double.parseDouble(b[5]);
                b[4] = fmt(Math.toDegrees(Math.atan2(cy + 1.6 - ty - 4, dist)));
                a = b;
            }
            double x = Double.parseDouble(a[1]), z = Double.parseDouble(a[2]);
            m.sample(x, z, c);
            double ground = Math.max(c.top() + 1, c.water != TerrainModel.NONE ? c.water : -999);
            if (!Double.isNaN(c.skyTop)) ground = Math.max(ground, Math.floor(c.skyTop) + 1);
            double y = a[5].startsWith("@") ? Double.parseDouble(a[5].substring(1)) : ground + Double.parseDouble(a[5]);
            if (a.length > 6) out.add("  - server: execute in minecraft:resona run time set " + a[6]);
            out.add(String.format("  - server: execute in minecraft:resona run tp {player} %.1f %.1f %.1f %s %s", x, y, z, a[3], a[4]));
            out.add("  - wait: " + (a.length > 7 ? a[7] : String.valueOf(wait)));
            out.add("  - screenshot: " + a[0]);
            System.out.printf("VIEW %s ground %.0f y %.0f region %s%n", a[0], ground, y, c.region >= 0 ? m.regionId(c.region) : "-");
        }
        out.add("  - server: execute in minecraft:resona run gamerule advance_time true");
        Files.writeString(Path.of(System.getenv("RESONA_VIEWS_OUT")), String.join("\n", out) + "\n");
    }

    private static String fmt(double v) { return String.format(java.util.Locale.ROOT, "%.1f", v); }
}
