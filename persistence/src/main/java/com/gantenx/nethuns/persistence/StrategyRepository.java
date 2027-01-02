package com.gantenx.nethuns.persistence;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

/** `strategy` 表查询。 */
@Repository
public class StrategyRepository {

    private final JdbcTemplate jdbc;

    public StrategyRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void insert(StrategyRow strategy) {
        jdbc.update(
                "INSERT INTO strategy (id, name, spec_json, buy_pct, add_pct, sell_pct, max_position_pct, "
                        + "stop_loss_pct, take_profit_pct, trail_stop_pct, created_at, updated_at) "
                        + "VALUES (?,?,?,?,?,?,?,?,?,?,?,?)",
                strategy.getId(), strategy.getName(), strategy.getSpecJson(), strategy.getBuyPct(), strategy.getAddPct(),
                strategy.getSellPct(), strategy.getMaxPositionPct(), strategy.getStopLossPct(),
                strategy.getTakeProfitPct(), strategy.getTrailStopPct(), strategy.getCreatedAt(), strategy.getUpdatedAt());
    }

    public void update(StrategyRow strategy) {
        jdbc.update(
                "UPDATE strategy SET name=?, spec_json=?, buy_pct=?, add_pct=?, sell_pct=?, max_position_pct=?, "
                        + "stop_loss_pct=?, take_profit_pct=?, trail_stop_pct=?, updated_at=? WHERE id=?",
                strategy.getName(), strategy.getSpecJson(), strategy.getBuyPct(), strategy.getAddPct(),
                strategy.getSellPct(), strategy.getMaxPositionPct(), strategy.getStopLossPct(),
                strategy.getTakeProfitPct(), strategy.getTrailStopPct(), strategy.getUpdatedAt(), strategy.getId());
    }

    public void delete(String id) {
        jdbc.update("DELETE FROM strategy WHERE id = ?", id);
    }

    public StrategyRow find(String id) {
        List<StrategyRow> rows = jdbc.query("SELECT * FROM strategy WHERE id = ?", mapper(), id);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public List<StrategyRow> list() {
        return jdbc.query("SELECT * FROM strategy ORDER BY updated_at DESC", mapper());
    }

    private static RowMapper<StrategyRow> mapper() {
        return new RowMapper<StrategyRow>() {
            @Override
            public StrategyRow mapRow(ResultSet rs, int rowNum) throws SQLException {
                StrategyRow strategy = new StrategyRow();
                strategy.setId(rs.getString("id"));
                strategy.setName(rs.getString("name"));
                strategy.setSpecJson(rs.getString("spec_json"));
                strategy.setBuyPct(Columns.decimal(rs, "buy_pct"));
                strategy.setAddPct(Columns.decimal(rs, "add_pct"));
                strategy.setSellPct(Columns.decimal(rs, "sell_pct"));
                strategy.setMaxPositionPct(Columns.decimal(rs, "max_position_pct"));
                strategy.setStopLossPct(Columns.decimal(rs, "stop_loss_pct"));
                strategy.setTakeProfitPct(Columns.decimal(rs, "take_profit_pct"));
                strategy.setTrailStopPct(Columns.decimal(rs, "trail_stop_pct"));
                strategy.setCreatedAt(rs.getLong("created_at"));
                strategy.setUpdatedAt(rs.getLong("updated_at"));
                return strategy;
            }
        };
    }
}
