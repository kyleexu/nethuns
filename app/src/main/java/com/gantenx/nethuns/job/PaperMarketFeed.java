package com.gantenx.nethuns.job;

import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import com.gantenx.nethuns.commons.enums.Period;
import com.gantenx.nethuns.commons.enums.Symbol;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.live.LiveMarketHub;
import com.gantenx.nethuns.live.MarketStreamSupervisor;
import com.gantenx.nethuns.market.QuoteSnapshot;

/**
 * 仿真任务的实时 K 线订阅。只负责挂上 WebSocket、筛出已收盘 bar。
 */
final class PaperMarketFeed implements LiveMarketHub.Listener {

    private final Symbol symbol;
    private final Period period;
    private final LinkedBlockingQueue<Candle> closedBars = new LinkedBlockingQueue<Candle>();
    private Candle forming;
    private boolean attached;
    private volatile boolean accepting;

    PaperMarketFeed(Symbol symbol, Period period) {
        this.symbol = symbol;
        this.period = period;
    }

    synchronized void attach() {
        if (attached) {
            return;
        }
        accepting = true;
        MarketStreamSupervisor.get().watchKline(symbol, period);
        LiveMarketHub.get().addListener(this);
        attached = true;
    }

    synchronized void detach() {
        if (!attached) {
            return;
        }
        accepting = false;
        attached = false;
        LiveMarketHub.get().removeListener(this);
        if (symbol != null && period != null) {
            MarketStreamSupervisor.get().unwatchKline(symbol, period);
        }
    }

    Candle poll(long seconds) throws InterruptedException {
        return closedBars.poll(seconds, TimeUnit.SECONDS);
    }

    Candle poll() {
        return closedBars.poll();
    }

    @Override
    public void onQuote(QuoteSnapshot quote) {}

    @Override
    public void onCandle(String candleSymbol, String candlePeriod, Candle candle, boolean closed) {
        if (!accepting || candle == null || symbol == null || period == null) {
            return;
        }
        if (!symbol.name().equals(candleSymbol) || !period.getDesc().equals(candlePeriod)) {
            return;
        }
        long now = System.currentTimeMillis();
        synchronized (this) {
            if (forming != null && forming.getTimestamp() < candle.getTimestamp()
                    && JobService.completed(forming, period, now)) {
                closedBars.offer(forming);
            }
            if (JobService.completed(candle, period, now)) {
                closedBars.offer(candle);
                forming = null;
            } else if (forming == null || candle.getTimestamp() >= forming.getTimestamp()) {
                forming = candle;
            }
        }
    }
}
