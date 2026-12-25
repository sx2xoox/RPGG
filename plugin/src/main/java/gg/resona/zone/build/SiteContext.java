package gg.resona.zone.build;

import gg.resona.zone.terrain.TerrainModel;
import gg.resona.zone.terrain.WorldLayout;

/**
 * Everything a site planner may read: the layout site, the terrain model (pure — plans never read the live world, so
 * a plan is a function of layout + generator version + planner version and its signature is stable), a ground sampler
 * and a seed derived from the site id.
 */
public final class SiteContext {
    public final WorldLayout.Site site;
    public final TerrainModel model;
    public final WorldLayout layout;
    public final Ground ground;
    /** Plateau / base height the terrain stage prepared for this site (rounded). */
    public final int y;
    public final long seed;
    public final int minY;
    public final int maxY;

    public SiteContext(WorldLayout.Site site, TerrainModel model, int minY, int maxY) {
        this.site = site;
        this.model = model;
        this.layout = model.layout;
        this.ground = new Ground(model);
        double y = model.siteY(site.id());
        this.y = Double.isNaN(y) ? ground.top((int) Math.floor(site.x()), (int) Math.floor(site.z())) : (int) Math.round(y);
        this.seed = Rand.seed(site.id());
        this.minY = minY;
        this.maxY = maxY;
    }

    public int cx() {
        return (int) Math.floor(site.x());
    }

    public int cz() {
        return (int) Math.floor(site.z());
    }

    /** Another layout site by id (null when missing). */
    public WorldLayout.Site other(String id) {
        return layout.site(id);
    }

    /** A waystone's layout position {x, z}, or null. */
    public int[] waystone(String id) {
        for (WorldLayout.Waystone w : layout.waystones) {
            if (w.id().equals(id)) return new int[]{(int) Math.floor(w.x()), (int) Math.floor(w.z())};
        }
        return null;
    }
}
