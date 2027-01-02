package com.gantenx.nethuns.report;

import com.gantenx.nethuns.model.report.Report;
import com.gantenx.nethuns.model.report.ReportSummary;
import java.math.BigDecimal;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import com.gantenx.nethuns.job.JobDates;
import org.springframework.stereotype.Service;
import com.gantenx.nethuns.market.MarketData;
import com.gantenx.nethuns.commons.enums.TradeMode;
import com.gantenx.nethuns.model.job.Job;
import com.gantenx.nethuns.commons.enums.JobStatus;
import com.gantenx.nethuns.persistence.JobRepository;
import com.gantenx.nethuns.engine.model.ReportTrade;
import com.gantenx.nethuns.job.JobOrderStore;
import static com.gantenx.nethuns.model.converter.JobConverter.toJob;
import static com.gantenx.nethuns.model.converter.JobConverter.toJobs;
import static com.gantenx.nethuns.model.converter.JobConverter.toRow;
import com.gantenx.nethuns.strategy.model.CompiledStrategy;
import com.gantenx.nethuns.strategy.model.StrategyRun;
import com.gantenx.nethuns.strategy.model.ReportParams;
import com.gantenx.nethuns.strategy.service.StrategyCompiler;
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
import com.gantenx.nethuns.model.fee.FeeTemplate;
import com.gantenx.nethuns.fee.FeeTemplateService;
import com.gantenx.nethuns.strategy.service.StrategyService;
import com.gantenx.nethuns.symbol.SymbolCatalog;
import lombok.extern.slf4j.Slf4j;
import com.gantenx.nethuns.commons.ReportNotFoundException;

@Slf4j
@Service
public class ReportCatalog {

    private final MarketData marketData;
    private final JobRepository jobs;
    private final JobOrderStore orders;
    private final StrategyService strategies;
    private final FeeTemplateService fees;
    private final SymbolCatalog symbols;

    public ReportCatalog(MarketData marketData, JobRepository jobs, JobOrderStore orders, StrategyService strategies,
            FeeTemplateService fees, SymbolCatalog symbols) {
        this.marketData = marketData;
        this.jobs = jobs;
        this.orders = orders;
        this.strategies = strategies;
        this.fees = fees;
        this.symbols = symbols;
    }

    public String save(String reportId, StrategyRun strategy, Period period, String strategyName,
            TradeRecord record, Map<Long, Candle> klineMap) {
        if (reportId == null || reportId.trim().isEmpty()) {
            throw new IllegalArgumentException("report id is required");
        }
        if (klineMap == null || klineMap.isEmpty()) {
            throw new IllegalStateException("no kline data to save");
        }
        ensureStrategy(reportId, strategy);
        List<Long> timestamps = new ArrayList<Long>(klineMap.keySet());
        Collections.sort(timestamps);
        Symbol symbol = symbols.requireMarketSymbol(strategy.getSymbol());
        Summary summary = ReportPayloadBuilder.buildSummary(symbol, klineMap, timestamps, record);
        long now = System.currentTimeMillis();
        ReportSummary row = new ReportSummary();
        row.setId(reportId);
        row.setSymbol(strategy.getSymbol());
        row.setStrategy(strategyName);
        row.setStrategyId(strategy.getStrategyId());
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
        saveReport(row, ReportPayloadBuilder.orderRows(record), ReportPayloadBuilder.tradeRows(record));
        return reportId;
    }

    public List<ReportSummary> list() {
        List<ReportSummary> rows = new ArrayList<ReportSummary>();
        for (Job job : toJobs(jobs.listSucceededBacktests())) {
            rows.add(toSummary(job));
        }
        return rows;
    }

    public Report load(String id) {
        requireId(id);
        ReportSummary stored = findReport(id);
        if (stored == null) {
            throw new ReportNotFoundException("report not found");
        }
        Report payload = loadReport(id);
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
        if (findReport(id) == null) {
            throw new ReportNotFoundException("report not found");
        }
        orders.delete(id);
        jobs.delete(id, TradeMode.BACKTEST.name());
    }

    private void saveReport(ReportSummary summary, List<ReportOrder> reportOrders, List<ReportTrade> trades) {
        long now = summary.getModifiedAt() > 0 ? summary.getModifiedAt() : System.currentTimeMillis();
        Job job = new Job();
        job.setId(summary.getId());
        job.setStatus(JobStatus.SUCCEEDED);
        job.setSymbol(summary.getSymbol());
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
        job.setCreatedAt(now);
        job.setUpdatedAt(now);
        jobs.saveReport(toRow(job));
        orders.replaceReportOrders(summary.getId(), reportOrders);
        orders.replaceTrades(summary.getId(), trades);
    }

    private ReportSummary findReport(String id) {
        Job job = toJob(jobs.findSucceededBacktest(id));
        return job == null ? null : toSummary(job);
    }

