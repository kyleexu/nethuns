package com.gantenx.nethuns.engine.config;

import java.math.BigDecimal;
import com.gantenx.nethuns.commons.utils.Decimal;

/**
 * 交易引擎配置类
 * 集中管理所有交易相关的配置参数
 */
public class TradingConfig {

    private final BigDecimal initialBalance;
    private final FeeMode feeMode;
    private final BigDecimal feeValue;
    private final BigDecimal epsilon;

    /**
     * 默认配置构造器
     */
    public TradingConfig() {
        this(Decimal.of("10000"), FeeMode.RATE, Decimal.of("0.001"), Decimal.EPSILON);
    }

    public TradingConfig(BigDecimal initialBalance, FeeMode feeMode, BigDecimal feeValue, BigDecimal epsilon) {
        if (initialBalance == null || Decimal.le(initialBalance, Decimal.ZERO)) {
            throw new IllegalArgumentException("Initial balance must be positive");
        }
        if (feeMode == null) {
            throw new IllegalArgumentException("Fee mode is required");
        }
        if (feeValue == null || Decimal.isNegative(feeValue)) {
            throw new IllegalArgumentException("Fee value must be a non-negative valid number");
        }
        if (feeMode == FeeMode.RATE && Decimal.gt(feeValue, Decimal.ONE)) {
            throw new IllegalArgumentException("Fee rate must be between 0 and 1");
        }
        if (epsilon == null || Decimal.le(epsilon, Decimal.ZERO)) {
            throw new IllegalArgumentException("Epsilon must be positive");
        }

        this.initialBalance = initialBalance;
        this.feeMode = feeMode;
        this.feeValue = feeValue;
        this.epsilon = epsilon;
    }

    public BigDecimal getInitialBalance() {
        return initialBalance;
    }

    public FeeMode getFeeMode() {
        return feeMode;
    }

    public BigDecimal getFeeValue() {
        return feeValue;
    }

    public BigDecimal getFeeRate() {
        return feeMode == FeeMode.RATE ? feeValue : Decimal.ZERO;
    }

    public BigDecimal getEpsilon() {
        return epsilon;
    }

    @Override
    public String toString() {
        return String.format("TradingConfig{initialBalance=%s, feeMode=%s, feeValue=%s, epsilon=%s}",
                Decimal.plain(initialBalance), feeMode, Decimal.plain(feeValue), Decimal.plain(epsilon));
    }
}
