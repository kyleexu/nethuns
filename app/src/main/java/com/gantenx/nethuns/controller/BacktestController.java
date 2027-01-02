package com.gantenx.nethuns.controller;

import java.util.ArrayList;
import java.util.List;

import com.gantenx.nethuns.controller.model.IdResponse;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import com.gantenx.nethuns.model.job.Job;
import com.gantenx.nethuns.job.JobService;
import com.gantenx.nethuns.model.job.JobStart;
import com.gantenx.nethuns.commons.enums.JobStatus;
import com.gantenx.nethuns.report.ReportCatalog;
import com.gantenx.nethuns.model.report.ReportSummary;

@RestController
@RequestMapping("/api/backtests")
public class BacktestController {

    private final JobService jobs;
    private final ReportCatalog catalog;

    public BacktestController(JobService jobs, ReportCatalog catalog) {
        this.jobs = jobs;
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
    public Job submit(@RequestBody(required = false) JobStart start) {
        return jobs.start(JobStart.backtest(start));
    }

    @GetMapping("/{id}")
    public Object detail(@PathVariable("id") String id) {
        Job job = jobs.getBacktest(id);
        if (job.getStatus() == JobStatus.SUCCEEDED) {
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
