package com.gantenx.nethuns.live;

import com.gantenx.nethuns.commons.enums.From;
import com.gantenx.nethuns.commons.enums.Period;
import com.gantenx.nethuns.commons.enums.Symbol;
import com.gantenx.nethuns.source.binance.socket.BinanceLiveClient;
import com.gantenx.nethuns.source.futu.FutuLiveClient;

public final class MarketStreamSupervisor {

    private static final MarketStreamSupervisor INSTANCE = new MarketStreamSupervisor();

    private final BinanceLiveClient binance = new BinanceLiveClient();
    private final FutuLiveClient futu = new FutuLiveClient();
    private volatile boolean started;

    private MarketStreamSupervisor() {}

    public static MarketStreamSupervisor get() {
        return INSTANCE;
    }

    public synchronized void start() {
        if (started) {
            return;
        }
        started = true;
        binance.start();
        futu.start();
    }

    public synchronized void stop() {
        if (!started) {
            return;
        }
        started = false;
        binance.stop();
        futu.stop();
    }

    public synchronized void reload() {
        if (!started) {
            return;
        }
        binance.stop();
        futu.stop();
        binance.start();
        futu.start();
    }

    public void watchKline(Symbol symbol, Period period) {
        if (symbol != null && symbol.getFrom() == From.FUTU) {
            futu.watchKline(symbol, period);
        }
    }

    public void unwatchKline(Symbol symbol, Period period) {
        if (symbol != null && symbol.getFrom() == From.FUTU) {
            futu.unwatchKline(symbol, period);
        }
    }
}
