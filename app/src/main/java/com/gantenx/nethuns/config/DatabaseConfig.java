package com.gantenx.nethuns.config;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import javax.sql.DataSource;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.core.io.ClassPathResource;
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
        return dataSource;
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
