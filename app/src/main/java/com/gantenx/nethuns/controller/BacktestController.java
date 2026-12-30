package com.gantenx.nethuns.controller;

import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.gantenx.nethuns.backtest.BacktestJob;
import com.gantenx.nethuns.backtest.BacktestRequest;
import com.gantenx.nethuns.backtest.BacktestService;

@RestController
@RequestMapping("/api/backtests")
public class BacktestController {

    private final BacktestService backtests;

    public BacktestController(BacktestService backtests) {
        this.backtests = backtests;
    }

    @GetMapping
    public List<BacktestJob> list() {
        return backtests.list();
    }

    @PostMapping
    public BacktestJob submit(@RequestBody(required = false) BacktestRequest request) {
        return backtests.submit(request);
    }

    @GetMapping("/{id}")
    public BacktestJob detail(@PathVariable("id") String id) {
        return backtests.get(id);
    }
}
