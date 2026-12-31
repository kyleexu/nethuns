package com.gantenx.nethuns.engine.export;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import com.gantenx.nethuns.commons.enums.Symbol;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.commons.model.ChartCandle;
import com.gantenx.nethuns.commons.model.IndicatorPoint;
import com.gantenx.nethuns.commons.model.IndicatorSeries;
import com.gantenx.nethuns.commons.model.SeriesPoint;
import com.gantenx.nethuns.commons.utils.DateUtils;
import com.gantenx.nethuns.commons.utils.DecimalUtils;
import com.gantenx.nethuns.engine.calculator.AssetCalculator;
import com.gantenx.nethuns.engine.calculator.ProfitCalculator;
import com.gantenx.nethuns.engine.model.Order;
import com.gantenx.nethuns.engine.model.ProfitRate;
import com.gantenx.nethuns.engine.model.ReportOrder;
import com.gantenx.nethuns.engine.model.ReportTrade;
import com.gantenx.nethuns.engine.model.Summary;
import com.gantenx.nethuns.engine.model.Trade;
import com.gantenx.nethuns.engine.model.TradeRecord;

/**
 * 从回测结果计算摘要，并按需生成 K 线、订单、成交、指标和资金曲线。
 */
public final class ReportPayloadBuilder {

    private ReportPayloadBuilder() {}

    public static Summary buildSummary(Symbol symbol, Map<Long, Candle> klineMap, List<Long> timestamps,
            TradeRecord tradeRecord) {
        BigDecimal initial = tradeRecord == null ? DecimalUtils.ZERO : DecimalUtils.nz(tradeRecord.getInitialBalance());
        return buildSummary(symbol, klineMap, timestamps, tradeRecord,
                equityMap(symbol, klineMap, timestamps, tradeRecord, initial));
    }

    static Summary buildSummary(Symbol symbol, Map<Long, Candle> klineMap, List<Long> timestamps,
            TradeRecord tradeRecord, Map<Long, BigDecimal> equityMap) {
        Summary summary = new Summary();
        BigDecimal initial = tradeRecord == null ? DecimalUtils.ZERO : DecimalUtils.nz(tradeRecord.getInitialBalance());
        BigDecimal balance = tradeRecord == null ? DecimalUtils.ZERO : DecimalUtils.nz(tradeRecord.getBalance());
        List<Trade> trades = tradeRecord == null || tradeRecord.getRecords() == null
                ? Collections.<Trade>emptyList()
                : tradeRecord.getRecords();
        int winCount = 0;
        int lossCount = 0;
        for (Trade trade : trades) {
            if (DecimalUtils.isPositive(trade.getProfit())) {
                winCount++;
            } else if (DecimalUtils.isNegative(trade.getProfit())) {
                lossCount++;
            }
        }
        summary.setInitialBalance(initial);
        summary.setFinalBalance(balance);
        summary.setReturnPct(DecimalUtils.isZero(initial) ? DecimalUtils.ZERO
                : DecimalUtils.percent(DecimalUtils.subtract(balance, initial), initial));
        summary.setFees(tradeRecord == null ? DecimalUtils.ZERO : DecimalUtils.nz(tradeRecord.getFeeCount()));
        summary.setOrderCount(tradeRecord == null || tradeRecord.getOrders() == null ? 0 : tradeRecord.getOrders().size());
        summary.setTradeCount(trades.size());
        summary.setWinCount(winCount);
        summary.setLossCount(lossCount);
        summary.setWinRate(trades.isEmpty() ? DecimalUtils.ZERO
                : DecimalUtils.percent(DecimalUtils.of(winCount), DecimalUtils.of(trades.size())));
        summary.setBuyHoldReturnPct(buyHoldReturnPct(symbol, klineMap, timestamps));
        summary.setMaxDrawdownPct(maxDrawdownPct(equityMap, initial));
        return summary;
    }

