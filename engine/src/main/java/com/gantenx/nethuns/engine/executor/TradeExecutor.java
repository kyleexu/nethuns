package com.gantenx.nethuns.engine.executor;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import com.gantenx.nethuns.commons.enums.Symbol;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.commons.utils.DecimalUtils;
import com.gantenx.nethuns.engine.broker.Broker;
import com.gantenx.nethuns.engine.broker.LedgerBroker;
import com.gantenx.nethuns.engine.config.ExecutorConfig;
import com.gantenx.nethuns.engine.exception.ExecutionException;
import com.gantenx.nethuns.engine.executor.strategy.TradingStrategy;
import com.gantenx.nethuns.engine.model.TradeRecord;
import lombok.extern.slf4j.Slf4j;

import lombok.Getter;

/**
 * 回测执行入口。内部把完整 K 线交给共用执行器。
 */
@Slf4j
public class TradeExecutor {

    @Getter
    private final TradingStrategy strategy;
    @Getter
    private final ExecutorConfig config;
    @Getter
    private final Symbol symbol;
    @Getter
    private final Map<Long, Candle> klineMap;

    private final TradeRuntime runtime;
    private TradeRecord tradeRecord;
    @Getter
    private boolean executed = false;

    public TradeExecutor(Map<Long, Candle> klineMap, Symbol symbol, TradingStrategy strategy, ExecutorConfig config) {
        this(klineMap, symbol, strategy, config,
                new LedgerBroker(klineMap.keySet().stream().sorted().collect(Collectors.toList()),
                        Collections.singletonMap(symbol, klineMap)));
    }

    public TradeExecutor(Map<Long, Candle> klineMap, Symbol symbol, TradingStrategy strategy, ExecutorConfig config,
            Broker broker) {
        this.symbol = symbol;
        this.klineMap = klineMap;
        this.strategy = strategy;
        this.config = config;
        this.runtime = new TradeRuntime(symbol, strategy, config, broker);
        log.info("TradeExecutor initialized: strategy={}, symbol={}, broker={}, config={}", strategy.getName(), symbol,
                broker.getClass().getSimpleName(), config);
    }

    public TradeRecord execute() {
        if (executed) {
            log.warn("Trade executor has already been executed, returning cached result");
            return tradeRecord;
        }
        log.info("Starting strategy execution: {}", strategy.getName());
        try {
            this.tradeRecord = runtime.replay(klineMap);
            this.executed = true;
            log.info("Strategy execution completed successfully: {}", executionSummary());
            return tradeRecord;
        } catch (Exception e) {
            log.error("Strategy execution failed: {}", strategy.getName(), e);
            throw new ExecutionException("Strategy execution failed", e);
        }
    }

    public List<ExecutionDecision> getDecisions() {
        return runtime.getDecisions();
    }

    public TradeRecord getTradeRecord() {
        if (!executed) {
            execute();
        }
        return tradeRecord;
    }

    private String executionSummary() {
        int orderCount = tradeRecord.getOrders() == null ? 0 : tradeRecord.getOrders().size();
        return String.format(
                "Strategy: %s | Symbol: %s | Orders: %d | "
                        + "Initial: %s | Final: %s | Return: %s%%",
                strategy.getName(), symbol, orderCount,
                DecimalUtils.plain(tradeRecord.getInitialBalance()), DecimalUtils.plain(tradeRecord.getBalance()),
                DecimalUtils.plain(DecimalUtils.percent(DecimalUtils.subtract(tradeRecord.getBalance(), tradeRecord.getInitialBalance()),
                        tradeRecord.getInitialBalance())));
    }
}
