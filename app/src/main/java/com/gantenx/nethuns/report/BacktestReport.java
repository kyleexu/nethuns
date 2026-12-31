package com.gantenx.nethuns.report;

import java.util.ArrayList;
import java.util.List;
import com.gantenx.nethuns.backtest.ReportParams;
import com.gantenx.nethuns.commons.model.ChartCandle;
import com.gantenx.nethuns.commons.model.IndicatorSeries;
import com.gantenx.nethuns.commons.model.SeriesPoint;
import com.gantenx.nethuns.engine.model.ReportOrder;
import com.gantenx.nethuns.engine.model.ReportTrade;
import com.gantenx.nethuns.engine.model.Summary;

public class BacktestReport {

    private String id;
    private String status;
    private String title;
    private String symbol;
    private String startDate;
    private String endDate;
    private String period;
    private String strategy;
    private String strategyId;
    private ReportParams params;
    private Summary summary;
    private List<ChartCandle> candles = new ArrayList<ChartCandle>();
    private List<ReportOrder> orders = new ArrayList<ReportOrder>();
    private List<ReportTrade> trades = new ArrayList<ReportTrade>();
    private List<IndicatorSeries> indicators = new ArrayList<IndicatorSeries>();
    private List<SeriesPoint> equity = new ArrayList<SeriesPoint>();
    private List<SeriesPoint> buyHoldEquity = new ArrayList<SeriesPoint>();

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getSymbol() {
        return symbol;
    }

    public void setSymbol(String symbol) {
        this.symbol = symbol;
    }

    public String getStartDate() {
        return startDate;
    }

    public void setStartDate(String startDate) {
        this.startDate = startDate;
    }

    public String getEndDate() {
        return endDate;
    }

    public void setEndDate(String endDate) {
        this.endDate = endDate;
    }

    public String getPeriod() {
        return period;
    }

    public void setPeriod(String period) {
        this.period = period;
    }

    public String getStrategy() {
        return strategy;
    }

    public void setStrategy(String strategy) {
        this.strategy = strategy;
    }

    public String getStrategyId() {
        return strategyId;
    }

    public void setStrategyId(String strategyId) {
        this.strategyId = strategyId;
    }

    public ReportParams getParams() {
        return params;
    }

    public void setParams(ReportParams params) {
        this.params = params;
    }

    public Summary getSummary() {
        return summary;
    }

    public void setSummary(Summary summary) {
        this.summary = summary;
    }

    public List<ChartCandle> getCandles() {
        return candles;
    }

    public void setCandles(List<ChartCandle> candles) {
        this.candles = candles == null ? new ArrayList<ChartCandle>() : candles;
    }

    public List<ReportOrder> getOrders() {
        return orders;
    }

    public void setOrders(List<ReportOrder> orders) {
        this.orders = orders == null ? new ArrayList<ReportOrder>() : orders;
    }

    public List<ReportTrade> getTrades() {
        return trades;
    }

    public void setTrades(List<ReportTrade> trades) {
        this.trades = trades == null ? new ArrayList<ReportTrade>() : trades;
    }

    public List<IndicatorSeries> getIndicators() {
        return indicators;
    }

    public void setIndicators(List<IndicatorSeries> indicators) {
        this.indicators = indicators == null ? new ArrayList<IndicatorSeries>() : indicators;
    }

    public List<SeriesPoint> getEquity() {
        return equity;
    }

    public void setEquity(List<SeriesPoint> equity) {
        this.equity = equity == null ? new ArrayList<SeriesPoint>() : equity;
    }

    public List<SeriesPoint> getBuyHoldEquity() {
        return buyHoldEquity;
    }

    public void setBuyHoldEquity(List<SeriesPoint> buyHoldEquity) {
        this.buyHoldEquity = buyHoldEquity == null ? new ArrayList<SeriesPoint>() : buyHoldEquity;
    }
}
