package com.gantenx.nethuns.controller;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.gantenx.nethuns.backtest.IndicatorSpec;
import com.gantenx.nethuns.indicator.IndicatorService;
import com.gantenx.nethuns.indicator.IndicatorWriteRequest;
import com.gantenx.nethuns.indicator.SavedIndicator;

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

    @PostMapping
    public SavedIndicator create(@RequestBody(required = false) IndicatorWriteRequest request) {
        return indicators.create(request);
    }

    @GetMapping("/{id}")
    public SavedIndicator detail(@PathVariable("id") String id) {
        return indicators.get(id);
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
    public Map<String, String> delete(@PathVariable("id") String id) {
        indicators.delete(id);
        Map<String, String> body = new LinkedHashMap<String, String>();
        body.put("id", id);
        return body;
    }
}
