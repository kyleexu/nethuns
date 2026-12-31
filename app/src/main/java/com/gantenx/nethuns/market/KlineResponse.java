package com.gantenx.nethuns.market;

import java.util.ArrayList;
import java.util.List;
import com.gantenx.nethuns.commons.model.ChartCandle;

public class KlineResponse {

    private String symbol;
    private String period;
    private List<ChartCandle> candles = new ArrayList<ChartCandle>();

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

    public List<ChartCandle> getCandles() {
        return candles;
    }

    public void setCandles(List<ChartCandle> candles) {
        this.candles = candles == null ? new ArrayList<ChartCandle>() : candles;
    }
}
