package com.gantenx.nethuns.engine.model;


import java.math.BigDecimal;
import java.util.List;
import com.gantenx.nethuns.commons.enums.Period;
import com.gantenx.nethuns.commons.enums.Symbol;
import com.gantenx.nethuns.commons.utils.Decimal;

public class Position {
    // 买入的时候的订单id
    private long orderId;
    // 买入价格
    private BigDecimal price;
    // 持仓数量
    private BigDecimal quantity;
    // 该仓位剩余未摊销的买入手续费
    private BigDecimal buyFee;
    // 买入时间
    private long timestamp;
    private Symbol symbol;

    public Symbol getSymbol() {
        return symbol;
    }

    public void setSymbol(Symbol symbol) {
        this.symbol = symbol;
    }

    public long getOrderId() {
        return orderId;
    }

    public void setOrderId(long orderId) {
        this.orderId = orderId;
    }

    public void setPrice(BigDecimal price) {
        this.price = price;
    }

    public void setQuantity(BigDecimal quantity) {
        this.quantity = quantity;
    }

    public BigDecimal getBuyFee() {
        return buyFee;
    }

    public void setBuyFee(BigDecimal buyFee) {
        this.buyFee = buyFee;
    }

    public long getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(long timestamp) {
        this.timestamp = timestamp;
    }

    public Position(Symbol symbol, long orderId, BigDecimal price, BigDecimal quantity, long timestamp) {
        this(symbol, orderId, price, quantity, Decimal.ZERO, timestamp);
    }

    public Position(Symbol symbol, long orderId, BigDecimal price, BigDecimal quantity, BigDecimal buyFee, long timestamp) {
        this.symbol = symbol;
        this.orderId = orderId;
        this.price = price;
        this.quantity = quantity;
        this.buyFee = buyFee;
        this.timestamp = timestamp;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public BigDecimal getQuantity() {
        return quantity;
    }


    /**
     * 计算持仓的平均价格
     *
     * @param positionList 持仓列表
     * @param timestamp    当前时间戳
     * @return 平均持仓价格，如果没有持仓返回0
     */
    public static BigDecimal getAveragePrice(List<Position> positionList, long timestamp) {
        if (positionList == null || positionList.isEmpty()) {
            return Decimal.ZERO;
        }

        BigDecimal totalValue = Decimal.ZERO;
        BigDecimal totalQuantity = Decimal.ZERO;

        for (Position position : positionList) {
            if (Decimal.isPositive(position.getQuantity()) && position.getTimestamp() <= timestamp) {
                totalValue = Decimal.add(totalValue, Decimal.multiply(position.getPrice(), position.getQuantity()));
                totalQuantity = Decimal.add(totalQuantity, position.getQuantity());
            }
        }

        return Decimal.isPositive(totalQuantity) ? Decimal.divide(totalValue, totalQuantity) : Decimal.ZERO;
    }

    /**
     * 计算平均持仓天数
     *
     * @param positionList 持仓列表
     * @param timestamp    当前时间戳
     * @return 平均持仓天数，如果没有持仓返回0
     */
    public static BigDecimal getAverageHoldingDays(List<Position> positionList, long timestamp) {
        if (positionList == null || positionList.isEmpty()) {
            return Decimal.ZERO;
        }

        BigDecimal totalDays = Decimal.ZERO;
        BigDecimal totalQuantity = Decimal.ZERO;

        for (Position position : positionList) {
            if (Decimal.isPositive(position.getQuantity()) && position.getTimestamp() <= timestamp) {
                // 将毫秒转换为天
                BigDecimal holdingDays = Decimal.divide(Decimal.of(timestamp - position.getTimestamp()),
                        Decimal.of(Period.D_1.getMillisecond()));
                totalDays = Decimal.add(totalDays, Decimal.multiply(holdingDays, position.getQuantity()));
                totalQuantity = Decimal.add(totalQuantity, position.getQuantity());
            }
        }

        return Decimal.isPositive(totalQuantity) ? Decimal.divide(totalDays, totalQuantity) : Decimal.ZERO;
    }
}
