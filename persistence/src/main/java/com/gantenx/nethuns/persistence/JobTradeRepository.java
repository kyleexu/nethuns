package com.gantenx.nethuns.persistence;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

/** `job_trade` 表查询。 */
@Repository
public class JobTradeRepository {

    private final JdbcTemplate jdbc;

    public JobTradeRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void replace(String jobId, List<JobTradeRow> trades) {
        delete(jobId);
        if (trades == null) {
            return;
        }
        for (JobTradeRow trade : trades) {
            jdbc.update(
                    "INSERT INTO job_trade (job_id, trade_id, buy_time, sell_time, buy_date, sell_date, buy_price, "
                            + "sell_price, quantity, profit, profit_rate, hold_days) VALUES (?,?,?,?,?,?,?,?,?,?,?,?)",
                    jobId, trade.getTradeId(), trade.getBuyTime(), trade.getSellTime(), trade.getBuyDate(),
                    trade.getSellDate(), trade.getBuyPrice(), trade.getSellPrice(), trade.getQuantity(), trade.getProfit(),
                    trade.getProfitRate(), trade.getHoldDays());
        }
    }

    public List<JobTradeRow> list(String jobId) {
        return jdbc.query(
                "SELECT job_id, trade_id, buy_time, sell_time, buy_date, sell_date, buy_price, sell_price, quantity, "
                        + "profit, profit_rate, hold_days FROM job_trade WHERE job_id = ? ORDER BY trade_id",
                mapper(), jobId);
    }

    public void delete(String jobId) {
        jdbc.update("DELETE FROM job_trade WHERE job_id = ?", jobId);
    }

    private static RowMapper<JobTradeRow> mapper() {
        return new RowMapper<JobTradeRow>() {
            @Override
            public JobTradeRow mapRow(ResultSet rs, int rowNum) throws SQLException {
                JobTradeRow trade = new JobTradeRow();
                trade.setJobId(rs.getString("job_id"));
                trade.setTradeId(rs.getLong("trade_id"));
                trade.setBuyTime(Columns.longValue(rs, "buy_time"));
                trade.setSellTime(Columns.longValue(rs, "sell_time"));
                trade.setBuyDate(rs.getString("buy_date"));
                trade.setSellDate(rs.getString("sell_date"));
                trade.setBuyPrice(Columns.decimal(rs, "buy_price"));
                trade.setSellPrice(Columns.decimal(rs, "sell_price"));
                trade.setQuantity(Columns.decimal(rs, "quantity"));
                trade.setProfit(Columns.decimal(rs, "profit"));
                trade.setProfitRate(Columns.decimal(rs, "profit_rate"));
                trade.setHoldDays(Columns.longValue(rs, "hold_days"));
                return trade;
            }
        };
    }
}
