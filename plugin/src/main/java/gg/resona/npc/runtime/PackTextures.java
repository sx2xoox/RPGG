package gg.resona.npc.runtime;

import java.io.InputStream;
import java.util.HashSet;
import java.util.Set;
import java.util.logging.Logger;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Texture files present in the bundled resource pack ({@code pack/resona-pack.zip}). NPC skins point at a pack texture
 * only when the pack really has it, so a missing skin never shows the magenta checkerboard.
 */
public final class PackTextures {

    private volatile Set<String> paths = Set.of();

    public int load(InputStream pack, Logger log) {
        Set<String> out = new HashSet<>();
        if (pack != null) {
            try (ZipInputStream zin = new ZipInputStream(pack)) {
                ZipEntry e;
                while ((e = zin.getNextEntry()) != null) {
                    String n = e.getName();
                    if (n.startsWith("assets/") && n.contains("/textures/") && n.endsWith(".png")) out.add(n);
                }
            } catch (Exception ex) {
                log.warning("Cannot read textures from the bundled resource pack: " + ex);
            }
        }
        paths = Set.copyOf(out);
        return out.size();
    }

    public boolean has(String packPath) {
        return paths.contains(packPath);
    }
}
