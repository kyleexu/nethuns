package com.gantenx.nethuns.symbol;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import javax.sql.DataSource;

import com.gantenx.nethuns.symbol.SymbolCatalog;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import com.gantenx.nethuns.commons.enums.SymbolRegistry;
import com.gantenx.nethuns.config.DatabaseConfig;
import com.gantenx.nethuns.config.TestDatabase;
import com.gantenx.nethuns.persistence.JobRepository;
import com.gantenx.nethuns.persistence.SymbolRepository;

class SymbolCatalogRefreshTest {

    private static final String TEMP_SYMBOL = "ZZREFRESHUSD";

    private DataSource dataSource;
    private JdbcTemplate jdbc;
    private SymbolCatalog catalog;

    @BeforeEach
    void open() {
        dataSource = new DatabaseConfig().dataSource(TestDatabase.properties());
        jdbc = new JdbcTemplate(dataSource);
        jdbc.update("DELETE FROM symbol WHERE symbol = ?", TEMP_SYMBOL);
        catalog = new SymbolCatalog(new SymbolRepository(jdbc), new JobRepository(jdbc));
        catalog.loadFromDatabase();
    }

    @AfterEach
    void close() throws Exception {
        if (jdbc != null) {
            jdbc.update("DELETE FROM symbol WHERE symbol = ?", TEMP_SYMBOL);
        }
        if (catalog != null) {
            catalog.loadFromDatabase();
        }
        if (dataSource instanceof AutoCloseable) {
            ((AutoCloseable) dataSource).close();
        }
    }

    @Test
    void refreshReloadsMemoryCatalogAfterInsertAndDelete() {
        assertFalse(catalog.refresh());
        assertNull(SymbolRegistry.findByName(TEMP_SYMBOL));

        jdbc.update(
                "INSERT INTO symbol (symbol, base, quote, source, periods, sort_order) VALUES (?,?,?,?,?,?)",
                TEMP_SYMBOL, "ZZREFRESH", "USD", "BINANCE", "[\"1m\",\"1d\"]", 9999);

        assertTrue(catalog.refresh());
        assertNotNull(SymbolRegistry.findByName(TEMP_SYMBOL));
        assertFalse(catalog.refresh());

        jdbc.update("DELETE FROM symbol WHERE symbol = ?", TEMP_SYMBOL);

        assertTrue(catalog.refresh());
        assertNull(SymbolRegistry.findByName(TEMP_SYMBOL));
    }

    @Test
    void periodOnlyChangeRefreshesCatalogWithoutLiveReload() {
        jdbc.update(
                "INSERT INTO symbol (symbol, base, quote, source, periods, sort_order) VALUES (?,?,?,?,?,?)",
                TEMP_SYMBOL, "ZZREFRESH", "USD", "BINANCE", "[\"1m\"]", 9999);
        assertTrue(catalog.refresh());

        jdbc.update("UPDATE symbol SET periods = ? WHERE symbol = ?", "[\"1m\",\"1d\"]", TEMP_SYMBOL);

        assertFalse(catalog.refresh());
        assertNotNull(SymbolRegistry.findByName(TEMP_SYMBOL));
    }

    @Test
    void disablingSymbolRemovesItFromRegistry() {
        jdbc.update(
                "INSERT INTO symbol (symbol, base, quote, source, periods, sort_order, enabled) VALUES (?,?,?,?,?,?,?)",
                TEMP_SYMBOL, "ZZREFRESH", "USD", "BINANCE", "[\"1m\",\"1d\"]", 0, 1);
        assertTrue(catalog.refresh());
        assertNotNull(SymbolRegistry.findByName(TEMP_SYMBOL));

        jdbc.update("UPDATE symbol SET enabled = 0 WHERE symbol = ?", TEMP_SYMBOL);

        assertTrue(catalog.refresh());
        assertNull(SymbolRegistry.findByName(TEMP_SYMBOL));
    }
}
