package gg.resona.zone.terrain;

import java.util.Random;

/**
 * Deterministic gradient (Perlin) noise, 2D and 3D, plus fbm and ridged fractals.
 * Immutable after construction and therefore safe to share across world-generation threads.
 * Same algorithm and normalisation as the prototype {@code tools/world/worldmap.py}: raw noise lies in about
 * [-0.7, 0.7], {@link #fbm} in about [-1, 1], {@link #ridged} in [0, 1]. Shapes match the prototype; exact values
 * do not (different permutation source), which docs/WORLD.md §6.1 accepts.
 */
public final class Noise {
    private final int[] perm = new int[512];
    private final double[] gx = new double[256];
    private final double[] gy = new double[256];
    private final double[] gz = new double[256];

    public Noise(long seed) {
        Random r = new Random(seed * 0x9E3779B97F4A7C15L + 0x632BE59BD9B4E019L);
        int[] p = new int[256];
        for (int i = 0; i < 256; i++) p[i] = i;
        for (int i = 255; i > 0; i--) {
            int j = r.nextInt(i + 1);
            int t = p[i];
            p[i] = p[j];
            p[j] = t;
        }
        for (int i = 0; i < 512; i++) perm[i] = p[i & 255];
        for (int i = 0; i < 256; i++) {
            double a = r.nextDouble() * Math.PI * 2;
            gx[i] = Math.cos(a);
            gy[i] = Math.sin(a);
            // 3D: uniform on the sphere
            double u = r.nextDouble() * 2 - 1;
            double s = Math.sqrt(1 - u * u);
            double b = r.nextDouble() * Math.PI * 2;
            gz[i] = u;
            // reuse gx/gy for the 2D case; 3D uses its own derived components below
            g3x[i] = s * Math.cos(b);
            g3y[i] = s * Math.sin(b);
        }
    }

    private final double[] g3x = new double[256];
    private final double[] g3y = new double[256];

    private static int floor(double v) {
        int i = (int) v;
        return v < i ? i - 1 : i;
    }

    private static double fade(double t) {
        return t * t * t * (t * (t * 6 - 15) + 10);
    }

    /** Raw 2D gradient noise, about [-0.7, 0.7]. */
    public double noise(double x, double y) {
        int xi = floor(x), yi = floor(y);
        double xf = x - xi, yf = y - yi;
        xi &= 255;
        yi &= 255;
        int a = perm[xi], b = perm[xi + 1];
        int h00 = perm[a + yi], h01 = perm[a + yi + 1], h10 = perm[b + yi], h11 = perm[b + yi + 1];
        double n00 = gx[h00] * xf + gy[h00] * yf;
        double n10 = gx[h10] * (xf - 1) + gy[h10] * yf;
        double n01 = gx[h01] * xf + gy[h01] * (yf - 1);
        double n11 = gx[h11] * (xf - 1) + gy[h11] * (yf - 1);
        double u = fade(xf), v = fade(yf);
        double nx0 = n00 + (n10 - n00) * u;
        double nx1 = n01 + (n11 - n01) * u;
        return nx0 + (nx1 - nx0) * v;
    }

    /** Raw 3D gradient noise, about [-0.8, 0.8]. */
    public double noise3(double x, double y, double z) {
        int xi = floor(x), yi = floor(y), zi = floor(z);
        double xf = x - xi, yf = y - yi, zf = z - zi;
        xi &= 255;
        yi &= 255;
        zi &= 255;
        double u = fade(xf), v = fade(yf), w = fade(zf);
        int a = perm[xi] + yi, aa = perm[a] + zi, ab = perm[a + 1] + zi;
        int b = perm[xi + 1] + yi, ba = perm[b] + zi, bb = perm[b + 1] + zi;
        double x1 = lerp(g3(perm[aa], xf, yf, zf), g3(perm[ba], xf - 1, yf, zf), u);
        double x2 = lerp(g3(perm[ab], xf, yf - 1, zf), g3(perm[bb], xf - 1, yf - 1, zf), u);
        double y1 = lerp(x1, x2, v);
        double x3 = lerp(g3(perm[aa + 1], xf, yf, zf - 1), g3(perm[ba + 1], xf - 1, yf, zf - 1), u);
        double x4 = lerp(g3(perm[ab + 1], xf, yf - 1, zf - 1), g3(perm[bb + 1], xf - 1, yf - 1, zf - 1), u);
        double y2 = lerp(x3, x4, v);
        return lerp(y1, y2, w);
    }

    private double g3(int h, double x, double y, double z) {
        return g3x[h] * x + g3y[h] * y + gz[h] * z;
    }

    private static double lerp(double a, double b, double t) {
        return a + (b - a) * t;
    }

    /** Fractal sum of {@code octaves} octaves, wavelength {@code scale} blocks, about [-1, 1]. */
    public double fbm(double x, double z, double scale, int octaves) {
        double a = 1, f = 1.0 / scale, s = 0, norm = 0;
        for (int o = 0; o < octaves; o++) {
            s += a * noise(x * f + o * 17.3, z * f - o * 31.7);
            norm += a;
            a *= 0.5;
            f *= 2.0;
        }
        return s / norm / 0.55;
    }

    /** Ridged fractal in [0, 1]: sharp crests where the base noise crosses zero. */
    public double ridged(double x, double z, double scale, int octaves) {
        double a = 1, f = 1.0 / scale, s = 0, norm = 0;
        for (int o = 0; o < octaves; o++) {
            double n = 1 - Math.abs(noise(x * f + o * 7.1, z * f + o * 3.3)) / 0.7;
            s += a * n * n;
            norm += a;
            a *= 0.5;
            f *= 2.03;
        }
        return s / norm;
    }

    /** 3D fbm, about [-1, 1]. */
    public double fbm3(double x, double y, double z, double scale, int octaves) {
        double a = 1, f = 1.0 / scale, s = 0, norm = 0;
        for (int o = 0; o < octaves; o++) {
            s += a * noise3(x * f + o * 11.1, y * f - o * 5.3, z * f + o * 23.9);
            norm += a;
            a *= 0.5;
            f *= 2.0;
        }
        return s / norm / 0.6;
    }
}
