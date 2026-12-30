package com.gantenx.nethuns.strategies;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.TreeMap;
import com.gantenx.nethuns.DefaultMarketData;
import com.gantenx.nethuns.MarketData;
import com.gantenx.nethuns.commons.enums.Period;
import com.gantenx.nethuns.commons.enums.Symbol;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.commons.utils.DateUtils;
import com.gantenx.nethuns.config.ExecutionConfig;
import com.gantenx.nethuns.engine.broker.Broker;
import com.gantenx.nethuns.engine.config.ExecutorConfig;
import com.gantenx.nethuns.engine.executor.PaperLiveSession;
import com.gantenx.nethuns.engine.executor.PaperResult;
import com.gantenx.nethuns.engine.executor.PaperRuntime;
import com.gantenx.nethuns.engine.executor.SignalConsistency;
import com.gantenx.nethuns.engine.executor.TradeExecutor;
import com.gantenx.nethuns.engine.executor.strategy.RuleBasedTradingStrategy;
import com.gantenx.nethuns.engine.indicator.RsiIndicator;
import com.gantenx.nethuns.engine.rule.CrossedDownIndicatorRule;
import com.gantenx.nethuns.engine.rule.CrossedUpIndicatorRule;
import com.gantenx.nethuns.execution.BrokerFactory;
import com.gantenx.nethuns.execution.ExecutionSource;
import lombok.extern.slf4j.Slf4j;

/**
 * RSI 仿真盘：真实行情、本地账本，并核对与回测信号是否一致。
 * 加上 {@code live} 参数后，会预热已收盘日线，并持续等待后续已收盘日线推进本地账户。
 */
@Slf4j
public class RsiPaperStrategy {

    private static final long DEFAULT_POLL_SECONDS = 60L;
    private static final int LIVE_LOOKBACK_DAYS = 180;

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
        ExecutionSource source = ExecutionConfig.requireBarDriven(ExecutionSource.PAPER);
        log.info("Execution source={}", source);
        RuleBasedTradingStrategy backtestStrategy = rsiStrategy(klineMap, config);
        TradeExecutor tradeExecutor = new TradeExecutor(klineMap, symbol, backtestStrategy, config,
                BrokerFactory.createBacktest(symbol, klineMap));
        tradeExecutor.execute();

        RuleBasedTradingStrategy paperStrategy = rsiStrategy(klineMap, config);
        Broker paperBroker = BrokerFactory.createBarDriven(source);
        PaperRuntime paperRuntime = new PaperRuntime(symbol, paperStrategy, config, paperBroker);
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
            runLive(marketData, symbol, pollSeconds(args));
        }
    }

    private static void runLive(MarketData marketData, Symbol symbol, long pollSeconds) {
        Map<Long, Candle> liveBars = new TreeMap<>(fetchCompletedDailyBars(marketData, symbol));
        if (liveBars.isEmpty()) {
            throw new IllegalStateException("No completed daily bars available for paper live session");
        }

        ExecutorConfig config = ExecutorConfig.testConfig().setVerboseLogging(true);
        ExecutionSource source = ExecutionConfig.requireBarDriven(ExecutionSource.PAPER);
        RsiIndicator rsiIndicator = new RsiIndicator(liveBars);
        CrossedDownIndicatorRule buyRule = new CrossedDownIndicatorRule(rsiIndicator, 30.0d);
        CrossedUpIndicatorRule sellRule = new CrossedUpIndicatorRule(rsiIndicator, 70.0d);
        RuleBasedTradingStrategy strategy =
                new RuleBasedTradingStrategy("RSI Paper Live Strategy", buyRule, sellRule, config);
        PaperRuntime runtime =
                new PaperRuntime(symbol, strategy, config, BrokerFactory.createBarDriven(source));
        PaperLiveSession session = new PaperLiveSession(runtime, liveBars, () -> {
            rsiIndicator.refresh();
            buyRule.refresh();
            sellRule.refresh();
        });
        session.warmup();
        log.info("PAPER live session started: bars={} lastPrice={} balance={} qty={} pollSeconds={}", liveBars.size(),
                marketData.getLastPrice(symbol), runtime.getBroker().getBalance(),
                runtime.getBroker().snapshot(symbol).getQuantity(symbol), pollSeconds);

        while (true) {
            sleepQuietly(pollSeconds * 1000L);
            try {
                Map<Long, Candle> latest = fetchCompletedDailyBars(marketData, symbol);
                int added = session.ingest(latest);
                if (added == 0) {
                    log.info("PAPER live waiting for next completed daily bar: lastTimestamp={} lastPrice={}",
                            session.getLastTimestamp(), marketData.getLastPrice(symbol));
                }
            } catch (RuntimeException e) {
                log.warn("PAPER live poll failed, will retry: {}", e.getMessage());
            }
        }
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

    private static Map<Long, Candle> fetchCompletedDailyBars(MarketData marketData, Symbol symbol) {
        long end = System.currentTimeMillis();
        long start = end - LIVE_LOOKBACK_DAYS * 24L * 3600 * 1000;
        return completedDailyBars(marketData.getKLineMap(symbol, Period.D_1, start, end));
    }

    private static long pollSeconds(String[] args) {
        if (args.length < 2) {
            return DEFAULT_POLL_SECONDS;
        }
        long parsed = Long.parseLong(args[1]);
        if (parsed <= 0) {
            throw new IllegalArgumentException("Poll seconds must be positive");
        }
        return parsed;
    }

    private static void sleepQuietly(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Paper live session interrupted", e);
        }
    }

    private static RuleBasedTradingStrategy rsiStrategy(Map<Long, Candle> klineMap, ExecutorConfig config) {
        RsiIndicator rsiIndicator = new RsiIndicator(klineMap);
        CrossedDownIndicatorRule buyRule = new CrossedDownIndicatorRule(rsiIndicator, 30.0d);
        CrossedUpIndicatorRule sellRule = new CrossedUpIndicatorRule(rsiIndicator, 70.0d);
        return new RuleBasedTradingStrategy("RSI Paper Strategy", buyRule, sellRule, config);
    }
}
