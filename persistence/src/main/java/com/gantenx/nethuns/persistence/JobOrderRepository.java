package com.gantenx.nethuns.persistence;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

/** `job_order` 表查询。 */
@Repository
public class JobOrderRepository {

    private final JdbcTemplate jdbc;

    public JobOrderRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void replace(String jobId, List<JobOrderRow> orders) {
        delete(jobId);
        if (orders == null) {
            return;
        }
        for (JobOrderRow order : orders) {
            jdbc.update(
                    "INSERT INTO job_order (job_id, order_id, timestamp, side, price, quantity, fee, broker, ref_order_id) "
                            + "VALUES (?,?,?,?,?,?,?,?,?)",
                    jobId, order.getOrderId(), order.getTimestamp(), order.getSide(), order.getPrice(),
                    order.getQuantity(), order.getFee(), emptyToNull(order.getBroker()), emptyToNull(order.getRefOrderId()));
        }
    }

    public List<JobOrderRow> list(String jobId) {
        return jdbc.query("SELECT * FROM job_order WHERE job_id = ? ORDER BY timestamp, order_id", mapper(), jobId);
    }

    public void delete(String jobId) {
        jdbc.update("DELETE FROM job_order WHERE job_id = ?", jobId);
    }

    private static RowMapper<JobOrderRow> mapper() {
        return (rs, rowNum) -> {
            JobOrderRow order = new JobOrderRow();
            order.setJobId(rs.getString("job_id"));
            order.setOrderId(rs.getLong("order_id"));
            order.setTimestamp(Columns.longValue(rs, "timestamp"));
            order.setSide(rs.getString("side"));
            order.setPrice(Columns.decimal(rs, "price"));
            order.setQuantity(Columns.decimal(rs, "quantity"));
            order.setFee(Columns.decimal(rs, "fee"));
            order.setBroker(rs.getString("broker"));
            order.setRefOrderId(rs.getString("ref_order_id"));
            return order;
        };
    }

    private static String emptyToNull(String value) {
        return value == null || value.trim().isEmpty() ? null : value;
    }
}
