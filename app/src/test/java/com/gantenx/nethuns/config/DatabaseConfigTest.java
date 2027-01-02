package com.gantenx.nethuns.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import java.sql.ResultSetMetaData;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import javax.sql.DataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

class DatabaseConfigTest {

    private DataSource dataSource;

    @AfterEach
    void close() throws Exception {
        if (dataSource instanceof AutoCloseable) {
            ((AutoCloseable) dataSource).close();
        }
    }

    @Test
    void createsMergedJobTables() throws Exception {
        dataSource = new DatabaseConfig().dataSource(TestDatabase.properties());
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        Set<String> columns = jdbc.query("SELECT * FROM backtest_job WHERE 1 = 0", rs -> {
            Set<String> names = new HashSet<String>();
            ResultSetMetaData meta = rs.getMetaData();
            for (int i = 1; i <= meta.getColumnCount(); i++) {
                names.add(meta.getColumnName(i).toLowerCase(Locale.ROOT));
            }
            return names;
        });
        assertTrue(columns.contains("strategy_id"));
        assertTrue(columns.contains("fee_template_id"));
        assertTrue(columns.contains("return_pct"));
        assertTrue(columns.contains("fees"));
        assertEquals(Boolean.FALSE, columns.contains("params_json"));
        assertEquals(Boolean.FALSE, columns.contains("report_id"));
        assertEquals(Boolean.FALSE, columns.contains("spec_json"));
        assertEquals(Boolean.FALSE, columns.contains("rsi_period"));
        assertEquals(Boolean.FALSE, columns.contains("fee_mode"));
        assertEquals(Boolean.FALSE, columns.contains("buy_pct"));
        Set<String> paperColumns = jdbc.query("SELECT * FROM paper_job WHERE 1 = 0", rs -> {
            Set<String> names = new HashSet<String>();
            ResultSetMetaData meta = rs.getMetaData();
            for (int i = 1; i <= meta.getColumnCount(); i++) {
                names.add(meta.getColumnName(i).toLowerCase(Locale.ROOT));
            }
            return names;
        });
        assertTrue(paperColumns.contains("strategy_id"));
        assertTrue(paperColumns.contains("fee_template_id"));
        assertEquals(Boolean.FALSE, paperColumns.contains("spec_json"));
        assertEquals(Boolean.FALSE, paperColumns.contains("fee_mode"));
        assertEquals(Boolean.FALSE, paperColumns.contains("add_pct"));
        Set<String> strategyColumns = jdbc.query("SELECT * FROM strategy WHERE 1 = 0", rs -> {
            Set<String> names = new HashSet<String>();
            ResultSetMetaData meta = rs.getMetaData();
            for (int i = 1; i <= meta.getColumnCount(); i++) {
                names.add(meta.getColumnName(i).toLowerCase(Locale.ROOT));
            }
            return names;
        });
        assertTrue(strategyColumns.contains("buy_pct"));
        assertTrue(strategyColumns.contains("add_pct"));
        assertTrue(strategyColumns.contains("sell_pct"));
        assertTrue(strategyColumns.contains("max_position_pct"));
        assertTrue(strategyColumns.contains("stop_loss_pct"));
        assertTrue(strategyColumns.contains("take_profit_pct"));
        assertTrue(strategyColumns.contains("trail_stop_pct"));
        Set<String> accountColumns = jdbc.query("SELECT * FROM account WHERE 1 = 0", rs -> {
            Set<String> names = new HashSet<String>();
            ResultSetMetaData meta = rs.getMetaData();
            for (int i = 1; i <= meta.getColumnCount(); i++) {
                names.add(meta.getColumnName(i).toLowerCase(Locale.ROOT));
            }
            return names;
        });
        assertTrue(accountColumns.contains("username"));
        assertTrue(accountColumns.contains("password_hash"));
        Set<String> tokenColumns = jdbc.query("SELECT * FROM auth_token WHERE 1 = 0", rs -> {
            Set<String> names = new HashSet<String>();
            ResultSetMetaData meta = rs.getMetaData();
            for (int i = 1; i <= meta.getColumnCount(); i++) {
                names.add(meta.getColumnName(i).toLowerCase(Locale.ROOT));
            }
            return names;
        });
        assertTrue(tokenColumns.contains("account_id"));
        jdbc.queryForObject("SELECT COUNT(*) FROM backtest_order", Integer.class);
        jdbc.queryForObject("SELECT COUNT(*) FROM backtest_trade", Integer.class);
        jdbc.queryForObject("SELECT COUNT(*) FROM paper_job", Integer.class);
        jdbc.queryForObject("SELECT COUNT(*) FROM paper_order", Integer.class);
        jdbc.queryForObject("SELECT COUNT(*) FROM paper_trade", Integer.class);
    }
}
