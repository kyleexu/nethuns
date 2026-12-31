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
import com.gantenx.nethuns.strategy.SavedStrategy;
import com.gantenx.nethuns.strategy.StrategyService;
import com.gantenx.nethuns.strategy.StrategyWriteRequest;

@RestController
@RequestMapping("/api/strategies")
public class StrategyController {

    private final StrategyService strategies;

    public StrategyController(StrategyService strategies) {
        this.strategies = strategies;
    }

    @GetMapping
    public List<SavedStrategy> list() {
        return strategies.list();
    }

    @PostMapping
    public SavedStrategy create(@RequestBody(required = false) StrategyWriteRequest request) {
        return strategies.create(request);
    }

    @GetMapping("/{id}")
    public SavedStrategy detail(@PathVariable("id") String id) {
        return strategies.get(id);
    }

    @PutMapping("/{id}")
    public SavedStrategy update(@PathVariable("id") String id,
            @RequestBody(required = false) StrategyWriteRequest request) {
        return strategies.update(id, request);
    }

    @DeleteMapping("/{id}")
    public Map<String, String> delete(@PathVariable("id") String id) {
        strategies.delete(id);
        Map<String, String> body = new LinkedHashMap<String, String>();
        body.put("id", id);
        return body;
    }
}
