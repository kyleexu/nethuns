package com.gantenx.nethuns.controller;

import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import com.gantenx.nethuns.fee.FeeTemplateNotFoundException;
import com.gantenx.nethuns.indicator.IndicatorNotFoundException;
import com.gantenx.nethuns.paper.PaperSessionNotFoundException;
import com.gantenx.nethuns.report.ReportNotFoundException;
import com.gantenx.nethuns.strategy.StrategyNotFoundException;

@RestControllerAdvice
public class ApiExceptionHandler {

    @ExceptionHandler(ReportNotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public Map<String, String> notFound(ReportNotFoundException exception) {
        return error(exception.getMessage());
    }

    @ExceptionHandler(StrategyNotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public Map<String, String> strategyNotFound(StrategyNotFoundException exception) {
        return error(exception.getMessage());
    }

    @ExceptionHandler(PaperSessionNotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public Map<String, String> paperNotFound(PaperSessionNotFoundException exception) {
        return error(exception.getMessage());
    }

    @ExceptionHandler(IndicatorNotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public Map<String, String> indicatorNotFound(IndicatorNotFoundException exception) {
        return error(exception.getMessage());
    }

    @ExceptionHandler(FeeTemplateNotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public Map<String, String> feeTemplateNotFound(FeeTemplateNotFoundException exception) {
        return error(exception.getMessage());
    }

    @ExceptionHandler(IllegalArgumentException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Map<String, String> badRequest(IllegalArgumentException exception) {
        return error(exception.getMessage());
    }

    @ExceptionHandler(IllegalStateException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public Map<String, String> conflict(IllegalStateException exception) {
        return error(exception.getMessage());
    }

    private static Map<String, String> error(String message) {
        Map<String, String> body = new LinkedHashMap<String, String>();
        body.put("error", message);
        return body;
    }
}
