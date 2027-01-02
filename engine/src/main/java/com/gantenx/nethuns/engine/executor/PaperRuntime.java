package com.gantenx.nethuns.engine.executor;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import com.gantenx.nethuns.commons.enums.Symbol;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.engine.broker.Broker;
import com.gantenx.nethuns.engine.config.ExecutorConfig;
import com.gantenx.nethuns.engine.executor.strategy.TradingStrategy;
import com.gantenx.nethuns.engine.model.TradeRecord;
import lombok.extern.slf4j.Slf4j;

import lombok.Getter;

/**
 * 仿真盘运行时薄封装。决策和成交交给共用执行器。
 */
@Slf4j
public class PaperRuntime {

    @Getter
    private final TradeRuntime runtime;

    public PaperRuntime(Symbol symbol, TradingStrategy strategy, ExecutorConfig config, Broker broker) {
        this.runtime = new TradeRuntime(symbol, strategy, config, broker);
    }

    public Broker getBroker() {
        return runtime.getBroker();
    }

    public List<ExecutionDecision> getDecisions() {
        return runtime.getDecisions();
    }

    public PaperResult replay(Map<Long, Candle> klineMap) {
        TradeRecord record = runtime.replay(klineMap);
        log.info("PAPER replay completed: decisions={} orders={} balance={}", runtime.getDecisions().size(),
                record.getOrders() == null ? 0 : record.getOrders().size(), record.getBalance());
        return new PaperResult(record, new ArrayList<ExecutionDecision>(runtime.getDecisions()), true);
    }

    public void warmBar(Candle candle) {
        runtime.warmBar(candle);
    }

    public void onBar(Candle candle) {
        runtime.onBar(candle);
    }
}
