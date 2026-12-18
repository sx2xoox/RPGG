package gg.resona.zone.build.sculpt;

/**
 * Signed distance field in world block coordinates: negative inside, positive outside, roughly Euclidean near the
 * surface (smooth unions and displacements keep it a bound, which is all the voxelizer needs).
 */
@FunctionalInterface
public interface Sdf {
    double d(double x, double y, double z);
}
