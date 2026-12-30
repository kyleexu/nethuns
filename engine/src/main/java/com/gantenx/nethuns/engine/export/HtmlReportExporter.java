package com.gantenx.nethuns.engine.export;

import static com.gantenx.nethuns.commons.constant.Constants.joiner;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import com.gantenx.nethuns.commons.enums.Symbol;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.commons.utils.DateUtils;
import com.gantenx.nethuns.engine.model.Order;
import com.gantenx.nethuns.engine.model.Trade;
import com.gantenx.nethuns.engine.model.TradeRecord;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import lombok.extern.slf4j.Slf4j;

/**
 * 把回测结果写成可直接打开的静态 HTML 报告。
 */
@Slf4j
public class HtmlReportExporter {

    private static final Gson GSON = new GsonBuilder().serializeNulls().create();
    private static final String TEMPLATE_PATH = "html/backtest-report.html";

    private final String filePrefix;
    private final boolean exportEnabled;

    public HtmlReportExporter() {
        this("trade_chart", true);
    }

    public HtmlReportExporter(String filePrefix, boolean exportEnabled) {
        this.filePrefix = filePrefix;
        this.exportEnabled = exportEnabled;
    }

    public String export(Symbol symbol, Map<Long, Candle> klineMap, TradeRecord tradeRecord,
            Map<String, Map<Long, Double>> indicators) {
        return export(symbol, klineMap, tradeRecord, indicators, generateUniqueId());
    }

    public String export(Symbol symbol, Map<Long, Candle> klineMap, TradeRecord tradeRecord,
            Map<String, Map<Long, Double>> indicators, String fileId) {
        if (!exportEnabled) {
            log.debug("HTML report export is disabled, skipping");
            return null;
        }
        if (klineMap == null || klineMap.isEmpty()) {
            log.warn("K-line data is null or empty, skipping HTML report export");
            return null;
        }

        try {
            String fileName = String.format("%s_%s_%s", filePrefix, symbol.name(), fileId);
            Path filePath = Paths.get(reportPath(fileName));
            Files.createDirectories(filePath.getParent());
            Files.write(filePath, render(symbol, klineMap, tradeRecord, indicators).getBytes(StandardCharsets.UTF_8));
            log.info("HTML report exported: {}", filePath.toAbsolutePath());
            return fileId;
        } catch (Exception e) {
            log.error("Failed to export HTML report for symbol {}", symbol, e);
            throw new HtmlReportExportException("Failed to export HTML report", e);
        }
    }

    String render(Symbol symbol, Map<Long, Candle> klineMap, TradeRecord tradeRecord,
            Map<String, Map<Long, Double>> indicators) throws IOException {
        String json = GSON.toJson(buildPayload(symbol, klineMap, tradeRecord, indicators)).replace("<", "\\u003c");
        return loadTemplate().replace("__REPORT_JSON__", json);
    }

    private Map<String, Object> buildPayload(Symbol symbol, Map<Long, Candle> klineMap, TradeRecord tradeRecord,
            Map<String, Map<Long, Double>> indicators) {
        List<Long> timestamps = new ArrayList<>(klineMap.keySet());
        Collections.sort(timestamps);

        List<Map<String, Object>> candles = new ArrayList<>();
        for (Long timestamp : timestamps) {
            Candle candle = klineMap.get(timestamp);
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("t", timestamp);
            row.put("date", DateUtils.getDate(timestamp));
            row.put("open", candle.getOpen());
            row.put("high", candle.getHigh());
            row.put("low", candle.getLow());
            row.put("close", candle.getClose());
            row.put("volume", candle.getVolume());
            candles.add(row);
        }

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("title", "Nethuns 回测报告");
        payload.put("symbol", symbol.name());
        payload.put("startDate", DateUtils.getDate(timestamps.get(0)));
        payload.put("endDate", DateUtils.getDate(timestamps.get(timestamps.size() - 1)));
        payload.put("summary", buildSummary(tradeRecord));
        payload.put("candles", candles);
        payload.put("orders", buildOrders(tradeRecord));
        payload.put("trades", buildTrades(tradeRecord));
        payload.put("indicators", buildIndicators(indicators));
        return payload;
    }

