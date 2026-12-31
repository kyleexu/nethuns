package com.gantenx.nethuns.report;

import java.math.BigDecimal;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import com.gantenx.nethuns.MarketData;
import com.gantenx.nethuns.backtest.BacktestJob;
import com.gantenx.nethuns.backtest.BacktestJobRepository;
import com.gantenx.nethuns.backtest.BacktestRequest;
import com.gantenx.nethuns.backtest.BacktestService;
import com.gantenx.nethuns.backtest.CompiledStrategy;
import com.gantenx.nethuns.backtest.ReportParams;
import com.gantenx.nethuns.backtest.StrategyCompiler;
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
import com.google.gson.Gson;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
public class ReportCatalog {

    private static final Gson GSON = new Gson();

    private final ReportRepository repository;
    private final MarketData marketData;
    private BacktestJobRepository jobs;

    public ReportCatalog(ReportRepository repository, MarketData marketData) {
        this.repository = repository;
        this.marketData = marketData;
    }

    @Autowired(required = false)
    void setJobs(BacktestJobRepository jobs) {
        this.jobs = jobs;
    }

    /** Fills columns, params and orders for reports stored before those tables existed. */
    @EventListener(ApplicationReadyEvent.class)
    public void backfillStoredReports() {
        for (ReportSummary report : repository.list()) {
            try {
                backfill(report);
            } catch (RuntimeException e) {
                log.warn("Skip backfilling report {}", report.getId(), e);
            }
        }
    }

    public String save(String reportId, BacktestRequest request, Period period, CompiledStrategy compiled,
            TradeRecord record, Map<Long, Candle> klineMap) {
        if (reportId == null || reportId.trim().isEmpty()) {
            throw new IllegalArgumentException("report id is required");
        }
        if (klineMap == null || klineMap.isEmpty()) {
            throw new IllegalStateException("no kline data to save");
        }
        List<Long> timestamps = new ArrayList<Long>(klineMap.keySet());
        Collections.sort(timestamps);
        Symbol symbol = Symbol.valueOf(request.getSymbol());
        Summary summary = ReportPayloadBuilder.buildSummary(symbol, klineMap, timestamps, record);
        long now = System.currentTimeMillis();
        ReportSummary row = new ReportSummary();
        row.setId(reportId);
        row.setFileName(reportId + ".json");
        row.setRelativePath(reportId);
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
        row.setParamsJson(GSON.toJson(request));
        repository.save(row, row.getParamsJson(), "{}", ReportPayloadBuilder.orderRows(record),
                ReportPayloadBuilder.tradeRows(record));
        return reportId;
    }

    public List<ReportSummary> list() {
        return repository.list();
    }

    public BacktestReport load(String id) {
        requireId(id);
        ReportSummary stored = repository.find(id);
        if (stored == null) {
            throw new ReportNotFoundException("report not found");
        }
        BacktestReport payload = repository.load(id);
        payload.setStrategyId(stored.getStrategyId());
        if (payload.getStrategy() == null) {
            payload.setStrategy(stored.getStrategy());
        }
        if (payload.getPeriod() == null) {
            payload.setPeriod(stored.getPeriod());
        }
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
        if (jobs != null) {
            jobs.deleteByReportId(id);
        }
    }

    private void backfill(ReportSummary report) {
        BacktestReport payload = repository.load(report.getId());
        boolean changed = false;
        if (report.getStrategy() == null || report.getBuyHoldReturnPct() == null || report.getWinRate() == null
                || report.getParamsJson() == null || report.getParamsJson().trim().isEmpty()) {
            fillFromPayload(report, payload);
            fillFromJob(report);
            changed = true;
        }
        if (changed) {
            repository.save(report, report.getParamsJson(), null, payload.getOrders(), payload.getTrades());
        }
    }

    private void fillFromPayload(ReportSummary report, BacktestReport payload) {
        if (report.getStrategy() == null) {
            report.setStrategy(payload.getStrategy());
        }
        if (report.getPeriod() == null) {
            report.setPeriod(payload.getPeriod());
        }
        ReportParams params = payload.getParams();
        if (report.getStrategyId() == null && params != null) {
            report.setStrategyId(params.getStrategyId());
        }
        Summary stats = payload.getSummary();
        if (stats != null) {
            if (report.getBuyHoldReturnPct() == null) {
                report.setBuyHoldReturnPct(stats.getBuyHoldReturnPct());
            }
            if (report.getFees() == null) {
                report.setFees(stats.getFees());
            }
            if (report.getWinCount() == null) {
                report.setWinCount(stats.getWinCount());
            }
            if (report.getLossCount() == null) {
                report.setLossCount(stats.getLossCount());
            }
            if (report.getWinRate() == null) {
                report.setWinRate(stats.getWinRate());
            }
            if (report.getMaxDrawdownPct() == null) {
                report.setMaxDrawdownPct(stats.getMaxDrawdownPct());
            }
        }
        if ((report.getParamsJson() == null || report.getParamsJson().trim().isEmpty()) && params != null) {
            report.setParamsJson(GSON.toJson(requestFrom(report, params)));
        }
    }

