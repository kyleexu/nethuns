package com.gantenx.nethuns.config;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.ResultSetMetaData;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import javax.sql.DataSource;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.sqlite.SQLiteDataSource;
import com.gantenx.nethuns.MarketData;
import com.gantenx.nethuns.DefaultMarketData;
import com.zaxxer.hikari.HikariDataSource;

@Configuration
@EnableConfigurationProperties(ReportProperties.class)
public class DatabaseConfig {

    @Bean
    @Primary
    public DataSource dataSource(ReportProperties properties) throws IOException {
        ReportProperties.Postgres postgres = properties.getPostgres();
        DataSource dataSource = postgres.getUrl() != null && !postgres.getUrl().trim().isEmpty()
                ? postgresDataSource(postgres) : sqliteDataSource(properties.getDbPath());
        ResourceDatabasePopulator populator = new ResourceDatabasePopulator(new ClassPathResource("schema.sql"));
        populator.execute(dataSource);
        addMissingColumns(dataSource, "report", "TEXT", "strategy", "strategy_id", "period", "params_json");
        addMissingColumns(dataSource, "report", "DOUBLE PRECISION", "buy_hold_return_pct", "fees", "win_rate",
                "max_drawdown_pct");
        addMissingColumns(dataSource, "report", "BIGINT", "win_count", "loss_count");
        addMissingColumns(dataSource, "paper_session", "TEXT", "strategy_id", "period", "fee_template_id", "fee_template_name",
                "fee_mode");
        addMissingColumns(dataSource, "paper_session", "DOUBLE PRECISION", "initial_balance", "fee_value", "add_pct");
        addMissingColumns(dataSource, "indicator", "INTEGER", "builtin");
        return dataSource;
    }

    /** CREATE TABLE IF NOT EXISTS leaves older tables untouched, so add columns introduced later. */
    static void addMissingColumns(DataSource dataSource, String table, String type, String... columns) {
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        Set<String> existing = jdbc.query("SELECT * FROM " + table + " WHERE 1 = 0", rs -> {
            Set<String> names = new HashSet<String>();
            ResultSetMetaData meta = rs.getMetaData();
            for (int i = 1; i <= meta.getColumnCount(); i++) {
                names.add(meta.getColumnName(i).toLowerCase(Locale.ROOT));
            }
            return names;
        });
        for (String column : columns) {
            if (!existing.contains(column)) {
                jdbc.execute("ALTER TABLE " + table + " ADD COLUMN " + column + " " + type);
            }
        }
    }

    private static DataSource postgresDataSource(ReportProperties.Postgres postgres) {
        String url = postgres.getUrl().trim();
        if (!url.startsWith("jdbc:postgresql:")) {
            throw new IllegalArgumentException("NETHUNS_DB_URL must start with jdbc:postgresql:");
        }
        HikariDataSource dataSource = new HikariDataSource();
        dataSource.setPoolName("nethuns-postgres");
        dataSource.setDriverClassName("org.postgresql.Driver");
        dataSource.setJdbcUrl(url);
        dataSource.setUsername(postgres.getUsername());
        dataSource.setPassword(postgres.getPassword());
        dataSource.setMaximumPoolSize(5);
        dataSource.setMinimumIdle(1);
        return dataSource;
    }

    private static DataSource sqliteDataSource(String configured) throws IOException {
        Path dbPath = resolveDbPath(configured);
        Files.createDirectories(dbPath.getParent());
        SQLiteDataSource dataSource = new SQLiteDataSource();
        dataSource.setUrl("jdbc:sqlite:" + dbPath.toAbsolutePath());
        return dataSource;
    }

    @Bean
    public MarketData marketData() {
        return new DefaultMarketData();
    }

    public static Path resolveDbPath(String configured) {
        if (configured != null && !configured.trim().isEmpty()) {
            return Paths.get(configured.trim()).toAbsolutePath().normalize();
        }
        Path cwd = Paths.get("").toAbsolutePath().normalize();
        Path local = cwd.resolve("alpha/nethuns.db");
        if (Files.isDirectory(cwd.resolve("alpha")) || !Files.isDirectory(cwd.resolve("app"))) {
            return local;
        }
        Path parent = cwd.getParent();
        if (cwd.getFileName() != null && "app".equals(cwd.getFileName().toString()) && parent != null) {
            return parent.resolve("alpha/nethuns.db");
        }
        return local;
    }
}
