package com.gantenx.nethuns.indicator;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;
import com.google.gson.Gson;

@Repository
public class IndicatorRepository {

    private static final Gson GSON = new Gson();

    private final JdbcTemplate jdbc;

    public IndicatorRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void insert(SavedIndicator indicator) {
        jdbc.update("INSERT INTO indicator (id, name, kind, spec_json, builtin, created_at, updated_at) VALUES (?,?,?,?,?,?,?)",
                indicator.getId(), indicator.getName(), indicator.getKind(), GSON.toJson(indicator.toSpec()),
                indicator.isBuiltin() ? 1 : 0, indicator.getCreatedAt(), indicator.getUpdatedAt());
    }

    public void update(SavedIndicator indicator) {
        jdbc.update("UPDATE indicator SET name=?, kind=?, spec_json=?, updated_at=? WHERE id=?", indicator.getName(),
                indicator.getKind(), GSON.toJson(indicator.toSpec()), indicator.getUpdatedAt(), indicator.getId());
    }

    public void delete(String id) {
        jdbc.update("DELETE FROM indicator WHERE id = ?", id);
    }

    public SavedIndicator find(String id) {
        List<SavedIndicator> rows = jdbc.query("SELECT * FROM indicator WHERE id = ?", mapper(), id);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public List<SavedIndicator> list() {
        return jdbc.query("SELECT * FROM indicator ORDER BY builtin DESC, updated_at DESC", mapper());
    }

    private static RowMapper<SavedIndicator> mapper() {
        return new RowMapper<SavedIndicator>() {
            @Override
            public SavedIndicator mapRow(ResultSet rs, int rowNum) throws SQLException {
                SavedIndicator indicator = new SavedIndicator();
                indicator.setId(rs.getString("id"));
                indicator.setName(rs.getString("name"));
                indicator.setKind(rs.getString("kind"));
                IndicatorWriteRequest spec = GSON.fromJson(rs.getString("spec_json"), IndicatorWriteRequest.class);
                if (spec != null) {
                    indicator.setType(spec.getType());
                    indicator.setSource(spec.getSource());
                    indicator.setPeriod(spec.getPeriod());
                    indicator.setFast(spec.getFast());
                    indicator.setSlow(spec.getSlow());
                    indicator.setSignal(spec.getSignal());
                    indicator.setMultiplier(spec.getMultiplier());
                    indicator.setLine(spec.getLine());
                    indicator.setFormula(spec.getFormula());
                    indicator.setInputs(spec.getInputs());
                }
                indicator.setBuiltin(rs.getInt("builtin") != 0);
                indicator.setCreatedAt(rs.getLong("created_at"));
                indicator.setUpdatedAt(rs.getLong("updated_at"));
                return indicator;
            }
        };
    }
}
