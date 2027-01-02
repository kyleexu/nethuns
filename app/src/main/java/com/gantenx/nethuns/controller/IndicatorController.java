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
import com.gantenx.nethuns.strategy.model.IndicatorSpec;
import com.gantenx.nethuns.model.indicator.IndicatorChart;
import com.gantenx.nethuns.model.indicator.IndicatorCheck;
import com.gantenx.nethuns.indicator.IndicatorService;
import com.gantenx.nethuns.model.indicator.IndicatorUsage;
import com.gantenx.nethuns.model.indicator.IndicatorWriteRequest;
import com.gantenx.nethuns.model.indicator.SavedIndicator;

@RestController
@RequestMapping("/api/indicators")
public class IndicatorController {

    private final IndicatorService indicators;

    public IndicatorController(IndicatorService indicators) {
        this.indicators = indicators;
    }

    @GetMapping
    public List<SavedIndicator> list() {
        return indicators.list();
    }

    @GetMapping("/series")
    public List<IndicatorChart> series(@RequestParam("symbol") String symbol,
            @RequestParam(value = "period", required = false, defaultValue = "1d") String period,
            @RequestParam("start") String start, @RequestParam("end") String end,
            @RequestParam(value = "ids", required = false, defaultValue = "") String ids) {
        return indicators.series(symbol, period, start, end, ids);
    }

    @PostMapping
    public SavedIndicator create(@RequestBody(required = false) IndicatorWriteRequest request) {
        return indicators.create(request);
    }

    @PostMapping("/check")
    public IndicatorCheck check(@RequestParam(value = "id", required = false) String id,
            @RequestBody(required = false) IndicatorWriteRequest request) {
        return indicators.check(request, id);
    }

    @GetMapping("/{id}")
    public SavedIndicator detail(@PathVariable("id") String id) {
        return indicators.get(id);
    }

    @GetMapping("/{id}/usage")
    public IndicatorUsage usage(@PathVariable("id") String id) {
        return indicators.usage(id);
    }

    @GetMapping("/{id}/snapshot")
    public List<IndicatorSpec> snapshot(@PathVariable("id") String id) {
        return indicators.snapshot(id);
    }

    @PutMapping("/{id}")
    public SavedIndicator update(@PathVariable("id") String id,
            @RequestBody(required = false) IndicatorWriteRequest request) {
        return indicators.update(id, request);
    }

    @DeleteMapping("/{id}")
    public IdResponse delete(@PathVariable("id") String id) {
        indicators.delete(id);
        return IdResponse.of(id);
    }
}
