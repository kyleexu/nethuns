package com.gantenx.nethuns.strategies;

import java.util.LinkedHashMap;
import java.util.Map;
import com.gantenx.nethuns.DefaultMarketData;
import com.gantenx.nethuns.MarketData;
import com.gantenx.nethuns.commons.constant.Constants;
import com.gantenx.nethuns.commons.enums.Period;
import com.gantenx.nethuns.commons.enums.Symbol;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.commons.utils.DateUtils;
import com.gantenx.nethuns.engine.config.ExecutorConfig;
import com.gantenx.nethuns.engine.executor.TradeExecutor;
import com.gantenx.nethuns.engine.executor.strategy.RuleBasedTradingStrategy;
import com.gantenx.nethuns.engine.indicator.RsiIndicator;
import com.gantenx.nethuns.engine.rule.CrossedDownIndicatorRule;
import com.gantenx.nethuns.engine.rule.CrossedUpIndicatorRule;
import com.gantenx.nethuns.execution.BrokerFactory;
import lombok.extern.slf4j.Slf4j;

@Slf4j
public class RsiStrategy {

    public static void main(String[] args) {
        Symbol symbol = Symbol.QQQUSD;
        String startStr = "20240101";
        String endStr = "20241001";
        long start = DateUtils.getTimestamp(startStr);
        long end = DateUtils.getTimestamp(endStr);
        MarketData marketData = new DefaultMarketData();
        Map<Long, Candle> klineMap = marketData.getKLineMap(symbol, Period.D_1, start, end);

        RsiIndicator rsiIndicator = new RsiIndicator(klineMap);
        CrossedDownIndicatorRule buyRule = new CrossedDownIndicatorRule(rsiIndicator, 30.0d);
        CrossedUpIndicatorRule sellRule = new CrossedUpIndicatorRule(rsiIndicator, 70.0d);

        ExecutorConfig config =
                ExecutorConfig.defaultConfig().setVerboseLogging(true).setExportFilePrefix("rsi_strategy_result");

        RuleBasedTradingStrategy strategy = new RuleBasedTradingStrategy("RSI Strategy", buyRule, sellRule, config);

        TradeExecutor tradeExecutor = new TradeExecutor(klineMap, symbol, strategy, config,
                BrokerFactory.createBacktest(symbol, klineMap));
        tradeExecutor.addIndicator("RSI", rsiIndicator.getResultMap());
        tradeExecutor.setReportMeta(rsiReportMeta(Period.D_1, 30.0d, 70.0d));
        log.info("Starting RSI strategy execution...");
        String exportId = TradeExecutor.processAndExport(tradeExecutor);

        log.info("RSI strategy execution completed:");
        log.info(tradeExecutor.getExecutionSummary());
        log.info("Results exported with ID: {}", exportId);
    }

    static Map<String, Object> rsiReportMeta(Period period, double rsiBuy, double rsiSell) {
        Map<String, Object> params = new LinkedHashMap<String, Object>();
        params.put("rsiPeriod", Constants.RSI_PERIOD);
        params.put("rsiBuy", rsiBuy);
        params.put("rsiSell", rsiSell);
        Map<String, Object> meta = new LinkedHashMap<String, Object>();
        meta.put("strategy", "RSI");
        meta.put("period", period.getDesc());
        meta.put("params", params);
        return meta;
    }
}
