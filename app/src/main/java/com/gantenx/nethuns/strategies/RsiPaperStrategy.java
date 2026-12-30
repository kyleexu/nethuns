package com.gantenx.nethuns.strategies;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import com.gantenx.nethuns.DefaultMarketData;
import com.gantenx.nethuns.MarketData;
import com.gantenx.nethuns.commons.enums.Period;
import com.gantenx.nethuns.commons.enums.Symbol;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.commons.utils.DateUtils;
import com.gantenx.nethuns.engine.config.ExecutorConfig;
import com.gantenx.nethuns.engine.executor.PaperResult;
import com.gantenx.nethuns.engine.executor.PaperRuntime;
import com.gantenx.nethuns.engine.executor.SignalConsistency;
import com.gantenx.nethuns.engine.executor.TradeExecutor;
import com.gantenx.nethuns.engine.executor.strategy.RuleBasedTradingStrategy;
import com.gantenx.nethuns.engine.indicator.RsiIndicator;
import com.gantenx.nethuns.engine.rule.CrossedDownIndicatorRule;
import com.gantenx.nethuns.engine.rule.CrossedUpIndicatorRule;
import lombok.extern.slf4j.Slf4j;

/**
 * RSI 仿真盘：真实行情、本地账本，并核对与回测信号是否一致。
 */
@Slf4j
public class RsiPaperStrategy {

    public static void main(String[] args) {
        Symbol symbol = Symbol.QQQUSD;
        String startStr = "20240101";
        String endStr = "20241001";
        long start = DateUtils.getTimestamp(startStr);
        long end = DateUtils.getTimestamp(endStr);
        MarketData marketData = new DefaultMarketData();
        Map<Long, Candle> klineMap = marketData.getKLineMap(symbol, Period.D_1, start, end);
        double lastPrice = marketData.getLastPrice(symbol);
        log.info("PAPER last price symbol={} price={}", symbol, lastPrice);

        ExecutorConfig config = ExecutorConfig.testConfig().setVerboseLogging(true);
        RuleBasedTradingStrategy backtestStrategy = rsiStrategy(klineMap, config);
        TradeExecutor tradeExecutor = new TradeExecutor(klineMap, symbol, backtestStrategy, config);
        tradeExecutor.execute();

        RuleBasedTradingStrategy paperStrategy = rsiStrategy(klineMap, config);
        PaperRuntime paperRuntime = new PaperRuntime(symbol, paperStrategy, config);
        PaperResult paperResult = paperRuntime.replay(klineMap);

        SignalConsistency.Report report =
                SignalConsistency.compare(tradeExecutor.getDecisions(), tradeExecutor.getTradeRecord(), paperResult);
        if (report.isConsistent()) {
            log.info("PAPER signals match backtest: orders={} balance={}",
                    tradeExecutor.getTradeRecord().getOrders().size(), tradeExecutor.getTradeRecord().getBalance());
        } else {
            for (String mismatch : report.getMismatches()) {
                log.error("PAPER mismatch: {}", mismatch);
            }
            throw new IllegalStateException("Paper signals diverged from backtest");
        }

        if (args.length > 0 && "live".equalsIgnoreCase(args[0])) {
            runLive(marketData, symbol, lastPrice);
        }
    }

    private static void runLive(MarketData marketData, Symbol symbol, double lastPrice) {
        long end = System.currentTimeMillis();
        long start = end - 180L * 24 * 3600 * 1000;
        Map<Long, Candle> recent = completedDailyBars(marketData.getKLineMap(symbol, Period.D_1, start, end));
        ExecutorConfig config = ExecutorConfig.testConfig().setVerboseLogging(true);
        PaperRuntime runtime = new PaperRuntime(symbol, rsiStrategy(recent, config), config);
        List<Long> timestamps = new ArrayList<>(recent.keySet());
        timestamps.sort(Long::compareTo);
        for (Long timestamp : timestamps) {
            runtime.onBar(recent.get(timestamp));
        }
        log.info("PAPER live session warmed up: bars={} lastPrice={} balance={} qty={}", timestamps.size(), lastPrice,
                runtime.getBroker().getBalance(), runtime.getBroker().snapshot(symbol).getQuantity(symbol));
    }

    static Map<Long, Candle> completedDailyBars(Map<Long, Candle> klineMap) {
        Map<Long, Candle> completed = new TreeMap<>();
        long today = LocalDate.now(ZoneOffset.UTC).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli();
        for (Map.Entry<Long, Candle> entry : klineMap.entrySet()) {
            if (entry.getKey() < today) {
                completed.put(entry.getKey(), entry.getValue());
            }
        }
        return completed;
    }

    private static RuleBasedTradingStrategy rsiStrategy(Map<Long, Candle> klineMap, ExecutorConfig config) {
        RsiIndicator rsiIndicator = new RsiIndicator(klineMap);
        CrossedDownIndicatorRule buyRule = new CrossedDownIndicatorRule(rsiIndicator, 30.0d);
        CrossedUpIndicatorRule sellRule = new CrossedUpIndicatorRule(rsiIndicator, 70.0d);
        return new RuleBasedTradingStrategy("RSI Paper Strategy", buyRule, sellRule, config);
    }
}
