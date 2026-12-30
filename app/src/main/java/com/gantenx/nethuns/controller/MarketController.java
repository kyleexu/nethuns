package com.gantenx.nethuns.controller;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import com.gantenx.nethuns.MarketData;
import com.gantenx.nethuns.backtest.BacktestService;
import com.gantenx.nethuns.commons.enums.Period;
import com.gantenx.nethuns.commons.enums.Symbol;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.commons.utils.DateUtils;
import com.gantenx.nethuns.market.QuoteService;

@RestController
@RequestMapping("/api")
public class MarketController {

    private final MarketData marketData;
    private final QuoteService quotes;

    public MarketController(MarketData marketData, QuoteService quotes) {
        this.marketData = marketData;
        this.quotes = quotes;
    }

    @GetMapping("/quote")
    public Map<String, Object> quote(@RequestParam("symbol") String symbol) {
        return quotes.quote(symbol);
    }

    @GetMapping("/symbols")
    public List<Map<String, Object>> symbols() {
        List<Map<String, Object>> rows = new ArrayList<Map<String, Object>>();
        for (Symbol symbol : Symbol.values()) {
            Map<String, Object> row = new LinkedHashMap<String, Object>();
            row.put("symbol", symbol.name());
            row.put("base", symbol.getBase().name());
            row.put("quote", symbol.getQuote().name());
            row.put("source", symbol.getFrom().name());
            rows.add(row);
        }
        return rows;
    }

    @GetMapping("/klines")
    public Map<String, Object> klines(@RequestParam("symbol") String rawSymbol,
            @RequestParam(value = "period", required = false, defaultValue = "1d") String rawPeriod,
            @RequestParam("start") String start, @RequestParam("end") String end) {
        Symbol symbol = Symbol.valueOf(rawSymbol.trim().toUpperCase());
        Period period = Period.fromDesc(rawPeriod);
        long startTs = BacktestService.parseDate(start);
        // Inclusive end-of-day so REST history covers the whole requested end date.
        long endTs = BacktestService.parseDate(end) + Period.D_1.getMillisecond() - 1L;
        Map<Long, Candle> klineMap = new TreeMap<Long, Candle>(marketData.getKLineMap(symbol, period, startTs, endTs));
        List<Map<String, Object>> candles = new ArrayList<Map<String, Object>>();
        for (Map.Entry<Long, Candle> entry : klineMap.entrySet()) {
            Candle candle = entry.getValue();
            Map<String, Object> row = new LinkedHashMap<String, Object>();
            row.put("t", entry.getKey());
            row.put("date", DateUtils.getDate(entry.getKey()));
            row.put("open", candle.getOpen());
            row.put("high", candle.getHigh());
            row.put("low", candle.getLow());
            row.put("close", candle.getClose());
            row.put("volume", candle.getVolume());
            candles.add(row);
        }
        Map<String, Object> body = new LinkedHashMap<String, Object>();
        body.put("symbol", symbol.name());
        body.put("period", period.getDesc());
        body.put("candles", candles);
        return body;
    }
}
