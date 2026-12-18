package gg.resona.admin;

import gg.resona.ResonaPlugin;
import gg.resona.core.content.ContentIssues;
import gg.resona.core.module.RpgModule;
import gg.resona.core.text.Glyphs;
import gg.resona.core.text.Messages;
import gg.resona.core.text.PackModels;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Structured startup summary (also {@code /rpgadmin selfcheck}): modules enabled, content entries and issues, lang
 * keys, glyphs, pack models, database, and the reference scan once it has finished. Plain English lines for the
 * console log; problems are counted here and listed by {@code /rpgadmin validate}.
 */
public final class StartupSelfCheck {

    private StartupSelfCheck() {
    }

    public static List<String> lines(ResonaPlugin plugin, ReferenceScanner.Result scan) {
        List<String> out = new ArrayList<>();
        List<String> all = plugin.moduleIds();
        Set<String> enabled = new HashSet<>();
        for (RpgModule m : plugin.enabledModules()) enabled.add(m.id());
        List<String> off = new ArrayList<>();
        for (String id : all) if (!enabled.contains(id)) off.add(id);
        out.add("modules: " + enabled.size() + "/" + all.size() + " enabled" + (off.isEmpty() ? "" : " (not enabled: " + String.join(", ", off) + ")"));
        Map<String, Integer> counts = plugin.content().counts();
        int entries = counts.values().stream().mapToInt(Integer::intValue).sum();
        long errors = 0, warnings = 0;
        for (ContentIssues.Issue i : plugin.content().issues().all()) {
            if (i.severity() == ContentIssues.Severity.ERROR) errors++;
            else warnings++;
        }
        out.add("content: " + entries + " entries in " + counts.size() + " types, " + errors + " error(s), " + warnings + " warning(s)");
        out.add("lang: " + Messages.size() + " keys, " + Messages.missing().size() + " missing requested");
        out.add("glyphs: " + Glyphs.names().size() + " loaded, " + Glyphs.missing().size() + " missing requested");
        out.add("pack models: " + (PackModels.indexed() ? PackModels.names().size() + " indexed" : "bundled pack not indexed"));
        out.add("database: " + plugin.database().dialect().name() + ", queue " + plugin.database().pendingTasks());
        if (scan == null) {
            out.add("references: scan running");
        } else if (scan.error() != null) {
            out.add("references: scan failed (" + scan.error() + ")");
        } else {
            ValidationReport r = new ValidationReport(plugin, scan);
            out.add("references: " + scan.glyphs().size() + " glyph and " + scan.models().size() + " model names in "
                    + scan.classes() + " classes / " + scan.files() + " files (" + scan.millis() + " ms); missing: "
                    + r.missingGlyphs().size() + " glyph(s), " + r.missingModels().size() + " model(s)");
        }
        boolean ok = off.isEmpty() && errors == 0;
        out.add(ok ? "result: OK" : "result: ATTENTION - run /rpgadmin validate");
        return out;
    }
}
