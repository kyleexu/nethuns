package com.gantenx.nethuns.engine.model;

public class Summary {

    private double initialBalance;
    private double finalBalance;
    private double returnPct;
    private double fees;
    private int orderCount;
    private int tradeCount;
    private int winCount;
    private int lossCount;
    private double winRate;
    private double buyHoldReturnPct;
    private double maxDrawdownPct;

    public double getInitialBalance() {
        return initialBalance;
    }

    public void setInitialBalance(double initialBalance) {
        this.initialBalance = initialBalance;
    }

    public double getFinalBalance() {
        return finalBalance;
    }

    public void setFinalBalance(double finalBalance) {
        this.finalBalance = finalBalance;
    }

    public double getReturnPct() {
        return returnPct;
    }

    public void setReturnPct(double returnPct) {
        this.returnPct = returnPct;
    }

    public double getFees() {
        return fees;
    }

    public void setFees(double fees) {
        this.fees = fees;
    }

    public int getOrderCount() {
        return orderCount;
    }

    public void setOrderCount(int orderCount) {
        this.orderCount = orderCount;
    }

    public int getTradeCount() {
        return tradeCount;
    }

    public void setTradeCount(int tradeCount) {
        this.tradeCount = tradeCount;
    }

    public int getWinCount() {
        return winCount;
    }

    public void setWinCount(int winCount) {
        this.winCount = winCount;
    }

    public int getLossCount() {
        return lossCount;
    }

    public void setLossCount(int lossCount) {
        this.lossCount = lossCount;
    }

    public double getWinRate() {
        return winRate;
    }

    public void setWinRate(double winRate) {
        this.winRate = winRate;
    }

    public double getBuyHoldReturnPct() {
        return buyHoldReturnPct;
    }

    public void setBuyHoldReturnPct(double buyHoldReturnPct) {
        this.buyHoldReturnPct = buyHoldReturnPct;
    }

    public double getMaxDrawdownPct() {
        return maxDrawdownPct;
    }

    public void setMaxDrawdownPct(double maxDrawdownPct) {
        this.maxDrawdownPct = maxDrawdownPct;
    }
}
