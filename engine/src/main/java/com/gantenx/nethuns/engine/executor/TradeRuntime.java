package com.gantenx.nethuns.engine.executor;

import java.util.ArrayList;
import java.util.List;
import com.gantenx.nethuns.commons.enums.Symbol;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.commons.utils.DecimalUtils;
import com.gantenx.nethuns.engine.broker.AccountSnapshot;
import com.gantenx.nethuns.engine.broker.Broker;
import com.gantenx.nethuns.engine.config.ExecutorConfig;
import com.gantenx.nethuns.engine.executor.strategy.TradingDecision;
import com.gantenx.nethuns.engine.executor.strategy.TradingStrategy;
import com.gantenx.nethuns.engine.model.TradeRecord;
import lombok.extern.slf4j.Slf4j;

import lombok.Getter;

/**
 * 回测和模拟盘共用的执行器。上一根收盘出信号，当前 bar 开盘价成交。
 * 停止时按最后一根已接受 bar 的收盘价估值，不平仓。
 */
@Slf4j
public class TradeRuntime implements TradeEventConsumer {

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

    @Override
    public void onEvent(TradeEvent event) {
        if (event == null || event.getType() == null) {
            throw new IllegalArgumentException("Trade event is required");
        }
        switch (event.getType()) {
            case WARM:
                warmBar(event.getCandle());
                return;
            case BAR:
                onBar(event.getCandle());
                return;
            case STOP:
                stop();
                return;
            case CREATE:
                throw new IllegalArgumentException("Executor does not consume Create");
            default:
                throw new IllegalArgumentException("Unsupported trade event: " + event.getType());
        }
    }

    public TradeRecord getTradeRecord() {
        if (tradeRecord == null) {
            throw new IllegalStateException("Trade runtime has not stopped");
        }
        return tradeRecord;
    }

    private void warmBar(Candle candle) {
        ensureOpen();
        advanceAndInitialize(candle);
        signalTime = candle.getTimestamp();
    }

    private void onBar(Candle candle) {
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
            if (executeDecision(decision)) {
                tradeCount++;
            }
            if (config.isVerboseLogging() && !decision.isHold()) {
                log.debug("Time: {}, Decision: {}, Balance: {}", currentTime, decision,
                        DecimalUtils.plain(broker.getBalance()));
            }
        } catch (RuntimeException e) {
            log.warn("Error in trading decision at time {}: {}", currentTime, e.getMessage());
        }
        signalTime = currentTime;
    }

    private TradeRecord stop() {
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
        if (decision.isBuy()) {
            broker.buy(symbol, decision.getProportion());
            log.debug("Executed BUY: {} - {}", decision.getProportion(), decision.getReason());
            return true;
        }
        if (decision.isSell()) {
            broker.sell(symbol, decision.getProportion());
            log.debug("Executed SELL: {} - {}", decision.getProportion(), decision.getReason());
            return true;
        }
        return false;
    }

    private void ensureOpen() {
        if (stopped) {
            throw new IllegalStateException("Trade runtime already stopped");
        }
    }
}
