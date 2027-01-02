package com.gantenx.nethuns.controller;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import com.gantenx.nethuns.market.MarketData;
import com.gantenx.nethuns.backtest.BacktestService;
import com.gantenx.nethuns.commons.enums.Period;
import com.gantenx.nethuns.commons.enums.Symbol;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.commons.model.ChartCandle;
import com.gantenx.nethuns.commons.utils.DateUtils;
import com.gantenx.nethuns.market.KlineResponse;
import com.gantenx.nethuns.market.QuoteService;
import com.gantenx.nethuns.market.QuoteView;
import com.gantenx.nethuns.symbol.ListedSymbol;
import com.gantenx.nethuns.symbol.SymbolCatalog;

@RestController
@RequestMapping("/api")
public class MarketController {

    private final MarketData marketData;
    private final QuoteService quotes;
    private final SymbolCatalog symbols;

    public MarketController(MarketData marketData, QuoteService quotes, SymbolCatalog symbols) {
        this.marketData = marketData;
        this.quotes = quotes;
        this.symbols = symbols;
    }

    @GetMapping("/quote")
    public QuoteView quote(@RequestParam("symbol") String symbol) {
        return quotes.quote(symbol);
    }

    @GetMapping("/symbols")
    public List<ListedSymbol> symbols() {
        return symbols.list();
    }

    @GetMapping("/klines")
    public KlineResponse klines(@RequestParam("symbol") String rawSymbol,
            @RequestParam(value = "period", required = false, defaultValue = "1d") String rawPeriod,
            @RequestParam("start") String start, @RequestParam("end") String end) {
        Symbol symbol = symbols.requireMarketSymbol(rawSymbol);
        Period period = symbols.requirePeriod(rawSymbol, rawPeriod);
        long startTs = BacktestService.parseDate(start);
        // Inclusive end-of-day so REST history covers the whole requested end date.
        long endTs = BacktestService.parseDate(end) + Period.D_1.getMillisecond() - 1L;
        Map<Long, Candle> klineMap = new TreeMap<Long, Candle>(marketData.getKLineMap(symbol, period, startTs, endTs));
        List<ChartCandle> candles = new ArrayList<ChartCandle>();
        for (Map.Entry<Long, Candle> entry : klineMap.entrySet()) {
            Candle candle = entry.getValue();
            ChartCandle row = new ChartCandle();
            row.setT(entry.getKey());
            row.setDate(DateUtils.getDate(entry.getKey()));
            row.setOpen(candle.getOpen());
            row.setHigh(candle.getHigh());
            row.setLow(candle.getLow());
            row.setClose(candle.getClose());
            row.setVolume(candle.getVolume());
            candles.add(row);
        }
        KlineResponse body = new KlineResponse();
        body.setSymbol(symbol.name());
        body.setPeriod(period.getDesc());
        body.setCandles(candles);
        return body;
    }
}
