package com.gantenx.nethuns.report;

import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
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
import com.gantenx.nethuns.backtest.IndicatorSpec;
import com.gantenx.nethuns.backtest.RuleSpec;
import com.gantenx.nethuns.backtest.StrategyCompiler;
import com.gantenx.nethuns.commons.enums.Period;
import com.gantenx.nethuns.commons.enums.Side;
import com.gantenx.nethuns.commons.enums.Symbol;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.commons.utils.DateUtils;
import com.gantenx.nethuns.engine.config.ExecutorConfig;
import com.gantenx.nethuns.engine.export.ReportPayloadBuilder;
import com.gantenx.nethuns.engine.model.Order;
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
        Map<String, Object> summary = ReportPayloadBuilder.buildSummary(symbol, klineMap, timestamps, record);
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
        row.setInitialBalance(asDouble(summary.get("initialBalance")));
        row.setFinalBalance(asDouble(summary.get("finalBalance")));
        row.setReturnPct(asDouble(summary.get("returnPct")));
        row.setBuyHoldReturnPct(asDouble(summary.get("buyHoldReturnPct")));
        row.setTradeCount(asInt(summary.get("tradeCount")));
        row.setOrderCount(asInt(summary.get("orderCount")));
        row.setFees(asDouble(summary.get("fees")));
        row.setWinCount(asInt(summary.get("winCount")));
        row.setLossCount(asInt(summary.get("lossCount")));
        row.setWinRate(asDouble(summary.get("winRate")));
        row.setMaxDrawdownPct(asDouble(summary.get("maxDrawdownPct")));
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

    public Map<String, Object> load(String id) {
        requireId(id);
        ReportSummary stored = repository.find(id);
        if (stored == null) {
            throw new ReportNotFoundException("report not found");
        }
        Map<String, Object> payload = repository.load(id);
        payload.put("strategyId", stored.getStrategyId());
        if (payload.get("strategy") == null) {
            payload.put("strategy", stored.getStrategy());
        }
        if (payload.get("period") == null) {
            payload.put("period", stored.getPeriod());
        }
        payload.put("title", "Nethuns 回测报告");
        attachChart(stored, payload);
        payload.remove("paramsJson");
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
        Map<String, Object> payload = repository.load(report.getId());
        boolean changed = false;
        if (report.getStrategy() == null || report.getBuyHoldReturnPct() == null || report.getWinRate() == null
                || report.getParamsJson() == null || report.getParamsJson().trim().isEmpty()) {
            fillFromPayload(report, payload);
            fillFromJob(report);
            changed = true;
        }
        if (changed) {
            repository.save(report, report.getParamsJson(), null, JdbcReportRepository.ordersOf(payload),
                    JdbcReportRepository.tradesOf(payload));
        }
    }

    private void fillFromPayload(ReportSummary report, Map<String, Object> payload) {
        if (report.getStrategy() == null) {
            report.setStrategy(asString(payload.get("strategy")));
        }
        if (report.getPeriod() == null) {
            report.setPeriod(asString(payload.get("period")));
        }
        Map<String, Object> params = asMap(payload.get("params"));
        if (report.getStrategyId() == null) {
            report.setStrategyId(asString(params.get("strategyId")));
        }
        Map<String, Object> stats = asMap(payload.get("summary"));
        if (report.getBuyHoldReturnPct() == null) {
            report.setBuyHoldReturnPct(asDouble(stats.get("buyHoldReturnPct")));
        }
        if (report.getFees() == null) {
            report.setFees(asDouble(stats.get("fees")));
        }
        if (report.getWinCount() == null) {
            report.setWinCount(asInt(stats.get("winCount")));
        }
        if (report.getLossCount() == null) {
            report.setLossCount(asInt(stats.get("lossCount")));
        }
        if (report.getWinRate() == null) {
            report.setWinRate(asDouble(stats.get("winRate")));
        }
        if (report.getMaxDrawdownPct() == null) {
            report.setMaxDrawdownPct(asDouble(stats.get("maxDrawdownPct")));
        }
        if ((report.getParamsJson() == null || report.getParamsJson().trim().isEmpty()) && !params.isEmpty()) {
            report.setParamsJson(GSON.toJson(requestFrom(report, payload, params)));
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
                        report.setStrategyId(asString(ReportJson.parse(job.getParamsJson()).get("strategyId")));
                    }
                } catch (RuntimeException ignored) {
                    // Older jobs may have no params.
                }
            }
            return;
        }
    }

    private void attachChart(ReportSummary stored, Map<String, Object> payload) {
        Map<String, Object> params = paramsOf(stored, payload);
        payload.put("params", params);
        try {
            Map<Long, Candle> klineMap = loadKlines(stored);
            if (klineMap == null || klineMap.isEmpty()) {
                fallbackChart(payload);
                return;
            }
            BacktestRequest request = requestFrom(stored, payload, params);
            ExecutorConfig config = ExecutorConfig.defaultConfig();
            StrategyCompiler.applyRiskAndSize(request, config);
            CompiledStrategy compiled = StrategyCompiler.compile(request, klineMap, config);
            payload.put("candles", ReportPayloadBuilder.candleRows(klineMap));
            payload.put("indicators", ReportPayloadBuilder.indicatorRows(compiled.getChartIndicators()));
            double initial = stored.getInitialBalance() == null ? 0.0 : stored.getInitialBalance();
            List<Order> orders = ordersFrom(stored.getSymbol(), JdbcReportRepository.ordersOf(payload));
            payload.put("equity", ReportPayloadBuilder.equityRows(Symbol.valueOf(stored.getSymbol()), klineMap, orders,
                    initial));
            payload.put("buyHoldEquity", ReportPayloadBuilder.buyHoldEquityRows(klineMap, initial));
            if (params.isEmpty()) {
                payload.put("params", reportParams(request, compiled));
            }
        } catch (RuntimeException e) {
            log.warn("Live chart data unavailable for report {}", stored.getId(), e);
            fallbackChart(payload);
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

    private static void fallbackChart(Map<String, Object> payload) {
        if (!(payload.get("candles") instanceof List)) {
            payload.put("candles", Collections.emptyList());
        }
        if (!(payload.get("indicators") instanceof List)) {
            payload.put("indicators", Collections.emptyList());
        }
        if (!(payload.get("equity") instanceof List)) {
            payload.put("equity", Collections.emptyList());
        }
        if (!(payload.get("buyHoldEquity") instanceof List)) {
            payload.put("buyHoldEquity", Collections.emptyList());
        }
    }

    private Map<String, Object> paramsOf(ReportSummary stored, Map<String, Object> payload) {
        if (stored.getParamsJson() != null && !stored.getParamsJson().trim().isEmpty()) {
            try {
                return reportParams(GSON.fromJson(stored.getParamsJson(), BacktestRequest.class), null);
            } catch (RuntimeException ignored) {
                // Fall through to payload params.
            }
        }
        Map<String, Object> params = asMap(payload.get("params"));
        return params.isEmpty() ? new LinkedHashMap<String, Object>() : new LinkedHashMap<String, Object>(params);
    }

    private BacktestRequest requestFrom(ReportSummary stored, Map<String, Object> payload, Map<String, Object> params) {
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

    @SuppressWarnings("unchecked")
    private static void copyParams(BacktestRequest request, Map<String, Object> params) {
        if (params == null || params.isEmpty()) {
            return;
        }
        request.setRsiPeriod(asInt(params.get("rsiPeriod")));
        request.setRsiBuy(asDouble(params.get("rsiBuy")));
        request.setRsiSell(asDouble(params.get("rsiSell")));
        request.setStopLossPct(asDouble(params.get("stopLossPct")));
        request.setTakeProfitPct(asDouble(params.get("takeProfitPct")));
        request.setTrailStopPct(asDouble(params.get("trailStopPct")));
        request.setBuyPct(asDouble(params.get("buyPct")));
        request.setAddPct(asDouble(params.get("addPct")));
        request.setSellPct(asDouble(params.get("sellPct")));
        request.setMaxPositionPct(asDouble(params.get("maxPositionPct")));
        request.setFeeTemplateId(asString(params.get("feeTemplateId")));
        request.setFeeTemplateName(asString(params.get("feeTemplateName")));
        request.setFeeMode(asString(params.get("feeMode")));
        request.setFeeValue(asDouble(params.get("feeValue")));
        request.setStrategyName(asString(params.get("strategyName")));
        Object indicators = params.get("indicators");
        if (indicators instanceof List) {
            List<IndicatorSpec> specs = new ArrayList<IndicatorSpec>();
            for (Object item : (List<Object>) indicators) {
                if (item instanceof Map) {
                    specs.add(indicatorFrom((Map<String, Object>) item));
                }
            }
            request.setIndicators(specs);
        }
        request.setEntry(ruleFrom(params.get("entry")));
        request.setExit(ruleFrom(params.get("exit")));
    }

    private static IndicatorSpec indicatorFrom(Map<String, Object> map) {
        IndicatorSpec spec = new IndicatorSpec();
        spec.setId(asString(map.get("id")));
        spec.setType(asString(map.get("type")));
        spec.setSource(asString(map.get("source")));
        spec.setPeriod(asInt(map.get("period")));
        spec.setFast(asInt(map.get("fast")));
        spec.setSlow(asInt(map.get("slow")));
        spec.setSignal(asInt(map.get("signal")));
        spec.setMultiplier(asDouble(map.get("multiplier")));
        spec.setLine(asString(map.get("line")));
        spec.setFormula(asString(map.get("formula")));
        spec.setName(asString(map.get("name")));
        spec.setLibraryId(asString(map.get("libraryId")));
        return spec;
    }

    @SuppressWarnings("unchecked")
    private static RuleSpec ruleFrom(Object raw) {
        if (!(raw instanceof Map)) {
            return null;
        }
        Map<String, Object> map = (Map<String, Object>) raw;
        RuleSpec spec = new RuleSpec();
        spec.setOp(asString(map.get("op")));
        spec.setType(asString(map.get("type")));
        spec.setLeft(map.get("left"));
        spec.setRight(map.get("right"));
        spec.setRule(ruleFrom(map.get("rule")));
        Object rules = map.get("rules");
        if (rules instanceof List) {
            List<RuleSpec> children = new ArrayList<RuleSpec>();
            for (Object item : (List<Object>) rules) {
                RuleSpec child = ruleFrom(item);
                if (child != null) {
                    children.add(child);
                }
            }
            spec.setRules(children);
        }
        return spec;
    }

    private static Map<String, Object> reportParams(BacktestRequest request, CompiledStrategy compiled) {
        Map<String, Object> params = new LinkedHashMap<String, Object>();
        if (compiled != null && compiled.getParams() != null) {
            params.putAll(compiled.getParams());
        } else if (request != null) {
            if (request.getRsiPeriod() != null) {
                params.put("rsiPeriod", request.getRsiPeriod());
            }
            if (request.getRsiBuy() != null) {
                params.put("rsiBuy", request.getRsiBuy());
            }
            if (request.getRsiSell() != null) {
                params.put("rsiSell", request.getRsiSell());
            }
            if (request.getIndicators() != null) {
                params.put("indicators", request.getIndicators());
            }
            if (request.getEntry() != null) {
                params.put("entry", request.getEntry());
            }
            if (request.getExit() != null) {
                params.put("exit", request.getExit());
            }
        }
        if (request == null) {
            return params;
        }
        if (request.getStrategyId() != null && !request.getStrategyId().trim().isEmpty()) {
            params.put("strategyId", request.getStrategyId());
        }
        if (request.getStrategyName() != null && !request.getStrategyName().trim().isEmpty()) {
            params.put("strategyName", request.getStrategyName());
        }
        if (request.getInitialBalance() != null) {
            params.put("initialBalance", request.getInitialBalance());
        }
        if (request.getFeeTemplateId() != null) {
            params.put("feeTemplateId", request.getFeeTemplateId());
        }
        if (request.getFeeTemplateName() != null) {
            params.put("feeTemplateName", request.getFeeTemplateName());
        }
        if (request.getFeeMode() != null) {
            params.put("feeMode", request.getFeeMode());
        }
        if (request.getFeeValue() != null) {
            params.put("feeValue", request.getFeeValue());
        }
        return params;
    }

    private static List<Order> ordersFrom(String symbolName, List<Map<String, Object>> rows) {
        List<Order> orders = new ArrayList<Order>();
        if (rows == null || symbolName == null) {
            return orders;
        }
        Symbol symbol = Symbol.valueOf(symbolName);
        long orderId = 1L;
        for (Map<String, Object> row : rows) {
            Long timestamp = asLong(row.get("t"));
            String side = asString(row.get("side"));
            Double price = asDouble(row.get("price"));
            Double quantity = asDouble(row.get("quantity"));
            if (timestamp == null || side == null || price == null || quantity == null) {
                continue;
            }
            orders.add(new Order(orderId++, symbol, Side.valueOf(side), price, quantity, timestamp));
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

    @SuppressWarnings("unchecked")
    private static Map<String, Object> asMap(Object value) {
        if (value instanceof Map) {
            return (Map<String, Object>) value;
        }
        return Collections.emptyMap();
    }

    private static String asString(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private static Double asDouble(Object value) {
        if (value instanceof Number) {
            return ((Number) value).doubleValue();
        }
        return null;
    }

    private static Integer asInt(Object value) {
        if (value instanceof Number) {
            return ((Number) value).intValue();
        }
        return null;
    }

    private static Long asLong(Object value) {
        if (value instanceof Number) {
            return ((Number) value).longValue();
        }
        return null;
    }
}
