package com.gantenx.nethuns.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import java.nio.file.Path;
import java.util.Set;
import javax.sql.DataSource;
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
                + "symbol TEXT, start_date TEXT, end_date TEXT, initial_balance NUMERIC, final_balance NUMERIC, "
                + "return_pct NUMERIC, trade_count INTEGER, order_count INTEGER, exported_at TEXT, "
                + "modified_at INTEGER, payload_json TEXT NOT NULL)");
        jdbc.update("INSERT INTO report (id, relative_path, payload_json) VALUES ('a', 'a.json', '{}')");
        jdbc.update("INSERT INTO report (id, file_name, relative_path, payload_json) VALUES "
                + "('old', 'strategy_result_chart_QQQUSD.json', '2026-12-31/18:49/strategy_result_chart_QQQUSD.json', "
                + "'{\"symbol\":\"QQQUSD\"}')");

        ReportProperties properties = new ReportProperties();
        properties.setDbPath(db.toString());
        DataSource migrated = new DatabaseConfig().dataSource(properties);
        new DatabaseConfig().dataSource(properties);

        jdbc.update("UPDATE report SET strategy='s', strategy_id='1', period='1d', params_json='{}', win_rate=50 WHERE id='a'");
        assertEquals(Integer.valueOf(1), jdbc.queryForObject("SELECT COUNT(*) FROM report", Integer.class));
        assertEquals("s", jdbc.queryForObject("SELECT strategy FROM report", String.class));
        assertEquals("{}", jdbc.queryForObject("SELECT params_json FROM report", String.class));
        Set<String> columns = DatabaseConfig.tableColumns(migrated, "report");
        assertFalse(columns.contains("file_name"));
        assertFalse(columns.contains("relative_path"));
        assertFalse(columns.contains("payload_json"));
        jdbc.queryForObject("SELECT COUNT(*) FROM backtest_trade", Integer.class);
        if (migrated instanceof AutoCloseable) {
            ((AutoCloseable) migrated).close();
        }
    }
}
