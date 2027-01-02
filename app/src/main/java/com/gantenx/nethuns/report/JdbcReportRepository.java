package com.gantenx.nethuns.report;

import java.util.ArrayList;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import com.gantenx.nethuns.engine.executor.TradeMode;
import com.gantenx.nethuns.engine.model.ReportOrder;
import com.gantenx.nethuns.engine.model.ReportTrade;
import com.gantenx.nethuns.engine.model.Summary;
import com.gantenx.nethuns.job.Job;
import com.gantenx.nethuns.job.JobRepository;
import com.gantenx.nethuns.job.JobStatus;

@Repository
public class JdbcReportRepository implements ReportRepository {

    private final JobRepository jobs;

    public JdbcReportRepository(JdbcTemplate jdbc) {
        this.jobs = new JobRepository(jdbc);
    }

    @Override
    public void save(ReportSummary summary, List<ReportOrder> orders, List<ReportTrade> trades) {
        long now = summary.getModifiedAt() > 0 ? summary.getModifiedAt() : System.currentTimeMillis();
        Job job = new Job();
        job.setId(summary.getId());
        job.setStatus(JobStatus.SUCCEEDED);
        job.setSymbol(summary.getSymbol());
        job.setStrategyId(summary.getStrategyId());
        job.setPeriod(summary.getPeriod());
        job.setStartDate(summary.getStartDate());
        job.setEndDate(summary.getEndDate());
        job.setInitialBalance(summary.getInitialBalance());
        job.setFinalBalance(summary.getFinalBalance());
        job.setReturnPct(summary.getReturnPct());
        job.setBuyHoldReturnPct(summary.getBuyHoldReturnPct());
        job.setFees(summary.getFees());
        job.setTradeCount(summary.getTradeCount());
        job.setOrderCount(summary.getOrderCount());
        job.setWinCount(summary.getWinCount());
        job.setLossCount(summary.getLossCount());
        job.setWinRate(summary.getWinRate());
        job.setMaxDrawdownPct(summary.getMaxDrawdownPct());
        job.setCreatedAt(now);
        job.setUpdatedAt(now);
        jobs.saveReport(job);
        jobs.replaceReportOrders(summary.getId(), orders);
        jobs.replaceTrades(summary.getId(), trades);
    }

    @Override
    public List<ReportSummary> list() {
        List<ReportSummary> rows = new ArrayList<ReportSummary>();
        for (Job job : jobs.listSucceededBacktests()) {
            rows.add(toSummary(job));
        }
        return rows;
    }

    @Override
    public ReportSummary find(String id) {
        Job job = jobs.findSucceededBacktest(id);
        return job == null ? null : toSummary(job);
    }

    @Override
    public void delete(String id) {
        jobs.delete(id, TradeMode.BACKTEST);
    }

    @Override
    public Report load(String id) {
        ReportSummary summary = find(id);
        if (summary == null) {
            throw new ReportNotFoundException("report not found");
        }
        Report payload = new Report();
        payload.setId(summary.getId());
        payload.setSymbol(summary.getSymbol());
        payload.setStrategy(summary.getStrategy());
        payload.setStrategyId(summary.getStrategyId());
        payload.setPeriod(summary.getPeriod());
        payload.setStartDate(summary.getStartDate());
        payload.setEndDate(summary.getEndDate());
        payload.setSummary(statsOf(summary));
        payload.setOrders(jobs.loadReportOrders(id));
        payload.setTrades(jobs.loadTrades(id, false));
        return payload;
    }

    private static ReportSummary toSummary(Job job) {
        ReportSummary summary = new ReportSummary();
        summary.setId(job.getId());
        summary.setSymbol(job.getSymbol());
        summary.setStrategy(job.getStrategy());
        summary.setStrategyId(job.getStrategyId());
        summary.setPeriod(job.getPeriod());
        summary.setStartDate(job.getStartDate());
        summary.setEndDate(job.getEndDate());
        summary.setInitialBalance(job.getInitialBalance());
        summary.setFinalBalance(job.getFinalBalance());
        summary.setReturnPct(job.getReturnPct());
        summary.setBuyHoldReturnPct(job.getBuyHoldReturnPct());
        summary.setTradeCount(job.getTradeCount());
        summary.setOrderCount(job.getOrderCount());
        summary.setModifiedAt(job.getUpdatedAt());
        summary.setFees(job.getFees());
        summary.setWinCount(job.getWinCount());
        summary.setLossCount(job.getLossCount());
        summary.setWinRate(job.getWinRate());
        summary.setMaxDrawdownPct(job.getMaxDrawdownPct());
        return summary;
    }

    private Summary statsOf(ReportSummary summary) {
        Summary stats = new Summary();
        stats.setInitialBalance(summary.getInitialBalance());
        stats.setFinalBalance(summary.getFinalBalance());
        stats.setReturnPct(summary.getReturnPct());
        stats.setBuyHoldReturnPct(summary.getBuyHoldReturnPct());
        stats.setTradeCount(summary.getTradeCount() == null ? 0 : summary.getTradeCount());
        stats.setOrderCount(summary.getOrderCount() == null ? 0 : summary.getOrderCount());
        stats.setFees(summary.getFees());
        stats.setWinCount(summary.getWinCount() == null ? 0 : summary.getWinCount());
        stats.setLossCount(summary.getLossCount() == null ? 0 : summary.getLossCount());
        stats.setWinRate(summary.getWinRate());
        stats.setMaxDrawdownPct(summary.getMaxDrawdownPct());
        return stats;
    }
}