    private Report loadReport(String id) {
        ReportSummary summary = findReport(id);
        if (summary == null) {
            throw new ReportNotFoundException("report not found");
        }
        Report payload = new Report();
        payload.setId(summary.getId());
        payload.setSymbol(summary.getSymbol());
        payload.setStrategy(summary.getStrategy());
        payload.setStrategyId(summary.getStrategyId());
        payload.setPeriod(summary.getPeriod());
        payload.setStartDate(summary.getStartDate());
        payload.setEndDate(summary.getEndDate());
        payload.setSummary(statsOf(summary));
        payload.setOrders(orders.loadReportOrders(id));
        payload.setTrades(orders.loadTrades(id, false));
        return payload;
    }

    private static ReportSummary toSummary(Job job) {
        ReportSummary summary = new ReportSummary();
        summary.setId(job.getId());
        summary.setSymbol(job.getSymbol());
        summary.setStrategy(job.getStrategy());
        summary.setStrategyId(job.getStrategyId());
        summary.setPeriod(job.getPeriod());
        summary.setStartDate(job.getStartDate());
        summary.setEndDate(job.getEndDate());
        summary.setInitialBalance(job.getInitialBalance());
        summary.setFinalBalance(job.getFinalBalance());
        summary.setReturnPct(job.getReturnPct());
        summary.setBuyHoldReturnPct(job.getBuyHoldReturnPct());
        summary.setTradeCount(job.getTradeCount());
        summary.setOrderCount(job.getOrderCount());
        summary.setModifiedAt(job.getUpdatedAt());
        summary.setFees(job.getFees());
        summary.setWinCount(job.getWinCount());
        summary.setLossCount(job.getLossCount());
        summary.setWinRate(job.getWinRate());
        summary.setMaxDrawdownPct(job.getMaxDrawdownPct());
        return summary;
    }

    private static Summary statsOf(ReportSummary summary) {
        Summary stats = new Summary();
        stats.setInitialBalance(summary.getInitialBalance());
        stats.setFinalBalance(summary.getFinalBalance());
        stats.setReturnPct(summary.getReturnPct());
        stats.setBuyHoldReturnPct(summary.getBuyHoldReturnPct());
        stats.setTradeCount(summary.getTradeCount() == null ? 0 : summary.getTradeCount());
        stats.setOrderCount(summary.getOrderCount() == null ? 0 : summary.getOrderCount());
        stats.setFees(summary.getFees());
        stats.setWinCount(summary.getWinCount() == null ? 0 : summary.getWinCount());
        stats.setLossCount(summary.getLossCount() == null ? 0 : summary.getLossCount());
        stats.setWinRate(summary.getWinRate());
        stats.setMaxDrawdownPct(summary.getMaxDrawdownPct());
        return stats;
    }

