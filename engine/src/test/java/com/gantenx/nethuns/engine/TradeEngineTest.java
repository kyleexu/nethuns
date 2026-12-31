package com.gantenx.nethuns.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import com.gantenx.nethuns.commons.enums.Side;
import com.gantenx.nethuns.commons.enums.Symbol;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.engine.config.FeeMode;
import com.gantenx.nethuns.engine.config.TradingConfig;
import com.gantenx.nethuns.engine.model.Order;
import com.gantenx.nethuns.engine.model.Trade;
import com.gantenx.nethuns.engine.model.TradeRecord;

class TradeEngineTest {

    private static final long DAY = 24L * 3600 * 1000;
    private static final long T1 = 1_704_067_200_000L;
    private static final long T2 = T1 + DAY;

    @Test
    void buyAndSellIncludeFeesInBalanceAndProfit() {
        TradeEngine engine = newEngine(1000.0, 0.001);

        engine.next();
        engine.buy(Symbol.QQQUSD, 1.0);
        assertEquals(899.9, engine.getBalance(), 1e-9);

        engine.next();
        engine.sell(Symbol.QQQUSD, 1.0);
        TradeRecord record = engine.exit();

        assertEquals(1009.79, record.getBalance(), 1e-9);
        assertEquals(0.21, record.getFeeCount(), 1e-9);
        assertEquals(1, record.getRecords().size());

        Trade trade = record.getRecords().get(0);
        assertEquals(100.1, trade.getCost(), 1e-9);
        assertEquals(109.89, trade.getRevenue(), 1e-9);
        assertEquals(9.79, trade.getProfit(), 1e-9);
        assertEquals(9.79 / 100.1, trade.getProfitRate(), 1e-9);
    }

    @Test
    void sellDoesNotCreateOrderWhenThereIsNoPosition() {
        TradeEngine engine = newEngine(1000.0, 0.001);
        engine.next();
        engine.sell(Symbol.QQQUSD, 1.0);

        TradeRecord record = engine.exit();
        assertTrue(record.getOrders() == null || record.getOrders().isEmpty());
        assertEquals(1000.0, record.getBalance(), 1e-9);
    }

    @Test
    void sellOrderQuantityMatchesActualFill() {
        TradeEngine engine = newEngine(1000.0, 0.0);
        engine.next();
        engine.buy(Symbol.QQQUSD, 2.0);
        engine.next();
        engine.sell(Symbol.QQQUSD, 5.0);

        TradeRecord record = engine.exit();
        Order sellOrder = record.getOrders().stream().filter(order -> order.getType() == Side.SELL).findFirst()
                .orElseThrow(AssertionError::new);
        assertEquals(2.0, sellOrder.getQuantity(), 1e-9);
        assertEquals(0.0, engine.getQuantity(Symbol.QQQUSD), 1e-9);
    }

    private TradeEngine newEngine(double initialBalance, double feeRate) {
        Map<Long, Candle> klines = new LinkedHashMap<>();
        klines.put(T1, candle(T1, 100.0, 100.0));
        klines.put(T2, candle(T2, 110.0, 110.0));
        List<Long> timestamps = Arrays.asList(T1, T2);
        return new TradeEngine(timestamps, Collections.singletonMap(Symbol.QQQUSD, klines),
                new TradingConfig(initialBalance, FeeMode.RATE, feeRate, 1e-6));
    }

    private Candle candle(long timestamp, double open, double close) {
        return new Candle(timestamp, open, Math.max(open, close), Math.min(open, close), close, 1.0);
    }
}
