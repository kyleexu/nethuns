package com.gantenx.nethuns.report.service;

import com.gantenx.nethuns.model.report.Report;
import com.gantenx.nethuns.model.report.ReportSummary;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import java.util.Collections;
import javax.sql.DataSource;

import com.gantenx.nethuns.report.ReportCatalog;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import com.gantenx.nethuns.commons.enums.Side;
import com.gantenx.nethuns.commons.enums.Symbol;
import com.gantenx.nethuns.commons.utils.DecimalUtils;
import com.gantenx.nethuns.config.DatabaseConfig;
import com.gantenx.nethuns.config.TestDatabase;
import com.gantenx.nethuns.engine.model.Order;
import com.gantenx.nethuns.commons.enums.TradeMode;
import com.gantenx.nethuns.engine.model.Trade;
import com.gantenx.nethuns.fee.FeeTemplateService;
import com.gantenx.nethuns.market.MarketData;
import com.gantenx.nethuns.market.QuoteSnapshot;
import com.gantenx.nethuns.persistence.FeeTemplateRepository;
import com.gantenx.nethuns.persistence.StrategyRepository;
import com.gantenx.nethuns.persistence.SymbolRepository;
import com.gantenx.nethuns.strategy.model.CompiledStrategy;
import com.gantenx.nethuns.strategy.model.IndicatorSpec;
import com.gantenx.nethuns.strategy.model.RuleSpec;
import com.gantenx.nethuns.strategy.model.StrategyRun;
import com.gantenx.nethuns.strategy.model.StrategyWriteRequest;
import com.gantenx.nethuns.strategy.service.StrategyCompiler;
import com.gantenx.nethuns.strategy.service.StrategyService;
import com.gantenx.nethuns.symbol.SymbolCatalog;
import com.gantenx.nethuns.commons.enums.Period;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.commons.utils.DateUtils;
import com.gantenx.nethuns.engine.config.ExecutorConfig;
import com.gantenx.nethuns.engine.config.TradingConfig;
import com.gantenx.nethuns.engine.executor.TradeEvent;
import com.gantenx.nethuns.engine.executor.TradeRuntime;
import com.gantenx.nethuns.engine.model.TradeRecord;
import com.gantenx.nethuns.execution.BrokerFactory;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import com.gantenx.nethuns.job.JobOrderStore;
import com.gantenx.nethuns.job.PaperLauncher;
import com.gantenx.nethuns.model.job.Job;
import com.gantenx.nethuns.commons.enums.JobStatus;
import com.gantenx.nethuns.persistence.JobRepository;
import com.gantenx.nethuns.job.JobPositions;

class JdbcReportRepositoryTest {

    private static final long NOW = 1_798_680_000_000L;
    private static final Symbol QQQ = new Symbol("QQQ", "QQQ", "USD", "FUTU");

    private DataSource dataSource;
    private JdbcTemplate jdbc;

    @BeforeEach
    void openDatabase() throws Exception {
        dataSource = new DatabaseConfig().dataSource(TestDatabase.properties());
        jdbc = new JdbcTemplate(dataSource);
        clean();
        jdbc.update("DELETE FROM strategy WHERE id IN ('s1','s2')");
        jdbc.update(
                "INSERT INTO strategy (id, name, spec_json, buy_pct, add_pct, sell_pct, max_position_pct, created_at, updated_at) "
                        + "VALUES (?,?,?,?,?,?,?,?,?)",
                "s1", "均线交叉", "{\"indicators\":[],\"entry\":{},\"exit\":{}}", 100, 25, 100, 100, NOW, NOW);
    }

    @AfterEach
    void closeDatabase() throws Exception {
        clean();
        if (dataSource instanceof AutoCloseable) {
            ((AutoCloseable) dataSource).close();
        }
    }

