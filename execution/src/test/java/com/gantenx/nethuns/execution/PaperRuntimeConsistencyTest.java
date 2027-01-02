package com.gantenx.nethuns.execution;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import com.gantenx.nethuns.commons.enums.Proportion;
import com.gantenx.nethuns.commons.enums.Symbol;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.commons.utils.DecimalUtils;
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

    private static final Symbol QQQ = new Symbol("QQQUSD", "QQQ", "USD", "FUTU");

    private static final long DAY = 24L * 3600 * 1000;
    private static final long T1 = 1_704_067_200_000L;
    private static final long T2 = T1 + DAY;
    private static final long T3 = T2 + DAY;

    @Test
    void paperReplayMatchesBacktestSignalsAndFills() {
        Map<Long, Candle> klines = new LinkedHashMap<>();
        klines.put(T1, candle(T1, 10, 10, 10, 10, 1));
        klines.put(T2, candle(T2, 11, 20, 11, 20, 1));
        klines.put(T3, candle(T3, 30, 30, 30, 30, 1));

        TradeExecutor backtest = new TradeExecutor(klines, QQQ, breakoutStrategy(klines),
                quietConfig(), BrokerFactory.createBacktest(QQQ, klines));
        backtest.execute();

        PaperRuntime paper = new PaperRuntime(QQQ, breakoutStrategy(klines), quietConfig(),
                new PaperBroker(new TradingConfig()));
        PaperResult paperResult = paper.replay(klines);

        SignalConsistency.Report report =
                SignalConsistency.compare(backtest.getDecisions(), backtest.getTradeRecord(), paperResult);
        assertTrue(report.isConsistent(), String.join("; ", report.getMismatches()));

        TradeRecord record = paperResult.getTradeRecord();
        Order buyOrder = record.getOrders().get(0);
        assertEquals(T3, buyOrder.getTimestamp());
        assertTrue(DecimalUtils.eq(DecimalUtils.of(30), buyOrder.getPrice()));
        assertTrue(DecimalUtils.eq(backtest.getTradeRecord().getBalance(), record.getBalance()));
    }

    private static Candle candle(long timestamp, long open, long high, long low, long close, long volume) {
        return new Candle(timestamp, open, high, low, close, volume);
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
                if (DecimalUtils.gt(candle.getClose(), DecimalUtils.of(15)) && DecimalUtils.le(account.getQuantity(symbol), DecimalUtils.ZERO)) {
                    return TradingDecision.buy(Proportion.PROPORTION_OF_100, "close breakout");
                }
                return TradingDecision.hold("wait");
            }
        };
    }
}
