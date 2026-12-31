package com.gantenx.nethuns.controller;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import com.gantenx.nethuns.backtest.BacktestJob;
import com.gantenx.nethuns.backtest.BacktestService;
import com.gantenx.nethuns.report.ReportCatalog;
import com.gantenx.nethuns.report.ReportJson;
import com.gantenx.nethuns.report.ReportSummary;

@RestController
@RequestMapping("/api/reports")
public class ReportController {

    private final ReportCatalog catalog;
    private final BacktestService backtests;

    public ReportController(ReportCatalog catalog, BacktestService backtests) {
        this.catalog = catalog;
        this.backtests = backtests;
    }

    /** Lists reports with the strategy and period of the backtest that produced them. */
    @GetMapping
    public List<ReportSummary> list(@RequestParam(value = "strategy", required = false) String strategy) {
        Map<String, BacktestJob> byReport = new HashMap<String, BacktestJob>();
        for (BacktestJob job : backtests.list()) {
            if (job.getReportId() != null) {
                byReport.put(job.getReportId(), job);
            }
        }
        List<ReportSummary> reports = new ArrayList<ReportSummary>();
        for (ReportSummary report : catalog.list()) {
            BacktestJob job = byReport.get(report.getId());
            if (job != null) {
                report.setStrategy(job.getStrategy());
                report.setPeriod(job.getPeriod());
                report.setStrategyId(strategyId(job.getParamsJson()));
            }
            if (strategy == null || strategy.trim().isEmpty() || strategy.trim().equals(report.getStrategy())
                    || strategy.trim().equals(report.getStrategyId())) {
                reports.add(report);
            }
        }
        return reports;
    }

    @GetMapping("/{id}")
    public Map<String, Object> detail(@PathVariable("id") String id) {
        return catalog.load(id);
    }

    private static String strategyId(String paramsJson) {
        if (paramsJson == null || paramsJson.isEmpty()) {
            return null;
        }
        try {
            Object id = ReportJson.parse(paramsJson).get("strategyId");
            return id == null ? null : String.valueOf(id);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
