package com.gantenx.nethuns.engine.model;

import java.math.BigDecimal;
import com.gantenx.nethuns.commons.enums.Side;
import com.gantenx.nethuns.commons.enums.Symbol;
import com.gantenx.nethuns.commons.model.Time;
import com.gantenx.nethuns.engine.executor.BrokerKind;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class Order extends Time {
    private final Symbol symbol; // 标的符号
    private final Side type; // "buy" or "sell"
    private final BigDecimal price; // 价格
    private final BigDecimal quantity; // 数量
    private BigDecimal fee;
    private long orderId;
    private BrokerKind broker;
    private String refOrderId;

    public Order(long orderId, Symbol symbol, Side side, BigDecimal price, BigDecimal quantity, long timestamp) {
        super(timestamp);
        this.orderId = orderId;
        this.symbol = symbol;
        this.type = side;
        this.price = price;
        this.quantity = quantity;
    }

    @Override
    public String toString() {
        return "Order{" + "type='" + type + '\'' + ", price=" + price + ", quantity=" + quantity + ", fee=" + fee
                + ", timestamp=" + super.getTimestamp() + '}';
    }
}
