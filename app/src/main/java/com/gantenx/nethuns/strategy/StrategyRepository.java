package com.gantenx.nethuns.strategy;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;
import com.gantenx.nethuns.commons.utils.DecimalUtils;
import com.google.gson.Gson;

@Repository
public class StrategyRepository {

    private static final Gson GSON = new Gson();

    private final JdbcTemplate jdbc;

    public StrategyRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void insert(SavedStrategy strategy) {
        jdbc.update(
                "INSERT INTO strategy (id, name, spec_json, buy_pct, add_pct, sell_pct, max_position_pct, "
                        + "stop_loss_pct, take_profit_pct, trail_stop_pct, created_at, updated_at) "
                        + "VALUES (?,?,?,?,?,?,?,?,?,?,?,?)",
                strategy.getId(), strategy.getName(), GSON.toJson(strategy.toSpec()), strategy.getBuyPct(),
                strategy.getAddPct(), strategy.getSellPct(), strategy.getMaxPositionPct(), strategy.getStopLossPct(),
                strategy.getTakeProfitPct(), strategy.getTrailStopPct(), strategy.getCreatedAt(), strategy.getUpdatedAt());
    }

    public void update(SavedStrategy strategy) {
        jdbc.update(
                "UPDATE strategy SET name=?, spec_json=?, buy_pct=?, add_pct=?, sell_pct=?, max_position_pct=?, "
                        + "stop_loss_pct=?, take_profit_pct=?, trail_stop_pct=?, updated_at=? WHERE id=?",
                strategy.getName(), GSON.toJson(strategy.toSpec()), strategy.getBuyPct(), strategy.getAddPct(),
                strategy.getSellPct(), strategy.getMaxPositionPct(), strategy.getStopLossPct(),
                strategy.getTakeProfitPct(), strategy.getTrailStopPct(), strategy.getUpdatedAt(), strategy.getId());
    }

    public void delete(String id) {
        jdbc.update("DELETE FROM strategy WHERE id = ?", id);
    }

    public SavedStrategy find(String id) {
        List<SavedStrategy> rows = jdbc.query("SELECT * FROM strategy WHERE id = ?", mapper(), id);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public List<SavedStrategy> list() {
        return jdbc.query("SELECT * FROM strategy ORDER BY updated_at DESC", mapper());
    }

    private static RowMapper<SavedStrategy> mapper() {
        return new RowMapper<SavedStrategy>() {
            @Override
            public SavedStrategy mapRow(ResultSet rs, int rowNum) throws SQLException {
                SavedStrategy strategy = new SavedStrategy();
                strategy.setId(rs.getString("id"));
                strategy.setName(rs.getString("name"));
                StrategySpec spec = GSON.fromJson(rs.getString("spec_json"), StrategySpec.class);
                if (spec != null) {
                    strategy.setIndicators(spec.getIndicators());
                    strategy.setEntry(spec.getEntry());
                    strategy.setExit(spec.getExit());
                }
                BigDecimal buyPct = decimal(rs, "buy_pct");
                strategy.setBuyPct(buyPct == null ? DecimalUtils.HUNDRED : buyPct);
                BigDecimal addPct = decimal(rs, "add_pct");
                strategy.setAddPct(addPct == null ? strategy.getBuyPct() : addPct);
                BigDecimal sellPct = decimal(rs, "sell_pct");
                strategy.setSellPct(sellPct == null ? DecimalUtils.HUNDRED : sellPct);
                BigDecimal maxPositionPct = decimal(rs, "max_position_pct");
                strategy.setMaxPositionPct(maxPositionPct == null ? DecimalUtils.HUNDRED : maxPositionPct);
                strategy.setStopLossPct(decimal(rs, "stop_loss_pct"));
                strategy.setTakeProfitPct(decimal(rs, "take_profit_pct"));
                strategy.setTrailStopPct(decimal(rs, "trail_stop_pct"));
                strategy.setCreatedAt(rs.getLong("created_at"));
                strategy.setUpdatedAt(rs.getLong("updated_at"));
                return strategy;
            }
        };
    }

    private static BigDecimal decimal(ResultSet rs, String column) throws SQLException {
        BigDecimal value = rs.getBigDecimal(column);
        return rs.wasNull() ? null : value;
    }
}
