package com.gantenx.nethuns.report.service;

import com.gantenx.nethuns.model.report.Report;
import com.gantenx.nethuns.model.report.ReportSummary;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.sql.DataSource;

import com.gantenx.nethuns.report.ReportCatalog;
import com.gantenx.nethuns.report.ReportIds;
import com.gantenx.nethuns.commons.ReportNotFoundException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import com.gantenx.nethuns.market.MarketData;
import com.gantenx.nethuns.market.QuoteSnapshot;
import com.gantenx.nethuns.persistence.JobRepository;
import com.gantenx.nethuns.strategy.model.StrategyRun;
import com.gantenx.nethuns.strategy.model.CompiledStrategy;
import com.gantenx.nethuns.strategy.service.StrategyCompiler;
import com.gantenx.nethuns.commons.enums.Period;
import com.gantenx.nethuns.commons.enums.Symbol;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.commons.utils.DateUtils;
import com.gantenx.nethuns.commons.utils.DecimalUtils;
import com.gantenx.nethuns.config.DatabaseConfig;
import com.gantenx.nethuns.config.TestDatabase;
import com.gantenx.nethuns.engine.config.ExecutorConfig;
import com.gantenx.nethuns.engine.config.TradingConfig;
import com.gantenx.nethuns.engine.executor.TradeEvent;
import com.gantenx.nethuns.engine.executor.TradeRuntime;
import com.gantenx.nethuns.engine.model.TradeRecord;
import com.gantenx.nethuns.execution.BrokerFactory;
import com.gantenx.nethuns.fee.FeeTemplateService;
import com.gantenx.nethuns.job.JobOrderStore;
import com.gantenx.nethuns.persistence.FeeTemplateRepository;
import com.gantenx.nethuns.persistence.StrategyRepository;
import com.gantenx.nethuns.persistence.SymbolRepository;
import com.gantenx.nethuns.strategy.model.SavedStrategy;
import com.gantenx.nethuns.strategy.service.StrategyService;
import com.gantenx.nethuns.strategy.model.StrategyWriteRequest;
import com.gantenx.nethuns.symbol.SymbolCatalog;
import com.gantenx.nethuns.strategy.model.IndicatorSpec;
import com.gantenx.nethuns.strategy.model.RuleSpec;

class ReportCatalogTest {

    private DataSource dataSource;
    private JdbcTemplate jdbc;
    private ReportCatalog catalog;
    private StrategyService strategies;
    private static final Symbol QQQ = new Symbol("QQQ", "QQQ", "USD", "FUTU");

    private SavedStrategy strategy;
    private Map<Long, Candle> klines;

    @BeforeEach
    void open() throws Exception {
        dataSource = new DatabaseConfig().dataSource(TestDatabase.properties());
        jdbc = new JdbcTemplate(dataSource);
        deleteJob("job1");
        klines = sampleKlines();
        strategies = new StrategyService(new StrategyRepository(jdbc));
        FeeTemplateService fees = new FeeTemplateService(new FeeTemplateRepository(jdbc));
        fees.seedMissing();
        SymbolCatalog symbols = new SymbolCatalog(new SymbolRepository(jdbc), new JobRepository(jdbc));
        Integer listed = jdbc.queryForObject("SELECT COUNT(*) FROM symbol WHERE symbol = ?", Integer.class, "QQQ");
        if (listed == null || listed.intValue() == 0) {
            jdbc.update(
                    "INSERT INTO symbol (symbol, base, quote, source, periods, sort_order) VALUES (?,?,?,?,?,?)",
                    "QQQ", "QQQ", "USD", "FUTU", "[\"1m\",\"15m\",\"30m\",\"1h\",\"4h\",\"1d\"]", 0);
        }
        symbols.loadFromDatabase();
        strategy = strategies.create(rsiStrategy());
        catalog = new ReportCatalog(new MarketData() {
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
        }, new JobRepository(jdbc), new JobOrderStore(jdbc), strategies, fees, symbols);
    }

    @AfterEach
    void close() throws Exception {
        deleteJob("job1");
        if (strategy != null) {
            jdbc.update("DELETE FROM strategy WHERE id = ?", strategy.getId());
        }
        if (dataSource instanceof AutoCloseable) {
            ((AutoCloseable) dataSource).close();
        }
    }

