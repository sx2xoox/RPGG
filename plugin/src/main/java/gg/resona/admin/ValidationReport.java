package gg.resona.admin;

import gg.resona.ResonaPlugin;
import gg.resona.core.content.ContentIssues;
import gg.resona.core.text.Glyphs;
import gg.resona.core.text.Messages;
import gg.resona.core.text.PackModels;
import gg.resona.core.text.Text;
import net.kyori.adventure.text.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * Lines of {@code /rpgadmin validate}: content issues of the last load, glyphs and item models that code, lang or
 * content refer to but the pack lacks (from the reference scan and from runtime lookups), and lang keys requested
 * at runtime that do not exist.
 */
public final class ValidationReport {

    /** Report sections; {@code ALL} concatenates them. */
    public enum Category {
        ALL, CONTENT, GLYPHS, MODELS, LANG;

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }

        public static Category parse(String raw) {
            for (Category c : values()) if (c.id().equalsIgnoreCase(raw) || c.korean().equals(raw)) return c;
            return null;
        }

        public String korean() {
            return switch (this) {
                case ALL -> "전체";
                case CONTENT -> "콘텐츠";
                case GLYPHS -> "글리프";
                case MODELS -> "모델";
                case LANG -> "언어";
            };
        }
    }

    /** Counts shown in the report header. */
    public record Summary(long contentErrors, long contentWarnings, int missingGlyphs, int missingModels, int missingLang,
                          boolean scanReady) {
    }

    private final ResonaPlugin plugin;
    private final ReferenceScanner.Result scan;

    public ValidationReport(ResonaPlugin plugin, ReferenceScanner.Result scan) {
        this.plugin = plugin;
        this.scan = scan;
    }

    public Summary summary() {
        long errors = 0, warnings = 0;
        for (ContentIssues.Issue i : plugin.content().issues().all()) {
            if (i.severity() == ContentIssues.Severity.ERROR) errors++;
            else warnings++;
        }
        return new Summary(errors, warnings, missingGlyphs().size(), missingModels().size(), Messages.missing().size(),
                scan != null);
    }

    public List<Component> lines(Category c) {
        List<Component> out = new ArrayList<>();
        if (c == Category.ALL || c == Category.CONTENT) content(out);
        if (c == Category.ALL || c == Category.GLYPHS) {
            for (Map.Entry<String, String> e : missingGlyphs().entrySet()) {
                out.add(Messages.get("admin.validate.line.glyph", Text.ph("name", e.getKey()), Text.ph("source", e.getValue())));
            }
        }
        if (c == Category.ALL || c == Category.MODELS) {
            for (Map.Entry<String, String> e : missingModels().entrySet()) {
                out.add(Messages.get("admin.validate.line.model", Text.ph("name", e.getKey()), Text.ph("source", e.getValue())));
            }
        }
        if (c == Category.ALL || c == Category.LANG) {
            for (String k : new TreeSet<>(Messages.missing())) {
                out.add(Messages.get("admin.validate.line.lang", Text.ph("key", k)));
            }
        }
        return out;
    }

    private void content(List<Component> out) {
        for (ContentIssues.Issue i : plugin.content().issues().all()) {
            String key = i.severity() == ContentIssues.Severity.ERROR ? "admin.validate.line.error" : "admin.validate.line.warning";
            out.add(Messages.get(key, Text.ph("where", i.where()), Text.ph("message", i.message())));
        }
    }

    /** Missing glyphs: scanned references the glyph table lacks, plus names looked up at runtime and not found. */
    public Map<String, String> missingGlyphs() {
        Map<String, String> out = new java.util.TreeMap<>();
        if (scan != null) out.putAll(scan.missingGlyphs(Glyphs::has));
        for (String g : Glyphs.missing()) out.putIfAbsent(g, "runtime");
        return out;
    }

    /** Missing item models: scanned references the bundled pack lacks, plus GUI lookups that fell back. */
    public Map<String, String> missingModels() {
        Map<String, String> out = new java.util.TreeMap<>();
        if (!PackModels.indexed()) return out;
        if (scan != null) out.putAll(scan.missingModels(PackModels::contains));
        Set<String> runtime = PackModels.missing();
        for (String m : runtime) out.putIfAbsent(m, "runtime");
        return out;
    }
}
