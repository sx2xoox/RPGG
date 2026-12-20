package gg.resona.mob.content;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Custom sound events defined by the bundled resource pack ({@code assets/<ns>/sounds.json} inside
 * {@code pack/resona-pack.zip}). Mob voices are {@code resona:mob.<family>.<event>} events the pack generates
 * (tools/pack/gen/mob_sounds.py); the server registry does not know them, so the validator checks them here.
 */
public final class PackSounds {

    private PackSounds() {
    }

    /** Every {@code <namespace>:<event>} key declared by a sounds.json in the zip (empty on a null stream). */
    public static Set<String> read(InputStream zip) throws java.io.IOException {
        Set<String> out = new HashSet<>();
        if (zip == null) return out;
        try (ZipInputStream zin = new ZipInputStream(zip)) {
            ZipEntry e;
            while ((e = zin.getNextEntry()) != null) {
                String n = e.getName();
                if (!n.startsWith("assets/") || !n.endsWith("/sounds.json")) continue;
                String ns = n.substring("assets/".length(), n.length() - "/sounds.json".length());
                if (ns.contains("/")) continue;
                JsonObject o = JsonParser.parseReader(new InputStreamReader(zin, StandardCharsets.UTF_8)).getAsJsonObject();
                for (String k : o.keySet()) out.add(ns + ":" + k);
            }
        }
        return out;
    }
}
