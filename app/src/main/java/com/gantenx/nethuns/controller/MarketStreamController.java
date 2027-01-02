package com.gantenx.nethuns.controller;

import com.gantenx.nethuns.controller.model.QuoteView;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import com.gantenx.nethuns.commons.enums.Period;
import com.gantenx.nethuns.commons.enums.Symbol;
import com.gantenx.nethuns.market.QuoteService;
import com.gantenx.nethuns.market.Stream;
import com.gantenx.nethuns.symbol.SymbolCatalog;

@RestController
@RequestMapping("/api")
public class MarketStreamController {

    private final QuoteService quotes;
    private final SymbolCatalog symbols;

    public MarketStreamController(QuoteService quotes, SymbolCatalog symbols) {
        this.quotes = quotes;
        this.symbols = symbols;
    }

    @GetMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream(@RequestParam("symbol") String rawSymbol,
            @RequestParam(value = "period", required = false, defaultValue = "1d") String rawPeriod) {
        Symbol symbol = symbols.requireMarketSymbol(rawSymbol);
        Period period = symbols.requirePeriod(rawSymbol, rawPeriod);
        // Resolve the first quote before opening the stream so failures surface as normal HTTP errors.
        QuoteView initial = quotes.quote(symbol.name());
        Stream stream = new Stream(symbol, period, quotes);
        return stream.open(initial);
    }
}
