package com.gantenx.nethuns.source.binance.model;

import lombok.Getter;

@Getter
public class TickerPrice {

    private String symbol;
    private String price;
    private String lastPrice;
    private String openPrice;
    private String highPrice;
    private String lowPrice;
    private String prevClosePrice;

}
