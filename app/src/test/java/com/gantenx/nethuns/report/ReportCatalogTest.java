package com.gantenx.nethuns.report;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.sql.DataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import com.gantenx.nethuns.MarketData;
import com.gantenx.nethuns.QuoteSnapshot;
import com.gantenx.nethuns.backtest.BacktestJobRepository;
import com.gantenx.nethuns.backtest.BacktestRequest;
import com.gantenx.nethuns.backtest.CompiledStrategy;
import com.gantenx.nethuns.backtest.StrategyCompiler;
import com.gantenx.nethuns.commons.enums.Period;
import com.gantenx.nethuns.commons.enums.Symbol;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.commons.utils.DateUtils;
import com.gantenx.nethuns.commons.utils.DecimalUtils;
import com.gantenx.nethuns.config.DatabaseConfig;
import com.gantenx.nethuns.config.TestDatabase;
import com.gantenx.nethuns.engine.config.ExecutorConfig;
import com.gantenx.nethuns.engine.executor.TradeExecutor;
import com.gantenx.nethuns.execution.BrokerFactory;
import com.gantenx.nethuns.fee.FeeTemplateRepository;
import com.gantenx.nethuns.fee.FeeTemplateService;
import com.gantenx.nethuns.strategy.SavedStrategy;
import com.gantenx.nethuns.strategy.StrategyRepository;
import com.gantenx.nethuns.strategy.StrategyService;
import com.gantenx.nethuns.strategy.StrategyWriteRequest;
import com.gantenx.nethuns.backtest.IndicatorSpec;
import com.gantenx.nethuns.backtest.RuleSpec;
import java.util.ArrayList;

class ReportCatalogTest {

    private DataSource dataSource;
    private JdbcTemplate jdbc;
    private JdbcReportRepository repository;
    private ReportCatalog catalog;
    private StrategyService strategies;
    private SavedStrategy strategy;
    private Map<Long, Candle> klines;

    @BeforeEach
    void open() throws Exception {
        dataSource = new DatabaseConfig().dataSource(TestDatabase.properties());
        jdbc = new JdbcTemplate(dataSource);
        jdbc.update("DELETE FROM backtest_trade");
        jdbc.update("DELETE FROM backtest_order");
        jdbc.update("DELETE FROM backtest_job");
        repository = new JdbcReportRepository(jdbc);
        klines = sampleKlines();
        strategies = new StrategyService(new StrategyRepository(jdbc));
        FeeTemplateService fees = new FeeTemplateService(new FeeTemplateRepository(jdbc));
        fees.seedMissing();
        strategy = strategies.create(rsiStrategy());
        catalog = new ReportCatalog(repository, new MarketData() {
            @Override
            public Map<Long, Candle> getKLineMap(Symbol symbol, Period period, long startTime, long endTime) {
                return klines;
            }

            @Override
            public BigDecimal getLastPrice(Symbol symbol) {
                return DecimalUtils.of(100);
            }

            @Override
            public QuoteSnapshot getQuote(Symbol symbol) {
                return null;
            }
        }, new BacktestJobRepository(jdbc), strategies, fees);
    }

    @AfterEach
    void close() throws Exception {
        jdbc.update("DELETE FROM backtest_trade");
        jdbc.update("DELETE FROM backtest_order");
        jdbc.update("DELETE FROM backtest_job");
        if (strategy != null) {
            jdbc.update("DELETE FROM strategy WHERE id = ?", strategy.getId());
        }
        if (dataSource instanceof AutoCloseable) {
            ((AutoCloseable) dataSource).close();
        }
    }

