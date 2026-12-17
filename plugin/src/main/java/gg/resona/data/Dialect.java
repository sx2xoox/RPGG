package gg.resona.data;

/**
 * SQL differences between SQLite and MySQL/MariaDB. Migration DDL may use these placeholders:
 * <ul>
 *   <li>{@code {AUTO_ID}} – auto-increment 64-bit primary key column definition</li>
 *   <li>{@code {LONGTEXT}} – large text column</li>
 *   <li>{@code {BLOB}} – large binary column</li>
 * </ul>
 * Upserts: use {@link #upsertSuffix(String...)} after an {@code INSERT ... VALUES (...)}.
 */
public enum Dialect {
    SQLITE {
        @Override
        public String upsertSuffix(String conflictColumns, String... updateColumns) {
            StringBuilder sb = new StringBuilder(" ON CONFLICT(").append(conflictColumns).append(") DO UPDATE SET ");
            for (int i = 0; i < updateColumns.length; i++) {
                if (i > 0) sb.append(", ");
                sb.append(updateColumns[i]).append(" = excluded.").append(updateColumns[i]);
            }
            return sb.toString();
        }
    },
    MYSQL {
        @Override
        public String upsertSuffix(String conflictColumns, String... updateColumns) {
            StringBuilder sb = new StringBuilder(" ON DUPLICATE KEY UPDATE ");
            for (int i = 0; i < updateColumns.length; i++) {
                if (i > 0) sb.append(", ");
                sb.append(updateColumns[i]).append(" = VALUES(").append(updateColumns[i]).append(")");
            }
            return sb.toString();
        }
    };

    public String expand(String ddl) {
        return switch (this) {
            case SQLITE -> ddl.replace("{AUTO_ID}", "INTEGER PRIMARY KEY AUTOINCREMENT")
                    .replace("{LONGTEXT}", "TEXT").replace("{BLOB}", "BLOB");
            case MYSQL -> ddl.replace("{AUTO_ID}", "BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY")
                    .replace("{LONGTEXT}", "LONGTEXT").replace("{BLOB}", "LONGBLOB");
        };
    }

    public abstract String upsertSuffix(String conflictColumns, String... updateColumns);
}
