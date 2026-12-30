package com.gantenx.nethuns.source.binance.model;

public class TickerPrice {

    private String symbol;
    private String price;
    private String lastPrice;
    private String openPrice;
    private String highPrice;
    private String lowPrice;
    private String prevClosePrice;

    public String getSymbol() {
        return symbol;
    }

    public String getPrice() {
        return price;
    }

    public String getLastPrice() {
        return lastPrice;
    }

    public String getOpenPrice() {
        return openPrice;
    }

    public String getHighPrice() {
        return highPrice;
    }

    public String getLowPrice() {
        return lowPrice;
    }

    public String getPrevClosePrice() {
        return prevClosePrice;
    }
}
