package com.gantenx.nethuns.engine.config;

/**
 * 交易引擎配置类
 * 集中管理所有交易相关的配置参数
 */
public class TradingConfig {

    private final double initialBalance;
    private final FeeMode feeMode;
    private final double feeValue;
    private final double epsilon;

    /**
     * 默认配置构造器
     */
    public TradingConfig() {
        this(10000.0, FeeMode.RATE, 0.001, 1e-6);
    }

    /**
     * 自定义配置构造器
     *
     * @param initialBalance 初始余额
     * @param feeRate        手续费率 (0-1之间)
     * @param epsilon        精度值
     */
    public TradingConfig(double initialBalance, double feeRate, double epsilon) {
        this(initialBalance, FeeMode.RATE, feeRate, epsilon);
    }

    public TradingConfig(double initialBalance, FeeMode feeMode, double feeValue, double epsilon) {
        if (initialBalance <= 0) {
            throw new IllegalArgumentException("Initial balance must be positive");
        }
        if (feeMode == null) {
            throw new IllegalArgumentException("Fee mode is required");
        }
        if (feeValue < 0 || Double.isNaN(feeValue) || Double.isInfinite(feeValue)) {
            throw new IllegalArgumentException("Fee value must be a non-negative valid number");
        }
        if (feeMode == FeeMode.RATE && feeValue > 1) {
            throw new IllegalArgumentException("Fee rate must be between 0 and 1");
        }
        if (epsilon <= 0) {
            throw new IllegalArgumentException("Epsilon must be positive");
        }

        this.initialBalance = initialBalance;
        this.feeMode = feeMode;
        this.feeValue = feeValue;
        this.epsilon = epsilon;
    }

    public double getInitialBalance() {
        return initialBalance;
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

    public double getEpsilon() {
        return epsilon;
    }

    @Override
    public String toString() {
        return String.format("TradingConfig{initialBalance=%.2f, feeMode=%s, feeValue=%.6f, epsilon=%.2e}",
                initialBalance, feeMode, feeValue, epsilon);
    }
}
