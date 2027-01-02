package com.gantenx.nethuns.execution;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import com.gantenx.nethuns.commons.enums.Proportion;
import com.gantenx.nethuns.commons.enums.Symbol;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.engine.broker.Broker;
import com.gantenx.nethuns.engine.broker.LedgerBroker;
import com.gantenx.nethuns.engine.config.TradingConfig;
import com.gantenx.nethuns.execution.binance.BinanceBroker;
import com.gantenx.nethuns.execution.futu.FutuBroker;
import com.gantenx.nethuns.commons.enums.ExecutionSource;

class BrokerFactoryTest {

    private static final long T1 = 1_704_067_200_000L;
    private static final Symbol QQQ = new Symbol("QQQ", "QQQ", "USD", "FUTU");
    private static final Symbol BTC = new Symbol("BTCUSDT", "BTC", "USDT", "BINANCE");

    @Test
    void localBrokersAdvanceAndLiveBrokersStayUnimplemented() {
        Map<Long, Candle> klines = new LinkedHashMap<>();
        Candle candle = new Candle(T1, 10L, 10L, 10L, 10L, 1L);
        klines.put(T1, candle);

        TradingConfig trading = new TradingConfig();
        Broker backtest = BrokerFactory.createBacktest(QQQ, klines, trading);
        Broker paper = BrokerFactory.createBarDriven(ExecutionSource.PAPER, trading);
        assertTrue(backtest instanceof LedgerBroker);
        assertTrue(paper instanceof LedgerBroker);
        backtest.advance(QQQ, candle);
        paper.advance(QQQ, candle);
        assertEquals(ExecutionSource.PAPER, ExecutionSource.from("paper"));

        Broker binance = BrokerFactory.createBarDriven(ExecutionSource.BINANCE, trading);
        Broker futu = BrokerFactory.createBarDriven(ExecutionSource.FUTU, trading);
        assertTrue(binance instanceof BinanceBroker);
        assertTrue(futu instanceof FutuBroker);
        assertTrue(assertThrows(UnsupportedOperationException.class, () -> binance.advance(BTC, candle)).getMessage()
                .contains("not implemented"));
        assertTrue(assertThrows(UnsupportedOperationException.class, () -> futu.buy(QQQ, Proportion.PROPORTION_OF_100))
                .getMessage().contains("not implemented"));
    }
}
