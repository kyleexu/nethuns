package com.gantenx.nethuns.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import java.math.BigDecimal;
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

class AccountLedgerTest {

    private static final long DAY = 24L * 3600 * 1000;
    private static final long T1 = 1_704_067_200_000L;
    private static final long T2 = T1 + DAY;
    private static final Symbol QQQ = new Symbol("QQQ", "QQQ", "USD", "FUTU");

    @Test
    void buyAndSellIncludeFeesInBalanceAndProfit() {
        AccountLedger engine = newEngine(DecimalUtils.of(1000), DecimalUtils.of("0.001"));

        engine.advance(QQQ, candle(T1, 100, 100));
        engine.buy(QQQ, DecimalUtils.ONE);
        assertEquals(0, DecimalUtils.of("899.9").compareTo(engine.getBalance()));

        engine.advance(QQQ, candle(T2, 110, 110));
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
        AccountLedger engine = newEngine(DecimalUtils.of(1000), DecimalUtils.of("0.001"));
        engine.advance(QQQ, candle(T1, 100, 100));
        engine.sell(QQQ, DecimalUtils.ONE);

        TradeRecord record = engine.exit();
        assertTrue(record.getOrders() == null || record.getOrders().isEmpty());
        assertEquals(0, DecimalUtils.of(1000).compareTo(record.getBalance()));
    }

    @Test
    void sellOrderQuantityMatchesActualFill() {
        AccountLedger engine = newEngine(DecimalUtils.of(1000), DecimalUtils.ZERO);
        engine.advance(QQQ, candle(T1, 100, 100));
        engine.buy(QQQ, DecimalUtils.of(2));
        engine.advance(QQQ, candle(T2, 110, 110));
        engine.sell(QQQ, DecimalUtils.of(5));

        TradeRecord record = engine.exit();
        Order sellOrder = record.getOrders().stream().filter(order -> order.getType() == Side.SELL).findFirst()
                .orElseThrow(AssertionError::new);
        assertEquals(0, DecimalUtils.of(2).compareTo(sellOrder.getQuantity()));
        assertEquals(0, DecimalUtils.ZERO.compareTo(engine.getQuantity(QQQ)));
    }

    private AccountLedger newEngine(BigDecimal initialBalance, BigDecimal feeRate) {
        return new AccountLedger(new TradingConfig(initialBalance, FeeMode.RATE, feeRate, DecimalUtils.EPSILON));
    }

    private Candle candle(long timestamp, long open, long close) {
        return new Candle(timestamp, open, Math.max(open, close), Math.min(open, close), close, 1);
    }
}
