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

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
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

    public void setCandles(List<ChartCandle> candles) {
        this.candles = candles == null ? new ArrayList<ChartCandle>() : candles;
    }

    public void setOrders(List<ReportOrder> orders) {
        this.orders = orders == null ? new ArrayList<ReportOrder>() : orders;
    }

    public void setTrades(List<ReportTrade> trades) {
        this.trades = trades == null ? new ArrayList<ReportTrade>() : trades;
    }

    public void setIndicators(List<IndicatorSeries> indicators) {
        this.indicators = indicators == null ? new ArrayList<IndicatorSeries>() : indicators;
    }

    public void setEquity(List<SeriesPoint> equity) {
        this.equity = equity == null ? new ArrayList<SeriesPoint>() : equity;
    }

    public void setBuyHoldEquity(List<SeriesPoint> buyHoldEquity) {
        this.buyHoldEquity = buyHoldEquity == null ? new ArrayList<SeriesPoint>() : buyHoldEquity;
    }
}
