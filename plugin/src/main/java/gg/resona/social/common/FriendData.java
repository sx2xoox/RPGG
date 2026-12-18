package gg.resona.social.common;

import java.util.LinkedHashMap;
import java.util.Map;

/** {@code social.friends} account data: friends and blocked players by account uuid (string keys for JSON). */
public final class FriendData {

    public static final class Entry {
        public String name = "";
        public long since;

        public Entry() {
        }

        public Entry(String name, long since) {
            this.name = name;
            this.since = since;
        }
    }

    public Map<String, Entry> friends = new LinkedHashMap<>();
    /** uuid → name at the time of blocking. */
    public Map<String, String> blocked = new LinkedHashMap<>();
}
