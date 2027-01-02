package com.gantenx.nethuns.report;

import java.math.BigDecimal;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import com.gantenx.nethuns.market.MarketData;
import com.gantenx.nethuns.engine.executor.TradeMode;
import com.gantenx.nethuns.job.Job;
import com.gantenx.nethuns.job.JobDates;
import com.gantenx.nethuns.job.JobRepository;
import com.gantenx.nethuns.job.JobStatus;
import com.gantenx.nethuns.strategy.CompiledStrategy;
import com.gantenx.nethuns.strategy.StrategyRun;
import com.gantenx.nethuns.strategy.ReportParams;
import com.gantenx.nethuns.strategy.StrategyCompiler;
import com.gantenx.nethuns.commons.enums.Period;
import com.gantenx.nethuns.commons.enums.Side;
import com.gantenx.nethuns.commons.enums.Symbol;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.commons.utils.DateUtils;
import com.gantenx.nethuns.commons.utils.DecimalUtils;
import com.gantenx.nethuns.engine.config.ExecutorConfig;
import com.gantenx.nethuns.engine.export.ReportPayloadBuilder;
import com.gantenx.nethuns.engine.model.Order;
import com.gantenx.nethuns.engine.model.ReportOrder;
import com.gantenx.nethuns.engine.model.Summary;
import com.gantenx.nethuns.engine.model.TradeRecord;
import com.gantenx.nethuns.fee.FeeTemplate;
import com.gantenx.nethuns.fee.FeeTemplateService;
import com.gantenx.nethuns.strategy.StrategyService;
import com.gantenx.nethuns.symbol.SymbolCatalog;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
public class ReportCatalog {

    private final ReportRepository repository;
    private final MarketData marketData;
    private final JobRepository jobs;
    private final StrategyService strategies;
    private final FeeTemplateService fees;
    private final SymbolCatalog symbols;

    public ReportCatalog(ReportRepository repository, MarketData marketData, JobRepository jobs,
            StrategyService strategies, FeeTemplateService fees, SymbolCatalog symbols) {
        this.repository = repository;
        this.marketData = marketData;
        this.jobs = jobs;
        this.strategies = strategies;
        this.fees = fees;
        this.symbols = symbols;
    }

    public String save(String reportId, StrategyRun request, Period period, CompiledStrategy compiled,
            TradeRecord record, Map<Long, Candle> klineMap) {
        if (reportId == null || reportId.trim().isEmpty()) {
            throw new IllegalArgumentException("report id is required");
        }
        if (klineMap == null || klineMap.isEmpty()) {
            throw new IllegalStateException("no kline data to save");
        }
        ensureRequest(reportId, request);
        List<Long> timestamps = new ArrayList<Long>(klineMap.keySet());
        Collections.sort(timestamps);
        Symbol symbol = symbols.requireMarketSymbol(request.getSymbol());
        Summary summary = ReportPayloadBuilder.buildSummary(symbol, klineMap, timestamps, record);
        long now = System.currentTimeMillis();
        ReportSummary row = new ReportSummary();
        row.setId(reportId);
        row.setSymbol(request.getSymbol());
        row.setStrategy(compiled.getName());
        row.setStrategyId(request.getStrategyId());
        row.setPeriod(period.getDesc());
        row.setStartDate(DateUtils.getDate(timestamps.get(0)));
        row.setEndDate(DateUtils.getDate(timestamps.get(timestamps.size() - 1)));
        row.setInitialBalance(summary.getInitialBalance());
        row.setFinalBalance(summary.getFinalBalance());
        row.setReturnPct(summary.getReturnPct());
        row.setBuyHoldReturnPct(summary.getBuyHoldReturnPct());
        row.setTradeCount(summary.getTradeCount());
        row.setOrderCount(summary.getOrderCount());
        row.setFees(summary.getFees());
        row.setWinCount(summary.getWinCount());
        row.setLossCount(summary.getLossCount());
        row.setWinRate(summary.getWinRate());
        row.setMaxDrawdownPct(summary.getMaxDrawdownPct());
        row.setExportedAt(exportedAt(now));
        row.setModifiedAt(now);
        applyResults(reportId, row);
        repository.save(row, ReportPayloadBuilder.orderRows(record), ReportPayloadBuilder.tradeRows(record));
        return reportId;
    }

    public List<ReportSummary> list() {
        return repository.list();
    }

    public Report load(String id) {
        requireId(id);
        ReportSummary stored = repository.find(id);
        if (stored == null) {
            throw new ReportNotFoundException("report not found");
        }
        Report payload = repository.load(id);
        payload.setStrategyId(stored.getStrategyId());
        if (payload.getStrategy() == null) {
            payload.setStrategy(stored.getStrategy());
        }
        if (payload.getPeriod() == null) {
            payload.setPeriod(stored.getPeriod());
        }
        payload.setStatus("SUCCEEDED");
        payload.setTitle("Nethuns 回测报告");
        attachChart(stored, payload);
        return payload;
    }