    private void attachChart(ReportSummary summary, Report payload) {
        Job job = toJob(jobs.find(summary.getId(), TradeMode.BACKTEST.name()));
        StrategyRun strategy = strategyFrom(summary, job);
        payload.setParams(paramsOf(strategy));
        try {
            Map<Long, Candle> klineMap = loadKlines(summary);
            if (klineMap == null || klineMap.isEmpty() || !strategy.hasRuleSpec()) {
                return;
            }
            ExecutorConfig config = ExecutorConfig.defaultConfig();
            StrategyCompiler.applyRiskAndSize(strategy, config);
            CompiledStrategy chartStrategy = StrategyCompiler.compile(strategy, klineMap, config);
            payload.setCandles(ReportPayloadBuilder.candleRows(klineMap));
            payload.setIndicators(ReportPayloadBuilder.indicatorRows(chartStrategy.getChartIndicators()));
            BigDecimal initial = summary.getInitialBalance() == null ? DecimalUtils.ZERO : summary.getInitialBalance();
            List<Order> orders = ordersFrom(summary.getSymbol(), payload.getOrders());
            payload.setEquity(ReportPayloadBuilder.equityRows(symbols.requireMarketSymbol(summary.getSymbol()), klineMap,
                    orders, initial));
            payload.setBuyHoldEquity(ReportPayloadBuilder.buyHoldEquityRows(klineMap, initial));
            payload.setParams(reportParams(strategy, chartStrategy.getParams()));
        } catch (RuntimeException e) {
            log.warn("Live chart data unavailable for report {}", summary.getId(), e);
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

    private void ensureStrategy(String id, StrategyRun strategy) {
        Job job = toJob(jobs.find(id, TradeMode.BACKTEST.name()));
        if (job == null) {
            insertBacktest(id, strategy);
            return;
        }
        job = new Job();
        fillRun(job, strategy);
        jobs.updateBacktest(id, toRow(job));
    }

    private void insertBacktest(String id, StrategyRun strategy) {
        Job job = new Job();
        job.setId(id);
        job.setType(TradeMode.BACKTEST);
        job.setStatus(JobStatus.SUCCEEDED);
        fillRun(job, strategy);
        long now = System.currentTimeMillis();
        job.setCreatedAt(now);
        job.setUpdatedAt(now);
        jobs.insert(toRow(job));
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
        jobs.applyBacktestResults(id, toRow(job));
    }

    private static void fillRun(Job job, StrategyRun strategy) {
        if (job == null || strategy == null) {
            return;
        }
        job.setType(TradeMode.BACKTEST);
        job.setSymbol(strategy.getSymbol());
        job.setStrategyId(strategy.getStrategyId());
        job.setStrategy(strategy.getStrategyName() == null ? strategy.getStrategy() : strategy.getStrategyName());
        job.setPeriod(strategy.getPeriod());
        job.setStartDate(strategy.getStartDate());
        job.setEndDate(strategy.getEndDate());
        job.setInitialBalance(strategy.getInitialBalance());
        job.setFeeTemplateId(strategy.getFeeTemplateId());
    }

    private StrategyRun strategyFrom(ReportSummary stored, Job job) {
        StrategyRun strategy = new StrategyRun();
        if (stored.getStrategyId() != null) {
            strategy.setStrategyId(stored.getStrategyId());
            try {
                strategies.applyTo(strategy);
            } catch (RuntimeException ignored) {
                // Strategy may have been deleted after the run.
            }
        }
        if (stored.getSymbol() != null) {
            strategy.setSymbol(stored.getSymbol());
        }
        if (stored.getPeriod() != null) {
            strategy.setPeriod(stored.getPeriod());
        }
        if (stored.getStartDate() != null) {
            strategy.setStartDate(stored.getStartDate());
        }
        if (stored.getEndDate() != null) {
            strategy.setEndDate(stored.getEndDate());
        }
        if (stored.getStrategy() != null) {
            strategy.setStrategy(stored.getStrategy());
            strategy.setStrategyName(stored.getStrategy());
        }
        if (stored.getInitialBalance() != null) {
            strategy.setInitialBalance(stored.getInitialBalance());
        }
        String feeTemplateId = job == null ? null : job.getFeeTemplateId();
        if (feeTemplateId != null && !feeTemplateId.trim().isEmpty()) {
            try {
                FeeTemplate template = fees.get(feeTemplateId);
                strategy.setFeeTemplateId(template.getId());
                strategy.setFeeTemplateName(template.getName());
                strategy.setFeeMode(template.getFeeMode());
                strategy.setFeeValue(template.getFeeValue());
            } catch (RuntimeException ignored) {
                strategy.setFeeTemplateId(feeTemplateId);
            }
        }
        return strategy;
    }

    private static ReportParams paramsOf(StrategyRun strategy) {
        return reportParams(strategy, null);
    }

    static ReportParams reportParams(StrategyRun strategy, ReportParams params) {
        params = params == null ? new ReportParams() : params;
        if (strategy == null) {
            return params;
        }
        if (strategy.getStrategyId() != null && !strategy.getStrategyId().trim().isEmpty()) {
            params.setStrategyId(strategy.getStrategyId());
        }
        if (strategy.getStrategyName() != null && !strategy.getStrategyName().trim().isEmpty()) {
            params.setStrategyName(strategy.getStrategyName());
        }
        if (strategy.getInitialBalance() != null) {
            params.setInitialBalance(strategy.getInitialBalance());
        }
        if (strategy.getFeeTemplateId() != null) {
            params.setFeeTemplateId(strategy.getFeeTemplateId());
        }
        if (strategy.getFeeTemplateName() != null) {
            params.setFeeTemplateName(strategy.getFeeTemplateName());
        }
        if (strategy.getFeeMode() != null) {
            params.setFeeMode(strategy.getFeeMode());
        }
        if (strategy.getFeeValue() != null) {
            params.setFeeValue(strategy.getFeeValue());
        }
        if (params.getRsiPeriod() == null) {
            params.setRsiPeriod(strategy.getRsiPeriod());
        }
        if (params.getRsiBuy() == null) {
            params.setRsiBuy(strategy.getRsiBuy());
        }
        if (params.getRsiSell() == null) {
            params.setRsiSell(strategy.getRsiSell());
        }
        if (params.getIndicators() == null) {
            params.setIndicators(strategy.getIndicators());
        }
        if (params.getEntry() == null) {
            params.setEntry(strategy.getEntry());
        }
        if (params.getExit() == null) {
            params.setExit(strategy.getExit());
        }
        if (params.getBuyPct() == null) {
            params.setBuyPct(strategy.getBuyPct());
        }
        if (params.getAddPct() == null) {
            params.setAddPct(strategy.getAddPct());
        }
        if (params.getSellPct() == null) {
            params.setSellPct(strategy.getSellPct());
        }
        if (params.getMaxPositionPct() == null) {
            params.setMaxPositionPct(strategy.getMaxPositionPct());
        }
        if (params.getStopLossPct() == null) {
            params.setStopLossPct(strategy.getStopLossPct());
        }
        if (params.getTakeProfitPct() == null) {
            params.setTakeProfitPct(strategy.getTakeProfitPct());
        }
        if (params.getTrailStopPct() == null) {
            params.setTrailStopPct(strategy.getTrailStopPct());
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
