package com.gantenx.nethuns.job;

import com.gantenx.nethuns.engine.executor.TradeMode;
import com.gantenx.nethuns.engine.export.ReportPayloadBuilder;
import com.gantenx.nethuns.engine.model.ReportTrade;
import com.gantenx.nethuns.engine.model.Trade;
import com.gantenx.nethuns.engine.model.TradeRecord;
import com.gantenx.nethuns.commons.enums.JobStatus;
import com.gantenx.nethuns.model.Job;
import com.gantenx.nethuns.persistence.JobRow;

import java.util.ArrayList;
import java.util.List;

public class Converter {
    public static List<ReportTrade> tradeRows(List<Trade> trades) {
        TradeRecord record = new TradeRecord();
        record.setRecords(trades);
        return ReportPayloadBuilder.tradeRows(record);
    }

    public static List<Job> toJobs(List<JobRow> rows) {
        List<Job> jobs = new ArrayList<>();
        for (JobRow row : rows) {
            jobs.add(toJob(row));
        }
        return jobs;
    }

    public static JobRow toRow(Job job) {
        JobRow row = new JobRow();
        row.setId(job.getId());
        row.setType(name(job.getType()));
        row.setStatus(name(job.getStatus()));
        row.setError(job.getError());
        row.setSymbol(job.getSymbol());
        row.setStrategyId(job.getStrategyId());
        row.setStrategyName(job.getStrategy());
        row.setPeriod(job.getPeriod());
        row.setStartDate(job.getStartDate());
        row.setEndDate(job.getEndDate());
        row.setPollSeconds(job.getPollSeconds());
        row.setInitialBalance(job.getInitialBalance());
        row.setBalance(job.getBalance());
        row.setQuantity(job.getQuantity());
        row.setLastPrice(job.getLastPrice());
        row.setLastTimestamp(job.getLastTimestamp());
        row.setFinalBalance(job.getFinalBalance());
        row.setReturnPct(job.getReturnPct());
        row.setBuyHoldReturnPct(job.getBuyHoldReturnPct());
        row.setFees(job.getFees());
        row.setTradeCount(job.getTradeCount());
        row.setOrderCount(job.getOrderCount());
        row.setWinCount(job.getWinCount());
        row.setLossCount(job.getLossCount());
        row.setWinRate(job.getWinRate());
        row.setMaxDrawdownPct(job.getMaxDrawdownPct());
        row.setFeeTemplateId(job.getFeeTemplateId());
        row.setCreatedAt(job.getCreatedAt());
        row.setUpdatedAt(job.getUpdatedAt());
        row.setEndedAt(job.getEndedAt());
        return row;
    }

    public static Job toJob(JobRow row) {
        if (row == null) {
            return null;
        }
        Job job = new Job();
        job.setId(row.getId());
        job.setType(parseType(row.getType()));
        job.setStatus(parseStatus(row.getStatus()));
        job.setError(row.getError());
        job.setSymbol(row.getSymbol());
        job.setStrategy(row.getStrategyName());
        job.setStrategyId(row.getStrategyId());
        job.setPeriod(row.getPeriod());
        job.setStartDate(row.getStartDate());
        job.setEndDate(row.getEndDate());
        job.setPollSeconds(row.getPollSeconds());
        job.setInitialBalance(row.getInitialBalance());
        job.setBalance(row.getBalance());
        job.setQuantity(row.getQuantity());
        job.setLastPrice(row.getLastPrice());
        job.setLastTimestamp(row.getLastTimestamp());
        job.setFinalBalance(row.getFinalBalance());
        job.setReturnPct(row.getReturnPct());
        job.setBuyHoldReturnPct(row.getBuyHoldReturnPct());
        job.setFees(row.getFees());
        job.setTradeCount(row.getTradeCount());
        job.setOrderCount(row.getOrderCount());
        job.setWinCount(row.getWinCount());
        job.setLossCount(row.getLossCount());
        job.setWinRate(row.getWinRate());
        job.setMaxDrawdownPct(row.getMaxDrawdownPct());
        job.setFeeTemplateId(row.getFeeTemplateId());
        job.setCreatedAt(row.getCreatedAt());
        job.setUpdatedAt(row.getUpdatedAt());
        job.setEndedAt(row.getEndedAt());
        return job;
    }

    public static String name(Enum<?> value) {
        return value == null ? null : value.name();
    }

    public static TradeMode parseType(String raw) {
        return raw == null || raw.trim().isEmpty() ? null : TradeMode.valueOf(raw);
    }

    public static JobStatus parseStatus(String raw) {
        return raw == null || raw.trim().isEmpty() ? null : JobStatus.valueOf(raw);
    }
}
