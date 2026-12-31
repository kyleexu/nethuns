package com.gantenx.nethuns.fee;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

@Repository
public class FeeTemplateRepository {

    private final JdbcTemplate jdbc;

    public FeeTemplateRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void insert(FeeTemplate template) {
        jdbc.update(
                "INSERT INTO fee_template (id, name, market, fee_mode, fee_value, created_at, updated_at) VALUES (?,?,?,?,?,?,?)",
                template.getId(), template.getName(), template.getMarket(), template.getFeeMode(), template.getFeeValue(),
                template.getCreatedAt(), template.getUpdatedAt());
    }

    public void update(FeeTemplate template) {
        jdbc.update("UPDATE fee_template SET name=?, market=?, fee_mode=?, fee_value=?, updated_at=? WHERE id=?",
                template.getName(), template.getMarket(), template.getFeeMode(), template.getFeeValue(),
                template.getUpdatedAt(), template.getId());
    }

    public void delete(String id) {
        jdbc.update("DELETE FROM fee_template WHERE id = ?", id);
    }

    public FeeTemplate find(String id) {
        List<FeeTemplate> rows = jdbc.query("SELECT * FROM fee_template WHERE id = ?", mapper(), id);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public List<FeeTemplate> list() {
        return jdbc.query("SELECT * FROM fee_template ORDER BY market, name, id", mapper());
    }

    public FeeTemplate findDefault(String market) {
        List<FeeTemplate> rows = jdbc.query(
                "SELECT * FROM fee_template WHERE market = ? ORDER BY updated_at DESC, id LIMIT 1", mapper(), market);
        return rows.isEmpty() ? null : rows.get(0);
    }

    private static RowMapper<FeeTemplate> mapper() {
        return new RowMapper<FeeTemplate>() {
            @Override
            public FeeTemplate mapRow(ResultSet rs, int rowNum) throws SQLException {
                FeeTemplate template = new FeeTemplate();
                template.setId(rs.getString("id"));
                template.setName(rs.getString("name"));
                template.setMarket(rs.getString("market"));
                template.setFeeMode(rs.getString("fee_mode"));
                template.setFeeValue(getDecimal(rs, "fee_value"));
                template.setCreatedAt(rs.getLong("created_at"));
                template.setUpdatedAt(rs.getLong("updated_at"));
                return template;
            }
        };
    }

    private static BigDecimal getDecimal(ResultSet rs, String column) throws SQLException {
        BigDecimal value = rs.getBigDecimal(column);
        return rs.wasNull() ? null : value;
    }
}
