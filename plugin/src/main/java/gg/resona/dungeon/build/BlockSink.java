package gg.resona.dungeon.build;

/** Receives blocks from the builder. Coordinates are layout-relative; y = 0 is the floor. */
@FunctionalInterface
public interface BlockSink {
    /** {@code block} is a block-data string ({@code stone_bricks}, {@code lantern[hanging=true]}); "air" clears. */
    void set(int x, int y, int z, String block);
}
