package com.gantenx.nethuns.engine.export;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import com.gantenx.nethuns.commons.enums.Symbol;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.commons.utils.DateUtils;
import com.gantenx.nethuns.engine.calculator.AssetCalculator;
import com.gantenx.nethuns.engine.calculator.ProfitCalculator;
import com.gantenx.nethuns.engine.model.Order;
import com.gantenx.nethuns.engine.model.ProfitRate;
import com.gantenx.nethuns.engine.model.Trade;
import com.gantenx.nethuns.engine.model.TradeRecord;

/**
 * 把回测结果收成报告 JSON，包含 K 线、订单、成交、指标、资金曲线和策略参数。
 */
public final class ReportPayloadBuilder {

    private ReportPayloadBuilder() {}

    public static Map<String, Object> build(Symbol symbol, Map<Long, Candle> klineMap, TradeRecord tradeRecord,
            Map<String, Map<Long, Double>> indicators, Map<String, Object> meta) {
        List<Long> timestamps = new ArrayList<Long>(klineMap.keySet());
        Collections.sort(timestamps);

        List<Map<String, Object>> candles = new ArrayList<Map<String, Object>>();
        for (Long timestamp : timestamps) {
            Candle candle = klineMap.get(timestamp);
            Map<String, Object> row = new LinkedHashMap<String, Object>();
            row.put("t", timestamp);
            row.put("date", DateUtils.getDate(timestamp));
            row.put("open", candle.getOpen());
            row.put("high", candle.getHigh());
            row.put("low", candle.getLow());
            row.put("close", candle.getClose());
            row.put("volume", candle.getVolume());
            candles.add(row);
        }

        double initial = tradeRecord == null ? 0.0 : tradeRecord.getInitialBalance();
        Map<Long, Double> equityMap = equityMap(symbol, klineMap, timestamps, tradeRecord, initial);
        Map<String, Object> payload = new LinkedHashMap<String, Object>();
        payload.put("title", "Nethuns 回测报告");
        payload.put("symbol", symbol.name());
        payload.put("startDate", DateUtils.getDate(timestamps.get(0)));
        payload.put("endDate", DateUtils.getDate(timestamps.get(timestamps.size() - 1)));
        payload.put("strategy", metaValue(meta, "strategy"));
        payload.put("period", metaValue(meta, "period"));
        payload.put("params", metaParams(meta));
        payload.put("summary", buildSummary(symbol, klineMap, timestamps, tradeRecord, equityMap));
        payload.put("candles", candles);
        payload.put("orders", buildOrders(tradeRecord));
        payload.put("trades", buildTrades(tradeRecord));
        payload.put("indicators", buildIndicators(indicators));
        payload.put("equity", toSeries(timestamps, equityMap));
        payload.put("buyHoldEquity", toSeries(timestamps, buyHoldEquityMap(klineMap, timestamps, initial)));
        return payload;
    }

    public static Map<String, Object> buildSummary(Symbol symbol, Map<Long, Candle> klineMap, List<Long> timestamps,
            TradeRecord tradeRecord) {
        double initial = tradeRecord == null ? 0.0 : tradeRecord.getInitialBalance();
        return buildSummary(symbol, klineMap, timestamps, tradeRecord,
                equityMap(symbol, klineMap, timestamps, tradeRecord, initial));
    }

    static Map<String, Object> buildSummary(Symbol symbol, Map<Long, Candle> klineMap, List<Long> timestamps,
            TradeRecord tradeRecord, Map<Long, Double> equityMap) {
        Map<String, Object> summary = new LinkedHashMap<String, Object>();
        double initial = tradeRecord == null ? 0.0 : tradeRecord.getInitialBalance();
        double balance = tradeRecord == null ? 0.0 : tradeRecord.getBalance();
        List<Trade> trades = tradeRecord == null || tradeRecord.getRecords() == null
                ? Collections.<Trade>emptyList()
                : tradeRecord.getRecords();
        int winCount = 0;
        int lossCount = 0;
        for (Trade trade : trades) {
            if (trade.getProfit() > 0) {
                winCount++;
            } else if (trade.getProfit() < 0) {
                lossCount++;
            }
        }
        summary.put("initialBalance", initial);
        summary.put("finalBalance", balance);
        summary.put("returnPct", initial == 0.0 ? 0.0 : (balance - initial) / initial * 100);
        summary.put("fees", tradeRecord == null ? 0.0 : tradeRecord.getFeeCount());
        summary.put("orderCount",
                tradeRecord == null || tradeRecord.getOrders() == null ? 0 : tradeRecord.getOrders().size());
        summary.put("tradeCount", trades.size());
        summary.put("winCount", winCount);
        summary.put("lossCount", lossCount);
        summary.put("winRate", trades.isEmpty() ? 0.0 : winCount * 100.0 / trades.size());
        summary.put("buyHoldReturnPct", buyHoldReturnPct(symbol, klineMap, timestamps));
        summary.put("maxDrawdownPct", maxDrawdownPct(equityMap, initial));
        return summary;
    }

