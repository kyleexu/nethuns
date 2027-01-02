package com.gantenx.nethuns.backtest;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import javax.annotation.PreDestroy;
import org.springframework.stereotype.Service;
import com.gantenx.nethuns.market.MarketData;
import com.gantenx.nethuns.commons.enums.Period;
import com.gantenx.nethuns.commons.enums.Symbol;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.commons.utils.DateUtils;
import com.gantenx.nethuns.commons.utils.DecimalUtils;
import com.gantenx.nethuns.engine.config.ExecutorConfig;
import com.gantenx.nethuns.engine.config.FeeMode;
import com.gantenx.nethuns.engine.config.TradingConfig;
import com.gantenx.nethuns.engine.executor.BrokerKind;
import com.gantenx.nethuns.engine.executor.TradeEvent;
import com.gantenx.nethuns.engine.executor.TradeEventProxy;
import com.gantenx.nethuns.engine.executor.TradeMode;
import com.gantenx.nethuns.engine.executor.TradeNew;
import com.gantenx.nethuns.engine.executor.TradeRuntime;
import com.gantenx.nethuns.engine.model.TradeRecord;
import com.gantenx.nethuns.fee.FeeTemplate;
import com.gantenx.nethuns.fee.FeeTemplateService;
import com.gantenx.nethuns.report.ReportCatalog;
import com.gantenx.nethuns.strategy.StrategyService;
import com.gantenx.nethuns.symbol.ListedSymbol;
import com.gantenx.nethuns.symbol.SymbolCatalog;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
public class BacktestService {

    private final MarketData marketData;
    private final BacktestJobRepository jobs;
    private final ReportCatalog reports;
    private final StrategyService strategies;
    private final SymbolCatalog symbols;
    private final FeeTemplateService fees;
    private final TradeEventProxy proxy;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    public BacktestService(MarketData marketData, BacktestJobRepository jobs, ReportCatalog reports,
            StrategyService strategies, SymbolCatalog symbols, FeeTemplateService fees, TradeEventProxy proxy) {
        this.marketData = marketData;
        this.jobs = jobs;
        this.reports = reports;
        this.strategies = strategies;
        this.symbols = symbols;
        this.fees = fees;
        this.proxy = proxy;
    }

    public BacktestJob submit(BacktestRequest request) {
        if (request == null) {
            request = new BacktestRequest();
        }
        if (request.getStrategyId() == null || request.getStrategyId().trim().isEmpty()) {
            throw new IllegalArgumentException("strategyId is required");
        }
        strategies.applyTo(request);
        BacktestRequest normalized = normalize(request);
        BacktestJob job = new BacktestJob();
        job.setId(UUID.randomUUID().toString().replace("-", "").substring(0, 16));
        job.setStatus("QUEUED");
        BacktestJobRepository.fillRun(job, normalized);
        long now = System.currentTimeMillis();
        job.setCreatedAt(now);
        job.setUpdatedAt(now);
        jobs.insert(job);
        executor.submit(new Runnable() {
            @Override
            public void run() {
                execute(job.getId(), normalized);
            }
        });
        return job;
    }

    public BacktestJob get(String id) {
        BacktestJob job = jobs.find(id);
        if (job == null) {
            throw new com.gantenx.nethuns.report.ReportNotFoundException("backtest job not found");
        }
        return job;
    }

    void execute(String jobId, BacktestRequest request) {
        BacktestJob job = jobs.find(jobId);
        if (job == null) {
            return;
        }
        mark(job, "RUNNING", null);
        try {
            run(jobId, request);
            job.setStatus("SUCCEEDED");
            job.setError(null);
        } catch (Exception e) {
            log.error("Backtest job {} failed", jobId, e);
            releaseIfCreated(jobId);
            job.setStatus("FAILED");
            job.setError(e.getMessage());
        }
        job.setUpdatedAt(System.currentTimeMillis());
        jobs.updateStatus(job);
    }

    private void run(String jobId, BacktestRequest request) {
        Symbol symbol = symbols.requireMarketSymbol(request.getSymbol());
        Period period = symbols.requirePeriod(request.getSymbol(), request.getPeriod());
        Map<Long, Candle> klineMap = loadKlines(symbol, period, request);
        ExecutorConfig config = ExecutorConfig.defaultConfig();
        StrategyCompiler.applyRiskAndSize(request, config);
        CompiledStrategy compiled = StrategyCompiler.compile(request, klineMap, config);
        createTask(jobId, symbol, period, tradingConfig(request), compiled, config);
        TradeRuntime runtime = proxy.runtime(jobId);
        feedBars(jobId, runtime, klineMap);
        proxy.onEvent(TradeEvent.stop(jobId));
        TradeRecord tradeRecord = runtime.getTradeRecord();
        proxy.release(jobId);
        reports.save(jobId, request, period, compiled, tradeRecord, klineMap);
    }

