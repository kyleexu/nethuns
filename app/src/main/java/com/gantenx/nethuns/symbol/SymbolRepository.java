package com.gantenx.nethuns.symbol;

import java.lang.reflect.Type;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;
import com.gantenx.nethuns.commons.enums.StockSymbols;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

@Repository
public class SymbolRepository {

    private static final Gson GSON = new Gson();
    private static final Type PERIODS_TYPE = new TypeToken<List<String>>() {}.getType();

    private final JdbcTemplate jdbc;

    public SymbolRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void insert(ListedSymbol symbol) {
        jdbc.update(
                "INSERT INTO symbol (symbol, base, quote, source, periods, sort_order, enabled, display_name) VALUES (?,?,?,?,?,0,?,?)",
                symbol.getSymbol(), symbol.getBase(), symbol.getQuote(), symbol.getSource(),
                GSON.toJson(symbol.getPeriods()), symbol.isEnabled() ? 1 : 0, symbol.getDisplayName());
    }

    public ListedSymbol find(String symbol) {
        List<ListedSymbol> rows = jdbc.query("SELECT * FROM symbol WHERE symbol = ?", mapper(), symbol);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public List<ListedSymbol> list() {
        return jdbc.query("SELECT * FROM symbol ORDER BY symbol", mapper());
    }

    public List<ListedSymbol> listEnabled() {
        return jdbc.query("SELECT * FROM symbol WHERE enabled = 1 ORDER BY symbol", mapper());
    }

    public void update(ListedSymbol symbol) {
        jdbc.update(
                "UPDATE symbol SET base = ?, quote = ?, source = ?, periods = ?, enabled = ?, display_name = ? WHERE symbol = ?",
                symbol.getBase(), symbol.getQuote(), symbol.getSource(), GSON.toJson(symbol.getPeriods()),
                symbol.isEnabled() ? 1 : 0, symbol.getDisplayName(), symbol.getSymbol());
    }

    public void delete(String symbol) {
        jdbc.update("DELETE FROM symbol WHERE symbol = ?", symbol);
    }

    /** Renames legacy FUTU symbols ({@code QQQUSD}, {@code HK00700HKD}) and updates dependent rows. */
    public void seedDisplayNames() {
        for (ListedSymbol row : list()) {
            if (row.getDisplayName() != null && !row.getDisplayName().isEmpty()) {
                continue;
            }
            String name = SymbolDisplayNames.defaultFor(row.getSymbol());
            if (name == null) {
                continue;
            }
            jdbc.update("UPDATE symbol SET display_name = ? WHERE symbol = ?", name, row.getSymbol());
        }
    }

    public void migrateLegacySymbols() {
        for (ListedSymbol row : list()) {
            String next = StockSymbols.canonicalFutuSymbol(row.getSymbol(), row.getSource());
            if (next == null || next.equals(row.getSymbol())) {
                continue;
            }
            if (find(next) != null) {
                continue;
            }
            jdbc.update("UPDATE backtest_job SET symbol = ? WHERE symbol = ?", next, row.getSymbol());
            jdbc.update("UPDATE paper_job SET symbol = ? WHERE symbol = ?", next, row.getSymbol());
            jdbc.update(
                    "UPDATE symbol SET symbol = ?, base = ?, quote = ? WHERE symbol = ?",
                    next, next, StockSymbols.defaultQuote(next, row.getSource()), row.getSymbol());
        }
    }

    private static RowMapper<ListedSymbol> mapper() {
        return new RowMapper<ListedSymbol>() {
            @Override
            public ListedSymbol mapRow(ResultSet rs, int rowNum) throws SQLException {
                ListedSymbol symbol = new ListedSymbol();
                symbol.setSymbol(rs.getString("symbol"));
                symbol.setBase(rs.getString("base"));
                symbol.setQuote(rs.getString("quote"));
                symbol.setSource(rs.getString("source"));
                symbol.setPeriods(parsePeriods(rs.getString("periods")));
                symbol.setEnabled(rs.getInt("enabled") != 0);
                String displayName = rs.getString("display_name");
                symbol.setDisplayName(displayName == null ? "" : displayName);
                return symbol;
            }
        };
    }

    static List<String> parsePeriods(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            return new ArrayList<String>();
        }
        List<String> periods = GSON.fromJson(raw, PERIODS_TYPE);
        return periods == null ? new ArrayList<String>() : periods;
    }
}