    private void fillFromJob(ReportSummary report) {
        if (jobs == null) {
            return;
        }
        for (BacktestJob job : jobs.list()) {
            if (!report.getId().equals(job.getReportId())) {
                continue;
            }
            if (report.getStrategy() == null) {
                report.setStrategy(job.getStrategy());
            }
            if (report.getPeriod() == null) {
                report.setPeriod(job.getPeriod());
            }
            if ((report.getParamsJson() == null || report.getParamsJson().trim().isEmpty())
                    && job.getParamsJson() != null) {
                report.setParamsJson(job.getParamsJson());
                try {
                    if (report.getStrategyId() == null) {
                        report.setStrategyId(GSON.fromJson(job.getParamsJson(), BacktestRequest.class).getStrategyId());
                    }
                } catch (RuntimeException ignored) {
                    // Older jobs may have no params.
                }
            }
            return;
        }
    }

    private void attachChart(ReportSummary stored, BacktestReport payload) {
        ReportParams params = paramsOf(stored, payload);
        payload.setParams(params);
        try {
            Map<Long, Candle> klineMap = loadKlines(stored);
            if (klineMap == null || klineMap.isEmpty()) {
                return;
            }
            BacktestRequest request = requestFrom(stored, params);
            ExecutorConfig config = ExecutorConfig.defaultConfig();
            StrategyCompiler.applyRiskAndSize(request, config);
            CompiledStrategy compiled = StrategyCompiler.compile(request, klineMap, config);
            payload.setCandles(ReportPayloadBuilder.candleRows(klineMap));
            payload.setIndicators(ReportPayloadBuilder.indicatorRows(compiled.getChartIndicators()));
            BigDecimal initial = stored.getInitialBalance() == null ? DecimalUtils.ZERO : stored.getInitialBalance();
            List<Order> orders = ordersFrom(stored.getSymbol(), payload.getOrders());
            payload.setEquity(ReportPayloadBuilder.equityRows(Symbol.valueOf(stored.getSymbol()), klineMap, orders,
                    initial));
            payload.setBuyHoldEquity(ReportPayloadBuilder.buyHoldEquityRows(klineMap, initial));
            if (params.getRsiPeriod() == null && params.getIndicators() == null) {
                payload.setParams(reportParams(request, compiled));
            }
        } catch (RuntimeException e) {
            log.warn("Live chart data unavailable for report {}", stored.getId(), e);
        }
    }

    private Map<Long, Candle> loadKlines(ReportSummary stored) {
        if (stored.getSymbol() == null || stored.getPeriod() == null || stored.getStartDate() == null
                || stored.getEndDate() == null) {
            return Collections.emptyMap();
        }
        Symbol symbol = Symbol.valueOf(stored.getSymbol());
        Period period = Period.fromDesc(stored.getPeriod());
        return marketData.getKLineMap(symbol, period, BacktestService.parseDate(stored.getStartDate()),
                BacktestService.parseDate(stored.getEndDate()));
    }

    private ReportParams paramsOf(ReportSummary stored, BacktestReport payload) {
        if (stored.getParamsJson() != null && !stored.getParamsJson().trim().isEmpty()) {
            try {
                return reportParams(GSON.fromJson(stored.getParamsJson(), BacktestRequest.class), null);
            } catch (RuntimeException ignored) {
                // Fall through to payload params.
            }
        }
        return payload.getParams() == null ? new ReportParams() : payload.getParams();
    }

    private BacktestRequest requestFrom(ReportSummary stored, ReportParams params) {
        BacktestRequest request = null;
        if (stored.getParamsJson() != null && !stored.getParamsJson().trim().isEmpty()) {
            try {
                request = GSON.fromJson(stored.getParamsJson(), BacktestRequest.class);
            } catch (RuntimeException ignored) {
                request = null;
            }
        }
        if (request == null) {
            request = new BacktestRequest();
            copyParams(request, params);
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
        if (stored.getStrategyId() != null) {
            request.setStrategyId(stored.getStrategyId());
        }
        if (stored.getStrategy() != null) {
            request.setStrategy(stored.getStrategy());
        }
        if (stored.getInitialBalance() != null) {
            request.setInitialBalance(stored.getInitialBalance());
        }
        return request;
    }

    private static void copyParams(BacktestRequest request, ReportParams params) {
        if (params == null) {
            return;
        }
        request.setRsiPeriod(params.getRsiPeriod());
        request.setRsiBuy(params.getRsiBuy());
        request.setRsiSell(params.getRsiSell());
        request.setStopLossPct(params.getStopLossPct());
        request.setTakeProfitPct(params.getTakeProfitPct());
        request.setTrailStopPct(params.getTrailStopPct());
        request.setBuyPct(params.getBuyPct());
        request.setAddPct(params.getAddPct());
        request.setSellPct(params.getSellPct());
        request.setMaxPositionPct(params.getMaxPositionPct());
        request.setFeeTemplateId(params.getFeeTemplateId());
        request.setFeeTemplateName(params.getFeeTemplateName());
        request.setFeeMode(params.getFeeMode());
        request.setFeeValue(params.getFeeValue());
        request.setStrategyName(params.getStrategyName());
        request.setIndicators(params.getIndicators());
        request.setEntry(params.getEntry());
        request.setExit(params.getExit());
    }

    static ReportParams reportParams(BacktestRequest request, CompiledStrategy compiled) {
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
        return params;
    }

    private static List<Order> ordersFrom(String symbolName, List<ReportOrder> rows) {
        List<Order> orders = new ArrayList<Order>();
        if (rows == null || symbolName == null) {
            return orders;
        }
        Symbol symbol = Symbol.valueOf(symbolName);
        long orderId = 1L;
        for (ReportOrder row : rows) {
            if (row.getSide() == null) {
                continue;
            }
            orders.add(new Order(orderId++, symbol, Side.valueOf(row.getSide()), row.getPrice(), row.getQuantity(),
                    row.getT()));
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
