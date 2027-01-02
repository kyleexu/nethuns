package com.gantenx.nethuns.model.converter;

import com.gantenx.nethuns.engine.model.ReportTrade;
import com.gantenx.nethuns.persistence.JobTradeRow;
import java.util.ArrayList;
import java.util.List;

public class JobTradeConverter {

    public static List<JobTradeRow> toRows(String jobId, List<ReportTrade> trades) {
        List<JobTradeRow> rows = new ArrayList<JobTradeRow>();
        if (trades == null) {
            return rows;
        }
        for (int i = 0; i < trades.size(); i++) {
            rows.add(toRow(jobId, i + 1L, trades.get(i)));
        }
        return rows;
    }

    public static JobTradeRow toRow(String jobId, long tradeId, ReportTrade trade) {
        JobTradeRow row = new JobTradeRow();
        row.setJobId(jobId);
        row.setTradeId(tradeId);
        row.setBuyTime(trade.getBuyTime());
        row.setSellTime(trade.getSellTime());
        row.setBuyDate(trade.getBuyDate());
        row.setSellDate(trade.getSellDate());
        row.setBuyPrice(trade.getBuyPrice());
        row.setSellPrice(trade.getSellPrice());
        row.setQuantity(trade.getQuantity());
        row.setProfit(trade.getProfit());
        row.setProfitRate(trade.getProfitRate());
        row.setHoldDays(trade.getHoldDays());
        return row;
    }

    public static List<ReportTrade> toTrades(List<JobTradeRow> rows, boolean includeTimes) {
        List<ReportTrade> trades = new ArrayList<ReportTrade>();
        for (JobTradeRow row : rows) {
            trades.add(toTrade(row, includeTimes));
        }
        return trades;
    }

    public static ReportTrade toTrade(JobTradeRow row, boolean includeTimes) {
        ReportTrade trade = new ReportTrade();
        if (includeTimes) {
            trade.setBuyTime(row.getBuyTime() == null ? 0L : row.getBuyTime().longValue());
            trade.setSellTime(row.getSellTime() == null ? 0L : row.getSellTime().longValue());
        }
        trade.setBuyDate(row.getBuyDate());
        trade.setSellDate(row.getSellDate());
        trade.setBuyPrice(row.getBuyPrice());
        trade.setSellPrice(row.getSellPrice());
        trade.setQuantity(row.getQuantity());
        trade.setProfit(row.getProfit());
        trade.setProfitRate(row.getProfitRate());
        trade.setHoldDays(row.getHoldDays() == null ? 0L : row.getHoldDays().longValue());
        return trade;
    }
}
