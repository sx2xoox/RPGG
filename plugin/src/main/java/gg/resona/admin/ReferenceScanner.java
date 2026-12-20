package gg.resona.admin;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.Enumeration;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Predicate;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Finds glyph and item-model names the plugin refers to: string constants in compiled classes, {@code <glyph:...>}
 * tags in bundled lang files and {@code model:}/{@code icon:} values in bundled content. The result is checked against
 * the loaded glyph table and the bundled pack by {@code /rpgadmin validate}. Runs off the main thread (pure I/O).
 */
public final class ReferenceScanner {

    // A name segment never ends in '_': a literal like "gui/rift/party_" or "menu.bg.generic_" is a
    // concatenation prefix for a dynamically built name, not a reference, and must not be reported missing.
    private static final String SEG = "[a-z0-9]+(_[a-z0-9]+)*";
    /** Glyph names written as literals: {@code menu.bg.*} and {@code icon.*} (optionally {@code @variant}). */
    static final Pattern GLYPH = Pattern.compile("^(menu\\.bg|icon)\\." + SEG + "(\\." + SEG + ")*(@" + SEG + ")?$");
    /** Item-model names of GUI art written as literals. */
    static final Pattern MODEL = Pattern.compile("^(gui|screen)/" + SEG + "(/" + SEG + ")*$");
    static final Pattern LANG_GLYPH = Pattern.compile("<glyph:([a-z0-9_.@]+)>");
    static final Pattern CONTENT_MODEL = Pattern.compile("^\\s*(?:model|icon):\\s*[\"']?([a-z0-9_]+(?:/[a-z0-9_]+)+)[\"']?\\s*(?:#.*)?$",
            Pattern.MULTILINE);

    /** Names found and where each was first seen (class or file name). */
    public record Result(Map<String, String> glyphs, Map<String, String> models, int classes, int files, long millis,
                         String error) {

        public Map<String, String> missingGlyphs(Predicate<String> has) {
            return filter(glyphs, has);
        }

        public Map<String, String> missingModels(Predicate<String> has) {
            return filter(models, has);
        }

        private static Map<String, String> filter(Map<String, String> refs, Predicate<String> has) {
            Map<String, String> out = new TreeMap<>();
            refs.forEach((k, v) -> {
                if (!has.test(k)) out.put(k, v);
            });
            return Collections.unmodifiableMap(out);
        }
    }

    private ReferenceScanner() {
    }

    public static Result scan(File jar) {
        long start = System.nanoTime();
        Map<String, String> glyphs = new TreeMap<>();
        Map<String, String> models = new TreeMap<>();
        int classes = 0, files = 0;
        if (jar == null || !jar.isFile()) return new Result(Map.of(), Map.of(), 0, 0, 0, "plugin jar not found");
        try (JarFile jf = new JarFile(jar)) {
            Enumeration<JarEntry> en = jf.entries();
            while (en.hasMoreElements()) {
                JarEntry e = en.nextElement();
                if (e.isDirectory()) continue;
                String n = e.getName();
                if (n.startsWith("gg/resona/") && n.endsWith(".class")) {
                    classes++;
                    String source = n.substring(0, n.length() - 6).replace('/', '.');
                    try (InputStream in = jf.getInputStream(e)) {
                        for (String s : ConstantPool.utf8(in)) classify(s, source, glyphs, models);
                    } catch (IOException ex) {
                        // A class the scanner cannot parse is skipped; the rest of the scan stays useful.
                    }
                } else if (n.startsWith("lang/ko_kr/") && n.endsWith(".yml")) {
                    files++;
                    Matcher m = LANG_GLYPH.matcher(read(jf, e));
                    while (m.find()) glyphs.putIfAbsent(m.group(1), n);
                } else if (n.startsWith("content/") && n.endsWith(".yml")) {
                    files++;
                    Matcher m = CONTENT_MODEL.matcher(read(jf, e));
                    while (m.find()) models.putIfAbsent(m.group(1), n);
                }
            }
        } catch (IOException ex) {
            return new Result(Map.of(), Map.of(), classes, files, (System.nanoTime() - start) / 1_000_000, ex.toString());
        }
        return new Result(Collections.unmodifiableMap(glyphs), Collections.unmodifiableMap(models), classes, files,
                (System.nanoTime() - start) / 1_000_000, null);
    }

    /** Adds {@code s} to the glyph or model map when it looks like one. */
    static void classify(String s, String source, Map<String, String> glyphs, Map<String, String> models) {
        if (s.length() > 96) return;
        if (GLYPH.matcher(s).matches()) glyphs.putIfAbsent(s, source);
        else if (MODEL.matcher(s).matches()) models.putIfAbsent(s, source);
    }

    private static String read(JarFile jf, JarEntry e) throws IOException {
        try (InputStream in = jf.getInputStream(e)) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
