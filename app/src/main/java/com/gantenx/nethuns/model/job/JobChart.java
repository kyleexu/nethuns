package com.gantenx.nethuns.model.job;

import java.util.ArrayList;
import java.util.List;
import com.gantenx.nethuns.commons.model.ChartCandle;
import com.gantenx.nethuns.commons.model.IndicatorSeries;
import com.gantenx.nethuns.engine.model.ReportOrder;
import lombok.Data;

@Data
public class JobChart {

    private String symbol;
    private String period;
    private long startedAt;
    private List<ChartCandle> candles = new ArrayList<ChartCandle>();
    private List<IndicatorSeries> indicators = new ArrayList<IndicatorSeries>();
    private List<ReportOrder> orders = new ArrayList<ReportOrder>();

    public void setCandles(List<ChartCandle> candles) {
        this.candles = candles == null ? new ArrayList<ChartCandle>() : candles;
    }

    public void setIndicators(List<IndicatorSeries> indicators) {
        this.indicators = indicators == null ? new ArrayList<IndicatorSeries>() : indicators;
    }

    public void setOrders(List<ReportOrder> orders) {
        this.orders = orders == null ? new ArrayList<ReportOrder>() : orders;
    }
}
