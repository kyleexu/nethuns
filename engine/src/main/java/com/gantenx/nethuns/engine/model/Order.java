package com.gantenx.nethuns.engine.model;


import java.math.BigDecimal;
import com.gantenx.nethuns.commons.enums.Side;
import com.gantenx.nethuns.commons.enums.Symbol;
import com.gantenx.nethuns.commons.model.Time;

public class Order extends Time {
    private final Symbol symbol; // 标的符号
    private final Side type; // "buy" or "sell"
    private final BigDecimal price; // 价格
    private final BigDecimal quantity; // 数量
    private BigDecimal fee;
    private long orderId;

    public Order(long orderId, Symbol symbol, Side side, BigDecimal price, BigDecimal quantity, long timestamp) {
        super(timestamp);
        this.orderId = orderId;
        this.symbol = symbol;
        this.type = side;
        this.price = price;
        this.quantity = quantity;
    }

    public Side getType() {
        return type;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public BigDecimal getQuantity() {
        return quantity;
    }

    public BigDecimal getFee() {
        return fee;
    }

    public void setFee(BigDecimal fee) {
        this.fee = fee;
    }

    public Symbol getSymbol() {
        return this.symbol;
    }

    public long getOrderId() {
        return orderId;
    }

    public void setOrderId(long orderId) {
        this.orderId = orderId;
    }

    @Override
    public String toString() {
        return "Order{" + "type='" + type + '\'' + ", price=" + price + ", quantity=" + quantity + ", fee=" + fee
                + ", timestamp=" + super.getTimestamp() + '}';
    }
}
