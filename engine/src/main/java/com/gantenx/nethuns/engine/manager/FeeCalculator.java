package com.gantenx.nethuns.engine.manager;

import com.gantenx.nethuns.engine.config.FeeMode;
import com.gantenx.nethuns.engine.config.TradingConfig;

/**
 * 费用计算器
 * 负责所有交易费用相关的计算
 */
public class FeeCalculator {

    private final FeeMode feeMode;
    private final double feeValue;
    private double totalFees = 0.0;

    public FeeCalculator(double feeRate) {
        this(FeeMode.RATE, feeRate);
    }

    public FeeCalculator(TradingConfig config) {
        this(config.getFeeMode(), config.getFeeValue());
    }

    public FeeCalculator(FeeMode feeMode, double feeValue) {
        if (feeMode == null) {
            throw new IllegalArgumentException("Fee mode is required");
        }
        if (feeValue < 0 || Double.isNaN(feeValue) || Double.isInfinite(feeValue)) {
            throw new IllegalArgumentException("Fee value must be a non-negative valid number: " + feeValue);
        }
        if (feeMode == FeeMode.RATE && feeValue > 1) {
            throw new IllegalArgumentException("Fee rate must be between 0 and 1");
        }
        this.feeMode = feeMode;
        this.feeValue = feeValue;
    }

    /**
     * 计算买入总成本（包含手续费）
     */
    public double calculateTotalCost(double quantity, double price) {
        validateQuantityAndPrice(quantity, price);
        return quantity * price + calculateFee(quantity, price);
    }

    /**
     * 计算卖出净收入（扣除手续费）
     */
    public double calculateRevenue(double quantity, double price) {
        validateQuantityAndPrice(quantity, price);
        return Math.max(0.0, quantity * price - calculateFee(quantity, price));
    }

    /**
     * 根据可用资金计算可买入的最大数量
     */
    public double calculateMaxQuantity(double availableAmount, double price) {
        validateQuantityAndPrice(availableAmount, price);
        if (feeMode == FeeMode.FIXED) {
            double spendable = availableAmount - feeValue;
            return spendable <= 0 ? 0 : spendable / price;
        }
        return availableAmount / (price * (1 + feeValue));
    }

    /**
     * 计算单笔交易的手续费
     */
    public double calculateFee(double quantity, double price) {
        validateQuantityAndPrice(quantity, price);
        if (feeMode == FeeMode.FIXED) {
            return feeValue;
        }
        return quantity * price * feeValue;
    }

    /**
     * 累计一笔已成交手续费
     */
    public void addFee(double fee) {
        if (fee < 0 || Double.isNaN(fee) || Double.isInfinite(fee)) {
            throw new IllegalArgumentException("Fee must be a non-negative valid number: " + fee);
        }
        totalFees += fee;
    }

    public double getTotalFees() {
        return totalFees;
    }

    public FeeMode getFeeMode() {
        return feeMode;
    }

    public double getFeeValue() {
        return feeValue;
    }

    public double getFeeRate() {
        return feeMode == FeeMode.RATE ? feeValue : 0;
    }

    public void resetTotalFees() {
        totalFees = 0.0;
    }

    private void validateQuantityAndPrice(double quantity, double price) {
        if (quantity < 0) {
            throw new IllegalArgumentException("Quantity cannot be negative: " + quantity);
        }
        if (price <= 0) {
            throw new IllegalArgumentException("Price must be positive: " + price);
        }
        if (Double.isNaN(quantity) || Double.isInfinite(quantity)) {
            throw new IllegalArgumentException("Quantity must be a valid number: " + quantity);
        }
        if (Double.isNaN(price) || Double.isInfinite(price)) {
            throw new IllegalArgumentException("Price must be a valid number: " + price);
        }
    }

    @Override
    public String toString() {
        return String.format("FeeCalculator{feeMode=%s, feeValue=%.6f, totalFees=%.2f}", feeMode, feeValue, totalFees);
    }
}