    private Map<String, Object> buildSummary(TradeRecord tradeRecord) {
        Map<String, Object> summary = new LinkedHashMap<>();
        double initial = tradeRecord == null ? 0.0 : tradeRecord.getInitialBalance();
        double balance = tradeRecord == null ? 0.0 : tradeRecord.getBalance();
        summary.put("initialBalance", initial);
        summary.put("finalBalance", balance);
        summary.put("returnPct", initial == 0.0 ? 0.0 : (balance - initial) / initial * 100);
        summary.put("fees", tradeRecord == null ? 0.0 : tradeRecord.getFeeCount());
        summary.put("orderCount", tradeRecord == null || tradeRecord.getOrders() == null ? 0 : tradeRecord.getOrders().size());
        summary.put("tradeCount",
                tradeRecord == null || tradeRecord.getRecords() == null ? 0 : tradeRecord.getRecords().size());
        return summary;
    }

    private List<Map<String, Object>> buildOrders(TradeRecord tradeRecord) {
        List<Map<String, Object>> orders = new ArrayList<>();
        if (tradeRecord == null || tradeRecord.getOrders() == null) {
            return orders;
        }
        for (Order order : tradeRecord.getOrders()) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("t", order.getTimestamp());
            row.put("date", DateUtils.getDate(order.getTimestamp()));
            row.put("side", order.getType().name());
            row.put("price", order.getPrice());
            row.put("quantity", order.getQuantity());
            orders.add(row);
        }
        return orders;
    }

    private List<Map<String, Object>> buildTrades(TradeRecord tradeRecord) {
        List<Map<String, Object>> trades = new ArrayList<>();
        if (tradeRecord == null || tradeRecord.getRecords() == null) {
            return trades;
        }
        for (Trade trade : tradeRecord.getRecords()) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("buyDate", DateUtils.getDate(trade.getBuyTime()));
            row.put("sellDate", DateUtils.getDate(trade.getSellTime()));
            row.put("buyPrice", trade.getBuyPrice());
            row.put("sellPrice", trade.getSellPrice());
            row.put("quantity", trade.getQuantity());
            row.put("profit", trade.getProfit());
            row.put("profitRate", trade.getProfitRate() * 100);
            trades.add(row);
        }
        return trades;
    }

    private List<Map<String, Object>> buildIndicators(Map<String, Map<Long, Double>> indicators) {
        List<Map<String, Object>> series = new ArrayList<>();
        if (indicators == null) {
            return series;
        }
        for (Map.Entry<String, Map<Long, Double>> entry : indicators.entrySet()) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("name", entry.getKey());
            List<Map<String, Object>> values = new ArrayList<>();
            if (entry.getValue() != null) {
                List<Long> timestamps = new ArrayList<>(entry.getValue().keySet());
                Collections.sort(timestamps);
                for (Long timestamp : timestamps) {
                    Double value = entry.getValue().get(timestamp);
                    if (value == null) {
                        continue;
                    }
                    Map<String, Object> point = new LinkedHashMap<>();
                    point.put("t", timestamp);
                    point.put("v", value);
                    values.add(point);
                }
            }
            item.put("values", values);
            series.add(item);
        }
        return series;
    }

    private String loadTemplate() throws IOException {
        InputStream stream = HtmlReportExporter.class.getClassLoader().getResourceAsStream(TEMPLATE_PATH);
        if (stream == null) {
            throw new IOException("HTML report template not found: " + TEMPLATE_PATH);
        }
        StringBuilder builder = new StringBuilder();
        try (Reader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            char[] buffer = new char[4096];
            int read;
            while ((read = reader.read(buffer)) >= 0) {
                builder.append(buffer, 0, read);
            }
        }
        return builder.toString();
    }

    private String reportPath(String fileName) {
        String timeWithoutDate = DateUtils.getDateTimeForExport(System.currentTimeMillis(), ZoneOffset.ofHours(8));
        return joiner.join("alpha/export", timeWithoutDate, fileName + ".html");
    }

    private String generateUniqueId() {
        return UUID.randomUUID().toString().substring(0, 16);
    }

    public static class HtmlReportExportException extends RuntimeException {
        public HtmlReportExportException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
