package com.gantenx.nethuns.controller;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import com.gantenx.nethuns.auth.AuthNotConfiguredException;
import com.gantenx.nethuns.auth.UnauthorizedException;
import com.gantenx.nethuns.fee.FeeTemplateNotFoundException;
import com.gantenx.nethuns.indicator.IndicatorNotFoundException;
import com.gantenx.nethuns.paper.PaperSessionNotFoundException;
import com.gantenx.nethuns.report.ReportNotFoundException;
import com.gantenx.nethuns.strategy.StrategyNotFoundException;

@RestControllerAdvice
public class ApiExceptionHandler {

    @ExceptionHandler(ReportNotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public ErrorBody notFound(ReportNotFoundException exception) {
        return ErrorBody.of(exception.getMessage());
    }

    @ExceptionHandler(StrategyNotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public ErrorBody strategyNotFound(StrategyNotFoundException exception) {
        return ErrorBody.of(exception.getMessage());
    }

    @ExceptionHandler(PaperSessionNotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public ErrorBody paperNotFound(PaperSessionNotFoundException exception) {
        return ErrorBody.of(exception.getMessage());
    }

    @ExceptionHandler(IndicatorNotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public ErrorBody indicatorNotFound(IndicatorNotFoundException exception) {
        return ErrorBody.of(exception.getMessage());
    }

    @ExceptionHandler(FeeTemplateNotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public ErrorBody feeTemplateNotFound(FeeTemplateNotFoundException exception) {
        return ErrorBody.of(exception.getMessage());
    }

    @ExceptionHandler(UnauthorizedException.class)
    @ResponseStatus(HttpStatus.UNAUTHORIZED)
    public ErrorBody unauthorized(UnauthorizedException exception) {
        return ErrorBody.of(exception.getMessage());
    }

    @ExceptionHandler(AuthNotConfiguredException.class)
    @ResponseStatus(HttpStatus.SERVICE_UNAVAILABLE)
    public ErrorBody authNotConfigured(AuthNotConfiguredException exception) {
        return ErrorBody.of(exception.getMessage());
    }

    @ExceptionHandler(IllegalArgumentException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorBody badRequest(IllegalArgumentException exception) {
        return ErrorBody.of(exception.getMessage());
    }

    @ExceptionHandler(IllegalStateException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public ErrorBody conflict(IllegalStateException exception) {
        return ErrorBody.of(exception.getMessage());
    }
}
