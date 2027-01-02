package com.gantenx.nethuns.persistence;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

/** `symbol` 表查询。 */
@Repository
public class SymbolRepository {

    private final JdbcTemplate jdbc;

    public SymbolRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void insert(SymbolRow symbol) {
        jdbc.update(
                "INSERT INTO symbol (symbol, base, quote, source, periods, sort_order, enabled, display_name) VALUES (?,?,?,?,?,0,?,?)",
                symbol.getSymbol(), symbol.getBase(), symbol.getQuote(), symbol.getSource(), symbol.getPeriods(),
                symbol.getEnabled(), symbol.getDisplayName());
    }

    public SymbolRow find(String symbol) {
        List<SymbolRow> rows = jdbc.query("SELECT * FROM symbol WHERE symbol = ?", mapper(), symbol);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public List<SymbolRow> list() {
        return jdbc.query("SELECT * FROM symbol ORDER BY symbol", mapper());
    }

    public List<SymbolRow> listEnabled() {
        return jdbc.query("SELECT * FROM symbol WHERE enabled = 1 ORDER BY symbol", mapper());
    }

    public void update(SymbolRow symbol) {
        jdbc.update(
                "UPDATE symbol SET base = ?, quote = ?, source = ?, periods = ?, enabled = ?, display_name = ? WHERE symbol = ?",
                symbol.getBase(), symbol.getQuote(), symbol.getSource(), symbol.getPeriods(), symbol.getEnabled(),
                symbol.getDisplayName(), symbol.getSymbol());
    }

    public void rename(String from, String to, String base, String quote) {
        jdbc.update("UPDATE symbol SET symbol = ?, base = ?, quote = ? WHERE symbol = ?", to, base, quote, from);
    }

    public void updateDisplayName(String symbol, String displayName) {
        jdbc.update("UPDATE symbol SET display_name = ? WHERE symbol = ?", displayName, symbol);
    }

    public void delete(String symbol) {
        jdbc.update("DELETE FROM symbol WHERE symbol = ?", symbol);
    }

    private static RowMapper<SymbolRow> mapper() {
        return new RowMapper<SymbolRow>() {
            @Override
            public SymbolRow mapRow(ResultSet rs, int rowNum) throws SQLException {
                SymbolRow symbol = new SymbolRow();
                symbol.setSymbol(rs.getString("symbol"));
                symbol.setBase(rs.getString("base"));
                symbol.setQuote(rs.getString("quote"));
                symbol.setSource(rs.getString("source"));
                symbol.setPeriods(rs.getString("periods"));
                symbol.setSortOrder(rs.getInt("sort_order"));
                symbol.setEnabled(rs.getInt("enabled"));
                String displayName = rs.getString("display_name");
                symbol.setDisplayName(displayName == null ? "" : displayName);
                return symbol;
            }
        };
    }
}
