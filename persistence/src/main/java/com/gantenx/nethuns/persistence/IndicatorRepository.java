package com.gantenx.nethuns.persistence;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

/** `indicator` 表查询。 */
@Repository
public class IndicatorRepository {

    private final JdbcTemplate jdbc;

    public IndicatorRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void insert(IndicatorRow indicator) {
        jdbc.update("INSERT INTO indicator (id, name, kind, spec_json, builtin, created_at, updated_at) VALUES (?,?,?,?,?,?,?)",
                indicator.getId(), indicator.getName(), indicator.getKind(), indicator.getSpecJson(),
                indicator.getBuiltin(), indicator.getCreatedAt(), indicator.getUpdatedAt());
    }

    public void update(IndicatorRow indicator) {
        jdbc.update("UPDATE indicator SET name=?, kind=?, spec_json=?, updated_at=? WHERE id=?", indicator.getName(),
                indicator.getKind(), indicator.getSpecJson(), indicator.getUpdatedAt(), indicator.getId());
    }

    public void delete(String id) {
        jdbc.update("DELETE FROM indicator WHERE id = ?", id);
    }

    public IndicatorRow find(String id) {
        List<IndicatorRow> rows = jdbc.query("SELECT * FROM indicator WHERE id = ?", mapper(), id);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public List<IndicatorRow> list() {
        return jdbc.query("SELECT * FROM indicator ORDER BY builtin DESC, updated_at DESC", mapper());
    }

    private static RowMapper<IndicatorRow> mapper() {
        return new RowMapper<IndicatorRow>() {
            @Override
            public IndicatorRow mapRow(ResultSet rs, int rowNum) throws SQLException {
                IndicatorRow indicator = new IndicatorRow();
                indicator.setId(rs.getString("id"));
                indicator.setName(rs.getString("name"));
                indicator.setKind(rs.getString("kind"));
                indicator.setSpecJson(rs.getString("spec_json"));
                indicator.setBuiltin(rs.getInt("builtin"));
                indicator.setCreatedAt(rs.getLong("created_at"));
                indicator.setUpdatedAt(rs.getLong("updated_at"));
                return indicator;
            }
        };
    }
}
