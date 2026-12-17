package gg.resona.core.content;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Collects content validation problems so that all of them are reported at once. */
public final class ContentIssues {

    public enum Severity { WARNING, ERROR }

    public record Issue(Severity severity, String where, String message) {
        @Override
        public String toString() {
            return "[" + severity + "] " + where + ": " + message;
        }
    }

    private final List<Issue> issues = Collections.synchronizedList(new ArrayList<>());

    public void error(String where, String message) {
        issues.add(new Issue(Severity.ERROR, where, message));
    }

    public void warn(String where, String message) {
        issues.add(new Issue(Severity.WARNING, where, message));
    }

    public List<Issue> all() {
        synchronized (issues) {
            return List.copyOf(issues);
        }
    }

    public long errorCount() {
        return all().stream().filter(i -> i.severity() == Severity.ERROR).count();
    }

    public void clear() {
        issues.clear();
    }
}
