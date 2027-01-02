package com.gantenx.nethuns.engine.executor;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import com.gantenx.nethuns.commons.enums.Symbol;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.commons.utils.DecimalUtils;
import com.gantenx.nethuns.engine.broker.AccountSnapshot;
import com.gantenx.nethuns.engine.broker.Broker;
import com.gantenx.nethuns.engine.config.ExecutorConfig;
import com.gantenx.nethuns.engine.exception.ExecutionException;
import com.gantenx.nethuns.engine.executor.strategy.TradingDecision;
import com.gantenx.nethuns.engine.executor.strategy.TradingStrategy;
import com.gantenx.nethuns.engine.model.TradeRecord;
import lombok.extern.slf4j.Slf4j;

import lombok.Getter;

/**
 * 回测和模拟盘共用的执行器。上一根收盘出信号，当前 bar 开盘价成交。
 */
@Slf4j
public class TradeRuntime {

    private final Symbol symbol;
    private final TradingStrategy strategy;
    private final ExecutorConfig config;
    @Getter
    private final Broker broker;
    @Getter
    private final List<ExecutionDecision> decisions = new ArrayList<ExecutionDecision>();

    private Long signalTime;
    private boolean initialized;
    private int tradeCount;
    @Getter
    private boolean stopped;
    private TradeRecord tradeRecord;

    public TradeRuntime(Symbol symbol, TradingStrategy strategy, ExecutorConfig config, Broker broker) {
        this.symbol = symbol;
        this.strategy = strategy;
        this.config = config;
        this.broker = broker;
    }

    public TradeRecord replay(Map<Long, Candle> klineMap) {
        List<Long> timestamps = klineMap.keySet().stream().sorted().collect(Collectors.toList());
        for (Long timestamp : timestamps) {
            if (stopped) {
                break;
            }
            onBar(klineMap.get(timestamp));
        }
        return stop();
    }

    public void warmBar(Candle candle) {
        ensureOpen();
        advanceAndInitialize(candle);
        signalTime = candle.getTimestamp();
    }

    public void onBar(Candle candle) {
        ensureOpen();
        long currentTime = advanceAndInitialize(candle);
        if (config.getMaxTradeCount() > 0 && tradeCount >= config.getMaxTradeCount()) {
            stopped = true;
            log.info("Reached maximum trade count limit: {}", config.getMaxTradeCount());
            return;
        }
        if (signalTime == null) {
            signalTime = currentTime;
            return;
        }
        try {
            AccountSnapshot account = broker.snapshot(symbol);
            TradingDecision decision = strategy.decide(account, symbol, signalTime);
            decisions.add(new ExecutionDecision(signalTime, currentTime, decision));
            if (config.isVerboseLogging() && !decision.isHold()) {
                log.debug("Time: {}, Decision: {}, Balance: {}", currentTime, decision,
                        DecimalUtils.plain(broker.getBalance()));
            }
            if (executeDecision(decision)) {
                tradeCount++;
            }
        } catch (ExecutionException e) {
            throw e;
        } catch (RuntimeException e) {
            if (isOrderFailure(e)) {
                throw e;
            }
            log.warn("Error in trading decision at time {}: {}", currentTime, e.getMessage());
        }
        signalTime = currentTime;
    }

    public TradeRecord stop() {
        if (tradeRecord != null) {
            return tradeRecord;
        }
        stopped = true;
        strategy.cleanup(broker.snapshot(symbol), symbol);
        tradeRecord = broker.stop(symbol);
        return tradeRecord;
    }

    private long advanceAndInitialize(Candle candle) {
        long currentTime = broker.advance(symbol, candle);
        if (!initialized) {
            strategy.initialize(broker.snapshot(symbol), symbol);
            initialized = true;
        }
        return currentTime;
    }

    private boolean executeDecision(TradingDecision decision) {
        if (decision == null || decision.isHold()) {
            return false;
        }
        try {
            if (decision.isBuy()) {
                broker.buy(symbol, decision.getProportion());
                return true;
            }
            if (decision.isSell()) {
                broker.sell(symbol, decision.getProportion());
                return true;
            }
        } catch (RuntimeException e) {
            throw new ExecutionException("Failed to execute decision", e);
        }
        return false;
    }

    private void ensureOpen() {
        if (stopped) {
            throw new IllegalStateException("Trade runtime already stopped");
        }
    }

    private static boolean isOrderFailure(RuntimeException error) {
        return error instanceof ExecutionException;
    }
}
