package com.gantenx.nethuns.engine.executor;

import com.gantenx.nethuns.commons.enums.Period;
import com.gantenx.nethuns.commons.enums.Symbol;
import com.gantenx.nethuns.engine.config.ExecutorConfig;
import com.gantenx.nethuns.engine.config.TradingConfig;
import com.gantenx.nethuns.engine.executor.strategy.TradingStrategy;
import lombok.Getter;
import com.gantenx.nethuns.commons.enums.BrokerKind;
import com.gantenx.nethuns.commons.enums.TradeMode;

/**
 * New 事件载荷。代理用它创建该任务的执行器和 Broker。
 */
@Getter
public final class TradeNew {

    private final String jobId;
    private final TradeMode mode;
    private final Symbol symbol;
    private final Period period;
    private final TradingConfig trading;
    private final TradingStrategy strategy;
    private final ExecutorConfig config;
    private final BrokerKind brokerKind;

    public TradeNew(String jobId, TradeMode mode, Symbol symbol, Period period, TradingConfig trading,
            TradingStrategy strategy, ExecutorConfig config, BrokerKind brokerKind) {
        if (jobId == null || jobId.trim().isEmpty()) {
            throw new IllegalArgumentException("Job id is required");
        }
        if (mode == null) {
            throw new IllegalArgumentException("Trade mode is required");
        }
        if (symbol == null) {
            throw new IllegalArgumentException("Symbol is required");
        }
        if (period == null) {
            throw new IllegalArgumentException("Period is required");
        }
        if (trading == null) {
            throw new IllegalArgumentException("Trading config is required");
        }
        if (strategy == null) {
            throw new IllegalArgumentException("Strategy is required");
        }
        if (config == null) {
            throw new IllegalArgumentException("Executor config is required");
        }
        if (brokerKind == null) {
            throw new IllegalArgumentException("Broker kind is required");
        }
        this.jobId = jobId.trim();
        this.mode = mode;
        this.symbol = symbol;
        this.period = period;
        this.trading = trading;
        this.strategy = strategy;
        this.config = config;
        this.brokerKind = brokerKind;
    }
}