    private static double buyHoldReturnPct(Symbol symbol, Map<Long, Candle> klineMap, List<Long> timestamps) {
        if (timestamps == null || timestamps.size() < 2) {
            return 0.0;
        }
        try {
            List<ProfitRate> rates = ProfitCalculator.calculator(timestamps,
                    Collections.singletonMap(symbol, klineMap));
            if (rates.isEmpty()) {
                return 0.0;
            }
            return (rates.get(0).getRate() - 1.0) * 100.0;
        } catch (RuntimeException e) {
            return 0.0;
        }
    }

    private static Map<Long, Double> equityMap(Symbol symbol, Map<Long, Candle> klineMap, List<Long> timestamps,
            TradeRecord tradeRecord, double initial) {
        if (timestamps == null || timestamps.isEmpty() || initial < 0) {
            return Collections.emptyMap();
        }
        List<Order> orders = tradeRecord == null || tradeRecord.getOrders() == null
                ? Collections.<Order>emptyList()
                : tradeRecord.getOrders();
        try {
            return AssetCalculator.calculateAssetMap(Collections.singletonMap(symbol, klineMap), timestamps, orders,
                    initial);
        } catch (RuntimeException e) {
            return Collections.emptyMap();
        }
    }

    private static Map<Long, Double> buyHoldEquityMap(Map<Long, Candle> klineMap, List<Long> timestamps,
            double initial) {
        Map<Long, Double> values = new LinkedHashMap<Long, Double>();
        if (timestamps == null || timestamps.isEmpty() || initial <= 0) {
            return values;
        }
        Candle first = klineMap.get(timestamps.get(0));
        if (first == null || first.getClose() == 0.0) {
            return values;
        }
        double startClose = first.getClose();
        for (Long timestamp : timestamps) {
            Candle candle = klineMap.get(timestamp);
            if (candle == null) {
                continue;
            }
            values.put(timestamp, initial * candle.getClose() / startClose);
        }
        return values;
    }

    private static double maxDrawdownPct(Map<Long, Double> equityMap, double initial) {
        if (equityMap == null || equityMap.isEmpty() || initial <= 0) {
            return 0.0;
        }
        double peak = initial;
        double maxDrawdown = 0.0;
        for (Double value : equityMap.values()) {
            if (value == null) {
                continue;
            }
            if (value > peak) {
                peak = value;
            }
            if (peak > 0) {
                maxDrawdown = Math.max(maxDrawdown, (peak - value) / peak * 100.0);
            }
        }
        return maxDrawdown;
    }

    public static List<Map<String, Object>> candleRows(Map<Long, Candle> klineMap) {
        List<Map<String, Object>> candles = new ArrayList<Map<String, Object>>();
        if (klineMap == null || klineMap.isEmpty()) {
            return candles;
        }
        List<Long> timestamps = new ArrayList<Long>(klineMap.keySet());
        Collections.sort(timestamps);
        for (Long timestamp : timestamps) {
            Candle candle = klineMap.get(timestamp);
            Map<String, Object> row = new LinkedHashMap<String, Object>();
            row.put("t", timestamp);
            row.put("date", DateUtils.getDate(timestamp));
            row.put("open", candle.getOpen());
            row.put("high", candle.getHigh());
            row.put("low", candle.getLow());
            row.put("close", candle.getClose());
            row.put("volume", candle.getVolume());
            candles.add(row);
        }
        return candles;
    }

    public static List<Map<String, Object>> orderRows(TradeRecord tradeRecord) {
        return buildOrders(tradeRecord);
    }

    public static List<Map<String, Object>> tradeRows(TradeRecord tradeRecord) {
        return buildTrades(tradeRecord);
    }

    public static List<Map<String, Object>> indicatorRows(Map<String, Map<Long, Double>> indicators) {
        return buildIndicators(indicators);
    }

