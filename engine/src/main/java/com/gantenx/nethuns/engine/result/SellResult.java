package com.gantenx.nethuns.engine.result;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import com.gantenx.nethuns.commons.utils.DecimalUtils;
import com.gantenx.nethuns.engine.model.Trade;

/**
 * 卖出操作结果
 * 包含卖出生成的交易记录和实际卖出数量
 */
public class SellResult {

    private final List<Trade> trades;
    private final BigDecimal soldQuantity;

    /**
     * 构造器
     *
     * @param trades       交易记录列表
     * @param soldQuantity 实际卖出数量
     */
    public SellResult(List<Trade> trades, BigDecimal soldQuantity) {
        this.trades = trades != null ? new ArrayList<>(trades) : new ArrayList<>();
        this.soldQuantity = soldQuantity;
    }

    /**
     * 创建空的卖出结果
     *
     * @return 空的卖出结果
     */
    public static SellResult empty() {
        return new SellResult(Collections.emptyList(), DecimalUtils.ZERO);
    }

    /**
     * 获取交易记录列表（防御性副本）
     *
     * @return 交易记录列表
     */
    public List<Trade> getTrades() {
        return new ArrayList<>(trades);
    }

    /**
     * 获取实际卖出数量
     *
     * @return 实际卖出数量
     */
    public BigDecimal getSoldQuantity() {
        return soldQuantity;
    }

    /**
     * 获取交易记录数量
     *
     * @return 交易记录数量
     */
    public int getTradeCount() {
        return trades.size();
    }

    /**
     * 是否为空结果
     *
     * @return true如果没有任何交易
     */
    public boolean isEmpty() {
        return trades.isEmpty() && DecimalUtils.isZero(soldQuantity);
    }

    /**
     * 计算总收入
     *
     * @return 所有交易的总收入
     */
    public BigDecimal getTotalRevenue() {
        BigDecimal total = DecimalUtils.ZERO;
        for (Trade trade : trades) {
            total = DecimalUtils.add(total, trade.getRevenue());
        }
        return total;
    }

    /**
     * 计算总利润
     *
     * @return 所有交易的总利润
     */
    public BigDecimal getTotalProfit() {
        BigDecimal total = DecimalUtils.ZERO;
        for (Trade trade : trades) {
            total = DecimalUtils.add(total, trade.getProfit());
        }
        return total;
    }

    @Override
    public String toString() {
        return String.format("SellResult{trades=%d, soldQuantity=%s, totalRevenue=%s, totalProfit=%s}", trades.size(),
                DecimalUtils.plain(soldQuantity), DecimalUtils.plain(getTotalRevenue()), DecimalUtils.plain(getTotalProfit()));
    }
}
