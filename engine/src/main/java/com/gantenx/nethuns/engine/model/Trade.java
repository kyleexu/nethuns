package com.gantenx.nethuns.engine.model;


import java.math.BigDecimal;
import com.gantenx.nethuns.commons.enums.Symbol;

public class Trade {
    private long id;
    private Symbol symbol;
    // 买入时间
    private long buyTime;
    // 卖出时间
    private long sellTime;
    // 持有天数
    private long holdDays;
    // 收益率
    private BigDecimal profitRate;
    // 买入价格
    private BigDecimal buyPrice;
    // 卖出价格
    private BigDecimal sellPrice;
    // 交易数量（如果买入的时候和买出的订单，数量不同，那么生成条记录）
    private BigDecimal quantity;
    // 收益
    private BigDecimal profit;
    // 买入时候的订单id
    private long buyOrderId;
    // 卖出时候的订单id
    private long sellOrderId;
    private BigDecimal revenue;
    private BigDecimal cost;

    public BigDecimal getCost() {
        return cost;
    }

    public void setCost(BigDecimal cost) {
        this.cost = cost;
    }

    public BigDecimal getRevenue() {
        return revenue;
    }

    public void setRevenue(BigDecimal revenue) {
        this.revenue = revenue;
    }

    public long getId() {
        return id;
    }

    public void setId(long id) {
        this.id = id;
    }

    public Symbol getSymbol() {
        return symbol;
    }

    public void setSymbol(Symbol symbol) {
        this.symbol = symbol;
    }

    public long getHoldDays() {
        return holdDays;
    }

    public void setHoldDays(long holdDays) {
        this.holdDays = holdDays;
    }

    public long getBuyOrderId() {
        return buyOrderId;
    }

    public void setBuyOrderId(long buyOrderId) {
        this.buyOrderId = buyOrderId;
    }

    public long getSellOrderId() {
        return sellOrderId;
    }

    public void setSellOrderId(long sellOrderId) {
        this.sellOrderId = sellOrderId;
    }

    public long getBuyTime() {
        return buyTime;
    }

    public void setBuyTime(long buyTime) {
        this.buyTime = buyTime;
    }

    public long getSellTime() {
        return sellTime;
    }

    public void setSellTime(long sellTime) {
        this.sellTime = sellTime;
    }

    public BigDecimal getBuyPrice() {
        return buyPrice;
    }

    public void setBuyPrice(BigDecimal buyPrice) {
        this.buyPrice = buyPrice;
    }

    public BigDecimal getSellPrice() {
        return sellPrice;
    }

    public void setSellPrice(BigDecimal sellPrice) {
        this.sellPrice = sellPrice;
    }

    public BigDecimal getQuantity() {
        return quantity;
    }

    public void setQuantity(BigDecimal quantity) {
        this.quantity = quantity;
    }

    public BigDecimal getProfit() {
        return profit;
    }

    public void setProfit(BigDecimal profit) {
        this.profit = profit;
    }

    public BigDecimal getProfitRate() {
        return profitRate;
    }

    public void setProfitRate(BigDecimal profitRate) {
        this.profitRate = profitRate;
    }
}