    @Test
    void storesAndLoadsReportPayload() {
        Map<Long, Candle> klines = sampleKlines();
        StrategyService strategies = new StrategyService(new StrategyRepository(jdbc));
        FeeTemplateService fees = new FeeTemplateService(new FeeTemplateRepository(jdbc));
        fees.seedMissing();
        SymbolCatalog symbols = new SymbolCatalog(new SymbolRepository(jdbc), new JobRepository(jdbc));
        jdbc.update(
                "INSERT INTO symbol (symbol, base, quote, source, periods, sort_order) VALUES (?,?,?,?,?,?) "
                        + "ON CONFLICT (symbol) DO NOTHING",
                "QQQ", "QQQ", "USD", "FUTU", "[\"1m\",\"15m\",\"30m\",\"1h\",\"4h\",\"1d\"]", 0);
        symbols.loadFromDatabase();
        StrategyWriteRequest request = rsiStrategy();
        String strategyId = strategies.create(request).getId();
        ReportCatalog catalog = new ReportCatalog(new MarketData() {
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

        StrategyRun strategy = rsiRun(strategyId, strategies);
        CompiledStrategy compiled = StrategyCompiler.compile(strategy, klines, ExecutorConfig.defaultConfig());
        TradeRuntime runtime = new TradeRuntime(QQQ, compiled.getStrategy(), ExecutorConfig.defaultConfig(),
                BrokerFactory.createBacktest(QQQ, klines, new TradingConfig()));
        catalog.save("abc", strategy, Period.D_1, compiled.getName(), feedAndStop(runtime, klines), klines);

        ReportSummary saved = null;
        for (ReportSummary row : catalog.list()) {
            if ("abc".equals(row.getId())) {
                saved = row;
                break;
            }
        }
        assertNotNull(saved);
        assertEquals("QQQ", saved.getSymbol());
        assertEquals(strategyId, saved.getStrategyId());
        assertEquals("1d", saved.getPeriod());
        Report payload = catalog.load("abc");
        assertEquals("QQQ", payload.getSymbol());
        assertEquals("BACKTEST", jdbc.queryForObject("SELECT type FROM job WHERE id = 'abc'", String.class));
        Integer orderCount = jdbc.queryForObject("SELECT COUNT(*) FROM job_order WHERE job_id = 'abc'", Integer.class);
        if (orderCount != null && orderCount.intValue() > 0) {
            assertNull(jdbc.queryForObject("SELECT broker FROM job_order WHERE job_id = 'abc'", String.class));
            assertNull(jdbc.queryForObject("SELECT ref_order_id FROM job_order WHERE job_id = 'abc'", String.class));
        }

        catalog.delete("abc");
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM job WHERE id = 'abc'", Integer.class));
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM job_order WHERE job_id = 'abc'", Integer.class));
        jdbc.update("DELETE FROM strategy WHERE id = ?", strategyId);
    }

    @Test
    void overwritesPaperSnapshot() {
        PaperLauncher papers = new PaperLauncher(null, new JobRepository(jdbc), new JobOrderStore(jdbc),
                new FeeTemplateService(new FeeTemplateRepository(jdbc)), null, null, null);
        Job first = paper("p1", "1d", DecimalUtils.of(10000), DecimalUtils.ZERO, DecimalUtils.of(50),
                Collections.singletonList(
                        new Order(1L, QQQ, Side.BUY, DecimalUtils.of("436.78"), DecimalUtils.of("2.5"), NOW)),
                Collections.<Trade>emptyList());
        papers.savePaperSnapshot(first, Collections.singletonList(
                new Order(1L, QQQ, Side.BUY, DecimalUtils.of("436.78"), DecimalUtils.of("2.5"), NOW)),
                Collections.<Trade>emptyList());
        Job updated = paper("p1", "1h", DecimalUtils.of("9000.5"), DecimalUtils.of("2.5"), DecimalUtils.of(25),
                Collections.singletonList(
                        new Order(1L, QQQ, Side.BUY, DecimalUtils.of("436.78"), DecimalUtils.of("2.5"), NOW)),
                Collections.<Trade>emptyList());
        papers.savePaperSnapshot(updated, Collections.singletonList(
                new Order(1L, QQQ, Side.BUY, DecimalUtils.of("436.78"), DecimalUtils.of("2.5"), NOW)),
                Collections.<Trade>emptyList());
        Job other = paper("p2", "1d", DecimalUtils.of(8000), DecimalUtils.ONE, DecimalUtils.of(100),
                Collections.singletonList(
                        new Order(1L, QQQ, Side.SELL, DecimalUtils.of(440), DecimalUtils.ONE, NOW)),
                Collections.<Trade>emptyList());
        other.setInitialBalance(DecimalUtils.of(20000));
        other.setStrategyId("s2");
        papers.savePaperSnapshot(other, Collections.singletonList(
                new Order(1L, QQQ, Side.SELL, DecimalUtils.of(440), DecimalUtils.ONE, NOW)),
                Collections.<Trade>emptyList());
        assertNull(papers.loadPaper("p1").getEndedAt());
        papers.markPaperStopped("p1");
        papers.markPaperStopped("p2");

        Job session = papers.loadPaper("p1");
        session.setPositions(JobPositions.open(session.getOrders()));
        assertEquals(JobStatus.STOPPED, session.getStatus());
        assertNotNull(session.getEndedAt());
        assertEquals("s1", session.getStrategyId());
        assertEquals("1h", session.getPeriod());
        assertNotNull(papers.loadPaper("p2"));
        assertEquals("均线交叉", session.getStrategyName());
        assertTrue(DecimalUtils.eq(DecimalUtils.of("9000.5"), session.getBalance()));
        assertNull(session.getAddPct());
        assertEquals(Long.valueOf(NOW), session.getLastTimestamp());
        assertEquals(1, session.getOrders().size());
        assertEquals("BUY", session.getOrders().get(0).getSide());
        assertNull(session.getOrders().get(0).getBroker());
        assertNull(session.getOrders().get(0).getRefOrderId());
        assertEquals("PAPER", jdbc.queryForObject("SELECT type FROM job WHERE id = 'p1'", String.class));
        assertEquals("SELL", papers.loadPaper("p2").getOrders().get(0).getSide());
        assertEquals(1, session.getPositions().size());
        assertTrue(DecimalUtils.eq(DecimalUtils.of("2.5"), session.getPositions().get(0).getQuantity()));
    }

    private static Job paper(String id, String period, java.math.BigDecimal balance,
            java.math.BigDecimal quantity, java.math.BigDecimal addPct, java.util.List<Order> orders,
            java.util.List<Trade> trades) {
        Job session = new Job();
        session.setId(id);
        session.setStatus(JobStatus.RUNNING);
        session.setType(TradeMode.PAPER);
        session.setSymbol(QQQ.name());
        session.setStrategyId("s1");
        session.setPeriod(period);
        session.setPollSeconds(60L);
        session.setBalance(balance);
        session.setQuantity(quantity);
        session.setLastPrice(DecimalUtils.of("436.78"));
        session.setLastTimestamp(NOW);
        session.setStartedAt(NOW);
        session.setInitialBalance(DecimalUtils.of(10000));
        session.setFeeTemplateId("us-default");
        session.setFeeTemplateName("美股默认");
        session.setFeeMode("RATE");
        session.setFeeValue(DecimalUtils.of("0.001"));
        session.setAddPct(addPct);
        session.setOrderCount(orders == null ? 0 : orders.size());
        session.setTradeCount(trades == null ? 0 : trades.size());
        return session;
    }

    private static StrategyRun rsiRun(String strategyId, StrategyService strategies) {
        StrategyRun strategy = new StrategyRun();
        strategy.setSymbol("QQQ");
        strategy.setPeriod("1d");
        strategy.setStartDate("20240101");
        strategy.setEndDate("20240120");
        strategy.setStrategyId(strategyId);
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

    private void clean() {
        jdbc.update("DELETE FROM job_trade WHERE job_id IN ('abc','def','p1','p2')");
        jdbc.update("DELETE FROM job_order WHERE job_id IN ('abc','def','p1','p2')");
        jdbc.update("DELETE FROM job WHERE id IN ('abc','def','p1','p2')");
        jdbc.update("DELETE FROM strategy WHERE id IN ('s1','s2')");
    }
}
