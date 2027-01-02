package com.gantenx.nethuns.engine.model;

import java.math.BigDecimal;
import com.gantenx.nethuns.commons.enums.Symbol;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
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

}
