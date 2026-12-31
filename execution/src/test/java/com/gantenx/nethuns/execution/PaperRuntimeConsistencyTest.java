package com.gantenx.nethuns.execution;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import com.gantenx.nethuns.commons.enums.Proportion;
import com.gantenx.nethuns.commons.enums.Symbol;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.engine.broker.AccountSnapshot;
import com.gantenx.nethuns.engine.config.ExecutorConfig;
import com.gantenx.nethuns.engine.config.TradingConfig;
import com.gantenx.nethuns.engine.executor.PaperResult;
import com.gantenx.nethuns.engine.executor.PaperRuntime;
import com.gantenx.nethuns.engine.executor.SignalConsistency;
import com.gantenx.nethuns.engine.executor.TradeExecutor;
import com.gantenx.nethuns.engine.executor.strategy.TradingDecision;
import com.gantenx.nethuns.engine.executor.strategy.TradingStrategy;
import com.gantenx.nethuns.engine.model.Order;
import com.gantenx.nethuns.engine.model.TradeRecord;
import com.gantenx.nethuns.execution.paper.PaperBroker;

class PaperRuntimeConsistencyTest {

    private static final long DAY = 24L * 3600 * 1000;
    private static final long T1 = 1_704_067_200_000L;
    private static final long T2 = T1 + DAY;
    private static final long T3 = T2 + DAY;

    @Test
    void paperReplayMatchesBacktestSignalsAndFills() {
        Map<Long, Candle> klines = new LinkedHashMap<>();
        klines.put(T1, new Candle(T1, 10.0, 10.0, 10.0, 10.0, 1.0));
        klines.put(T2, new Candle(T2, 11.0, 20.0, 11.0, 20.0, 1.0));
        klines.put(T3, new Candle(T3, 30.0, 30.0, 30.0, 30.0, 1.0));

        TradeExecutor backtest = new TradeExecutor(klines, Symbol.QQQUSD, breakoutStrategy(klines),
                quietConfig(), BrokerFactory.createBacktest(Symbol.QQQUSD, klines));
        backtest.execute();

        PaperRuntime paper = new PaperRuntime(Symbol.QQQUSD, breakoutStrategy(klines), quietConfig(),
                new PaperBroker(new TradingConfig()));
        PaperResult paperResult = paper.replay(klines);

        SignalConsistency.Report report =
                SignalConsistency.compare(backtest.getDecisions(), backtest.getTradeRecord(), paperResult);
        assertTrue(report.isConsistent(), String.join("; ", report.getMismatches()));

        TradeRecord record = paperResult.getTradeRecord();
        Order buyOrder = record.getOrders().get(0);
        assertEquals(T3, buyOrder.getTimestamp());
        assertEquals(30.0, buyOrder.getPrice(), 1e-9);
        assertEquals(backtest.getTradeRecord().getBalance(), record.getBalance(), 1e-9);
    }

    private static ExecutorConfig quietConfig() {
        return ExecutorConfig.defaultConfig().setAutoExport(false).setGenerateChart(false).setVerboseLogging(true);
    }

    private static TradingStrategy breakoutStrategy(Map<Long, Candle> klines) {
        return new TradingStrategy() {
            @Override
            public String getName() {
                return "close-breakout";
            }

            @Override
            public TradingDecision decide(AccountSnapshot account, Symbol symbol, long timestamp) {
                Candle candle = klines.get(timestamp);
                if (candle.getClose() > 15.0 && account.getQuantity(symbol) <= 0) {
                    return TradingDecision.buy(Proportion.PROPORTION_OF_100, "close breakout");
                }
                return TradingDecision.hold("wait");
            }
        };
    }
}