    public synchronized void delete(String id) {
        requireId(id);
        if (repository.find(id) == null) {
            throw new ReportNotFoundException("report not found");
        }
        repository.delete(id);
    }

    private void attachChart(ReportSummary stored, Report payload) {
        Job job = jobs.find(stored.getId(), TradeMode.BACKTEST);
        StrategyRun request = requestFrom(stored, job);
        payload.setParams(paramsOf(request));
        try {
            Map<Long, Candle> klineMap = loadKlines(stored);
            if (klineMap == null || klineMap.isEmpty() || !request.hasRuleSpec()) {
                return;
            }
            ExecutorConfig config = ExecutorConfig.defaultConfig();
            StrategyCompiler.applyRiskAndSize(request, config);
            CompiledStrategy compiled = StrategyCompiler.compile(request, klineMap, config);
            payload.setCandles(ReportPayloadBuilder.candleRows(klineMap));
            payload.setIndicators(ReportPayloadBuilder.indicatorRows(compiled.getChartIndicators()));
            BigDecimal initial = stored.getInitialBalance() == null ? DecimalUtils.ZERO : stored.getInitialBalance();
            List<Order> orders = ordersFrom(stored.getSymbol(), payload.getOrders());
            payload.setEquity(ReportPayloadBuilder.equityRows(symbols.requireMarketSymbol(stored.getSymbol()), klineMap,
                    orders, initial));
            payload.setBuyHoldEquity(ReportPayloadBuilder.buyHoldEquityRows(klineMap, initial));
            payload.setParams(reportParams(request, compiled));
        } catch (RuntimeException e) {
            log.warn("Live chart data unavailable for report {}", stored.getId(), e);
        }
    }

    private Map<Long, Candle> loadKlines(ReportSummary stored) {
        if (stored.getSymbol() == null || stored.getPeriod() == null || stored.getStartDate() == null
                || stored.getEndDate() == null) {
            return Collections.emptyMap();
        }
        Symbol symbol = symbols.requireMarketSymbol(stored.getSymbol());
        Period period = Period.fromDesc(stored.getPeriod());
        return marketData.getKLineMap(symbol, period, JobDates.parseDate(stored.getStartDate()),
                JobDates.parseDate(stored.getEndDate()));
    }

    private void ensureRequest(String id, StrategyRun request) {
        Job existing = jobs.find(id, TradeMode.BACKTEST);
        if (existing == null) {
            Job job = new Job();
            job.setId(id);
            job.setType(TradeMode.BACKTEST);
            job.setStatus(JobStatus.SUCCEEDED);
            fillRun(job, request);
            long now = System.currentTimeMillis();
            job.setCreatedAt(now);
            job.setUpdatedAt(now);
            jobs.insert(job);
            return;
        }
        Job job = new Job();
        fillRun(job, request);
        jobs.updateBacktestJob(id, job);
    }

    private void applyResults(String id, ReportSummary summary) {
        Job job = new Job();
        job.setStrategyId(summary.getStrategyId());
        job.setPeriod(summary.getPeriod());
        job.setStartDate(summary.getStartDate());
        job.setEndDate(summary.getEndDate());
        job.setInitialBalance(summary.getInitialBalance());
        job.setFinalBalance(summary.getFinalBalance());
        job.setReturnPct(summary.getReturnPct());
        job.setBuyHoldReturnPct(summary.getBuyHoldReturnPct());
        job.setFees(summary.getFees());
        job.setTradeCount(summary.getTradeCount());
        job.setOrderCount(summary.getOrderCount());
        job.setWinCount(summary.getWinCount());
        job.setLossCount(summary.getLossCount());
        job.setWinRate(summary.getWinRate());
        job.setMaxDrawdownPct(summary.getMaxDrawdownPct());
        job.setUpdatedAt(summary.getModifiedAt());
        jobs.applyBacktestResults(id, job);
    }

    private static void fillRun(Job job, StrategyRun request) {
        if (job == null || request == null) {
            return;
        }
        job.setType(TradeMode.BACKTEST);
        job.setSymbol(request.getSymbol());
        job.setStrategyId(request.getStrategyId());
        job.setStrategy(request.getStrategyName() == null ? request.getStrategy() : request.getStrategyName());
        job.setPeriod(request.getPeriod());
        job.setStartDate(request.getStartDate());
        job.setEndDate(request.getEndDate());
        job.setInitialBalance(request.getInitialBalance());
        job.setFeeTemplateId(request.getFeeTemplateId());
    }