    @Test
    void savesSummaryAndLoadsLiveChart() {
        CompiledStrategy strategy = StrategyCompiler.compile(rsiRun(), klines, ExecutorConfig.defaultConfig());
        TradeRuntime runtime = new TradeRuntime(QQQ, strategy.getStrategy(), ExecutorConfig.defaultConfig(),
                BrokerFactory.createBacktest(QQQ, klines, new TradingConfig()));
        catalog.save("job1", rsiRun(), Period.D_1, strategy.getName(), feedAndStop(runtime, klines), klines);

        ReportSummary saved = findReport(catalog.list(), "job1");
        assertEquals("QQQ", saved.getSymbol());
        assertTrue(saved.getReturnPct() != null);
        Report payload = catalog.load("job1");
        assertEquals("QQQ", payload.getSymbol());
        assertEquals("RSI", payload.getStrategy());
        assertEquals(this.strategy.getId(), payload.getParams().getStrategyId());
        assertTrue(payload.getCandles().size() > 0);
        assertTrue(payload.getIndicators().size() > 0);
        assertTrue(payload.getEquity().size() > 0);
        assertEquals(this.strategy.getId(), payload.getParams().getStrategyId());
    }

    @Test
    void deletesDatabaseReport() {
        CompiledStrategy strategy = StrategyCompiler.compile(rsiRun(), klines, ExecutorConfig.defaultConfig());
        TradeRuntime runtime = new TradeRuntime(QQQ, strategy.getStrategy(), ExecutorConfig.defaultConfig(),
                BrokerFactory.createBacktest(QQQ, klines, new TradingConfig()));
        catalog.save("job1", rsiRun(), Period.D_1, strategy.getName(), feedAndStop(runtime, klines), klines);
        catalog.delete("job1");
        assertThrows(ReportNotFoundException.class, () -> catalog.load("job1"));
        assertThrows(ReportNotFoundException.class, () -> catalog.delete("job1"));
        assertThrows(ReportNotFoundException.class, () -> catalog.load("missing"));
        assertThrows(IllegalArgumentException.class, () -> catalog.load(" "));
    }

    @Test
    void reportIdRoundTrip() {
        String path = "2026-12-30/18:49/rsi_strategy_result_chart_QQQ_f0a962cb-4dc1-48";
        assertEquals(path, ReportIds.decode(ReportIds.encode(path)));
    }

    private void deleteJob(String id) {
        jdbc.update("DELETE FROM job_trade WHERE job_id = ?", id);
        jdbc.update("DELETE FROM job_order WHERE job_id = ?", id);
        jdbc.update("DELETE FROM job WHERE id = ?", id);
    }

    private static ReportSummary findReport(List<ReportSummary> reports, String id) {
        for (int i = 0; i < reports.size(); i++) {
            if (id.equals(reports.get(i).getId())) {
                return reports.get(i);
            }
        }
        throw new AssertionError("missing report " + id);
    }

    private StrategyRun rsiRun() {
        StrategyRun strategy = new StrategyRun();
        strategy.setSymbol("QQQ");
        strategy.setPeriod("1d");
        strategy.setStartDate("20240101");
        strategy.setEndDate("20240120");
        strategy.setStrategyId(this.strategy.getId());
        strategies.applyTo(strategy);
        strategy.setInitialBalance(DecimalUtils.of(10000));
        strategy.setFeeTemplateId("us-default");
        strategy.setFeeMode("RATE");
        strategy.setFeeValue(DecimalUtils.of("0.001"));
        return strategy;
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

    private static TradeRecord feedAndStop(TradeRuntime runtime, Map<Long, Candle> klines) {
        List<Long> timestamps = new ArrayList<Long>(klines.keySet());
        timestamps.sort(Long::compareTo);
        for (Long timestamp : timestamps) {
            if (runtime.isStopped()) {
                break;
            }
            runtime.onEvent(TradeEvent.bar("report", klines.get(timestamp)));
        }
        runtime.onEvent(TradeEvent.stop("report"));
        return runtime.getTradeRecord();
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