    private Map<Long, Candle> loadKlines(Symbol symbol, Period period, BacktestRequest request) {
        Map<Long, Candle> klineMap = marketData.getKLineMap(symbol, period, parseDate(request.getStartDate()),
                parseDate(request.getEndDate()));
        if (klineMap == null || klineMap.isEmpty()) {
            throw new IllegalStateException("no kline data for " + symbol);
        }
        return klineMap;
    }

    private void createTask(String jobId, Symbol symbol, Period period, TradingConfig trading,
            CompiledStrategy compiled, ExecutorConfig config) {
        proxy.onEvent(TradeEvent.create(new TradeNew(jobId, TradeMode.BACKTEST, symbol, period, trading,
                compiled.getStrategy(), config, BrokerKind.MOCK)));
    }

    private void feedBars(String jobId, TradeRuntime runtime, Map<Long, Candle> klineMap) {
        List<Long> timestamps = new ArrayList<Long>(klineMap.keySet());
        timestamps.sort(Long::compareTo);
        for (Long timestamp : timestamps) {
            if (runtime.isStopped()) {
                break;
            }
            proxy.onEvent(TradeEvent.bar(jobId, klineMap.get(timestamp)));
        }
    }

    private void releaseIfCreated(String jobId) {
        if (proxy.created(jobId)) {
            proxy.release(jobId);
        }
    }

    private void mark(BacktestJob job, String status, String error) {
        job.setStatus(status);
        job.setError(error);
        job.setUpdatedAt(System.currentTimeMillis());
        jobs.updateStatus(job);
    }

    private BacktestRequest normalize(BacktestRequest request) {
        if (request == null) {
            request = new BacktestRequest();
        }
        if (request.getSymbol() == null || request.getSymbol().trim().isEmpty()) {
            request.setSymbol(firstListedSymbol());
        }
        if (request.getStartDate() == null || request.getStartDate().trim().isEmpty()) {
            request.setStartDate("20240101");
        }
        if (request.getEndDate() == null || request.getEndDate().trim().isEmpty()) {
            request.setEndDate("20241001");
        }
        if (request.getPeriod() == null || request.getPeriod().trim().isEmpty()) {
            request.setPeriod("1d");
        }
        if (!request.hasRuleSpec()) {
            throw new IllegalArgumentException("strategyId is required");
        }
        request.setStrategy(strategyLabel(request));
        ListedSymbol listed = symbols.require(request.getSymbol());
        request.setSymbol(listed.getSymbol());
        symbols.requirePeriod(request.getSymbol(), request.getPeriod());
        request.setPeriod(Period.fromDesc(request.getPeriod()).getDesc());
        parseDate(request.getStartDate());
        parseDate(request.getEndDate());
        if (request.getInitialBalance() == null) {
            request.setInitialBalance(FeeTemplateService.DEFAULT_INITIAL_BALANCE);
        } else if (DecimalUtils.le(request.getInitialBalance(), DecimalUtils.ZERO)) {
            throw new IllegalArgumentException("initialBalance must be positive");
        }
        FeeTemplate template = fees.resolve(listed, request.getFeeTemplateId());
        request.setFeeTemplateId(template.getId());
        request.setFeeTemplateName(template.getName());
        request.setFeeMode(FeeMode.from(template.getFeeMode()).name());
        request.setFeeValue(template.getFeeValue());
        fees.tradingConfig(request.getInitialBalance(), request.getFeeMode(), request.getFeeValue());
        return request;
    }

    private String firstListedSymbol() {
        List<ListedSymbol> listed = symbols.listEnabled();
        if (listed.isEmpty()) {
            throw new IllegalArgumentException("symbol is required");
        }
        return listed.get(0).getSymbol();
    }

    private TradingConfig tradingConfig(BacktestRequest request) {
        BigDecimal balance = request.getInitialBalance() == null ? FeeTemplateService.DEFAULT_INITIAL_BALANCE
                : request.getInitialBalance();
        return new TradingConfig(balance, FeeMode.from(request.getFeeMode()),
                request.getFeeValue() == null ? DecimalUtils.of("0.001") : request.getFeeValue(), DecimalUtils.EPSILON);
    }

    private static String strategyLabel(BacktestRequest request) {
        if (request.getStrategyName() != null && !request.getStrategyName().trim().isEmpty()) {
            return request.getStrategyName().trim();
        }
        return request.hasRuleSpec() ? "RULES" : "RSI";
    }

    public static long parseDate(String raw) {
        if (raw == null) {
            throw new IllegalArgumentException("date is required");
        }
        String value = raw.trim().replace("-", "");
        if (value.length() != 8) {
            throw new IllegalArgumentException("date must be yyyyMMdd or yyyy-MM-dd");
        }
        return DateUtils.getTimestamp(value);
    }

    @PreDestroy
    public void shutdown() {
        executor.shutdownNow();
    }
}