    @Test
    void savesSummaryAndLoadsLiveChart() {
        BacktestRequest request = rsiRequest();
        CompiledStrategy compiled = StrategyCompiler.compile(request, klines, ExecutorConfig.defaultConfig());
        TradeExecutor executor = new TradeExecutor(klines, Symbol.QQQUSD, compiled.getStrategy(),
                ExecutorConfig.defaultConfig(), BrokerFactory.createBacktest(Symbol.QQQUSD, klines));
        executor.execute();
        catalog.save("job1", request, Period.D_1, compiled, executor.getTradeRecord(), klines);

        List<ReportSummary> reports = catalog.list();
        assertEquals(1, reports.size());
        assertEquals("job1", reports.get(0).getId());
        assertEquals("QQQUSD", reports.get(0).getSymbol());
        assertTrue(reports.get(0).getReturnPct() != null);
        BacktestReport payload = catalog.load("job1");
        assertEquals("QQQUSD", payload.getSymbol());
        assertEquals("RSI", payload.getStrategy());
        assertEquals(strategy.getId(), payload.getParams().getStrategyId());
        assertTrue(payload.getCandles().size() > 0);
        assertTrue(payload.getIndicators().size() > 0);
        assertTrue(payload.getEquity().size() > 0);
        assertEquals("job1", reports.get(0).getId());
        assertEquals(strategy.getId(), payload.getParams().getStrategyId());
    }

    @Test
    void deletesDatabaseReport() {
        BacktestRequest request = rsiRequest();
        CompiledStrategy compiled = StrategyCompiler.compile(request, klines, ExecutorConfig.defaultConfig());
        TradeExecutor executor = new TradeExecutor(klines, Symbol.QQQUSD, compiled.getStrategy(),
                ExecutorConfig.defaultConfig(), BrokerFactory.createBacktest(Symbol.QQQUSD, klines));
        executor.execute();
        catalog.save("job1", request, Period.D_1, compiled, executor.getTradeRecord(), klines);
        catalog.delete("job1");
        assertTrue(catalog.list().isEmpty());
        assertThrows(ReportNotFoundException.class, () -> catalog.delete("job1"));
        assertThrows(ReportNotFoundException.class, () -> catalog.load("missing"));
        assertThrows(IllegalArgumentException.class, () -> catalog.load(" "));
    }

    @Test
    void reportIdRoundTrip() {
        String path = "2026-12-30/18:49/rsi_strategy_result_chart_QQQUSD_f0a962cb-4dc1-48";
        assertEquals(path, ReportIds.decode(ReportIds.encode(path)));
    }

    private BacktestRequest rsiRequest() {
        BacktestRequest request = new BacktestRequest();
        request.setSymbol("QQQUSD");
        request.setPeriod("1d");
        request.setStartDate("20240101");
        request.setEndDate("20240120");
        request.setStrategyId(strategy.getId());
        strategies.applyTo(request);
        request.setInitialBalance(DecimalUtils.of(10000));
        request.setFeeTemplateId("us-default");
        request.setFeeMode("RATE");
        request.setFeeValue(DecimalUtils.of("0.001"));
        return request;
    }

    private static StrategyWriteRequest rsiStrategy() {
        StrategyWriteRequest request = new StrategyWriteRequest();
        request.setName("RSI");
        IndicatorSpec indicator = new IndicatorSpec();
        indicator.setId("rsi6");
        indicator.setType("RSI");
        indicator.setPeriod(6);
        List<IndicatorSpec> indicators = new ArrayList<IndicatorSpec>();
        indicators.add(indicator);
        request.setIndicators(indicators);
        RuleSpec entry = new RuleSpec();
        entry.setType("lt");
        entry.setLeft("rsi6");
        entry.setRight(30);
        request.setEntry(entry);
        RuleSpec exit = new RuleSpec();
        exit.setType("gt");
        exit.setLeft("rsi6");
        exit.setRight(70);
        request.setExit(exit);
        return request;
    }

    private static Map<Long, Candle> sampleKlines() {
        Map<Long, Candle> map = new LinkedHashMap<Long, Candle>();
        long start = DateUtils.getTimestamp("20240101");
        for (int i = 0; i < 20; i++) {
            long timestamp = start + i * 86_400_000L;
            BigDecimal close = DecimalUtils.of(100 - i);
            map.put(timestamp, new Candle(timestamp, close, DecimalUtils.add(close, DecimalUtils.ONE),
                    DecimalUtils.subtract(close, DecimalUtils.ONE), close, DecimalUtils.of(1000)));
        }
        return map;
    }
}
