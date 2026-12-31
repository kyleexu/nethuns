package com.gantenx.nethuns.controller;

import java.util.ArrayList;
import java.util.List;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import com.gantenx.nethuns.backtest.BacktestJob;
import com.gantenx.nethuns.backtest.BacktestRequest;
import com.gantenx.nethuns.backtest.BacktestService;
import com.gantenx.nethuns.report.BacktestReport;
import com.gantenx.nethuns.report.ReportCatalog;
import com.gantenx.nethuns.report.ReportSummary;

@RestController
@RequestMapping("/api/backtests")
public class BacktestController {

    private final BacktestService backtests;
    private final ReportCatalog catalog;

    public BacktestController(BacktestService backtests, ReportCatalog catalog) {
        this.backtests = backtests;
        this.catalog = catalog;
    }

    /** Lists finished backtests, optionally only those of one strategy id or name. */
    @GetMapping
    public List<ReportSummary> list(@RequestParam(value = "strategy", required = false) String strategy) {
        List<ReportSummary> reports = catalog.list();
        if (strategy == null || strategy.trim().isEmpty()) {
            return reports;
        }
        String wanted = strategy.trim();
        List<ReportSummary> matched = new ArrayList<ReportSummary>();
        for (ReportSummary report : reports) {
            if (wanted.equals(report.getStrategy()) || wanted.equals(report.getStrategyId())) {
                matched.add(report);
            }
        }
        return matched;
    }

    @PostMapping
    public BacktestJob submit(@RequestBody(required = false) BacktestRequest request) {
        return backtests.submit(request);
    }

    @GetMapping("/{id}")
    public Object detail(@PathVariable("id") String id) {
        BacktestJob job = backtests.get(id);
        if ("SUCCEEDED".equals(job.getStatus())) {
            return catalog.load(id);
        }
        return job;
    }

    @DeleteMapping("/{id}")
    public IdResponse delete(@PathVariable("id") String id) {
        catalog.delete(id);
        return IdResponse.of(id);
    }
}