    private StrategyRun requestFrom(ReportSummary stored, Job job) {
        StrategyRun request = new StrategyRun();
        if (stored.getStrategyId() != null) {
            request.setStrategyId(stored.getStrategyId());
            try {
                strategies.applyTo(request);
            } catch (RuntimeException ignored) {
                // Strategy may have been deleted after the run.
            }
        }
        if (stored.getSymbol() != null) {
            request.setSymbol(stored.getSymbol());
        }
        if (stored.getPeriod() != null) {
            request.setPeriod(stored.getPeriod());
        }
        if (stored.getStartDate() != null) {
            request.setStartDate(stored.getStartDate());
        }
        if (stored.getEndDate() != null) {
            request.setEndDate(stored.getEndDate());
        }
        if (stored.getStrategy() != null) {
            request.setStrategy(stored.getStrategy());
            request.setStrategyName(stored.getStrategy());
        }
        if (stored.getInitialBalance() != null) {
            request.setInitialBalance(stored.getInitialBalance());
        }
        String feeTemplateId = job == null ? null : job.getFeeTemplateId();
        if (feeTemplateId != null && !feeTemplateId.trim().isEmpty()) {
            try {
                FeeTemplate template = fees.get(feeTemplateId);
                request.setFeeTemplateId(template.getId());
                request.setFeeTemplateName(template.getName());
                request.setFeeMode(template.getFeeMode());
                request.setFeeValue(template.getFeeValue());
            } catch (RuntimeException ignored) {
                request.setFeeTemplateId(feeTemplateId);
            }
        }
        return request;
    }

    private static ReportParams paramsOf(StrategyRun request) {
        return reportParams(request, null);
    }

    static ReportParams reportParams(StrategyRun request, CompiledStrategy compiled) {
        ReportParams params = compiled == null || compiled.getParams() == null ? new ReportParams()
                : compiled.getParams();
        if (request == null) {
            return params;
        }
        if (request.getStrategyId() != null && !request.getStrategyId().trim().isEmpty()) {
            params.setStrategyId(request.getStrategyId());
        }
        if (request.getStrategyName() != null && !request.getStrategyName().trim().isEmpty()) {
            params.setStrategyName(request.getStrategyName());
        }
        if (request.getInitialBalance() != null) {
            params.setInitialBalance(request.getInitialBalance());
        }
        if (request.getFeeTemplateId() != null) {
            params.setFeeTemplateId(request.getFeeTemplateId());
        }
        if (request.getFeeTemplateName() != null) {
            params.setFeeTemplateName(request.getFeeTemplateName());
        }
        if (request.getFeeMode() != null) {
            params.setFeeMode(request.getFeeMode());
        }
        if (request.getFeeValue() != null) {
            params.setFeeValue(request.getFeeValue());
        }
        if (params.getRsiPeriod() == null) {
            params.setRsiPeriod(request.getRsiPeriod());
        }
        if (params.getRsiBuy() == null) {
            params.setRsiBuy(request.getRsiBuy());
        }
        if (params.getRsiSell() == null) {
            params.setRsiSell(request.getRsiSell());
        }
        if (params.getIndicators() == null) {
            params.setIndicators(request.getIndicators());
        }
        if (params.getEntry() == null) {
            params.setEntry(request.getEntry());
        }
        if (params.getExit() == null) {
            params.setExit(request.getExit());
        }
        if (params.getBuyPct() == null) {
            params.setBuyPct(request.getBuyPct());
        }
        if (params.getAddPct() == null) {
            params.setAddPct(request.getAddPct());
        }
        if (params.getSellPct() == null) {
            params.setSellPct(request.getSellPct());
        }
        if (params.getMaxPositionPct() == null) {
            params.setMaxPositionPct(request.getMaxPositionPct());
        }
        if (params.getStopLossPct() == null) {
            params.setStopLossPct(request.getStopLossPct());
        }
        if (params.getTakeProfitPct() == null) {
            params.setTakeProfitPct(request.getTakeProfitPct());
        }
        if (params.getTrailStopPct() == null) {
            params.setTrailStopPct(request.getTrailStopPct());
        }
        return params;
    }

    private List<Order> ordersFrom(String symbolName, List<ReportOrder> rows) {
        List<Order> orders = new ArrayList<Order>();
        if (rows == null || symbolName == null) {
            return orders;
        }
        Symbol symbol = symbols.requireMarketSymbol(symbolName);
        long orderId = 1L;
        for (ReportOrder row : rows) {
            if (row.getSide() == null) {
                continue;
            }
            Order order = new Order(orderId++, symbol, Side.valueOf(row.getSide()), row.getPrice(), row.getQuantity(),
                    row.getT());
            order.setFee(row.getFee());
            orders.add(order);
        }
        return orders;
    }

    private static void requireId(String id) {
        if (id == null || id.trim().isEmpty()) {
            throw new IllegalArgumentException("report id is empty");
        }
    }

    private static String exportedAt(long timestamp) {
        return DateUtils.getDateTimeForExport(timestamp, ZoneOffset.ofHours(8)).replace('/', ' ');
    }
}
