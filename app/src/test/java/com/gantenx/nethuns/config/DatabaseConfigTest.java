package com.gantenx.nethuns.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.jdbc.core.JdbcTemplate;
import org.sqlite.SQLiteDataSource;

class DatabaseConfigTest {

    @TempDir
    Path tempDir;

    @Test
    void addsStrategyColumnsToExistingReportTable() throws Exception {
        Path db = tempDir.resolve("old.db");
        SQLiteDataSource old = new SQLiteDataSource();
        old.setUrl("jdbc:sqlite:" + db);
        JdbcTemplate jdbc = new JdbcTemplate(old);
        jdbc.execute("CREATE TABLE report (id TEXT PRIMARY KEY, file_name TEXT, relative_path TEXT NOT NULL UNIQUE, "
                + "symbol TEXT, start_date TEXT, end_date TEXT, initial_balance REAL, final_balance REAL, "
                + "return_pct REAL, trade_count INTEGER, order_count INTEGER, exported_at TEXT, "
                + "modified_at INTEGER, payload_json TEXT NOT NULL)");
        jdbc.update("INSERT INTO report (id, relative_path, payload_json) VALUES ('a', 'a.json', '{}')");

        ReportProperties properties = new ReportProperties();
        properties.setDbPath(db.toString());
        new DatabaseConfig().dataSource(properties);
        new DatabaseConfig().dataSource(properties);

        jdbc.update("UPDATE report SET strategy='s', strategy_id='1', period='1d' WHERE id='a'");
        assertEquals("s", jdbc.queryForObject("SELECT strategy FROM report", String.class));
    }
}
