package gg.resona.mob.logic;

/** Spawn cap arithmetic (pure). */
public final class SpawnBudget {
    private SpawnBudget() {
    }

    /**
     * How many mobs a group may spawn this cycle.
     *
     * @param maxAlive    group cap
     * @param alive       group mobs alive
     * @param cooling     slots blocked by respawn timers
     * @param globalAlive custom mobs alive on the server
     * @param globalCap   server cap
     * @param cycleLeft   spawns left in this cycle's server-wide budget
     */
    public static int groupAllowance(int maxAlive, int alive, int cooling, int globalAlive, int globalCap, int cycleLeft) {
        int group = maxAlive - alive - cooling;
        int global = globalCap - globalAlive;
        return Math.max(0, Math.min(group, Math.min(global, cycleLeft)));
    }

    /** Room near one player for this group (per-player density cap). */
    public static int nearPlayerAllowance(int perPlayer, int groupNearPlayer) {
        return Math.max(0, perPlayer - groupNearPlayer);
    }

    public static boolean chunkHasRoom(int chunkCount, int chunkCap) {
        return chunkCount < chunkCap;
    }
}