    private static BigDecimal buyHoldReturnPct(Symbol symbol, Map<Long, Candle> klineMap, List<Long> timestamps) {
        if (timestamps == null || timestamps.size() < 2) {
            return DecimalUtils.ZERO;
        }
        try {
            List<ProfitRate> rates = ProfitCalculator.calculator(timestamps,
                    Collections.singletonMap(symbol, klineMap));
            if (rates.isEmpty()) {
                return DecimalUtils.ZERO;
            }
            return DecimalUtils.multiply(DecimalUtils.subtract(rates.get(0).getRate(), DecimalUtils.ONE), DecimalUtils.HUNDRED);
        } catch (RuntimeException e) {
            return DecimalUtils.ZERO;
        }
    }

    private static Map<Long, BigDecimal> equityMap(Symbol symbol, Map<Long, Candle> klineMap, List<Long> timestamps,
            TradeRecord tradeRecord, BigDecimal initial) {
        if (timestamps == null || timestamps.isEmpty() || initial == null || DecimalUtils.isNegative(initial)) {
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

    private static Map<Long, BigDecimal> buyHoldEquityMap(Map<Long, Candle> klineMap, List<Long> timestamps,
            BigDecimal initial) {
        Map<Long, BigDecimal> values = new LinkedHashMap<Long, BigDecimal>();
        if (timestamps == null || timestamps.isEmpty() || initial == null || DecimalUtils.le(initial, DecimalUtils.ZERO)) {
            return values;
        }
        Candle first = klineMap.get(timestamps.get(0));
        if (first == null || DecimalUtils.isZero(first.getClose())) {
            return values;
        }
        BigDecimal startClose = first.getClose();
        for (Long timestamp : timestamps) {
            Candle candle = klineMap.get(timestamp);
            if (candle == null) {
                continue;
            }
            values.put(timestamp, DecimalUtils.divide(DecimalUtils.multiply(initial, candle.getClose()), startClose));
        }
        return values;
    }

    private static BigDecimal maxDrawdownPct(Map<Long, BigDecimal> equityMap, BigDecimal initial) {
        if (equityMap == null || equityMap.isEmpty() || initial == null || DecimalUtils.le(initial, DecimalUtils.ZERO)) {
            return DecimalUtils.ZERO;
        }
        BigDecimal peak = initial;
        BigDecimal maxDrawdown = DecimalUtils.ZERO;
        for (BigDecimal value : equityMap.values()) {
            if (value == null) {
                continue;
            }
            if (DecimalUtils.gt(value, peak)) {
                peak = value;
            }
            if (DecimalUtils.isPositive(peak)) {
                maxDrawdown = DecimalUtils.max(maxDrawdown, DecimalUtils.percent(DecimalUtils.subtract(peak, value), peak));
            }
        }
        return maxDrawdown;
    }

    public static List<ChartCandle> candleRows(Map<Long, Candle> klineMap) {
        List<ChartCandle> candles = new ArrayList<ChartCandle>();
        if (klineMap == null || klineMap.isEmpty()) {
            return candles;
        }
        List<Long> timestamps = new ArrayList<Long>(klineMap.keySet());
        Collections.sort(timestamps);
        for (Long timestamp : timestamps) {
            Candle candle = klineMap.get(timestamp);
            ChartCandle row = new ChartCandle();
            row.setT(timestamp);
            row.setDate(DateUtils.getDate(timestamp));
            row.setOpen(candle.getOpen());
            row.setHigh(candle.getHigh());
            row.setLow(candle.getLow());
            row.setClose(candle.getClose());
            row.setVolume(candle.getVolume());
            candles.add(row);
        }
        return candles;
    }

    public static List<ReportOrder> orderRows(TradeRecord tradeRecord) {
        List<ReportOrder> orders = new ArrayList<ReportOrder>();
        if (tradeRecord == null || tradeRecord.getOrders() == null) {
            return orders;
        }
        for (Order order : tradeRecord.getOrders()) {
            ReportOrder row = new ReportOrder();
            row.setT(order.getTimestamp());
            row.setDate(DateUtils.getDate(order.getTimestamp()));
            row.setSide(order.getType().name());
            row.setPrice(order.getPrice());
            row.setQuantity(order.getQuantity());
            row.setFee(order.getFee());
            orders.add(row);
        }
        return orders;
    }

    public static List<ReportTrade> tradeRows(TradeRecord tradeRecord) {
        List<ReportTrade> trades = new ArrayList<ReportTrade>();
        if (tradeRecord == null || tradeRecord.getRecords() == null) {
            return trades;
        }
        for (Trade trade : tradeRecord.getRecords()) {
            ReportTrade row = new ReportTrade();
            row.setBuyTime(trade.getBuyTime());
            row.setSellTime(trade.getSellTime());
            row.setBuyDate(DateUtils.getDate(trade.getBuyTime()));
            row.setSellDate(DateUtils.getDate(trade.getSellTime()));
            row.setBuyPrice(trade.getBuyPrice());
            row.setSellPrice(trade.getSellPrice());
            row.setQuantity(trade.getQuantity());
            row.setProfit(trade.getProfit());
            row.setProfitRate(DecimalUtils.multiply(trade.getProfitRate(), DecimalUtils.HUNDRED));
            row.setHoldDays(trade.getHoldDays());
            trades.add(row);
        }
        return trades;
    }

    public static List<IndicatorSeries> indicatorRows(Map<String, Map<Long, BigDecimal>> indicators) {
        List<IndicatorSeries> series = new ArrayList<IndicatorSeries>();
        if (indicators == null || indicators.isEmpty()) {
            return series;
        }
        for (Map.Entry<String, Map<Long, BigDecimal>> entry : indicators.entrySet()) {
            IndicatorSeries item = new IndicatorSeries();
            item.setName(entry.getKey());
            item.setValues(indicatorPoints(entry.getValue()));
            series.add(item);
        }
        return series;
    }

    public static List<SeriesPoint> equityRows(Symbol symbol, Map<Long, Candle> klineMap, List<Order> orders,
            BigDecimal initial) {
        List<Long> timestamps = sortedTimestamps(klineMap);
        TradeRecord record = new TradeRecord();
        record.setOrders(orders);
        record.setInitialBalance(initial);
        return toSeries(timestamps, equityMap(symbol, klineMap, timestamps, record, initial));
    }

    public static List<SeriesPoint> buyHoldEquityRows(Map<Long, Candle> klineMap, BigDecimal initial) {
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

    private static List<IndicatorPoint> indicatorPoints(Map<Long, BigDecimal> values) {
        List<IndicatorPoint> points = new ArrayList<IndicatorPoint>();
        if (values == null || values.isEmpty()) {
            return points;
        }
        List<Long> timestamps = new ArrayList<Long>(values.keySet());
        Collections.sort(timestamps);
        for (Long timestamp : timestamps) {
            BigDecimal value = values.get(timestamp);
            if (value == null) {
                continue;
            }
            IndicatorPoint point = new IndicatorPoint();
            point.setT(timestamp);
            point.setV(value);
            points.add(point);
        }
        return points;
    }

    private static List<SeriesPoint> toSeries(List<Long> timestamps, Map<Long, BigDecimal> values) {
        List<SeriesPoint> series = new ArrayList<SeriesPoint>();
        if (timestamps == null || values == null) {
            return series;
        }
        for (Long timestamp : timestamps) {
            BigDecimal value = values.get(timestamp);
            if (value == null) {
                continue;
            }
            SeriesPoint point = new SeriesPoint();
            point.setT(timestamp);
            point.setDate(DateUtils.getDate(timestamp));
            point.setV(value);
            series.add(point);
        }
        return series;
    }
}
