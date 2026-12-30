package com.gantenx.nethuns.controller;

import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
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

    @GetMapping
    public List<ReportSummary> list() {
        return catalog.list();
    }

    @GetMapping("/{id}")
    public Map<String, Object> detail(@PathVariable("id") String id) {
        return catalog.load(id);
    }
}
