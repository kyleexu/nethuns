package com.gantenx.nethuns.engine.manager;

import java.math.BigDecimal;
import com.gantenx.nethuns.commons.utils.DecimalUtils;
import com.gantenx.nethuns.engine.exception.InsufficientFundsException;

/**
 * 余额管理器
 * 负责管理交易账户余额和资金操作
 */
public class BalanceManager {

    private BigDecimal balance;
    private final BigDecimal initialBalance;
    private final BigDecimal epsilon;

    /**
     * 构造器
     *
     * @param initialBalance 初始余额
     * @param epsilon        精度值
     */
    public BalanceManager(BigDecimal initialBalance, BigDecimal epsilon) {
        if (initialBalance == null || DecimalUtils.le(initialBalance, DecimalUtils.ZERO)) {
            throw new IllegalArgumentException("Initial balance must be positive");
        }
        if (epsilon == null || DecimalUtils.le(epsilon, DecimalUtils.ZERO)) {
            throw new IllegalArgumentException("Epsilon must be positive");
        }

        this.initialBalance = initialBalance;
        this.balance = initialBalance;
        this.epsilon = epsilon;
    }

    /**
     * 检查是否有足够余额
     *
     * @param amount 需要的金额
     * @return true如果余额足够
     */
    public boolean canAfford(BigDecimal amount) {
        validateAmount(amount);
        return DecimalUtils.ge(DecimalUtils.add(balance, epsilon), amount);
    }

    /**
     * 扣除金额
     *
     * @param amount 扣除的金额
     * @throws InsufficientFundsException 如果余额不足
     */
    public void deduct(BigDecimal amount) {
        validateAmount(amount);
        if (!canAfford(amount)) {
            throw new InsufficientFundsException(String.format("Insufficient funds. Required: %s, Available: %s",
                    DecimalUtils.plain(amount), DecimalUtils.plain(balance)));
        }
        balance = DecimalUtils.subtract(balance, amount);
    }

    /**
     * 增加金额
     *
     * @param amount 增加的金额
     */
    public void add(BigDecimal amount) {
        validateAmount(amount);
        balance = DecimalUtils.add(balance, amount);
    }

    /**
     * 获取当前余额
     *
     * @return 当前余额
     */
    public BigDecimal getBalance() {
        return balance;
    }

    /**
     * 获取初始余额
     *
     * @return 初始余额
     */
    public BigDecimal getInitialBalance() {
        return initialBalance;
    }

    /**
     * 获取盈亏金额
     *
     * @return 当前余额与初始余额的差值
     */
    public BigDecimal getProfitLoss() {
        return DecimalUtils.subtract(balance, initialBalance);
    }

    /**
     * 获取盈亏比例
     *
     * @return 盈亏比例（百分比）
     */
    public BigDecimal getProfitLossRate() {
        return DecimalUtils.percent(DecimalUtils.subtract(balance, initialBalance), initialBalance);
    }

    /**
     * 验证金额有效性
     */
    private void validateAmount(BigDecimal amount) {
        if (amount == null || DecimalUtils.isNegative(amount)) {
            throw new IllegalArgumentException("Amount cannot be negative: " + amount);
        }
    }

    @Override
    public String toString() {
        return String.format("BalanceManager{balance=%s, initial=%s, P&L=%s(%s%%)}", DecimalUtils.plain(balance),
                DecimalUtils.plain(initialBalance), DecimalUtils.plain(getProfitLoss()), DecimalUtils.plain(getProfitLossRate()));
    }
}
