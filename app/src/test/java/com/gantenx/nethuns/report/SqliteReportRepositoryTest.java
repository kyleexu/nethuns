package com.gantenx.nethuns.report;

import static org.junit.jupiter.api.Assertions.assertEquals;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.sqlite.SQLiteDataSource;

class SqliteReportRepositoryTest {

    @TempDir
    Path tempDir;

    @Test
    void storesAndLoadsReportPayload() {
        SQLiteDataSource dataSource = new SQLiteDataSource();
        dataSource.setUrl("jdbc:sqlite:" + tempDir.resolve("nethuns.db").toAbsolutePath());
        new ResourceDatabasePopulator(new ClassPathResource("schema.sql")).execute(dataSource);
        SqliteReportRepository repository = new SqliteReportRepository(new JdbcTemplate(dataSource));

        ReportSummary summary = new ReportSummary();
        summary.setId("abc");
        summary.setFileName("demo.json");
        summary.setRelativePath("demo.json");
        summary.setSymbol("QQQUSD");
        summary.setStartDate("20240102");
        summary.setEndDate("20241001");
        summary.setInitialBalance(10000d);
        summary.setFinalBalance(10579d);
        summary.setReturnPct(5.79);
        summary.setTradeCount(3);
        summary.setOrderCount(6);
        summary.setExportedAt("2026-12-30 18:49");
        summary.setModifiedAt(1L);
        repository.upsert(summary, "{\"symbol\":\"QQQUSD\",\"summary\":{\"returnPct\":5.79}}");

        assertEquals(1, repository.list().size());
        Map<String, Object> payload = repository.load("abc");
        assertEquals("QQQUSD", payload.get("symbol"));
    }
}
