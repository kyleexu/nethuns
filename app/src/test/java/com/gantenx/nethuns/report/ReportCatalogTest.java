package com.gantenx.nethuns.report;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.sql.DataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.jdbc.core.JdbcTemplate;
import com.gantenx.nethuns.MarketData;
import com.gantenx.nethuns.QuoteSnapshot;
import com.gantenx.nethuns.backtest.BacktestRequest;
import com.gantenx.nethuns.backtest.CompiledStrategy;
import com.gantenx.nethuns.backtest.StrategyCompiler;
import com.gantenx.nethuns.commons.enums.Period;
import com.gantenx.nethuns.commons.enums.Symbol;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.commons.utils.DateUtils;
import com.gantenx.nethuns.commons.utils.DecimalUtils;
import com.gantenx.nethuns.config.DatabaseConfig;
import com.gantenx.nethuns.config.ReportProperties;
import com.gantenx.nethuns.engine.config.ExecutorConfig;
import com.gantenx.nethuns.engine.executor.TradeExecutor;
import com.gantenx.nethuns.execution.BrokerFactory;

class ReportCatalogTest {

    @TempDir
    Path tempDir;

    private DataSource dataSource;
    private JdbcTemplate jdbc;
    private JdbcReportRepository repository;
    private ReportCatalog catalog;
    private Map<Long, Candle> klines;

    @BeforeEach
    void open() throws Exception {
        ReportProperties properties = new ReportProperties();
        properties.setDbPath(tempDir.resolve("nethuns.db").toString());
        dataSource = new DatabaseConfig().dataSource(properties);
        jdbc = new JdbcTemplate(dataSource);
        repository = new JdbcReportRepository(jdbc);
        klines = sampleKlines();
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
        });
    }

    @AfterEach
    void close() throws Exception {
        jdbc.update("DELETE FROM backtest_trade");
        jdbc.update("DELETE FROM backtest_order");
        jdbc.update("DELETE FROM report");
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
        assertEquals(6, payload.getParams().getRsiPeriod().intValue());
        assertTrue(payload.getCandles().size() > 0);
        assertTrue(payload.getIndicators().size() > 0);
        assertTrue(payload.getEquity().size() > 0);
        assertEquals("job1", reports.get(0).getId());
        assertTrue(reports.get(0).getParamsJson() != null && reports.get(0).getParamsJson().contains("QQQUSD"));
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

    private static BacktestRequest rsiRequest() {
        BacktestRequest request = new BacktestRequest();
        request.setSymbol("QQQUSD");
        request.setPeriod("1d");
        request.setStartDate("20240101");
        request.setEndDate("20240120");
        request.setStrategy("RSI");
        request.setRsiPeriod(6);
        request.setRsiBuy(DecimalUtils.of(30));
        request.setRsiSell(DecimalUtils.of(70));
        request.setInitialBalance(DecimalUtils.of(10000));
        request.setFeeMode("RATE");
        request.setFeeValue(DecimalUtils.of("0.001"));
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
