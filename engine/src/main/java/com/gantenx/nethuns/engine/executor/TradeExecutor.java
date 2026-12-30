package com.gantenx.nethuns.engine.executor;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import com.gantenx.nethuns.commons.enums.Symbol;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.engine.broker.AccountSnapshot;
import com.gantenx.nethuns.engine.broker.Broker;
import com.gantenx.nethuns.engine.broker.SimulatedBroker;
import com.gantenx.nethuns.engine.config.ExecutorConfig;
import com.gantenx.nethuns.engine.exception.ExecutionException;
import com.gantenx.nethuns.engine.exception.ExportException;
import com.gantenx.nethuns.engine.executor.strategy.TradingDecision;
import com.gantenx.nethuns.engine.executor.strategy.TradingStrategy;
import com.gantenx.nethuns.engine.export.HtmlReportExporter;
import com.gantenx.nethuns.engine.model.TradeRecord;
import com.gantenx.nethuns.engine.result.ExecutionResult;
import com.gantenx.nethuns.engine.result.ExecutionStatistics;
import lombok.extern.slf4j.Slf4j;

/**
 * 交易执行器
 * 负责策略回测和 HTML 报告导出
 */
@Slf4j
public class TradeExecutor {

    private final Broker broker;
    private final TradingStrategy strategy;
    private final ExecutorConfig config;

    private final HtmlReportExporter htmlReportExporter;
    private final Map<String, Map<Long, Double>> chartIndicators = new LinkedHashMap<>();
    private Map<String, Object> reportMeta = new LinkedHashMap<String, Object>();

    private final Symbol symbol;
    private final Map<Long, Candle> klineMap;
    private final List<Long> timeList;

    private TradeRecord tradeRecord;
    private ExecutionStatistics statistics;
    private boolean executed = false;
    private String lastRelativeReportId;
    private final List<PaperDecision> decisions = new ArrayList<>();

    public TradeExecutor(Map<Long, Candle> klineMap, Symbol symbol, TradingStrategy strategy, ExecutorConfig config) {
        this(klineMap, symbol, strategy, config,
                new SimulatedBroker(klineMap.keySet().stream().sorted().collect(Collectors.toList()),
                        Collections.singletonMap(symbol, klineMap)));
    }

    public TradeExecutor(Map<Long, Candle> klineMap, Symbol symbol, TradingStrategy strategy, ExecutorConfig config,
            Broker broker) {
        this.symbol = symbol;
        this.klineMap = klineMap;
        this.strategy = strategy;
        this.config = config;
        this.broker = broker;

        this.timeList = klineMap.keySet().stream().sorted().collect(Collectors.toList());
        this.htmlReportExporter =
                new HtmlReportExporter(config.getExportFilePrefix() + "_chart", config.isGenerateChart());
        this.statistics = new ExecutionStatistics();

        log.info("TradeExecutor initialized: strategy={}, symbol={}, broker={}, config={}", strategy.getName(), symbol,
                broker.getClass().getSimpleName(), config);
    }

    public TradeExecutor(Map<Long, Candle> klineMap, Symbol symbol, TradingStrategy strategy) {
        this(klineMap, symbol, strategy, ExecutorConfig.defaultConfig());
    }

    public TradeExecutor addIndicator(String name, Map<Long, Double> values) {
        if (name != null && values != null) {
            chartIndicators.put(name, values);
        }
        return this;
    }

    public TradeExecutor setReportMeta(Map<String, Object> meta) {
        this.reportMeta = meta == null ? new LinkedHashMap<String, Object>() : meta;
        return this;
    }

    public ExecutionResult execute() {
        if (executed) {
            log.warn("Trade executor has already been executed, returning cached result");
            return createExecutionResult();
        }

        log.info("Starting strategy execution: {}", strategy.getName());
        statistics.startExecution();

        try {
            executeTradeLoop();
            strategy.cleanup(broker.snapshot(symbol), symbol);

            this.tradeRecord = broker.exit();
            this.executed = true;

            statistics.endExecution();
            log.info("Strategy execution completed successfully: {}", getExecutionSummary());

            return createExecutionResult();

        } catch (Exception e) {
            statistics.recordError(e);
            log.error("Strategy execution failed: {}", strategy.getName(), e);
            throw new ExecutionException("Strategy execution failed", e);
        }
    }

