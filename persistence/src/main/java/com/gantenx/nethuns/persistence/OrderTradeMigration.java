package com.gantenx.nethuns.persistence;

import javax.sql.DataSource;
import org.springframework.jdbc.core.JdbcTemplate;

/** 把旧的回测、仿真任务、订单和成交表并进共用表。 */
public final class OrderTradeMigration {

    private OrderTradeMigration() {}

    public static void apply(DataSource dataSource) {
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        copyBacktestJobs(jdbc);
        copyPaperJobs(jdbc);
        copyOrders(jdbc, "backtest_order");
        copyOrders(jdbc, "paper_order");
        copyTrades(jdbc, "backtest_trade");
        copyTrades(jdbc, "paper_trade");
        jdbc.execute("DROP TABLE IF EXISTS backtest_order");
        jdbc.execute("DROP TABLE IF EXISTS backtest_trade");
        jdbc.execute("DROP TABLE IF EXISTS paper_order");
        jdbc.execute("DROP TABLE IF EXISTS paper_trade");
        jdbc.execute("DROP TABLE IF EXISTS backtest_job");
        jdbc.execute("DROP TABLE IF EXISTS paper_job");
    }

    private static void copyBacktestJobs(JdbcTemplate jdbc) {
        if (!tableExists(jdbc, "backtest_job")) {
            return;
        }
        jdbc.update("INSERT INTO job (id, type, status, error, symbol, strategy_id, period, start_date, end_date, "
                + "initial_balance, final_balance, return_pct, buy_hold_return_pct, fees, trade_count, order_count, "
                + "win_count, loss_count, win_rate, max_drawdown_pct, fee_template_id, created_at, updated_at) "
                + "SELECT id, 'BACKTEST', status, error, symbol, strategy_id, period, start_date, end_date, "
                + "initial_balance, final_balance, return_pct, buy_hold_return_pct, fees, trade_count, order_count, "
                + "win_count, loss_count, win_rate, max_drawdown_pct, fee_template_id, created_at, updated_at "
                + "FROM backtest_job ON CONFLICT (id) DO NOTHING");
    }

    private static void copyPaperJobs(JdbcTemplate jdbc) {
        if (!tableExists(jdbc, "paper_job")) {
            return;
        }
        jdbc.update("INSERT INTO job (id, type, status, symbol, strategy_id, period, poll_seconds, initial_balance, "
                + "balance, quantity, last_price, last_timestamp, fees, return_pct, trade_count, order_count, "
                + "fee_template_id, created_at, updated_at, ended_at) "
                + "SELECT id, 'PAPER', status, symbol, strategy_id, period, poll_seconds, initial_balance, "
                + "balance, quantity, last_price, last_timestamp, fees, return_pct, trade_count, order_count, "
                + "fee_template_id, started_at, updated_at, ended_at FROM paper_job ON CONFLICT (id) DO NOTHING");
    }

    private static void copyOrders(JdbcTemplate jdbc, String table) {
        if (!tableExists(jdbc, table)) {
            return;
        }
        jdbc.update("INSERT INTO job_order (job_id, order_id, timestamp, side, price, quantity, fee, broker, ref_order_id) "
                + "SELECT job_id, order_id, timestamp, side, price, quantity, fee, NULL, NULL FROM " + table
                + " ON CONFLICT (job_id, order_id) DO NOTHING");
    }

    private static void copyTrades(JdbcTemplate jdbc, String table) {
        if (!tableExists(jdbc, table)) {
            return;
        }
        jdbc.update("INSERT INTO job_trade (job_id, trade_id, buy_time, sell_time, buy_date, sell_date, buy_price, "
                + "sell_price, quantity, profit, profit_rate, hold_days) "
                + "SELECT job_id, trade_id, buy_time, sell_time, buy_date, sell_date, buy_price, sell_price, quantity, "
                + "profit, profit_rate, hold_days FROM " + table + " ON CONFLICT (job_id, trade_id) DO NOTHING");
    }

    private static boolean tableExists(JdbcTemplate jdbc, String table) {
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = current_schema() AND table_name = ?",
                Integer.class, table);
        return count != null && count.intValue() > 0;
    }
}
