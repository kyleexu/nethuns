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
import com.gantenx.nethuns.engine.executor.strategy.TradingDecision;
import com.gantenx.nethuns.engine.executor.strategy.TradingStrategy;
import com.gantenx.nethuns.engine.model.TradeRecord;
import lombok.extern.slf4j.Slf4j;

/**
 * 仿真盘运行时。决策时点和回测相同：上一根收盘出信号，当前 bar 开盘价成交。
 */
@Slf4j
public class PaperRuntime {

    private final Symbol symbol;
    private final TradingStrategy strategy;
    private final ExecutorConfig config;
    private final Broker broker;

    private final List<PaperDecision> decisions = new ArrayList<>();
    private Long signalTime;
    private boolean initialized;
    private int tradeCount;

    public PaperRuntime(Symbol symbol, TradingStrategy strategy, ExecutorConfig config, Broker broker) {
        this.symbol = symbol;
        this.strategy = strategy;
        this.config = config;
        this.broker = broker;
    }

    public PaperResult replay(Map<Long, Candle> klineMap) {
        List<Long> timestamps = klineMap.keySet().stream().sorted().collect(Collectors.toList());
        for (Long timestamp : timestamps) {
            onBar(klineMap.get(timestamp));
        }
        strategy.cleanup(broker.snapshot(symbol), symbol);
        TradeRecord record = broker.exit();
        log.info("PAPER replay completed: decisions={} orders={} balance={}", decisions.size(),
                record.getOrders() == null ? 0 : record.getOrders().size(), record.getBalance());
        return new PaperResult(record, new ArrayList<>(decisions), true);
    }

    public void warmBar(Candle candle) {
        long currentTime = broker.advance(symbol, candle);
        if (!initialized) {
            strategy.initialize(broker.snapshot(symbol), symbol);
            initialized = true;
        }
        signalTime = currentTime;
    }

    public void onBar(Candle candle) {
        long currentTime = broker.advance(symbol, candle);
        if (!initialized) {
            strategy.initialize(broker.snapshot(symbol), symbol);
            initialized = true;
        }
        if (signalTime == null) {
            signalTime = currentTime;
            return;
        }
        if (config.getMaxTradeCount() > 0 && tradeCount >= config.getMaxTradeCount()) {
            signalTime = currentTime;
            return;
        }

        AccountSnapshot account = broker.snapshot(symbol);
        TradingDecision decision = strategy.decide(account, symbol, signalTime);
        decisions.add(new PaperDecision(signalTime, currentTime, decision));
        log.info("PAPER signalTime={} fillTime={} decision={} balance={}", signalTime, currentTime, decision,
                DecimalUtils.plain(broker.getBalance()));
        if (executeDecision(decision)) {
            tradeCount++;
        }
        signalTime = currentTime;
    }

    public Broker getBroker() {
        return broker;
    }

    public List<PaperDecision> getDecisions() {
        return decisions;
    }

    private boolean executeDecision(TradingDecision decision) {
        if (decision.isHold()) {
            return false;
        }
        if (decision.isBuy()) {
            broker.buy(symbol, decision.getProportion());
            return true;
        }
        if (decision.isSell()) {
            broker.sell(symbol, decision.getProportion());
            return true;
        }
        return false;
    }
}
