package com.gantenx.nethuns.backtest;

public class BacktestRequest {

    private String symbol = "QQQUSD";
    private String startDate = "20240101";
    private String endDate = "20241001";
    private String period = "1d";
    private String strategy = "RSI";
    private Double rsiBuy = 30.0;
    private Double rsiSell = 70.0;
    private Double initialBalance;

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

    public Double getRsiBuy() {
        return rsiBuy;
    }

    public void setRsiBuy(Double rsiBuy) {
        this.rsiBuy = rsiBuy;
    }

    public Double getRsiSell() {
        return rsiSell;
    }

    public void setRsiSell(Double rsiSell) {
        this.rsiSell = rsiSell;
    }

    public Double getInitialBalance() {
        return initialBalance;
    }

    public void setInitialBalance(Double initialBalance) {
        this.initialBalance = initialBalance;
    }
}
