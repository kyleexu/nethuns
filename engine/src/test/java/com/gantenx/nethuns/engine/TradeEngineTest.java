package com.gantenx.nethuns.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import com.gantenx.nethuns.commons.enums.Side;
import com.gantenx.nethuns.commons.enums.Symbol;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.commons.utils.DecimalUtils;
import com.gantenx.nethuns.engine.config.FeeMode;
import com.gantenx.nethuns.engine.config.TradingConfig;
import com.gantenx.nethuns.engine.model.Order;
import com.gantenx.nethuns.engine.model.Trade;
import com.gantenx.nethuns.engine.model.TradeRecord;

class TradeEngineTest {

    private static final long DAY = 24L * 3600 * 1000;
    private static final long T1 = 1_704_067_200_000L;
    private static final long T2 = T1 + DAY;
    private static final Symbol QQQ = new Symbol("QQQUSD", "QQQ", "USD", "FUTU");

    @Test
    void buyAndSellIncludeFeesInBalanceAndProfit() {
        TradeEngine engine = newEngine(DecimalUtils.of(1000), DecimalUtils.of("0.001"));

        engine.next();
        engine.buy(QQQ, DecimalUtils.ONE);
        assertEquals(0, DecimalUtils.of("899.9").compareTo(engine.getBalance()));

        engine.next();
        engine.sell(QQQ, DecimalUtils.ONE);
        TradeRecord record = engine.exit();

        assertEquals(0, DecimalUtils.of("1009.79").compareTo(record.getBalance()));
        assertEquals(0, DecimalUtils.of("0.21").compareTo(record.getFeeCount()));
        assertEquals(1, record.getRecords().size());

        Trade trade = record.getRecords().get(0);
        assertEquals(0, DecimalUtils.of("100.1").compareTo(trade.getCost()));
        assertEquals(0, DecimalUtils.of("109.89").compareTo(trade.getRevenue()));
        assertEquals(0, DecimalUtils.of("9.79").compareTo(trade.getProfit()));
        assertEquals(0, DecimalUtils.divide(DecimalUtils.of("9.79"), DecimalUtils.of("100.1")).compareTo(trade.getProfitRate()));
    }

    @Test
    void sellDoesNotCreateOrderWhenThereIsNoPosition() {
        TradeEngine engine = newEngine(DecimalUtils.of(1000), DecimalUtils.of("0.001"));
        engine.next();
        engine.sell(QQQ, DecimalUtils.ONE);

        TradeRecord record = engine.exit();
        assertTrue(record.getOrders() == null || record.getOrders().isEmpty());
        assertEquals(0, DecimalUtils.of(1000).compareTo(record.getBalance()));
    }

    @Test
    void sellOrderQuantityMatchesActualFill() {
        TradeEngine engine = newEngine(DecimalUtils.of(1000), DecimalUtils.ZERO);
        engine.next();
        engine.buy(QQQ, DecimalUtils.of(2));
        engine.next();
        engine.sell(QQQ, DecimalUtils.of(5));

        TradeRecord record = engine.exit();
        Order sellOrder = record.getOrders().stream().filter(order -> order.getType() == Side.SELL).findFirst()
                .orElseThrow(AssertionError::new);
        assertEquals(0, DecimalUtils.of(2).compareTo(sellOrder.getQuantity()));
        assertEquals(0, DecimalUtils.ZERO.compareTo(engine.getQuantity(QQQ)));
    }

    private TradeEngine newEngine(BigDecimal initialBalance, BigDecimal feeRate) {
        Map<Long, Candle> klines = new LinkedHashMap<>();
        klines.put(T1, candle(T1, 100, 100));
        klines.put(T2, candle(T2, 110, 110));
        List<Long> timestamps = Arrays.asList(T1, T2);
        return new TradeEngine(timestamps, Collections.singletonMap(QQQ, klines),
                new TradingConfig(initialBalance, FeeMode.RATE, feeRate, DecimalUtils.EPSILON));
    }

    private Candle candle(long timestamp, long open, long close) {
        return new Candle(timestamp, open, Math.max(open, close), Math.min(open, close), close, 1);
    }
}
