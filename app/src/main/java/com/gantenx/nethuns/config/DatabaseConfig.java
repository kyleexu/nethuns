package com.gantenx.nethuns.config;

import javax.sql.DataSource;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import com.gantenx.nethuns.persistence.OrderTradeMigration;
import com.gantenx.nethuns.market.MarketData;
import com.gantenx.nethuns.market.DefaultMarketData;
import com.zaxxer.hikari.HikariDataSource;

@Configuration
@EnableConfigurationProperties(ReportProperties.class)
public class DatabaseConfig {

    @Bean
    @Primary
    public DataSource dataSource(ReportProperties properties) {
        DataSource dataSource = postgresDataSource(properties.getPostgres());
        ResourceDatabasePopulator populator = new ResourceDatabasePopulator(new ClassPathResource("schema.sql"));
        populator.execute(dataSource);
        OrderTradeMigration.apply(dataSource);
        return dataSource;
    }

    private static DataSource postgresDataSource(ReportProperties.Postgres postgres) {
        String url = postgres.getUrl() == null ? "" : postgres.getUrl().trim();
        if (url.isEmpty()) {
            throw new IllegalArgumentException("NETHUNS_DB_URL is required");
        }
        if (!url.startsWith("jdbc:postgresql:")) {
            throw new IllegalArgumentException("NETHUNS_DB_URL must start with jdbc:postgresql:");
        }
        HikariDataSource dataSource = new HikariDataSource();
        dataSource.setPoolName("nethuns-postgres");
        dataSource.setDriverClassName("org.postgresql.Driver");
        dataSource.setJdbcUrl(url);
        dataSource.setUsername(postgres.getUsername());
        dataSource.setPassword(postgres.getPassword());
        dataSource.setMaximumPoolSize(3);
        dataSource.setMinimumIdle(1);
        return dataSource;
    }

    @Bean
    public MarketData marketData() {
        return new DefaultMarketData();
    }
}
