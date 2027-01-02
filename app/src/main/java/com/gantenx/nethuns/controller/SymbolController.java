package com.gantenx.nethuns.controller;

import java.util.List;

import com.gantenx.nethuns.controller.model.IdResponse;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import com.gantenx.nethuns.model.symbol.ListedSymbol;
import com.gantenx.nethuns.symbol.SymbolService;
import com.gantenx.nethuns.model.symbol.SymbolWriteRequest;

@RestController
@RequestMapping("/api/symbols")
public class SymbolController {

    private final SymbolService symbols;

    public SymbolController(SymbolService symbols) {
        this.symbols = symbols;
    }

    @GetMapping
    public List<ListedSymbol> list(@RequestParam(name = "all", defaultValue = "false") boolean all) {
        return symbols.list(all);
    }

    @PostMapping
    public ListedSymbol create(@RequestBody(required = false) SymbolWriteRequest request) {
        return symbols.create(request);
    }

    @PutMapping("/{symbol}")
    public ListedSymbol update(@PathVariable("symbol") String symbol,
            @RequestBody(required = false) SymbolWriteRequest request) {
        return symbols.update(symbol, request);
    }

    @DeleteMapping("/{symbol}")
    public IdResponse delete(@PathVariable("symbol") String symbol) {
        symbols.delete(symbol);
        return IdResponse.of(symbol);
    }
}