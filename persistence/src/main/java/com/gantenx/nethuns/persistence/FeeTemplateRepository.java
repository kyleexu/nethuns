package com.gantenx.nethuns.persistence;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

/** `fee_template` 表查询。 */
@Repository
public class FeeTemplateRepository {

    private final JdbcTemplate jdbc;

    public FeeTemplateRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void insert(FeeTemplateRow template) {
        jdbc.update(
                "INSERT INTO fee_template (id, name, market, fee_mode, fee_value, created_at, updated_at) VALUES (?,?,?,?,?,?,?)",
                template.getId(), template.getName(), template.getMarket(), template.getFeeMode(), template.getFeeValue(),
                template.getCreatedAt(), template.getUpdatedAt());
    }

    public void update(FeeTemplateRow template) {
        jdbc.update("UPDATE fee_template SET name=?, market=?, fee_mode=?, fee_value=?, updated_at=? WHERE id=?",
                template.getName(), template.getMarket(), template.getFeeMode(), template.getFeeValue(),
                template.getUpdatedAt(), template.getId());
    }

    public void delete(String id) {
        jdbc.update("DELETE FROM fee_template WHERE id = ?", id);
    }

    public FeeTemplateRow find(String id) {
        List<FeeTemplateRow> rows = jdbc.query("SELECT * FROM fee_template WHERE id = ?", mapper(), id);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public List<FeeTemplateRow> list() {
        return jdbc.query("SELECT * FROM fee_template ORDER BY market, name, id", mapper());
    }

    public FeeTemplateRow findDefault(String market) {
        List<FeeTemplateRow> rows = jdbc.query(
                "SELECT * FROM fee_template WHERE market = ? ORDER BY updated_at DESC, id LIMIT 1", mapper(), market);
        return rows.isEmpty() ? null : rows.get(0);
    }

    private static RowMapper<FeeTemplateRow> mapper() {
        return new RowMapper<FeeTemplateRow>() {
            @Override
            public FeeTemplateRow mapRow(ResultSet rs, int rowNum) throws SQLException {
                FeeTemplateRow template = new FeeTemplateRow();
                template.setId(rs.getString("id"));
                template.setName(rs.getString("name"));
                template.setMarket(rs.getString("market"));
                template.setFeeMode(rs.getString("fee_mode"));
                template.setFeeValue(Columns.decimal(rs, "fee_value"));
                template.setCreatedAt(Columns.longValue(rs, "created_at"));
                template.setUpdatedAt(Columns.longValue(rs, "updated_at"));
                return template;
            }
        };
    }
}
