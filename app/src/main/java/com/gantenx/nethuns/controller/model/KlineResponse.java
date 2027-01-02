package com.gantenx.nethuns.controller.model;

import java.util.ArrayList;
import java.util.List;
import com.gantenx.nethuns.commons.model.ChartCandle;

import lombok.Data;

@Data
public class KlineResponse {

    private String symbol;
    private String period;
    private List<ChartCandle> candles = new ArrayList<ChartCandle>();

    public void setCandles(List<ChartCandle> candles) {
        this.candles = candles == null ? new ArrayList<ChartCandle>() : candles;
    }
}
