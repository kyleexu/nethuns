package com.gantenx.nethuns.market;

import java.util.ArrayList;
import java.util.List;
import com.gantenx.nethuns.commons.model.ChartCandle;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class KlineResponse {

    private String symbol;
    private String period;
    private List<ChartCandle> candles = new ArrayList<ChartCandle>();

    public void setCandles(List<ChartCandle> candles) {
        this.candles = candles == null ? new ArrayList<ChartCandle>() : candles;
    }
}
