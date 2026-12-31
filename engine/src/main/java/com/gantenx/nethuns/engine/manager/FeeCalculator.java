package com.gantenx.nethuns.engine.manager;

import java.math.BigDecimal;
import com.gantenx.nethuns.commons.utils.DecimalUtils;
import com.gantenx.nethuns.engine.config.FeeMode;
import com.gantenx.nethuns.engine.config.TradingConfig;

/**
 * 费用计算器
 * 负责所有交易费用相关的计算
 */
public class FeeCalculator {

    private final FeeMode feeMode;
    private final BigDecimal feeValue;
    private BigDecimal totalFees = DecimalUtils.ZERO;

    public FeeCalculator(TradingConfig config) {
        this(config.getFeeMode(), config.getFeeValue());
    }

    public FeeCalculator(FeeMode feeMode, BigDecimal feeValue) {
        if (feeMode == null) {
            throw new IllegalArgumentException("Fee mode is required");
        }
        if (feeValue == null || DecimalUtils.isNegative(feeValue)) {
            throw new IllegalArgumentException("Fee value must be a non-negative valid number: " + feeValue);
        }
        if (feeMode == FeeMode.RATE && DecimalUtils.gt(feeValue, DecimalUtils.ONE)) {
            throw new IllegalArgumentException("Fee rate must be between 0 and 1");
        }
        this.feeMode = feeMode;
        this.feeValue = feeValue;
    }

    /**
     * 根据可用资金计算可买入的最大数量
     */
    public BigDecimal calculateMaxQuantity(BigDecimal availableAmount, BigDecimal price) {
        validateQuantityAndPrice(availableAmount, price);
        if (feeMode == FeeMode.FIXED) {
            BigDecimal spendable = DecimalUtils.subtract(availableAmount, feeValue);
            return DecimalUtils.le(spendable, DecimalUtils.ZERO) ? DecimalUtils.ZERO : DecimalUtils.divide(spendable, price);
        }
        return DecimalUtils.divide(availableAmount, DecimalUtils.multiply(price, DecimalUtils.add(DecimalUtils.ONE, feeValue)));
    }

    /**
     * 计算单笔交易的手续费
     */
    public BigDecimal calculateFee(BigDecimal quantity, BigDecimal price) {
        validateQuantityAndPrice(quantity, price);
        if (feeMode == FeeMode.FIXED) {
            return feeValue;
        }
        return DecimalUtils.multiply(DecimalUtils.multiply(quantity, price), feeValue);
    }

    /**
     * 累计一笔已成交手续费
     */
    public void addFee(BigDecimal fee) {
        if (fee == null || DecimalUtils.isNegative(fee)) {
            throw new IllegalArgumentException("Fee must be a non-negative valid number: " + fee);
        }
        totalFees = DecimalUtils.add(totalFees, fee);
    }

    public BigDecimal getTotalFees() {
        return totalFees;
    }

    public FeeMode getFeeMode() {
        return feeMode;
    }

    public BigDecimal getFeeValue() {
        return feeValue;
    }

    public BigDecimal getFeeRate() {
        return feeMode == FeeMode.RATE ? feeValue : DecimalUtils.ZERO;
    }

    private void validateQuantityAndPrice(BigDecimal quantity, BigDecimal price) {
        if (quantity == null || DecimalUtils.isNegative(quantity)) {
            throw new IllegalArgumentException("Quantity cannot be negative: " + quantity);
        }
        if (price == null || DecimalUtils.le(price, DecimalUtils.ZERO)) {
            throw new IllegalArgumentException("Price must be positive: " + price);
        }
    }

    @Override
    public String toString() {
        return String.format("FeeCalculator{feeMode=%s, feeValue=%s, totalFees=%s}", feeMode, DecimalUtils.plain(feeValue),
                DecimalUtils.plain(totalFees));
    }
}
