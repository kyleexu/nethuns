package com.gantenx.nethuns.paper;

import java.util.ArrayList;
import java.util.List;
import com.gantenx.nethuns.commons.model.ChartCandle;
import com.gantenx.nethuns.commons.model.IndicatorSeries;
import com.gantenx.nethuns.engine.model.ReportOrder;

public class PaperChart {

    private String symbol;
    private String period;
    private long startedAt;
    private List<ChartCandle> candles = new ArrayList<ChartCandle>();
    private List<IndicatorSeries> indicators = new ArrayList<IndicatorSeries>();
    private List<ReportOrder> orders = new ArrayList<ReportOrder>();

    public String getSymbol() {
        return symbol;
    }

    public void setSymbol(String symbol) {
        this.symbol = symbol;
    }

    public String getPeriod() {
        return period;
    }

    public void setPeriod(String period) {
        this.period = period;
    }

    public long getStartedAt() {
        return startedAt;
    }

    public void setStartedAt(long startedAt) {
        this.startedAt = startedAt;
    }

    public List<ChartCandle> getCandles() {
        return candles;
    }

    public void setCandles(List<ChartCandle> candles) {
        this.candles = candles == null ? new ArrayList<ChartCandle>() : candles;
    }

    public List<IndicatorSeries> getIndicators() {
        return indicators;
    }

    public void setIndicators(List<IndicatorSeries> indicators) {
        this.indicators = indicators == null ? new ArrayList<IndicatorSeries>() : indicators;
    }

    public List<ReportOrder> getOrders() {
        return orders;
    }

    public void setOrders(List<ReportOrder> orders) {
        this.orders = orders == null ? new ArrayList<ReportOrder>() : orders;
    }
}
