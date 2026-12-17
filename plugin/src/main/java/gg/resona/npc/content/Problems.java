package gg.resona.npc.content;

import gg.resona.core.content.ContentIssues;

/** Issue sink with a location prefix (file:path). */
record Problems(ContentIssues issues, String file) {

    void error(String path, String msg) {
        issues.error(file + ":" + path, msg);
    }

    void warn(String path, String msg) {
        issues.warn(file + ":" + path, msg);
    }
}
