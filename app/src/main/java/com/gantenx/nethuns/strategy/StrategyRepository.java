package com.gantenx.nethuns.strategy;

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
        jdbc.update("INSERT INTO strategy (id, name, spec_json, created_at, updated_at) VALUES (?,?,?,?,?)",
                strategy.getId(), strategy.getName(), GSON.toJson(strategy.toSpec()), strategy.getCreatedAt(),
                strategy.getUpdatedAt());
    }

    public void update(SavedStrategy strategy) {
        jdbc.update("UPDATE strategy SET name=?, spec_json=?, updated_at=? WHERE id=?", strategy.getName(),
                GSON.toJson(strategy.toSpec()), strategy.getUpdatedAt(), strategy.getId());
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
                    strategy.setStopLossPct(spec.getStopLossPct());
                    strategy.setTakeProfitPct(spec.getTakeProfitPct());
                    strategy.setBuyPct(spec.getBuyPct() == null ? DecimalUtils.HUNDRED : spec.getBuyPct());
                    strategy.setAddPct(spec.getAddPct() == null ? strategy.getBuyPct() : spec.getAddPct());
                    strategy.setSellPct(spec.getSellPct() == null ? DecimalUtils.HUNDRED : spec.getSellPct());
                    strategy.setMaxPositionPct(spec.getMaxPositionPct() == null ? DecimalUtils.HUNDRED : spec.getMaxPositionPct());
                    strategy.setTrailStopPct(spec.getTrailStopPct());
                }
                strategy.setCreatedAt(rs.getLong("created_at"));
                strategy.setUpdatedAt(rs.getLong("updated_at"));
                return strategy;
            }
        };
    }
}