    public static List<Map<String, Object>> equityRows(Symbol symbol, Map<Long, Candle> klineMap, List<Order> orders,
            double initial) {
        List<Long> timestamps = sortedTimestamps(klineMap);
        TradeRecord record = new TradeRecord();
        record.setOrders(orders);
        record.setInitialBalance(initial);
        return toSeries(timestamps, equityMap(symbol, klineMap, timestamps, record, initial));
    }

    public static List<Map<String, Object>> buyHoldEquityRows(Map<Long, Candle> klineMap, double initial) {
        List<Long> timestamps = sortedTimestamps(klineMap);
        return toSeries(timestamps, buyHoldEquityMap(klineMap, timestamps, initial));
    }

    private static List<Long> sortedTimestamps(Map<Long, Candle> klineMap) {
        if (klineMap == null || klineMap.isEmpty()) {
            return Collections.emptyList();
        }
        List<Long> timestamps = new ArrayList<Long>(klineMap.keySet());
        Collections.sort(timestamps);
        return timestamps;
    }

    private static List<Map<String, Object>> buildOrders(TradeRecord tradeRecord) {
        List<Map<String, Object>> orders = new ArrayList<Map<String, Object>>();
        if (tradeRecord == null || tradeRecord.getOrders() == null) {
            return orders;
        }
        for (Order order : tradeRecord.getOrders()) {
            Map<String, Object> row = new LinkedHashMap<String, Object>();
            row.put("t", order.getTimestamp());
            row.put("date", DateUtils.getDate(order.getTimestamp()));
            row.put("side", order.getType().name());
            row.put("price", order.getPrice());
            row.put("quantity", order.getQuantity());
            orders.add(row);
        }
        return orders;
    }

    private static List<Map<String, Object>> buildTrades(TradeRecord tradeRecord) {
        List<Map<String, Object>> trades = new ArrayList<Map<String, Object>>();
        if (tradeRecord == null || tradeRecord.getRecords() == null) {
            return trades;
        }
        for (Trade trade : tradeRecord.getRecords()) {
            Map<String, Object> row = new LinkedHashMap<String, Object>();
            row.put("buyDate", DateUtils.getDate(trade.getBuyTime()));
            row.put("sellDate", DateUtils.getDate(trade.getSellTime()));
            row.put("buyPrice", trade.getBuyPrice());
            row.put("sellPrice", trade.getSellPrice());
            row.put("quantity", trade.getQuantity());
            row.put("profit", trade.getProfit());
            row.put("profitRate", trade.getProfitRate() * 100);
            row.put("holdDays", trade.getHoldDays());
            trades.add(row);
        }
        return trades;
    }

    private static List<Map<String, Object>> buildIndicators(Map<String, Map<Long, Double>> indicators) {
        List<Map<String, Object>> series = new ArrayList<Map<String, Object>>();
        if (indicators == null || indicators.isEmpty()) {
            return series;
        }
        for (Map.Entry<String, Map<Long, Double>> entry : indicators.entrySet()) {
            Map<String, Object> item = new LinkedHashMap<String, Object>();
            item.put("name", entry.getKey());
            item.put("values", toSeries(sortedKeys(entry.getValue()), entry.getValue()));
            series.add(item);
        }
        return series;
    }

    private static List<Long> sortedKeys(Map<Long, Double> values) {
        if (values == null || values.isEmpty()) {
            return Collections.emptyList();
        }
        List<Long> timestamps = new ArrayList<Long>(values.keySet());
        Collections.sort(timestamps);
        return timestamps;
    }

    private static List<Map<String, Object>> toSeries(List<Long> timestamps, Map<Long, Double> values) {
        List<Map<String, Object>> series = new ArrayList<Map<String, Object>>();
        if (timestamps == null || values == null) {
            return series;
        }
        for (Long timestamp : timestamps) {
            Double value = values.get(timestamp);
            if (value == null) {
                continue;
            }
            Map<String, Object> point = new LinkedHashMap<String, Object>();
            point.put("t", timestamp);
            point.put("date", DateUtils.getDate(timestamp));
            point.put("v", value);
            series.add(point);
        }
        return series;
    }

    private static Object metaValue(Map<String, Object> meta, String key) {
        if (meta == null) {
            return null;
        }
        return meta.get(key);
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> metaParams(Map<String, Object> meta) {
        if (meta != null && meta.get("params") instanceof Map) {
            return (Map<String, Object>) meta.get("params");
        }
        return new LinkedHashMap<String, Object>();
    }
}
