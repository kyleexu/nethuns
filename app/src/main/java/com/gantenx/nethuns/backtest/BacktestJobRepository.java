package com.gantenx.nethuns.backtest;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

@Repository
public class BacktestJobRepository {

    private final JdbcTemplate jdbc;

    public BacktestJobRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void insert(BacktestJob job) {
        jdbc.update(
                "INSERT INTO backtest_job (id, status, symbol, period, start_date, end_date, strategy, params_json, "
                        + "report_id, error, created_at, updated_at) VALUES (?,?,?,?,?,?,?,?,?,?,?,?)",
                job.getId(), job.getStatus(), job.getSymbol(), job.getPeriod(), job.getStartDate(), job.getEndDate(),
                job.getStrategy(), job.getParamsJson(), job.getReportId(), job.getError(), job.getCreatedAt(),
                job.getUpdatedAt());
    }

    public void update(BacktestJob job) {
        jdbc.update(
                "UPDATE backtest_job SET status=?, report_id=?, error=?, updated_at=? WHERE id=?",
                job.getStatus(), job.getReportId(), job.getError(), job.getUpdatedAt(), job.getId());
    }

    public void deleteByReportId(String reportId) {
        jdbc.update("DELETE FROM backtest_job WHERE report_id = ?", reportId);
    }

    public BacktestJob find(String id) {
        List<BacktestJob> rows = jdbc.query("SELECT * FROM backtest_job WHERE id = ?", mapper(), id);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public List<BacktestJob> list() {
        return jdbc.query("SELECT * FROM backtest_job ORDER BY created_at DESC", mapper());
    }

    private static RowMapper<BacktestJob> mapper() {
        return new RowMapper<BacktestJob>() {
            @Override
            public BacktestJob mapRow(ResultSet rs, int rowNum) throws SQLException {
                BacktestJob job = new BacktestJob();
                job.setId(rs.getString("id"));
                job.setStatus(rs.getString("status"));
                job.setSymbol(rs.getString("symbol"));
                job.setPeriod(rs.getString("period"));
                job.setStartDate(rs.getString("start_date"));
                job.setEndDate(rs.getString("end_date"));
                job.setStrategy(rs.getString("strategy"));
                job.setParamsJson(rs.getString("params_json"));
                job.setReportId(rs.getString("report_id"));
                job.setError(rs.getString("error"));
                job.setCreatedAt(rs.getLong("created_at"));
                job.setUpdatedAt(rs.getLong("updated_at"));
                return job;
            }
        };
    }
}
