package gg.resona.adventure.model;

import java.util.List;

/** Type-specific settings of a world event. */
public sealed interface EventParams {

    /** @param harvest seconds to channel one shard; mobs empty = the zone's spawn-group normals */
    record ShardFall(int shards, double harvest, int waves, int waveSize, List<String> mobs) implements EventParams {
        public ShardFall {
            mobs = List.copyOf(mobs);
        }
    }

    /** @param lieutenant named elite of the last wave (mob id), or null */
    record Invasion(int waves, int waveSize, List<String> mobs, String lieutenant) implements EventParams {
        public Invasion {
            mobs = List.copyOf(mobs);
        }
    }

    /** @param length route length in blocks; speed blocks per second; cartHp cart durability */
    record Caravan(int length, double speed, double cartHp, int ambushes, int ambushSize, List<String> mobs,
                   String master, String skin) implements EventParams {
        public Caravan {
            mobs = List.copyOf(mobs);
        }
    }

    record RareMonster(String mob) implements EventParams {
    }

    /**
     * @param name  merchant name shown on the plate and in announcements
     * @param shop  shop id opened on click (economy module)
     * @param skin  pack skin texture id ({@code resona:npc/<skin>}) with vanilla fallback
     * @param pack  pack animal: llama | mule | camel | none
     * @param lines greeting lines, one picked per click
     */
    record Merchant(String id, String name, String shop, String skin, String fallbackSkin, boolean slim, String pack,
                    List<String> lines) implements EventParams {
        public Merchant {
            lines = List.copyOf(lines);
        }
    }
}
