package com.gantenx.nethuns.job;

import com.gantenx.nethuns.strategy.StrategyRun;
import com.gantenx.nethuns.commons.enums.Period;
import com.gantenx.nethuns.commons.enums.Symbol;
import com.gantenx.nethuns.engine.config.TradingConfig;
import com.gantenx.nethuns.engine.executor.BrokerKind;
import com.gantenx.nethuns.fee.FeeTemplate;
import com.gantenx.nethuns.symbol.ListedSymbol;
import lombok.Getter;

/**
 * 启动参数归一化后的任务。创建执行器之前先得到这一份。
 */
@Getter
public final class PreparedJob {

    private final Job job;
    private final ListedSymbol listed;
    private final Symbol symbol;
    private final Period period;
    private final StrategyRun strategyRequest;
    private final FeeTemplate feeTemplate;
    private final TradingConfig trading;
    private final BrokerKind brokerKind;
    private final long pollSeconds;

    public PreparedJob(Job job, ListedSymbol listed, Symbol symbol, Period period, StrategyRun strategyRequest,
            FeeTemplate feeTemplate, TradingConfig trading, BrokerKind brokerKind, long pollSeconds) {
        this.job = job;
        this.listed = listed;
        this.symbol = symbol;
        this.period = period;
        this.strategyRequest = strategyRequest;
        this.feeTemplate = feeTemplate;
        this.trading = trading;
        this.brokerKind = brokerKind;
        this.pollSeconds = pollSeconds;
    }
}
