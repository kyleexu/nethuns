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
    void createsCurrentReportTable() throws Exception {
        dataSource = new DatabaseConfig().dataSource(TestDatabase.properties());
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        Set<String> columns = jdbc.query("SELECT * FROM report WHERE 1 = 0", rs -> {
            Set<String> names = new HashSet<String>();
            ResultSetMetaData meta = rs.getMetaData();
            for (int i = 1; i <= meta.getColumnCount(); i++) {
                names.add(meta.getColumnName(i).toLowerCase(Locale.ROOT));
            }
            return names;
        });
        assertTrue(columns.contains("params_json"));
        assertEquals(Boolean.FALSE, columns.contains("file_name"));
        assertEquals(Boolean.FALSE, columns.contains("relative_path"));
        assertEquals(Boolean.FALSE, columns.contains("payload_json"));
        jdbc.queryForObject("SELECT COUNT(*) FROM paper_position", Integer.class);
    }
}
