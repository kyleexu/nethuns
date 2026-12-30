package com.gantenx.nethuns.controller;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import com.gantenx.nethuns.report.ReportCatalog;
import com.gantenx.nethuns.report.ReportNotFoundException;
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

    @ExceptionHandler(ReportNotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public Map<String, String> notFound(ReportNotFoundException exception) {
        Map<String, String> body = new LinkedHashMap<String, String>();
        body.put("error", exception.getMessage());
        return body;
    }

    @ExceptionHandler(IllegalArgumentException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Map<String, String> badRequest(IllegalArgumentException exception) {
        Map<String, String> body = new LinkedHashMap<String, String>();
        body.put("error", exception.getMessage());
        return body;
    }
}
