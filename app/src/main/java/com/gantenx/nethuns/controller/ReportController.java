package com.gantenx.nethuns.controller;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import com.gantenx.nethuns.report.ReportCatalog;
import com.gantenx.nethuns.report.ReportSummary;

@RestController
@RequestMapping("/api/reports")
public class ReportController {

    private final ReportCatalog catalog;

    public ReportController(ReportCatalog catalog) {
        this.catalog = catalog;
    }

    /** Lists reports, optionally only those of one strategy id or name. */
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

    @DeleteMapping("/{id}")
    public Map<String, String> delete(@PathVariable("id") String id) {
        catalog.delete(id);
        return Collections.singletonMap("id", id);
    }

    @GetMapping("/{id}")
    public Map<String, Object> detail(@PathVariable("id") String id) {
        return catalog.load(id);
    }
}
