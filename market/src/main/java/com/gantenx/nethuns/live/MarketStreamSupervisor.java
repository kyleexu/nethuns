package com.gantenx.nethuns.live;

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
}
