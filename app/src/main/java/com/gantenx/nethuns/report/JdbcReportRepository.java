package com.gantenx.nethuns.report;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcReportRepository implements ReportRepository {

    private final JdbcTemplate jdbc;

    public JdbcReportRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void upsert(ReportSummary summary, String payloadJson) {
        jdbc.update(
                "INSERT INTO report (id, file_name, relative_path, symbol, start_date, end_date, "
                        + "initial_balance, final_balance, return_pct, trade_count, order_count, exported_at, "
                        + "modified_at, payload_json) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?) ON CONFLICT (id) DO UPDATE SET "
                        + "file_name=excluded.file_name, relative_path=excluded.relative_path, "
                        + "symbol=excluded.symbol, start_date=excluded.start_date, end_date=excluded.end_date, "
                        + "initial_balance=excluded.initial_balance, final_balance=excluded.final_balance, "
                        + "return_pct=excluded.return_pct, trade_count=excluded.trade_count, "
                        + "order_count=excluded.order_count, exported_at=excluded.exported_at, "
                        + "modified_at=excluded.modified_at, payload_json=excluded.payload_json",
                summary.getId(), summary.getFileName(), summary.getRelativePath(), summary.getSymbol(),
                summary.getStartDate(), summary.getEndDate(), summary.getInitialBalance(), summary.getFinalBalance(),
                summary.getReturnPct(), summary.getTradeCount(), summary.getOrderCount(), summary.getExportedAt(),
                summary.getModifiedAt(), payloadJson);
    }

    @Override
    public List<ReportSummary> list() {
        return jdbc.query("SELECT id, file_name, relative_path, symbol, start_date, end_date, initial_balance, "
                + "final_balance, return_pct, trade_count, order_count, exported_at, modified_at "
                + "FROM report ORDER BY modified_at DESC", new RowMapper<ReportSummary>() {
                    @Override
                    public ReportSummary mapRow(ResultSet rs, int rowNum) throws SQLException {
                        ReportSummary summary = new ReportSummary();
                        summary.setId(rs.getString("id"));
                        summary.setFileName(rs.getString("file_name"));
                        summary.setRelativePath(rs.getString("relative_path"));
                        summary.setSymbol(rs.getString("symbol"));
                        summary.setStartDate(rs.getString("start_date"));
                        summary.setEndDate(rs.getString("end_date"));
                        summary.setInitialBalance(getDouble(rs, "initial_balance"));
                        summary.setFinalBalance(getDouble(rs, "final_balance"));
                        summary.setReturnPct(getDouble(rs, "return_pct"));
                        summary.setTradeCount(getInt(rs, "trade_count"));
                        summary.setOrderCount(getInt(rs, "order_count"));
                        summary.setExportedAt(rs.getString("exported_at"));
                        summary.setModifiedAt(rs.getLong("modified_at"));
                        return summary;
                    }
                });
    }

    @Override
    public Map<String, Object> load(String id) {
        List<String> rows = jdbc.query("SELECT payload_json FROM report WHERE id = ?", new RowMapper<String>() {
            @Override
            public String mapRow(ResultSet rs, int rowNum) throws SQLException {
                return rs.getString("payload_json");
            }
        }, id);
        if (rows.isEmpty()) {
            throw new ReportNotFoundException("report not found");
        }
        return ReportJson.parse(rows.get(0));
    }

    private static Double getDouble(ResultSet rs, String column) throws SQLException {
        double value = rs.getDouble(column);
        return rs.wasNull() ? null : value;
    }

    private static Integer getInt(ResultSet rs, String column) throws SQLException {
        int value = rs.getInt(column);
        return rs.wasNull() ? null : value;
    }
}