    private void executeTradeLoop() {
        int tradeCount = 0;
        int maxTrades = config.getMaxTradeCount();
        Long signalTime = null;
        boolean initialized = false;

        while (broker.hasNext()) {
            long currentTime = broker.next();
            statistics.incrementTimeStep();

            if (!initialized) {
                strategy.initialize(broker.snapshot(symbol), symbol);
                initialized = true;
            }

            if (maxTrades > 0 && tradeCount >= maxTrades) {
                log.info("Reached maximum trade count limit: {}", maxTrades);
                break;
            }

            if (signalTime == null) {
                signalTime = currentTime;
                continue;
            }

            try {
                AccountSnapshot account = broker.snapshot(symbol);
                TradingDecision decision = strategy.decide(account, symbol, signalTime);
                decisions.add(new PaperDecision(signalTime, currentTime, decision));
                statistics.recordDecision(decision);

                if (executeDecision(decision)) {
                    tradeCount++;
                    statistics.incrementTradeCount();
                }

                if (config.isVerboseLogging() && !decision.isHold()) {
                    log.debug("Time: {}, Decision: {}, Balance: {}", currentTime, decision,
                            String.format("%.2f", broker.getBalance()));
                }

            } catch (Exception e) {
                statistics.recordDecisionError(e);
                log.warn("Error in trading decision at time {}: {}", currentTime, e.getMessage());
            }

            signalTime = currentTime;
        }

        log.info("Trade loop completed: {} time steps, {} trades executed", statistics.getTimeSteps(),
                statistics.getTradeCount());
    }

    private boolean executeDecision(TradingDecision decision) {
        if (decision.isHold()) {
            return false;
        }

        try {
            if (decision.isBuy()) {
                broker.buy(symbol, decision.getProportion());
                log.debug("Executed BUY: {} - {}", decision.getProportion(), decision.getReason());
                return true;
            } else if (decision.isSell()) {
                broker.sell(symbol, decision.getProportion());
                log.debug("Executed SELL: {} - {}", decision.getProportion(), decision.getReason());
                return true;
            }
        } catch (Exception e) {
            log.error("Failed to execute decision: {}", decision, e);
            throw e;
        }

        return false;
    }

    /**
     * 导出 HTML 回测报告
     */
    public String export() {
        if (!executed) {
            log.warn("Cannot export before execution, running execute() first");
            execute();
        }

        if (!config.isAutoExport()) {
            log.info("Auto export is disabled, skipping export");
            return null;
        }

        try {
            log.info("Starting result export");
            String reportId = htmlReportExporter.export(symbol, klineMap, tradeRecord, chartIndicators, reportMeta);
            this.lastRelativeReportId = htmlReportExporter.getLastRelativeId();
            log.info("Export completed successfully with ID: {}", reportId);
            return reportId;
        } catch (Exception e) {
            log.error("Failed to export results", e);
            throw new ExportException("Failed to export results", e);
        }
    }

    public String exportChart() {
        if (!executed) {
            execute();
        }
        String reportId = htmlReportExporter.export(symbol, klineMap, tradeRecord, chartIndicators, reportMeta);
        this.lastRelativeReportId = htmlReportExporter.getLastRelativeId();
        return reportId;
    }

    public String getLastRelativeReportId() {
        return lastRelativeReportId;
    }

    public TradeRecord getTradeRecord() {
        if (!executed) {
            execute();
        }
        return tradeRecord;
    }

    public ExecutionStatistics getStatistics() {
        return statistics;
    }

    public String getExecutionSummary() {
        if (!executed) {
            return "Strategy not executed yet";
        }

        return String.format(
                "Strategy: %s | Symbol: %s | Duration: %dms | Trades: %d | "
                        + "Initial: %.2f | Final: %.2f | Return: %.2f%%",
                strategy.getName(), symbol, statistics.getExecutionDuration(), statistics.getTradeCount(),
                tradeRecord.getInitialBalance(), tradeRecord.getBalance(),
                ((tradeRecord.getBalance() - tradeRecord.getInitialBalance()) / tradeRecord.getInitialBalance()) * 100);
    }

    private ExecutionResult createExecutionResult() {
        return new ExecutionResult(tradeRecord, statistics, getExecutionSummary());
    }

    public Symbol getSymbol() {
        return symbol;
    }

    public TradingStrategy getStrategy() {
        return strategy;
    }

    public List<PaperDecision> getDecisions() {
        return decisions;
    }

    public ExecutorConfig getConfig() {
        return config;
    }

    public boolean isExecuted() {
        return executed;
    }

    public static String processAndExport(TradeExecutor executor) {
        executor.execute();
        return executor.export();
    }

    public static ExecutionResult process(TradeExecutor executor) {
        return executor.execute();
    }
}
